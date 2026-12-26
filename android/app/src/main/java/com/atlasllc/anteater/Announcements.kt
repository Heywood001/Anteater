package com.atlasllc.anteater

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL

/** One banner on the home screen. type is info, update, promo or warning. */
data class Announcement(
    val id: String,
    val type: String,
    val text: String,
    val link: String?,
    val startsMs: Long,
    val endsMs: Long,
) {
    fun activeAt(now: Long) = now in startsMs until endsMs
}

/**
 * Banners Heywood can change without an app update: Anteater reads announcements.json from the
 * GitHub repo (main branch) at most every 6 hours, keeps the last copy for offline use, and falls
 * back to the built-in list. Every banner has an end date, so nothing seasonal stays forever.
 */
object Announcements {
    const val SOURCE = "https://raw.githubusercontent.com/Heywood001/anteater/main/announcements.json"
    private const val SIX_HOURS = 6L * 60 * 60 * 1000

    /** Built in, so the app still has its Christmas greeting offline. Ends Jan 3, 2027 (EAT). */
    val builtIn = listOf(
        Announcement("xmas-2026", "promo", "Merry Christmas and a happy New Year from Anteater",
            null, 1796072400000L, 1798923600000L)
    )

    /** Reads the JSON file's list. Bad entries are skipped; links must be https on a trusted host. */
    fun parse(json: String): List<Announcement> {
        val arr = try {
            val t = json.trim()
            if (t.startsWith("{")) JSONObject(t).optJSONArray("announcements") ?: JSONArray() else JSONArray(t)
        } catch (_: Exception) { return emptyList() }
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val id = o.optString("id").take(64)
            val text = o.optString("text").take(200)
            val ends = o.optLong("ends", 0L)
            if (id.isBlank() || text.isBlank() || ends <= 0L) return@mapNotNull null
            val type = o.optString("type", "info").takeIf { it in setOf("info", "update", "promo", "warning") } ?: "info"
            Announcement(id, type, text, safeLink(o.optString("link", "")), o.optLong("starts", 0L), ends)
        }
    }

    private val trustedHosts = setOf("anteater.unbiasedplanet.co.ke", "github.com", "www.facebook.com", "facebook.com")

    fun safeLink(raw: String): String? = try {
        val u = URI(raw)
        if (u.scheme == "https" && (u.host in trustedHosts || u.host == URI(Site.SITE_URL).host)) raw else null
    } catch (_: Exception) { null }

    /** The first banner that is on now and that the person hasn't closed. */
    fun pick(list: List<Announcement>, dismissed: Set<String>, now: Long): Announcement? =
        list.firstOrNull { it.activeAt(now) && it.id !in dismissed }

    suspend fun current(ctx: Context): Announcement? = withContext(Dispatchers.IO) {
        val prefs = ctx.getSharedPreferences("anteater_announcements", Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        if (now - prefs.getLong("fetched_at", 0L) > SIX_HOURS) {
            try {
                val c = URL(SOURCE).openConnection() as HttpURLConnection
                c.connectTimeout = 8000; c.readTimeout = 10000
                if (c.responseCode == 200) {
                    val body = c.inputStream.bufferedReader().use { it.readText() }.take(20_000)
                    if (parse(body).isNotEmpty() || body.contains("announcements")) {
                        prefs.edit().putString("cached", body).putLong("fetched_at", now).apply()
                    }
                } else prefs.edit().putLong("fetched_at", now).apply()
            } catch (_: Exception) { /* offline: keep the last copy */ }
        }
        val remote = prefs.getString("cached", null)?.let { parse(it) }.orEmpty()
        val dismissed = prefs.getStringSet("dismissed", emptySet()).orEmpty()
        pick(remote + builtIn.filter { b -> remote.none { it.id == b.id } }, dismissed, now)
    }

    /** Where soda tips go, from the "tip" part of announcements.json. Junk values are ignored. */
    data class TipTarget(val mpesa: String, val isTill: Boolean, val paypal: String) {
        val any get() = mpesa.isNotBlank() || paypal.isNotBlank()
    }

    private val phoneRe = Regex("""^0[17]\d{8}$""")
    private val tillRe = Regex("""^\d{5,7}$""")
    private val emailRe = Regex("""^[A-Za-z0-9._%+-]{1,64}@[A-Za-z0-9.-]{1,180}\.[A-Za-z]{2,24}$""")

    fun parseTip(json: String?): TipTarget? = try {
        val o = JSONObject(json?.trim().orEmpty()).optJSONObject("tip")
        if (o == null) null else {
            val till = o.optBoolean("till", false)
            val raw = o.optString("mpesa").replace(" ", "")
            val mpesa = if ((till && tillRe.matches(raw)) || (!till && phoneRe.matches(raw))) raw else ""
            val paypal = o.optString("paypal").trim().takeIf { emailRe.matches(it) }.orEmpty()
            TipTarget(mpesa, till, paypal)
        }
    } catch (_: Exception) { null }

    /** The tip target from the last copy of announcements.json, else TipConfig. */
    fun tip(ctx: Context): TipTarget {
        val cached = ctx.getSharedPreferences("anteater_announcements", Context.MODE_PRIVATE).getString("cached", null)
        return parseTip(cached)?.takeIf { it.any }
            ?: TipTarget(TipConfig.MPESA_NUMBER, TipConfig.MPESA_IS_TILL, TipConfig.PAYPAL_EMAIL)
    }

    fun dismiss(ctx: Context, id: String) {
        val prefs = ctx.getSharedPreferences("anteater_announcements", Context.MODE_PRIVATE)
        val set = prefs.getStringSet("dismissed", emptySet()).orEmpty() + id
        prefs.edit().putStringSet("dismissed", set).apply()
    }
}
