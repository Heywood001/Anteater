package com.atlasllc.anteater

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Anteater isn't on the Play Store, so it checks GitHub for a newer version once a day
 * and the screen shows a "new version" card when there is one.
 */
object Updates {
    private const val LATEST = "https://api.github.com/repos/Heywood001/anteater/releases/latest"
    private const val DAY_MS = 24L * 60 * 60 * 1000

    /** Returns the newer version name (like "0.4"), or null. Network errors just return the last answer. */
    suspend fun newerVersion(ctx: Context, force: Boolean = false): String? = withContext(Dispatchers.IO) {
        val prefs = ctx.getSharedPreferences("anteater_updates", Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        if (force || now - prefs.getLong("checked_at", 0L) > DAY_MS) {
            try {
                val c = URL(LATEST).openConnection() as HttpURLConnection
                c.connectTimeout = 10000; c.readTimeout = 15000
                c.setRequestProperty("Accept", "application/vnd.github+json")
                if (c.responseCode == 200) {
                    val tag = JSONObject(c.inputStream.bufferedReader().use { it.readText() }).optString("tag_name")
                    prefs.edit().putString("latest", tag.removePrefix("v")).putLong("checked_at", now).apply()
                }
            } catch (_: Exception) { }
        }
        val latest = prefs.getString("latest", null) ?: return@withContext null
        if (isNewer(latest, BuildConfig.VERSION_NAME)) latest else null
    }

    /** "0.10" is newer than "0.9"; compares number by number. */
    fun isNewer(a: String, b: String): Boolean {
        val x = a.split('.').map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        val y = b.split('.').map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(x.size, y.size)) {
            val d = (x.getOrElse(i) { 0 }) - (y.getOrElse(i) { 0 })
            if (d != 0) return d > 0
        }
        return false
    }
}
