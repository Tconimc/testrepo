package com.natsuki.chat

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Persistência local: definições (SharedPreferences) e histórico (JSON em filesDir). */
class Store(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("natsuki", Context.MODE_PRIVATE)
    private val file = File(ctx.filesDir, "history.json")

    fun loadSettings(): AppSettings {
        val d = AppSettings()
        return AppSettings(
            provider = runCatching { Provider.valueOf(prefs.getString("provider", d.provider.name)!!) }.getOrDefault(d.provider),
            theme = prefs.getString("theme", d.theme) ?: d.theme,
            freeModel = prefs.getString("freeModel", d.freeModel) ?: d.freeModel,
            geminiKey = prefs.getString("geminiKey", d.geminiKey) ?: d.geminiKey,
            geminiModel = (prefs.getString("geminiModel", d.geminiModel) ?: d.geminiModel).takeUnless { it.startsWith("gemini-2") } ?: d.geminiModel,
            orKey = prefs.getString("orKey", d.orKey) ?: d.orKey,
            orModel = prefs.getString("orModel", d.orModel) ?: d.orModel,
            apiKey = prefs.getString("apiKey", d.apiKey) ?: d.apiKey,
            model = prefs.getString("model", d.model) ?: d.model,
            language = prefs.getString("language", d.language) ?: d.language,
            pitch = prefs.getFloat("pitch", d.pitch),
            rate = prefs.getFloat("rate", d.rate),
            speakInChat = prefs.getBoolean("speakInChat", d.speakInChat),
        )
    }

    fun saveSettings(s: AppSettings) {
        prefs.edit()
            .putString("provider", s.provider.name).putString("theme", s.theme)
            .putString("freeModel", s.freeModel).putString("geminiKey", s.geminiKey).putString("geminiModel", s.geminiModel).putString("orKey", s.orKey).putString("orModel", s.orModel)
            .putString("apiKey", s.apiKey).putString("model", s.model)
            .putString("language", s.language).putFloat("pitch", s.pitch)
            .putFloat("rate", s.rate).putBoolean("speakInChat", s.speakInChat)
            .apply()
    }

    fun loadHistory(): List<ChatMessage> = try {
        if (!file.exists()) emptyList() else {
            val arr = JSONArray(file.readText())
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                ChatMessage(
                    id = o.getLong("id"), fromUser = o.getBoolean("u"), text = o.getString("t"),
                    expression = Expression.fromTag(o.optString("e")),
                    viaVoice = o.optBoolean("v"), time = o.optLong("ts"),
                )
            }
        }
    } catch (e: Exception) {
        emptyList()
    }

    @Synchronized
    fun saveHistory(list: List<ChatMessage>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(JSONObject().put("id", it.id).put("u", it.fromUser).put("t", it.text)
                .put("e", it.expression.tag).put("v", it.viaVoice).put("ts", it.time))
        }
        val tmp = File(file.parentFile, "history.tmp")
        tmp.writeText(arr.toString())
        tmp.renameTo(file)
    }
}
