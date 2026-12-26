package com.pourledger.scan

import android.content.Context
import com.pourledger.data.newId
import org.json.JSONArray
import org.json.JSONObject

/** The request formats the app can speak. */
enum class Provider(val label: String, val baseUrl: String, val models: List<String>) {
    GEMINI("Google Gemini", "https://generativelanguage.googleapis.com/v1beta",
        listOf("gemini-3.5-flash-lite", "gemini-3.8-flash")),
    CLAUDE("Anthropic Claude", "https://api.anthropic.com/v1",
        listOf("claude-haiku-5-5", "claude-sonnet-5-6", "claude-opus-5-6")),
    OPENAI("OpenAI", "https://api.openai.com/v1",
        listOf("gpt-6-luna", "gpt-6.1-terra", "gpt-6.2-sol")),
    CUSTOM("Other (OpenAI-compatible)", "", emptyList()),
}

data class AiProfile(
    val id: String = newId(),
    val name: String = "",
    val provider: Provider = Provider.GEMINI,
    val model: String = Provider.GEMINI.models.first(),
    val key: String = "",
    val baseUrl: String = "", // used by CUSTOM only
)

/** Keys stay in this app's private settings on this phone. They are not part of sync or Android backup. */
object AiStore {
    private fun prefs(context: Context) = context.getSharedPreferences("ai", Context.MODE_PRIVATE)

    fun profiles(context: Context): List<AiProfile> {
        migrate(context)
        val saved = JSONArray(prefs(context).getString("profiles", "[]"))
        return (0 until saved.length()).map { i ->
            val o = saved.getJSONObject(i)
            AiProfile(
                o.getString("id"), o.getString("name"),
                Provider.entries.firstOrNull { it.name == o.getString("provider") } ?: Provider.CUSTOM,
                o.getString("model"), o.getString("key"), o.optString("baseUrl"),
            )
        }
    }

    private fun write(context: Context, list: List<AiProfile>) {
        val array = JSONArray()
        list.forEach {
            array.put(
                JSONObject().put("id", it.id).put("name", it.name).put("provider", it.provider.name)
                    .put("model", it.model).put("key", it.key).put("baseUrl", it.baseUrl)
            )
        }
        prefs(context).edit().putString("profiles", array.toString()).apply()
    }

    /** The key to use, or null to read on the phone. */
    fun active(context: Context): AiProfile? {
        val list = profiles(context)
        val id = prefs(context).getString("active", null)
        return list.firstOrNull { it.id == id }
    }

    fun choose(context: Context, id: String?) = prefs(context).edit().putString("active", id).apply()

    /** Adds a new profile or replaces the one with the same id. */
    fun save(context: Context, profile: AiProfile) {
        val list = profiles(context)
        val isNew = list.none { it.id == profile.id }
        write(context, if (isNew) list + profile else list.map { if (it.id == profile.id) profile else it })
        if (isNew) choose(context, profile.id)
    }

    fun remove(context: Context, id: String) {
        write(context, profiles(context).filter { it.id != id })
        if (prefs(context).getString("active", null) == id) choose(context, null)
    }

    fun customModels(context: Context, provider: Provider): List<String> =
        prefs(context).getString("models_${provider.name}", "").orEmpty().split("\n").filter { it.isNotBlank() }

    fun setCustomModels(context: Context, provider: Provider, models: List<String>) =
        prefs(context).edit().putString("models_${provider.name}", models.distinct().joinToString("\n")).apply()

    // Version 0.5 kept a single Gemini key. Turn it into a profile once.
    private fun migrate(context: Context) {
        val old = prefs(context).getString("key", "").orEmpty()
        if (old.isEmpty()) return
        val model = prefs(context).getString("model", null) ?: Provider.GEMINI.models.first()
        val profile = AiProfile(name = "Gemini", model = model, key = old)
        prefs(context).edit().remove("key").remove("model").apply()
        write(context, listOf(profile))
        choose(context, profile.id)
    }
}
