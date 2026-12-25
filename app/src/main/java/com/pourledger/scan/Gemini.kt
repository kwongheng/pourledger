package com.pourledger.scan

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.util.Base64
import com.pourledger.ui.photoFile
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** Optional reading with Google's Gemini API, using the user's own key. Photos leave the phone only then. */
object Gemini {
    const val DEFAULT_MODEL = "gemini-3.5-flash-lite"

    private fun prefs(context: Context) = context.getSharedPreferences("ai", Context.MODE_PRIVATE)
    fun key(context: Context): String = prefs(context).getString("key", "").orEmpty()
    fun model(context: Context): String = prefs(context).getString("model", DEFAULT_MODEL).orEmpty()
    fun save(context: Context, key: String, model: String) =
        prefs(context).edit().putString("key", key.trim()).putString("model", model.trim().ifEmpty { DEFAULT_MODEL }).apply()

    private const val PROMPT =
        "These photos show one bag of coffee beans and any cards that came with it. " +
        "Return a JSON object with the string keys roaster, name, country, region, farm, varietal, process, notes, roastDate. " +
        "roaster is the company that roasted the coffee, often shown as a logo. farm may be a farm, producer or washing station. " +
        "notes are the flavour notes, comma separated. roastDate is yyyy-mm-dd, read day-first when ambiguous, " +
        "and is never a best-before date. Use only what is visible in the photos. Use an empty string for anything not shown."

    /** A smaller, upright JPEG, which uploads faster. */
    private fun encode(file: File): String {
        val bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val longest = maxOf(info.size.width, info.size.height)
            if (longest > 1600) {
                decoder.setTargetSize(info.size.width * 1600 / longest, info.size.height * 1600 / longest)
            }
        }
        val bytes = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 85, bytes)
        return Base64.encodeToString(bytes.toByteArray(), Base64.NO_WRAP)
    }

    /** Throws with a readable message if the request fails. */
    suspend fun read(context: Context, fileNames: List<String>): BagInfo = withContext(Dispatchers.IO) {
        val parts = JSONArray().put(JSONObject().put("text", PROMPT))
        fileNames.take(6).map { photoFile(context, it) }.filter { it.length() > 0 }.forEach {
            parts.put(JSONObject().put("inline_data", JSONObject().put("mime_type", "image/jpeg").put("data", encode(it))))
        }
        val body = JSONObject()
            .put("contents", JSONArray().put(JSONObject().put("parts", parts)))
            .put("generationConfig", JSONObject().put("responseMimeType", "application/json"))

        val url = URL("https://generativelanguage.googleapis.com/v1beta/models/${model(context)}:generateContent")
        val connection = url.openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 20_000
            connection.readTimeout = 60_000
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json")
            connection.setRequestProperty("x-goog-api-key", key(context))
            connection.outputStream.use { it.write(body.toString().toByteArray()) }
            val code = connection.responseCode
            if (code != 200) {
                val detail = connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                val message = runCatching { JSONObject(detail).getJSONObject("error").getString("message") }.getOrDefault("")
                error("error $code. $message")
            }
            val reply = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
            val answer = reply.getJSONArray("candidates").getJSONObject(0).getJSONObject("content").getJSONArray("parts")
            val text = (0 until answer.length()).joinToString("") { answer.getJSONObject(it).optString("text") }
            val json = JSONObject(text)
            fun field(name: String) = if (json.isNull(name)) "" else json.optString(name).trim()
            val date = field("roastDate").takeIf { runCatching { LocalDate.parse(it) }.isSuccess }.orEmpty()
            BagInfo(
                field("roaster"), field("name"), field("country"), field("region"), field("farm"),
                field("varietal"), field("process"), field("notes"), date,
            )
        } finally {
            connection.disconnect()
        }
    }
}
