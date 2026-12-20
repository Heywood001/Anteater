package com.atlasllc.anteater

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** One saved file, for the History list. */
data class Saved(val name: String, val uri: String, val mime: String, val audio: Boolean, val at: Long)

/** Remembers the last 100 files Anteater saved, newest first. Kept on the phone only. */
class History(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("anteater_history", Context.MODE_PRIVATE)

    fun all(): List<Saved> {
        val arr = try { JSONArray(prefs.getString("items", "[]")) } catch (_: Exception) { JSONArray() }
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            Saved(o.optString("name"), o.optString("uri"), o.optString("mime"), o.optBoolean("audio"), o.optLong("at"))
        }
    }

    @Synchronized
    fun add(name: String, uri: String, mime: String, audio: Boolean) {
        val items = listOf(Saved(name, uri, mime, audio, System.currentTimeMillis())) + all()
        save(items.take(MAX))
    }

    fun remove(item: Saved) = save(all().filterNot { it.uri == item.uri && it.at == item.at })

    fun clear() = prefs.edit().remove("items").apply()

    private fun save(items: List<Saved>) {
        val arr = JSONArray()
        items.forEach {
            arr.put(JSONObject().put("name", it.name).put("uri", it.uri).put("mime", it.mime)
                .put("audio", it.audio).put("at", it.at))
        }
        prefs.edit().putString("items", arr.toString()).apply()
    }

    companion object { const val MAX = 100 }
}
