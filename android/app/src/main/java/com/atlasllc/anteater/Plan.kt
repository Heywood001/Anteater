package com.atlasllc.anteater

import android.annotation.SuppressLint
import android.content.Context
import android.provider.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Keeps track of free downloads, the KES 20 day pass and sign-in.
 *
 * The free count is kept on the phone. The day pass is checked with the payments
 * server (PlanConfig.BACKEND_URL), which is the only thing that can say a payment
 * really went through.
 */
class Plan(private val ctx: Context) {
    private val prefs = ctx.getSharedPreferences("anteater_plan", Context.MODE_PRIVATE)

    @SuppressLint("HardwareIds")
    val deviceId: String =
        Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ANDROID_ID) ?: "unknown"

    val freeUsed: Int get() = prefs.getInt("free_used", 0)
    val freeLeft: Int get() = (PlanConfig.FREE_DOWNLOADS - freeUsed).coerceAtLeast(0)
    val passUntil: Long get() = prefs.getLong("pass_until", 0L)
    val hasPass: Boolean get() = System.currentTimeMillis() < passUntil
    val account: String? get() = prefs.getString("account", null)
    val signedIn: Boolean get() = account != null
    val paymentsOpen: Boolean get() = PlanConfig.PAYMENTS_ON && PlanConfig.BACKEND_URL.isNotBlank()

    /**
     * True once the payments server says it can really take M-Pesa (live Paystack key and
     * database set). Until then nobody is stopped at 5, because nobody could pay.
     */
    val paymentsReady: Boolean get() = paymentsOpen && prefs.getBoolean("payments_ready", false)

    /**
     * True if one more link may be fed. Links already waiting or downloading count against the
     * free ones too, so five free can't turn into fifty by queueing them all at once.
     */
    fun canDownload(inProgress: Int = 0): Boolean = hasPass || !paymentsReady || freeLeft - inProgress > 0

    /** Asks the server whether payments are switched on, and remembers the answer. */
    suspend fun refreshReady(): Boolean = withContext(Dispatchers.IO) {
        if (!paymentsOpen) return@withContext false
        try {
            val res = get("/api/health")
            val ready = res.optBoolean("paymentsReady",
                res.optString("paystackKey") == "live" && res.optString("database") == "set")
            prefs.edit().putBoolean("payments_ready", ready).apply()
        } catch (_: Exception) { }
        paymentsReady
    }

    /** Counts a finished download against the free ones, unless a day pass is on. */
    fun recordDownload() {
        if (!hasPass) prefs.edit().putInt("free_used", freeUsed + 1).apply()
    }

    /** Short line for the pill on the main screen. */
    fun pill(): String = when {
        hasPass -> {
            val mins = (passUntil - System.currentTimeMillis()) / 60000
            "Day pass · ${mins / 60}h ${mins % 60}m left"
        }
        !PlanConfig.PAYMENTS_ON -> "Free · no limits"
        !paymentsReady -> "Free for now"
        freeLeft > 0 -> "$freeLeft of ${PlanConfig.FREE_DOWNLOADS} free left"
        else -> "Day pass · KES ${PlanConfig.DAY_PASS_KES}"
    }

    fun summary(): String = when {
        hasPass -> {
            val mins = (passUntil - System.currentTimeMillis()) / 60000
            "Day pass on: unlimited downloads for ${mins / 60}h ${mins % 60}m more."
        }
        !PlanConfig.PAYMENTS_ON -> "Anteater is free: no download limit and no ads."
        !paymentsReady -> "Free downloads for everyone while M-Pesa payments are set up."
        freeLeft > 0 -> "$freeLeft free download${if (freeLeft == 1) "" else "s"} left."
        else -> "Free downloads used. A day of unlimited downloads is KES ${PlanConfig.DAY_PASS_KES}."
    }

    /** Asks the server to send an M-Pesa prompt to this phone number. Returns a payment id. */
    suspend fun requestPayment(phone: String): String = withContext(Dispatchers.IO) {
        val body = JSONObject()
            .put("phone", phone)
            .put("device", deviceId)
            .put("account", account ?: JSONObject.NULL)
            .put("amount", PlanConfig.DAY_PASS_KES)
        val res = post("/api/pay", body)
        res.optString("paymentId").ifBlank { throw Exception(res.optString("error", "Payment could not start")) }
    }

    /** Asks the server whether this device (or account) has a paid day pass, and saves the answer. */
    suspend fun refreshPass(): Boolean = withContext(Dispatchers.IO) {
        if (!paymentsOpen) return@withContext hasPass
        val q = "device=" + deviceId + (account?.let { "&account=" + java.net.URLEncoder.encode(it, "UTF-8") } ?: "")
        val res = get("/api/pass?$q")
        // Only a real answer changes the saved pass; a server hiccup must not wipe a paid pass.
        if (!res.has("passUntil")) return@withContext hasPass
        val until = res.optLong("passUntil", 0L)
        prefs.edit().putLong("pass_until", until).apply()
        System.currentTimeMillis() < until
    }

    fun saveAccount(name: String?) {
        prefs.edit().putString("account", name).apply()
    }

    private fun post(path: String, body: JSONObject): JSONObject {
        val c = URL(PlanConfig.BACKEND_URL.trimEnd('/') + path).openConnection() as HttpURLConnection
        c.requestMethod = "POST"
        c.connectTimeout = 15000; c.readTimeout = 30000
        c.setRequestProperty("Content-Type", "application/json")
        c.doOutput = true
        c.outputStream.use { it.write(body.toString().toByteArray()) }
        return read(c)
    }

    private fun get(path: String): JSONObject {
        val c = URL(PlanConfig.BACKEND_URL.trimEnd('/') + path).openConnection() as HttpURLConnection
        c.connectTimeout = 15000; c.readTimeout = 30000
        return read(c)
    }

    private fun read(c: HttpURLConnection): JSONObject {
        val stream = if (c.responseCode in 200..299) c.inputStream else c.errorStream
        val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        return if (text.isBlank()) JSONObject() else JSONObject(text)
    }
}
