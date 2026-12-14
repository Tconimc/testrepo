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
