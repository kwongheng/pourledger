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

/** Reads bag photos with the chosen AI service. Photos leave the phone only through this. */
object AiReader {
    private const val PROMPT =
        "These photos show one bag of coffee beans and any cards that came with it. " +
        "Return only a JSON object with the string keys roaster, name, country, region, farm, varietal, process, notes, roastDate. " +
        "roaster is the company that roasted the coffee, often shown as a logo. farm may be a farm, producer or washing station. " +
        "notes are the flavour notes, comma separated. roastDate is yyyy-mm-dd, read day-first when ambiguous, " +
        "and is never a best-before date. Use only what is visible in the photos. Use an empty string for anything not shown."

    private fun obj(vararg pairs: Pair<String, Any>) = JSONObject().apply { pairs.forEach { put(it.first, it.second) } }
    private fun list(items: List<Any>) = JSONArray().apply { items.forEach { put(it) } }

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

    private fun post(url: String, headers: Map<String, String>, body: JSONObject): JSONObject {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 20_000
            connection.readTimeout = 90_000
            connection.doOutput = true
            // A redirect could carry the key to another server, so none is followed.
            connection.instanceFollowRedirects = false
            connection.setRequestProperty("Content-Type", "application/json")
            headers.forEach { (name, value) -> connection.setRequestProperty(name, value) }
            connection.outputStream.use { it.write(body.toString().toByteArray()) }
            val code = connection.responseCode
            if (code != 200) {
                val detail = connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                val message = runCatching { JSONObject(detail).getJSONObject("error").getString("message") }.getOrDefault("")
                error("error $code. $message")
            }
            return JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
        } finally {
            connection.disconnect()
        }
    }

    private fun joinText(parts: JSONArray) = (0 until parts.length()).joinToString("") { parts.getJSONObject(it).optString("text") }

    private fun gemini(p: AiProfile, images: List<String>): String {
        val parts = listOf(obj("text" to PROMPT)) +
            images.map { obj("inline_data" to obj("mime_type" to "image/jpeg", "data" to it)) }
        val reply = post(
            "${p.provider.baseUrl}/models/${p.model}:generateContent",
            mapOf("x-goog-api-key" to p.key),
            obj("contents" to list(listOf(obj("parts" to list(parts))))),
        )
        return joinText(reply.getJSONArray("candidates").getJSONObject(0).getJSONObject("content").getJSONArray("parts"))
    }

    private fun claude(p: AiProfile, images: List<String>): String {
        val content = images.map {
            obj("type" to "image", "source" to obj("type" to "base64", "media_type" to "image/jpeg", "data" to it))
        } + obj("type" to "text", "text" to PROMPT)
        val reply = post(
            "${p.provider.baseUrl}/messages",
            mapOf("x-api-key" to p.key, "anthropic-version" to "2023-06-01"),
            obj("model" to p.model, "max_tokens" to 4000,
                "messages" to list(listOf(obj("role" to "user", "content" to list(content))))),
        )
        return joinText(reply.getJSONArray("content"))
    }

    private fun openAi(p: AiProfile, images: List<String>): String {
        val base = if (p.provider == Provider.CUSTOM) p.baseUrl.trimEnd('/') else p.provider.baseUrl
        require(base.startsWith("https://")) { "The address must start with https://" }
        val content = listOf(obj("type" to "text", "text" to PROMPT)) +
            images.map { obj("type" to "image_url", "image_url" to obj("url" to "data:image/jpeg;base64,$it")) }
        val reply = post(
            "$base/chat/completions",
            mapOf("Authorization" to "Bearer ${p.key}"),
            obj("model" to p.model, "messages" to list(listOf(obj("role" to "user", "content" to list(content))))),
        )
        return reply.getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content")
    }

    /** Throws with a readable message if the request fails. */
    suspend fun read(context: Context, profile: AiProfile, fileNames: List<String>): BagInfo = withContext(Dispatchers.IO) {
        val images = fileNames.map { photoFile(context, it) }.filter { it.length() > 0 }.take(6).map(::encode)
        require(images.isNotEmpty()) { "There is no photo to read." }
        val answer = when (profile.provider) {
            Provider.GEMINI -> gemini(profile, images)
            Provider.CLAUDE -> claude(profile, images)
            Provider.OPENAI, Provider.CUSTOM -> openAi(profile, images)
        }
        // Some models wrap the JSON in other text.
        val start = answer.indexOf('{')
        val end = answer.lastIndexOf('}')
        require(start >= 0 && end > start) { "The model did not return bag details." }
        val json = JSONObject(answer.substring(start, end + 1))
        fun field(name: String) = if (json.isNull(name)) "" else json.optString(name).trim()
        val date = field("roastDate").takeIf { runCatching { LocalDate.parse(it) }.isSuccess }.orEmpty()
        BagInfo(
            field("roaster"), field("name"), field("country"), field("region"), field("farm"),
            field("varietal"), field("process"), field("notes"), date,
        )
    }
}
