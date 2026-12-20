package com.atlasllc.anteater

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.text.format.DateUtils
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.yausername.youtubedl_android.YoutubeDL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : AppCompatActivity() {

    private lateinit var link: EditText
    private lateinit var tagline: TextView
    private lateinit var go: TextView
    private lateinit var cancel: TextView
    private lateinit var progress: ProgressBar
    private lateinit var status: TextView
    private lateinit var planPill: TextView
    private lateinit var rings: RingsView
    private lateinit var rain: MatrixRainView
    private lateinit var plan: Plan

    private lateinit var formatChips: List<TextView>
    private lateinit var qualityChips: List<TextView>
    private var audioOnly = false
    private var height = 0

    private var engineReady = false
    private var seenFinished = -1
    private var xmasClosed = false
    /** Set while the person is away paying on the website. */
    private var waitingForPayment = false
    private var pendingAfterPermission: List<Job>? = null

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean("xmasClosed", xmasClosed)
        outState.putBoolean("waitingForPayment", waitingForPayment)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        plan = Plan(this)
        waitingForPayment = savedInstanceState?.getBoolean("waitingForPayment") == true

        link = findViewById(R.id.link)
        tagline = findViewById(R.id.tagline)
        go = findViewById(R.id.go)
        cancel = findViewById(R.id.cancel)
        progress = findViewById(R.id.progress)
        status = findViewById(R.id.status)
        planPill = findViewById(R.id.plan_pill)
        rings = findViewById(R.id.rings)
        rain = findViewById(R.id.rain)

        findViewById<TextView>(R.id.footer).text = "Anteater ${BuildConfig.VERSION_NAME} · a product of ATLAS LLC"

        // Christmas banner until Jan 3, 2027 (EAT); hides itself after that.
        val xmas = findViewById<View>(R.id.xmas_banner)
        xmasClosed = savedInstanceState?.getBoolean("xmasClosed") == true
        if (Christmas.bannerOn() && !xmasClosed) {
            xmas.visibility = View.VISIBLE
            findViewById<View>(R.id.xmas_close).setOnClickListener {
                xmas.visibility = View.GONE
                xmasClosed = true
            }
        }

        // A new funny line each time the app opens.
        tagline.text = resources.getStringArray(R.array.taglines).random()

        // MP4 / MP3 and quality as chips.
        formatChips = listOf(findViewById(R.id.format_mp4), findViewById(R.id.format_mp3))
        qualityChips = listOf(R.id.q_best, R.id.q_1080, R.id.q_720, R.id.q_480, R.id.q_360).map { findViewById(it) }
        val heights = listOf(0, 1080, 720, 480, 360)
        val prefs = getSharedPreferences("anteater", MODE_PRIVATE)
        audioOnly = prefs.getBoolean("audio_only", false)
        height = prefs.getInt("height", 0)
        formatChips.forEachIndexed { i, chip ->
            chip.onTap {
                audioOnly = i == 1
                prefs.edit().putBoolean("audio_only", audioOnly).apply()
                markChoices(heights)
            }
        }
        qualityChips.forEachIndexed { i, chip ->
            chip.onTap {
                height = heights[i]
                prefs.edit().putInt("height", height).apply()
                markChoices(heights)
            }
        }
        markChoices(heights)

        findViewById<View>(R.id.paste).onTap { pasteFromClipboard() }
        go.onTap { startDownload() }
        cancel.onTap { DownloadService.stopCurrent() }
        planPill.onTap { if (!plan.hasPass && plan.paymentsReady) showPassDialog() else status.text = plan.summary() }
        link.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_GO) { startDownload(); true } else false
        }
        findViewById<View>(R.id.open_history).onTap { showHistory() }
        findViewById<View>(R.id.soda).onTap { showTipDialog() }
        findViewById<View>(R.id.share_app).onTap { shareApp() }

        // Premium tiles: shown here, done on the website.
        findViewById<View>(R.id.tile_pass).onTap { if (plan.hasPass) status.text = plan.summary() else openPay() }
        findViewById<View>(R.id.tile_batch).onTap { showBatchDialog() }
        findViewById<View>(R.id.tile_idm).onTap { Site.open(this, "#bar", plan) }
        findViewById<View>(R.id.tile_rachael).onTap { Site.open(this, "#rachael", plan) }
        findViewById<View>(R.id.tile_pc).onTap { Site.open(this, "", plan) }
        val torrent = findViewById<LinearLayout>(R.id.tile_torrent)
        if (Site.TORRENT_ON) {
            torrent.onTap { Site.open(this, "torrent.html", plan) }
        } else {
            (torrent.getChildAt(1) as TextView).setText(R.string.tile_torrent_soon)
            torrent.alpha = 0.55f
            torrent.onTap { Toast.makeText(this, R.string.tile_torrent_soon, Toast.LENGTH_SHORT).show() }
        }

        findViewById<View>(R.id.update_get).onTap { Site.open(this, "#get", plan) }

        readSharedLink(intent)
        if (intent?.getBooleanExtra(DownloadService.EXTRA_SHOW_HISTORY, false) == true) showHistory()
        prepareEngine()
        watchDownloads()
        checkForUpdate()
    }

    private fun markChoices(heights: List<Int>) {
        formatChips.forEachIndexed { i, c -> c.isSelected = (i == 1) == audioOnly }
        qualityChips.forEachIndexed { i, c ->
            c.isSelected = heights[i] == height
            c.isEnabled = !audioOnly
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readSharedLink(intent)
        if (intent.getBooleanExtra(DownloadService.EXTRA_SHOW_HISTORY, false)) showHistory()
    }

    /** Picks up a link shared from another app, like YouTube or TikTok. */
    private fun readSharedLink(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND) return
        val text = intent.getStringExtra(Intent.EXTRA_TEXT) ?: return
        val url = Regex("https?://\\S+").find(text)?.value ?: return
        link.setText(url)
        if (engineReady) startDownload()
    }

    /** Unpacks yt-dlp, Python and ffmpeg on first run, then fetches the newest yt-dlp. */
    private fun prepareEngine() {
        if (!DownloadHub.state.value.busy) showStatus("Anteater is waking up…", busyBar = true)
        lifecycleScope.launch {
            val error = withContext(Dispatchers.IO) {
                try { DownloadService.ensureEngine(applicationContext); null }
                catch (e: Exception) { e.message ?: "unknown error" }
            }
            if (error != null) {
                showStatus("Could not start the downloader: $error", isError = true)
                go.isEnabled = false
                return@launch
            }
            engineReady = true
            try { plan.refreshReady() } catch (_: Exception) { }
            refreshPlanPill()
            if (!DownloadHub.state.value.busy) {
                showStatus("Ready. Paste a link and feed it.\n" + plan.summary())
                if (link.text.isNotBlank()) startDownload()
            }

            // Sites change often, so keep yt-dlp fresh. Failing here is fine.
            withContext(Dispatchers.IO) {
                try {
                    if (!DownloadHub.state.value.busy) {
                        YoutubeDL.getInstance().updateYoutubeDL(applicationContext, YoutubeDL.UpdateChannel._STABLE)
                    }
                } catch (_: Exception) { }
            }
        }
    }

    /** Follows the background downloader and mirrors it on screen. */
    private fun watchDownloads() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                DownloadHub.read.collect { s ->
                    if (seenFinished == -1) seenFinished = s.finishedCount
                    val downloading = s.busy
                    go.isEnabled = !downloading && engineReady
                    cancel.visibility = if (downloading) View.VISIBLE else View.GONE
                    rings.setFast(downloading)
                    rain.setFast(downloading)
                    if (downloading) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                        progress.visibility = View.VISIBLE
                        progress.isIndeterminate = s.percent < 0
                        if (s.percent >= 0) progress.progress = s.percent.toInt()
                        val more = if (s.waiting > 0) "\n${s.waiting} more link(s) waiting." else ""
                        status.setTextColor(ContextCompat.getColor(this@MainActivity, R.color.text_soft))
                        status.text = when {
                            s.message.startsWith("Skipped") || s.message.startsWith("Done") -> s.message + more
                            s.percent >= 0 && s.etaSeconds > 0 -> "Chewing… ${s.percent.toInt()}% (${s.etaSeconds}s left)$more"
                            s.percent >= 0 -> "Chewing… ${s.percent.toInt()}%$more"
                            else -> "Chewing…$more"
                        }
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                        progress.visibility = View.GONE
                        if (s.message.isNotBlank() && engineReady) {
                            showStatus(
                                if (s.isError) s.message else s.message + "\n" + plan.summary(),
                                isError = s.isError
                            )
                        }
                    }
                    if (s.finishedCount != seenFinished) {
                        seenFinished = s.finishedCount
                        refreshPlanPill()
                        if (!s.busy) {
                            link.text.clear()
                            tagline.text = resources.getStringArray(R.array.taglines).random()
                            maybeShowTip()
                        }
                    }
                }
            }
        }
    }

    private fun pasteFromClipboard() {
        val clip = (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).primaryClip
        val text = clip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(this)?.toString()
        if (text.isNullOrBlank()) {
            showStatus("Nothing to paste. Copy a video link first.")
            return
        }
        link.setText(Regex("https?://\\S+").find(text)?.value ?: text.trim())
    }

    private fun startDownload() {
        if (!engineReady || DownloadHub.state.value.busy) return
        val url = link.text.toString().trim()
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            showStatus("That is not a full link. It should start with https://", isError = true)
            return
        }
        if (!plan.canDownload()) { showPassDialog(); return }
        enqueue(listOf(Job(url, audioOnly, if (audioOnly) 0 else height)))
    }

    /** Hands links to the background downloader, after asking for any permission it needs. */
    private fun enqueue(jobs: List<Job>) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE)
            != PackageManager.PERMISSION_GRANTED
        ) {
            pendingAfterPermission = jobs
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE), REQ_STORAGE)
            return
        }
        val prefs = getSharedPreferences("anteater", MODE_PRIVATE)
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED &&
            !prefs.getBoolean("asked_notify", false)
        ) {
            prefs.edit().putBoolean("asked_notify", true).apply()
            pendingAfterPermission = jobs
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQ_NOTIFY)
            return
        }
        DownloadService.enqueue(applicationContext, jobs)
    }

    private fun openPay() {
        waitingForPayment = true
        Site.open(this, "pay.html", plan)
    }

    /** Free downloads used: the day pass is paid on the website, then Anteater checks for it here. */
    private fun showPassDialog() {
        val view = layoutInflater.inflate(R.layout.dialog_pass, null)
        val dialog = AlertDialog.Builder(this).setView(view).create()
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        view.findViewById<TextView>(R.id.pass_body).text = getString(
            R.string.pass_web_body, PlanConfig.FREE_DOWNLOADS, PlanConfig.DAY_PASS_KES, PlanConfig.PASS_HOURS
        )
        val pay = view.findViewById<Button>(R.id.pass_pay)
        pay.text = getString(R.string.pass_web_go, PlanConfig.DAY_PASS_KES)
        pay.setOnClickListener { dialog.dismiss(); openPay() }
        view.findViewById<Button>(R.id.pass_close).setOnClickListener { dialog.dismiss() }
        dialog.show()
    }

    /** Several links at once. Needs a day pass, which is bought on the website. */
    private fun showBatchDialog() {
        if (DownloadHub.state.value.busy) return
        if (plan.paymentsReady && !plan.hasPass) { showPassDialog(); return }
        val view = layoutInflater.inflate(R.layout.dialog_batch, null)
        val dialog = AlertDialog.Builder(this).setView(view).create()
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        val box = view.findViewById<EditText>(R.id.batch_links)
        view.findViewById<Button>(R.id.batch_go).setOnClickListener {
            val links = Regex("https?://\\S+").findAll(box.text).map { it.value }.distinct().toList()
            if (links.isEmpty()) {
                box.error = getString(R.string.batch_empty)
                return@setOnClickListener
            }
            dialog.dismiss()
            enqueue(links.map { Job(it, audioOnly, if (audioOnly) 0 else height) })
        }
        view.findViewById<Button>(R.id.batch_close).setOnClickListener { dialog.dismiss() }
        dialog.show()
    }

    override fun onResume() {
        super.onResume()
        refreshPlanPill()
        if (plan.paymentsOpen) lifecycleScope.launch {
            try {
                plan.refreshReady()
                val had = plan.hasPass
                val now = plan.refreshPass()
                if (now && !had && waitingForPayment) {
                    waitingForPayment = false
                    showStatus(getString(R.string.pass_done) + "\n" + plan.summary())
                } else if (!now && waitingForPayment && !DownloadHub.state.value.busy) {
                    showStatus(getString(R.string.pass_web_wait))
                }
            } catch (_: Exception) { }
            refreshPlanPill()
        }
    }

    private fun refreshPlanPill() {
        planPill.text = plan.pill()
    }

    private fun checkForUpdate() {
        lifecycleScope.launch {
            val newer = Updates.newerVersion(applicationContext) ?: return@launch
            findViewById<TextView>(R.id.update_text).text =
                getString(R.string.update_text, newer, BuildConfig.VERSION_NAME)
            findViewById<View>(R.id.update_card).visibility = View.VISIBLE
        }
    }

    /** The list of saved files, newest first, with Open and Share. */
    private fun showHistory() {
        val items = History(this).all()
        val pad = (16 * resources.displayMetrics.density).toInt()
        val list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.panel)
            setPadding(pad, pad, pad, pad)
        }
        list.addView(TextView(this).apply {
            setText(R.string.history_title)
            textSize = 20f
            setTypeface(android.graphics.Typeface.MONOSPACE, android.graphics.Typeface.BOLD)
            setTextColor(ContextCompat.getColor(context, R.color.matrix_green))
            setPadding(0, 0, 0, pad / 2)
        })
        val dialog = AlertDialog.Builder(this).setView(ScrollView(this).apply { addView(list) }).create()
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        if (items.isEmpty()) {
            list.addView(TextView(this).apply {
                setText(R.string.history_empty)
                setTextColor(ContextCompat.getColor(context, R.color.text_soft))
            })
        }
        items.forEach { item ->
            val row = layoutInflater.inflate(R.layout.row_history, list, false)
            row.findViewById<TextView>(R.id.h_name).text = (if (item.audio) "♪ " else "▶ ") + item.name
            row.findViewById<TextView>(R.id.h_when).text =
                DateUtils.getRelativeTimeSpanString(item.at, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS)
            row.findViewById<View>(R.id.h_open).onTap { openSaved(item) }
            row.findViewById<View>(R.id.h_share).onTap { shareSaved(item) }
            list.addView(row)
        }
        if (items.isNotEmpty()) {
            list.addView(TextView(this).apply {
                setText(R.string.history_clear)
                setTextColor(ContextCompat.getColor(context, R.color.text_muted))
                setPadding(0, pad, 0, 0)
                onTap { History(context).clear(); dialog.dismiss() }
            })
        }
        dialog.show()
    }

    private fun openSaved(item: Saved) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse(item.uri), item.mime)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
        } catch (_: Exception) {
            Toast.makeText(this, R.string.history_gone, Toast.LENGTH_SHORT).show()
        }
    }

    /** Shares the saved file itself, for example to WhatsApp. */
    private fun shareSaved(item: Saved) {
        try {
            val send = Intent(Intent.ACTION_SEND).setType(item.mime)
                .putExtra(Intent.EXTRA_STREAM, Uri.parse(item.uri))
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            startActivity(Intent.createChooser(send, getString(R.string.share)))
        } catch (_: Exception) {
            Toast.makeText(this, R.string.history_gone, Toast.LENGTH_SHORT).show()
        }
    }

    private fun shareApp() {
        val text = getString(R.string.share_app_text, Site.SITE_URL)
        startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, text), getString(R.string.share_app)))
    }

    /** After a few downloads, and then once every few days, ask kindly for a soda. */
    private fun maybeShowTip() {
        val prefs = getSharedPreferences("anteater", MODE_PRIVATE)
        val count = prefs.getInt("downloads", 0) + 1
        prefs.edit().putInt("downloads", count).apply()
        val last = prefs.getLong("tip_shown_at", 0L)
        val gapMs = TipConfig.DAYS_BETWEEN * 24L * 60 * 60 * 1000
        if (count >= TipConfig.SHOW_AFTER_DOWNLOADS && System.currentTimeMillis() - last >= gapMs) {
            prefs.edit().putLong("tip_shown_at", System.currentTimeMillis()).apply()
            showTipDialog()
        }
    }

    private fun showTipDialog() {
        val view = layoutInflater.inflate(R.layout.dialog_tip, null)
        val dialog = AlertDialog.Builder(this).setView(view).create()
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)

        val mpesaBox = view.findViewById<View>(R.id.tip_mpesa)
        if (TipConfig.MPESA_NUMBER.isBlank()) {
            mpesaBox.visibility = View.GONE
        } else {
            view.findViewById<TextView>(R.id.tip_mpesa_label).setText(
                if (TipConfig.MPESA_IS_TILL) R.string.tip_mpesa_till else R.string.tip_mpesa_send
            )
            view.findViewById<TextView>(R.id.tip_mpesa_value).text = TipConfig.MPESA_NUMBER
            view.findViewById<Button>(R.id.tip_mpesa_copy).setOnClickListener {
                copyText("M-Pesa", TipConfig.MPESA_NUMBER)
            }
        }

        val paypalBox = view.findViewById<View>(R.id.tip_paypal)
        if (TipConfig.PAYPAL_EMAIL.isBlank()) {
            paypalBox.visibility = View.GONE
        } else {
            view.findViewById<TextView>(R.id.tip_paypal_value).text = TipConfig.PAYPAL_EMAIL
            view.findViewById<Button>(R.id.tip_paypal_copy).setOnClickListener {
                copyText("PayPal", TipConfig.PAYPAL_EMAIL)
            }
        }

        view.findViewById<Button>(R.id.tip_close).setOnClickListener { dialog.dismiss() }
        dialog.show()
    }

    private fun copyText(label: String, value: String) {
        (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager)
            .setPrimaryClip(ClipData.newPlainText(label, value))
        Toast.makeText(this, R.string.tip_copied, Toast.LENGTH_SHORT).show()
    }

    private fun showStatus(message: String, isError: Boolean = false, busyBar: Boolean = false) {
        progress.visibility = if (busyBar) View.VISIBLE else View.GONE
        if (busyBar) progress.isIndeterminate = true
        status.setTextColor(ContextCompat.getColor(this, if (isError) R.color.danger else R.color.text_soft))
        status.text = message
    }

    override fun onRequestPermissionsResult(code: Int, perms: Array<out String>, results: IntArray) {
        super.onRequestPermissionsResult(code, perms, results)
        val jobs = pendingAfterPermission
        pendingAfterPermission = null
        when (code) {
            REQ_STORAGE -> if (results.firstOrNull() == PackageManager.PERMISSION_GRANTED && jobs != null) enqueue(jobs)
                else showStatus("Anteater needs storage permission to save videos.", isError = true)
            // Downloads still run without notifications, so carry on either way.
            REQ_NOTIFY -> if (jobs != null) DownloadService.enqueue(applicationContext, jobs)
        }
    }

    companion object {
        private const val REQ_STORAGE = 7
        private const val REQ_NOTIFY = 8
    }
}
