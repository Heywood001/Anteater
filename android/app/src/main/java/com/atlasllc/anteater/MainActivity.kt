package com.atlasllc.anteater

import android.Manifest
import android.app.RecoverableSecurityException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.text.Editable
import android.text.TextWatcher
import android.view.HapticFeedbackConstants
import android.view.LayoutInflater
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.yausername.youtubedl_android.YoutubeDL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job as CoJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class MainActivity : AppCompatActivity() {

    private lateinit var plan: Plan
    private lateinit var settings: Settings
    private lateinit var rain: MatrixRainView
    private lateinit var rings: RingsView

    // Home
    private lateinit var link: EditText
    private lateinit var linkClear: View
    private lateinit var linkInfo: TextView
    private lateinit var go: TextView
    private lateinit var status: TextView
    private lateinit var planPill: TextView
    private lateinit var qualityRow: FlowLayout
    private lateinit var qualityLabel: View
    private lateinit var formatVideo: TextView
    private lateinit var formatAudio: TextView

    private var engineReady = false
    private lateinit var quips: QuipTicker
    private var brandTaps = 0
    private var lastSecret = ""
    private var sniffJob: CoJob? = null
    private var sniffed: Sniffed? = null
    private var sniffedUrl: String? = null
    private var choices: List<QualityChoice> = defaultChoices()
    private var waitingForPayment = false
    private var pendingAfterPermission: List<DownloadItem>? = null
    private var pendingDelete: DownloadItem? = null

    // Tabs
    private val tabs = listOf("home", "downloads", "library", "tools", "settings")
    private var tab = "home"
    private lateinit var navItems: List<View>
    private lateinit var pageViews: List<View>

    // Lists
    private lateinit var dlAdapter: ItemAdapter
    private lateinit var libAdapter: ItemAdapter
    private var libFilter = "all"
    private var libSort = "newest"
    private var libQuery = ""

    private val deleteLauncher = registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { res ->
        val item = pendingDelete ?: return@registerForActivityResult
        pendingDelete = null
        if (res.resultCode == RESULT_OK) {
            // Android 11+ deletes on its own; Android 10 needs a second try now that it's allowed.
            if (Build.VERSION.SDK_INT == Build.VERSION_CODES.Q) runCatching { contentResolver.delete(Uri.parse(item.savedUri), null, null) }
            DownloadStore.remove(item.id)
            toast("Deleted")
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("tab", tab)
        outState.putBoolean("waitingForPayment", waitingForPayment)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        DownloadStore.load(applicationContext)
        plan = Plan(this)
        settings = Settings(this)
        waitingForPayment = savedInstanceState?.getBoolean("waitingForPayment") == true
        rain = findViewById(R.id.rain)
        rings = findViewById(R.id.rings)
        applyMotion()

        setUpNav()
        setUpHome()
        setUpDownloads()
        setUpLibrary()
        setUpTools()
        setUpSettings()
        findViewById<View>(R.id.open_settings).onTap { showTab("settings") }
        setUpTopBar()
        setUpLegalLine()

        showTab(savedInstanceState?.getString("tab") ?: intent?.getStringExtra(DownloadService.EXTRA_TAB) ?: "home")
        readSharedLink(intent)
        prepareEngine()
        watchStore()
        showBanner()
        DownloadService.kick(applicationContext) // carries on anything queued before a restart
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        rings.post { sizeRings() } // portrait and landscape get their own ring size
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.getStringExtra(DownloadService.EXTRA_TAB)?.let { showTab(it) }
        readSharedLink(intent)
    }

    // ---------------- Navigation ----------------

    private fun setUpNav() {
        val nav = findViewById<LinearLayout>(R.id.nav)
        val icons = listOf(R.drawable.ic_nav_home, R.drawable.ic_nav_downloads, R.drawable.ic_nav_library, R.drawable.ic_nav_tools, R.drawable.ic_nav_settings)
        val labels = listOf(R.string.nav_home, R.string.nav_downloads, R.string.nav_library, R.string.nav_tools, R.string.nav_settings)
        val tint = ContextCompat.getColorStateList(this, R.color.nav_tint)
        navItems = tabs.indices.map { i ->
            LinearLayout(this).apply {
                // Icon above label, both centred in an equal fifth of the bar.
                orientation = LinearLayout.VERTICAL
                gravity = android.view.Gravity.CENTER
                setBackgroundResource(R.drawable.nav_item)
                isClickable = true; isFocusable = true
                layoutParams = LinearLayout.LayoutParams(0, dp(56), 1f).apply { marginStart = dp(2); marginEnd = dp(2) }
                contentDescription = getString(labels[i])
                addView(ImageView(context).apply {
                    setImageResource(icons[i]); imageTintList = tint
                    layoutParams = LinearLayout.LayoutParams(dp(24), dp(24)).apply { gravity = android.view.Gravity.CENTER_HORIZONTAL }
                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                    isDuplicateParentStateEnabled = true
                })
                addView(TextView(context).apply {
                    setText(labels[i]); textSize = 11f; setTextColor(tint)
                    gravity = android.view.Gravity.CENTER
                    maxLines = 1; includeFontPadding = false
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                        .apply { topMargin = dp(3) }
                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                    isDuplicateParentStateEnabled = true
                })
                setOnClickListener { showTab(tabs[i]) }
                nav.addView(this)
            }
        }
        pageViews = listOf(R.id.page_home, R.id.page_downloads, R.id.page_library, R.id.page_tools, R.id.page_settings).map { findViewById(it) }
    }

    /** Home, How to download and Desktop version, right under the name. */
    private fun setUpTopBar() {
        findViewById<View>(R.id.top_home).onTap {
            showTab("home")
            (findViewById<View>(R.id.page_home) as? ScrollView)?.smoothScrollTo(0, 0)
        }
        findViewById<View>(R.id.top_how).onTap { showHowTo() }
        findViewById<View>(R.id.top_desktop).onTap { Site.open(this, "", plan) }
    }

    /** "Anteater is a product of ATLAS LLC. By using this app you agree to our terms and conditions." */
    private fun setUpLegalLine() {
        val tv = findViewById<TextView>(R.id.legal_line)
        val terms = getString(R.string.legal_terms)
        val full = getString(R.string.legal_line, terms)
        val start = full.indexOf(terms)
        val span = android.text.SpannableString(full)
        span.setSpan(object : android.text.style.ClickableSpan() {
            override fun onClick(widget: View) = openTerms()
            override fun updateDrawState(ds: android.text.TextPaint) {
                ds.color = color(R.color.matrix_green); ds.isUnderlineText = true
            }
        }, start, start + terms.length, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        tv.text = span
        tv.movementMethod = android.text.method.LinkMovementMethod.getInstance()
        tv.highlightColor = android.graphics.Color.TRANSPARENT
    }

    private fun openTerms() = startActivity(Intent(this, TermsActivity::class.java))

    /** Four steps, shown in the app so they work offline. */
    private fun showHowTo() {
        val steps = listOf(
            "1. Copy a link" to "In YouTube, TikTok, Instagram, Facebook or another app, tap Share, then Copy link. Or tap Share and pick Anteater straight away.",
            "2. Paste it here" to "Tap Paste on Home. The rain turns purple and gold when Anteater spots a link.",
            "3. Pick MP4 or MP3" to "Choose video or music, and the quality you want. Best is already picked.",
            "4. Feed it" to "Tap Feed it. Your file is saved in Downloads/Anteater, and you'll find it in Library too.",
        )
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(20), dp(22), dp(8))
        }
        steps.forEach { (h, b) ->
            col.addView(TextView(this).apply {
                text = h; textSize = 16f; setTextColor(color(R.color.matrix_green))
                typeface = android.graphics.Typeface.create(android.graphics.Typeface.MONOSPACE, android.graphics.Typeface.BOLD)
                setPadding(0, dp(10), 0, dp(2))
            })
            col.addView(TextView(this).apply {
                text = b; textSize = 14f; setTextColor(color(R.color.text_soft)); setLineSpacing(dp(2).toFloat(), 1f)
            })
        }
        col.addView(TextView(this).apply {
            text = "Only download what you have the right to save."
            textSize = 12f; setTextColor(color(R.color.text_muted)); setPadding(0, dp(16), 0, 0)
        })
        AlertDialog.Builder(this)
            .setTitle(R.string.how_title)
            .setView(col)
            .setPositiveButton("Got it", null)
            .setNeutralButton("Terms") { _, _ -> openTerms() }
            .show()
    }

    private fun showTab(name: String) {
        tab = if (name in tabs) name else "home"
        val i = tabs.indexOf(tab)
        pageViews.forEachIndexed { j, v -> v.visibility = if (j == i) View.VISIBLE else View.GONE }
        navItems.forEachIndexed { j, v ->
            val on = j == i
            v.isSelected = on
            // The active item lifts a little; motion "off" keeps it still.
            val target = if (on && settings.motion != "off") 1.08f else 1f
            v.animate().scaleX(target).scaleY(target).setDuration(180).start()
        }
        findViewById<View>(R.id.top_home)?.isSelected = tab == "home"
        hideKeyboard()
        if (tab == "library") pruneMissing()
    }

    // ---------------- Home ----------------

    private fun setUpHome() {
        link = findViewById(R.id.link)
        linkClear = findViewById(R.id.link_clear)
        linkInfo = findViewById(R.id.link_info)
        go = findViewById(R.id.go)
        status = findViewById(R.id.status)
        planPill = findViewById(R.id.plan_pill)
        qualityRow = findViewById(R.id.quality_row)
        qualityLabel = findViewById(R.id.quality_label)
        formatVideo = findViewById(R.id.format_mp4)
        formatAudio = findViewById(R.id.format_audio)
        quips = QuipTicker(findViewById(R.id.tagline))
        // Easter egg: tap ANTEATER at the top seven times.
        findViewById<View>(R.id.brand).setOnClickListener {
            if (++brandTaps >= 7) { brandTaps = 0; quips.say("You found me. Now feed me. 🐜"); buzz() }
        }
        sizeRings()

        formatVideo.onTap { settings.audioOnly = false; renderChoices() }
        formatAudio.onTap { settings.audioOnly = true; renderChoices() }
        findViewById<View>(R.id.paste).onTap { pasteFromClipboard() }
        linkClear.onTap { link.text.clear(); link.requestFocus() }
        go.onTap { feed() }
        planPill.onTap {
            when {
                !PlanConfig.PAYMENTS_ON && Announcements.tip(this).any -> showTipDialog()
                !plan.hasPass && plan.paymentsReady -> showPassDialog()
                else -> status(plan.summary())
            }
        }
        link.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_GO) { feed(); true } else false
        }
        link.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) = onLinkChanged()
        })
        findViewById<View>(R.id.p_more).onTap { showTab("downloads") }
        renderChoices()
        onLinkChanged()
    }

    /** Rings take about 60% of the screen width (less in landscape), never more than 230dp. */
    private fun sizeRings() {
        val m = resources.displayMetrics
        val size = minOf((m.widthPixels * 0.6f).toInt(), (m.heightPixels * 0.34f).toInt(), dp(230)).coerceAtLeast(dp(120))
        rings.layoutParams = rings.layoutParams.apply { width = size; height = size }
    }

    private fun onLinkChanged() {
        val text = link.text.toString()
        linkClear.visibility = if (text.isEmpty()) View.GONE else View.VISIBLE
        val word = text.trim().lowercase()
        Quips.secret[word]?.let { if (word != lastSecret) { lastSecret = word; quips.say(it) } }
        if (word.isEmpty()) lastSecret = ""
        if (word in Quips.secret) { linkInfo.text = ""; go.isEnabled = false; return }
        sniffJob?.cancel()
        val check = Links.check(text)
        if (text.isBlank()) {
            linkInfo.text = ""
            go.isEnabled = engineReady
            sniffed = null; sniffedUrl = null; choices = defaultChoices(); renderChoices()
            setRingsIdle()
            return
        }
        when (check) {
            is Links.Check.Bad -> {
                linkInfo.setTextColor(color(R.color.danger))
                linkInfo.text = check.reason
                go.isEnabled = false
                setRingsIdle()
            }
            is Links.Check.Ok -> {
                go.isEnabled = engineReady
                linkInfo.setTextColor(color(R.color.text_muted))
                if (sniffedUrl == check.url && sniffed != null) return
                linkInfo.text = check.site ?: "Link spotted"
                if (!DownloadStore.items.value.any { it.status == DlStatus.RUNNING }) setRingsMode(RingsView.Mode.DETECTED)
                if (settings.sniff) sniffJob = lifecycleScope.launch {
                    delay(600) // wait until the person stops typing
                    linkInfo.text = "Sniffing…"
                    pulse(go, true)
                    try {
                        val s = Sniffer.sniff(applicationContext, check.url)
                        sniffed = s; sniffedUrl = check.url
                        choices = Qualities.choices(s.formats)
                        val len = if (s.durationSec > 0) " · " + Sizes.time(s.durationSec.toLong()) else ""
                        linkInfo.text = (s.title ?: check.site ?: "Ready") + len
                        renderChoices()
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        linkInfo.text = "Couldn't check qualities. I'll still try."
                        choices = defaultChoices(); renderChoices()
                    } finally { pulse(go, false) }
                }
            }
        }
    }

    /** Rings and rain move together: a pasted link turns the rain purple and gold. */
    private fun setRingsMode(mode: RingsView.Mode, percent: Float = -1f) {
        rings.setMode(mode, percent)
        rain.setMood(if (mode == RingsView.Mode.DETECTED) MatrixRainView.Mood.LINK else MatrixRainView.Mood.CALM)
    }

    private fun setRingsIdle() {
        if (!DownloadStore.items.value.any { it.status == DlStatus.RUNNING }) setRingsMode(RingsView.Mode.IDLE)
    }

    private fun defaultChoices() = listOf(0, 1080, 720, 480, 360).map { QualityChoice(it, if (it == 0) "Best" else "${it}p", 0) }

    /** Format and quality chips. Qualities come from the link itself when it could be looked up. */
    private fun renderChoices() {
        val audio = settings.audioOnly
        formatVideo.isSelected = !audio
        formatAudio.isSelected = audio
        formatAudio.text = "Audio (${settings.audioFormat.uppercase()})"
        qualityRow.removeAllViews()
        if (audio) {
            (qualityLabel as TextView).text = getString(R.string.label_audio_format)
            val est = sniffed?.let { Qualities.audioBytes(it.formats) } ?: 0
            listOf("mp3", "m4a").forEach { f ->
                qualityRow.addView(chip(f.uppercase() + if (est > 0) " · ~${Sizes.human(est)}" else "", settings.audioFormat == f) {
                    settings.audioFormat = f; renderChoices()
                })
            }
            return
        }
        (qualityLabel as TextView).text = getString(R.string.label_quality)
        if (choices.none { it.height == settings.height }) settings.height = 0
        choices.forEach { c ->
            val label = c.label + if (c.bytes > 0) " · ~${Sizes.human(c.bytes)}" else ""
            qualityRow.addView(chip(label, c.height == settings.height) { settings.height = c.height; renderChoices() })
        }
    }

    private fun chip(text: String, selected: Boolean, action: () -> Unit): TextView =
        (LayoutInflater.from(this).inflate(R.layout.chip, qualityRow, false) as TextView).apply {
            this.text = text; isSelected = selected; onTap(action)
        }

    private fun pasteFromClipboard() {
        val clip = (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).primaryClip
        val text = clip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(this)?.toString()
        if (text.isNullOrBlank()) { status("Nothing to paste. Copy a link first."); return }
        link.setText(Links.extract(text) ?: text.trim())
        link.setSelection(link.text.length)
    }

    private fun readSharedLink(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND) return
        val url = Links.extract(intent.getStringExtra(Intent.EXTRA_TEXT)) ?: return
        showTab("home")
        link.setText(url)
        if (engineReady) feed()
    }

    /** "Feed it": checks the link, the plan and doubles, then hands it to the background downloader. */
    private fun feed() {
        if (!engineReady) { status("Anteater is still waking up…"); return }
        val check = Links.check(link.text.toString())
        if (check is Links.Check.Bad) { status(check.reason, error = true); return }
        val ok = check as Links.Check.Ok
        if (!plan.canDownload(DownloadStore.items.value.count { it.active || it.status == DlStatus.PAUSED })) { showPassDialog(); return }
        val item = DownloadItem(
            url = ok.url, site = ok.site, title = sniffed?.takeIf { sniffedUrl == ok.url }?.title,
            audioOnly = settings.audioOnly, height = if (settings.audioOnly) 0 else settings.height,
            audioFormat = settings.audioFormat,
        )
        val all = DownloadStore.items.value
        if (all.any { it.active && it.sameAs(item) }) { status("Already chewing that link. It's in Downloads."); return }
        val done = all.firstOrNull { it.status == DlStatus.DONE && it.sameAs(item) }
        buzz()
        if (done != null) {
            AlertDialog.Builder(this)
                .setTitle("Already in your library")
                .setMessage("You downloaded this before: ${done.savedName ?: done.title ?: "this file"}. Download it again?")
                .setPositiveButton("Download again") { _, _ -> enqueue(listOf(item)) }
                .setNegativeButton("Keep the one I have", null)
                .show()
            return
        }
        enqueue(listOf(item))
    }

    private fun enqueue(items: List<DownloadItem>) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
        ) {
            pendingAfterPermission = items
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE), REQ_STORAGE)
            return
        }
        val prefs = getSharedPreferences("anteater", MODE_PRIVATE)
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED &&
            !prefs.getBoolean("asked_notify", false)
        ) {
            prefs.edit().putBoolean("asked_notify", true).apply()
            pendingAfterPermission = items
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQ_NOTIFY)
            return
        }
        DownloadService.enqueue(applicationContext, items)
        link.text.clear()
        hideKeyboard()
        status(if (items.size == 1) "" else "${items.size} links queued.")
    }

    private fun prepareEngine() {
        status("Anteater is waking up…")
        go.isEnabled = false
        lifecycleScope.launch {
            val error = withContext(Dispatchers.IO) {
                try { DownloadService.ensureEngine(applicationContext); null } catch (e: Exception) { e.message ?: "unknown error" }
            }
            if (error != null) { status("Could not start the downloader: $error", error = true); return@launch }
            engineReady = true
            onLinkChanged()
            try { plan.refreshReady() } catch (_: Exception) { }
            refreshPill()
            if (DownloadStore.items.value.none { it.active }) status("")
            if (link.text.isNotBlank() && intent?.action == Intent.ACTION_SEND) feed()
            // Sites change often, so keep yt-dlp fresh, once a day, when nothing is downloading.
            val prefs = getSharedPreferences("anteater", MODE_PRIVATE)
            if (System.currentTimeMillis() - prefs.getLong("engine_updated", 0) > 24L * 3600_000 &&
                DownloadStore.items.value.none { it.active }) {
                withContext(Dispatchers.IO) {
                    try {
                        YoutubeDL.getInstance().updateYoutubeDL(applicationContext, YoutubeDL.UpdateChannel._STABLE)
                        prefs.edit().putLong("engine_updated", System.currentTimeMillis()).apply()
                    } catch (_: Exception) { }
                }
            }
        }
    }

    /** Mirrors the download list on Home (progress card, rings), Downloads and Library. */
    private fun watchStore() {
        val card = findViewById<View>(R.id.progress_card)
        val pTitle = findViewById<TextView>(R.id.p_title)
        val pBar = findViewById<ProgressBar>(R.id.p_bar)
        val pStats = findViewById<TextView>(R.id.p_stats)
        val pMore = findViewById<TextView>(R.id.p_more)
        val pPause = findViewById<TextView>(R.id.p_pause)
        val pStop = findViewById<TextView>(R.id.p_stop)
        var lastDone = -1
        val shownFailures = mutableSetOf<String>()
        var firstEmit = true
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                DownloadStore.items.collect { items ->
                    val running = items.filter { it.status == DlStatus.RUNNING }
                    val queued = items.filter { it.status == DlStatus.QUEUED }
                    val focus = running.firstOrNull() ?: queued.lastOrNull()
                        ?: items.firstOrNull { it.status == DlStatus.PAUSED }
                    if (focus == null) {
                        card.visibility = View.GONE
                        rain.setFast(false)
                        if (rings.isShown) onLinkChangedRingsOnly()
                    } else {
                        card.visibility = View.VISIBLE
                        pTitle.text = focus.title ?: focus.url
                        pBar.isIndeterminate = focus.status == DlStatus.RUNNING && focus.percent < 0
                        if (focus.percent >= 0) pBar.progress = (focus.percent * 10).toInt()
                        pStats.text = when (focus.status) {
                            DlStatus.RUNNING -> statsLine(focus)
                            DlStatus.QUEUED -> "Waiting for its turn…"
                            else -> "Paused" + if (focus.percent >= 0) " at ${focus.percent.toInt()}%" else ""
                        }
                        val others = running.size + queued.size - if (focus.active) 1 else 0
                        pMore.text = if (others > 0) "+$others more ›" else "All downloads ›"
                        pPause.text = getString(if (focus.status == DlStatus.PAUSED) R.string.resume else R.string.pause)
                        pPause.setOnClickListener {
                            it.bounce()
                            if (focus.status == DlStatus.PAUSED) DownloadService.resume(applicationContext, focus.id)
                            else DownloadService.pause(focus.id)
                        }
                        pStop.setOnClickListener { it.bounce(); confirmCancel(focus) }
                        val downloading = running.isNotEmpty()
                        rain.setFast(downloading)
                        if (downloading) setRingsMode(RingsView.Mode.DOWNLOADING, focus.percent) else onLinkChangedRingsOnly()
                    }
                    // Lists
                    dlAdapter.submitList(downloadsOrder(items))
                    findViewById<View>(R.id.dl_empty).visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
                    findViewById<TextView>(R.id.dl_pause_all).text =
                        getString(if (items.none { it.active } && items.any { it.status == DlStatus.PAUSED }) R.string.resume_all else R.string.pause_all)
                    renderLibrary(items)
                    val doneCount = items.count { it.status == DlStatus.DONE }
                    if (lastDone >= 0 && doneCount > lastDone) {
                        refreshPill()
                        val newest = items.filter { it.status == DlStatus.DONE }.maxByOrNull { it.finishedAt }
                        status("Saved: ${newest?.savedName ?: ""}")
                        maybeShowTip()
                    }
                    lastDone = doneCount
                    items.filter { it.status == DlStatus.FAILED && it.id !in shownFailures }.forEach { f ->
                        shownFailures += f.id
                        if (!firstEmit) status((f.note ?: "A download failed.") + "\nTap Retry in Downloads.", error = true)
                    }
                    firstEmit = false
                }
            }
        }
    }

    private fun onLinkChangedRingsOnly() {
        val ok = Links.check(link.text.toString()) is Links.Check.Ok
        setRingsMode(if (ok) RingsView.Mode.DETECTED else RingsView.Mode.IDLE)
    }

    private fun statsLine(it: DownloadItem): String {
        val parts = mutableListOf<String>()
        parts += if (it.percent >= 0) "Chewing… ${it.percent.toInt()}%" else "Chewing…"
        if (it.totalBytes > 0) parts += "${Sizes.human((it.totalBytes * it.percent.coerceAtLeast(0f) / 100).toLong())} / ${Sizes.human(it.totalBytes)}"
        if (it.speed > 0) parts += "${Sizes.human(it.speed)}/s"
        if (it.etaSeconds > 0) parts += Sizes.time(it.etaSeconds) + " left"
        return parts.joinToString("  ·  ")
    }

    private fun confirmCancel(item: DownloadItem) {
        AlertDialog.Builder(this)
            .setTitle("Stop this download?")
            .setMessage("Anteater stops and throws away what it has so far. To carry on later, use Pause instead.")
            .setPositiveButton("Stop") { _, _ -> DownloadService.cancel(applicationContext, item.id) }
            .setNegativeButton("Keep going", null)
            .show()
    }

    // ---------------- Downloads ----------------

    private fun setUpDownloads() {
        dlAdapter = ItemAdapter(library = false) { item, action ->
            when (action) {
                "pause" -> DownloadService.pause(item.id)
                "resume" -> DownloadService.resume(applicationContext, item.id)
                "retry" -> DownloadService.retry(applicationContext, item.id)
                "cancel" -> confirmCancel(item)
                "remove" -> DownloadStore.remove(item.id)
                "open" -> openFile(item)
                "share" -> shareFile(item)
            }
        }
        findViewById<RecyclerView>(R.id.dl_list).apply {
            layoutManager = LinearLayoutManager(this@MainActivity)
            adapter = dlAdapter
            itemAnimator = null // progress updates often; skip the flicker
        }
        findViewById<View>(R.id.dl_pause_all).onTap {
            val items = DownloadStore.items.value
            if (items.any { it.active }) DownloadService.stopAll()
            else items.filter { it.status == DlStatus.PAUSED }.forEach { DownloadService.resume(applicationContext, it.id) }
        }
        findViewById<View>(R.id.dl_clear).onTap { DownloadStore.clearFinished() }
    }

    private fun downloadsOrder(items: List<DownloadItem>): List<DownloadItem> {
        val rank = mapOf(DlStatus.RUNNING to 0, DlStatus.QUEUED to 1, DlStatus.PAUSED to 2, DlStatus.FAILED to 3, DlStatus.DONE to 4)
        return items.sortedWith(compareBy<DownloadItem> { rank[it.status] }.thenByDescending { maxOf(it.finishedAt, it.createdAt) })
    }

    // ---------------- Library ----------------

    private fun setUpLibrary() {
        libAdapter = ItemAdapter(library = true) { item, action ->
            when (action) {
                "open" -> openFile(item)
                "share" -> shareFile(item)
                "fav" -> DownloadStore.update(item.id) { it.copy(favourite = !it.favourite) }
                "info" -> showInfo(item)
                "delete" -> confirmDelete(item)
            }
        }
        findViewById<RecyclerView>(R.id.lib_list).apply {
            layoutManager = LinearLayoutManager(this@MainActivity)
            adapter = libAdapter
        }
        val filters = findViewById<LinearLayout>(R.id.lib_filters)
        val names = listOf("all" to "All", "video" to "Videos", "music" to "Music", "other" to "Other", "fav" to "★ Favourites", "recent" to "Recent")
        names.forEach { (key, label) ->
            val c = LayoutInflater.from(this).inflate(R.layout.chip, filters, false) as TextView
            c.text = label
            c.tag = key
            c.onTap {
                libFilter = key
                for (i in 0 until filters.childCount) filters.getChildAt(i).isSelected = filters.getChildAt(i).tag == key
                renderLibrary(DownloadStore.items.value)
            }
            c.isSelected = key == libFilter
            filters.addView(c)
        }
        val sort = findViewById<TextView>(R.id.lib_sort)
        val sortLabel = mapOf("newest" to "Newest first", "name" to "A to Z", "size" to "Biggest first")
        sort.text = "Sort: " + sortLabel[libSort]
        sort.onTap {
            libSort = when (libSort) { "newest" -> "name"; "name" -> "size"; else -> "newest" }
            sort.text = "Sort: " + sortLabel[libSort]
            renderLibrary(DownloadStore.items.value)
        }
        findViewById<EditText>(R.id.lib_search).addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) { libQuery = s?.toString().orEmpty(); renderLibrary(DownloadStore.items.value) }
        })
    }

    private fun renderLibrary(items: List<DownloadItem>) {
        val done = items.filter { it.status == DlStatus.DONE && it.savedUri != null }
        val week = System.currentTimeMillis() - 7L * 24 * 3600_000
        var list = done.filter {
            when (libFilter) {
                "video", "music", "other" -> it.kind == libFilter
                "fav" -> it.favourite
                "recent" -> it.finishedAt >= week
                else -> true
            }
        }
        if (libQuery.isNotBlank()) list = list.filter {
            (it.title ?: "").contains(libQuery, true) || (it.savedName ?: "").contains(libQuery, true) || (it.site ?: "").contains(libQuery, true)
        }
        list = when (libSort) {
            "name" -> list.sortedBy { (it.title ?: it.savedName ?: "").lowercase() }
            "size" -> list.sortedByDescending { it.sizeBytes }
            else -> list.sortedByDescending { it.finishedAt }
        }
        libAdapter.duplicates = Library.duplicateIds(done.map { Triple(it.id, it.savedName ?: it.title ?: "", it.sizeBytes) })
        libAdapter.submitList(list)
        val total = done.sumOf { it.sizeBytes }
        val v = done.count { it.kind == "video" }; val m = done.count { it.kind == "music" }
        findViewById<TextView>(R.id.lib_usage).text =
            "${done.size} files · ${Sizes.human(total).takeIf { total > 0 } ?: "0 MB"} · $v videos, $m songs"
        findViewById<View>(R.id.lib_empty).visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
    }

    /** Takes off the list any file that was deleted outside Anteater. */
    private fun pruneMissing() {
        lifecycleScope.launch {
            val gone = withContext(Dispatchers.IO) {
                DownloadStore.items.value.filter { it.status == DlStatus.DONE && it.savedUri != null && !exists(Uri.parse(it.savedUri)) }
            }
            gone.forEach { DownloadStore.remove(it.id) }
            if (gone.isNotEmpty()) toast("${gone.size} file(s) were deleted outside Anteater and left the list.")
        }
    }

    private fun exists(uri: Uri): Boolean = try {
        if (uri.scheme == "file") File(uri.path!!).exists()
        else contentResolver.query(uri, arrayOf(MediaStore.MediaColumns._ID), null, null, null)?.use { it.count > 0 } ?: false
    } catch (_: SecurityException) { true } catch (_: Exception) { false }

    private fun openFile(item: DownloadItem) {
        val uri = item.savedUri?.let { Uri.parse(it) } ?: return
        try {
            startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, item.mime ?: "*/*").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
        } catch (_: Exception) { toast(getString(R.string.history_gone)) }
    }

    /** Shares the saved file itself, for example to WhatsApp. */
    private fun shareFile(item: DownloadItem) {
        val uri = item.savedUri?.let { Uri.parse(it) } ?: return
        try {
            val send = Intent(Intent.ACTION_SEND).setType(item.mime ?: "*/*")
                .putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            startActivity(Intent.createChooser(send, getString(R.string.share)))
        } catch (_: Exception) { toast(getString(R.string.history_gone)) }
    }

    private fun showInfo(item: DownloadItem) {
        val rows = listOfNotNull(
            "Name" to (item.savedName ?: "?"),
            item.title?.let { "Title" to it },
            "Type" to (item.mime ?: item.kind),
            "Size" to Sizes.human(item.sizeBytes),
            "Quality" to (if (item.audioOnly) item.audioFormat.uppercase() else if (item.height > 0) "${item.height}p" else "Best"),
            item.site?.let { "From" to it },
            "Saved" to android.text.format.DateFormat.getMediumDateFormat(this).format(item.finishedAt) + " " +
                android.text.format.DateFormat.getTimeFormat(this).format(item.finishedAt),
            "Folder" to "Downloads/Anteater",
            "Link" to item.url,
        )
        AlertDialog.Builder(this)
            .setTitle("File info")
            .setMessage(rows.joinToString("\n\n") { "${it.first}\n${it.second}" })
            .setPositiveButton(android.R.string.ok, null)
            .show()
    }

    private fun confirmDelete(item: DownloadItem) {
        AlertDialog.Builder(this)
            .setTitle("Delete this file?")
            .setMessage("${item.savedName ?: "This file"} will be deleted from your phone. This can't be undone.")
            .setPositiveButton(R.string.delete) { _, _ -> deleteFile(item) }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun deleteFile(item: DownloadItem) {
        val uri = item.savedUri?.let { Uri.parse(it) } ?: return
        try {
            if (uri.scheme == "file") File(uri.path!!).delete() else contentResolver.delete(uri, null, null)
            Thumbs.forget(item.savedUri)
            DownloadStore.remove(item.id)
            toast("Deleted")
        } catch (e: SecurityException) {
            // The phone asks the person first, for files Anteater no longer owns (for example after a reinstall).
            val sender = when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> MediaStore.createDeleteRequest(contentResolver, listOf(uri)).intentSender
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && e is RecoverableSecurityException -> e.userAction.actionIntent.intentSender
                else -> null
            }
            if (sender == null) { toast("Anteater isn't allowed to delete that file. Use your Files app."); return }
            pendingDelete = item
            deleteLauncher.launch(IntentSenderRequest.Builder(sender).build())
        } catch (_: Exception) {
            toast("Couldn't delete that file.")
        }
    }

    // ---------------- Tools ----------------

    private fun setUpTools() {
        val box = findViewById<LinearLayout>(R.id.tools_box)
        fun section(title: String) = box.addView(TextView(this).apply {
            text = title; textSize = 13f; letterSpacing = 0.12f; isAllCaps = true
            setTextColor(color(R.color.text_muted)); setPadding(0, dp(18), 0, dp(4))
        })
        fun tile(title: String, sub: String, action: () -> Unit) = box.addView(
            (LayoutInflater.from(this).inflate(R.layout.tool_row, box, false)).apply {
                findViewById<TextView>(R.id.t_title).text = title
                findViewById<TextView>(R.id.t_sub).text = sub
                onTap(action)
            })
        section("In the app")
        tile(getString(R.string.tile_batch), "Paste a list of links. Each one goes to the queue.") { showBatchDialog() }
        tile("Check a link", "See a link's title, length, qualities and sizes before downloading.") { checkLinkDialog() }
        tile("Update the downloader", "Fetch the newest yt-dlp so sites that changed work again.") { updateEngine() }
        tile(getString(R.string.share_app), "Send Anteater to a friend on WhatsApp or anywhere.") { shareApp() }
        if (Announcements.tip(this).any) {
            tile(getString(R.string.soda_button), "Support Heywood: Anteater is free and has no ads.") { showTipDialog() }
        }
        section(if (PlanConfig.PAYMENTS_ON) "Premium on the website" else "On the website")
        if (PlanConfig.PAYMENTS_ON) {
            tile(getString(R.string.tile_pass) + " · KES 20", if (plan.hasPass) plan.summary() else getString(R.string.tile_pass_sub)) {
                if (plan.hasPass) status(plan.summary()) else openPay()
            }
        }
        tile(getString(R.string.tile_idm), getString(R.string.tile_idm_sub)) { Site.open(this, "#dlbar", plan) }
        tile(getString(R.string.tile_pc), getString(R.string.tile_pc_sub)) { Site.open(this, "", plan) }
        tile(getString(R.string.tile_rachael), getString(R.string.tile_rachael_sub)) { Site.open(this, "#rachael", plan) }
        tile(getString(R.string.tile_torrent) + " · " + getString(R.string.tile_torrent_soon), "Magnet links are on the way.") {
            if (Site.TORRENT_ON) Site.open(this, "torrent.html", plan) else toast(getString(R.string.tile_torrent_soon))
        }
    }

    private fun checkLinkDialog() {
        val box = EditText(this).apply {
            hint = getString(R.string.hint_link); setSingleLine(); inputType = android.text.InputType.TYPE_TEXT_VARIATION_URI
            setText(Links.extract(link.text.toString()) ?: "")
        }
        AlertDialog.Builder(this).setTitle("Check a link").setView(box.also { it.setPadding(dp(20), dp(12), dp(20), dp(12)) })
            .setPositiveButton("Check") { _, _ ->
                val c = Links.check(box.text.toString())
                if (c is Links.Check.Bad) { toast(c.reason); return@setPositiveButton }
                val url = (c as Links.Check.Ok).url
                toast("Sniffing…")
                lifecycleScope.launch {
                    try {
                        val s = Sniffer.sniff(applicationContext, url)
                        val q = Qualities.choices(s.formats).joinToString("\n") { "• ${it.label}" + if (it.bytes > 0) "  ~${Sizes.human(it.bytes)}" else "" }
                        val a = Qualities.audioBytes(s.formats)
                        AlertDialog.Builder(this@MainActivity)
                            .setTitle(s.title ?: "This link")
                            .setMessage(listOfNotNull(
                                c.site?.let { "From $it" },
                                if (s.durationSec > 0) "Length ${Sizes.time(s.durationSec.toLong())}" else null,
                                "Video\n$q",
                                if (a > 0) "Audio only  ~${Sizes.human(a)}" else null,
                            ).joinToString("\n\n"))
                            .setPositiveButton("Download it") { _, _ -> showTab("home"); link.setText(url) }
                            .setNegativeButton(android.R.string.cancel, null).show()
                    } catch (e: Exception) {
                        toast(DownloadService.friendlyError(e.message).lines().first())
                    }
                }
            }
            .setNegativeButton(android.R.string.cancel, null).show()
    }

    private fun updateEngine() {
        if (DownloadStore.items.value.any { it.status == DlStatus.RUNNING }) { toast("Wait for downloads to finish first."); return }
        toast("Updating the downloader…")
        lifecycleScope.launch {
            val msg = withContext(Dispatchers.IO) {
                try {
                    DownloadService.ensureEngine(applicationContext)
                    val r = YoutubeDL.getInstance().updateYoutubeDL(applicationContext, YoutubeDL.UpdateChannel._STABLE)
                    getSharedPreferences("anteater", MODE_PRIVATE).edit().putLong("engine_updated", System.currentTimeMillis()).apply()
                    if (r == YoutubeDL.UpdateStatus.ALREADY_UP_TO_DATE) "The downloader is already up to date." else "The downloader is updated."
                } catch (e: Exception) { "Couldn't update right now. Check your internet." }
            }
            toast(msg)
        }
    }

    // ---------------- Settings ----------------

    private fun setUpSettings() {
        val box = findViewById<LinearLayout>(R.id.settings_box)
        fun label(t: String) = box.addView(TextView(this).apply {
            text = t; textSize = 13f; letterSpacing = 0.12f; isAllCaps = true
            setTextColor(color(R.color.text_muted)); setPadding(0, dp(18), 0, dp(8))
        })
        fun choiceRow(options: List<Pair<String, String>>, current: () -> String, set: (String) -> Unit) {
            val row = FlowLayout(this)
            fun refresh() { for (i in 0 until row.childCount) row.getChildAt(i).isSelected = row.getChildAt(i).tag == current() }
            options.forEach { (key, text) ->
                val c = LayoutInflater.from(this).inflate(R.layout.chip, row, false) as TextView
                c.text = text; c.tag = key
                c.onTap { set(key); refresh() }
                row.addView(c)
            }
            refresh()
            box.addView(row)
        }
        fun toggle(title: String, sub: String, get: () -> Boolean, set: (Boolean) -> Unit) {
            val v = LayoutInflater.from(this).inflate(R.layout.toggle_row, box, false)
            v.findViewById<TextView>(R.id.s_title).text = title
            v.findViewById<TextView>(R.id.s_sub).text = sub
            val sw = v.findViewById<androidx.appcompat.widget.SwitchCompat>(R.id.s_switch)
            sw.isChecked = get()
            sw.setOnCheckedChangeListener { _, on -> set(on) }
            v.setOnClickListener { sw.toggle() }
            box.addView(v)
        }
        fun button(title: String, sub: String, action: () -> Unit) = box.addView(
            LayoutInflater.from(this).inflate(R.layout.tool_row, box, false).apply {
                findViewById<TextView>(R.id.t_title).text = title
                findViewById<TextView>(R.id.t_sub).text = sub
                onTap(action)
            })

        label("Downloads")
        choiceRow(listOf("video" to "Video (MP4)", "audio" to "Audio"), { if (settings.audioOnly) "audio" else "video" }) {
            settings.audioOnly = it == "audio"; renderChoices()
        }
        choiceRow(listOf("0" to "Best", "1080" to "1080p", "720" to "720p", "480" to "480p", "360" to "360p"), { settings.height.toString() }) {
            settings.height = it.toInt(); renderChoices()
        }
        label("Audio format")
        choiceRow(listOf("mp3" to "MP3", "m4a" to "M4A"), { settings.audioFormat }) { settings.audioFormat = it; renderChoices() }
        label("Downloads at the same time")
        choiceRow(listOf("1" to "1", "2" to "2", "3" to "3"), { settings.parallel.toString() }) { settings.parallel = it.toInt(); DownloadService.kick(applicationContext) }
        toggle("Look up qualities and sizes", "When you paste a link, Anteater checks what the site offers.", { settings.sniff }) { settings.sniff = it }
        toggle("Carry on after a restart", "Downloads stopped by a restart start again by themselves.", { settings.autoResume }) { settings.autoResume = it }

        label("Look and feel")
        choiceRow(listOf("full" to "Full animation", "calm" to "Calm (saves battery)", "off" to "Off"), { settings.motion }) {
            settings.motion = it; applyMotion()
        }
        toggle("Vibrate on Feed it", "A small tap when Anteater takes a link.", { settings.haptics }) { settings.haptics = it }

        label("App")
        button("Check for an Anteater update", "You have version ${BuildConfig.VERSION_NAME}.") {
            lifecycleScope.launch {
                val newer = Updates.newerVersion(applicationContext, force = true)
                if (newer == null) toast("You have the newest Anteater.") else { showBanner(); toast("Anteater $newer is out.") }
            }
        }
        button("Update the downloader", "Fetch the newest yt-dlp.") { updateEngine() }
        button("Clear finished downloads", "Takes finished and failed items off the Downloads list. Your files stay.") {
            DownloadStore.clearFinished(); toast("Cleared")
        }
        label("About")
        button("Terms and conditions", "Only download what you have the right to save.") { openTerms() }
        button("Privacy", "Your links stay on your phone.") { Site.open(this, "privacy.html") }
        button("Contact and takedowns", "Reach Heywood at ATLAS.") { Site.open(this, "terms.html#contact") }
        box.addView(TextView(this).apply {
            text = "Anteater ${BuildConfig.VERSION_NAME}\nAnteater is a product of ATLAS CAPITAL LLC"
            textSize = 12f; setTextColor(color(R.color.matrix_green_dim)); typeface = android.graphics.Typeface.MONOSPACE
            setPadding(0, dp(24), 0, 0)
        })
    }

    private fun applyMotion() {
        rain.setMotion(settings.motion)
        rings.setMotion(settings.motion)
        if (::quips.isInitialized) { quips.stop(); quips.start(settings.motion) }
    }

    override fun onStart() {
        super.onStart()
        quips.start(settings.motion)
    }

    override fun onStop() {
        quips.stop()
        super.onStop()
    }

    // ---------------- Banner: update notice first, then announcements ----------------

    private fun showBanner() {
        val bar = findViewById<View>(R.id.announce)
        val text = findViewById<TextView>(R.id.announce_text)
        val close = findViewById<View>(R.id.announce_close)
        lifecycleScope.launch {
            val prefs = getSharedPreferences("anteater_announcements", MODE_PRIVATE)
            val a = Announcements.current(applicationContext) // also refreshes where soda tips go
            refreshPill()
            val newer = Updates.newerVersion(applicationContext)
            if (newer != null && prefs.getString("update_dismissed", null) != newer) {
                bar.setBackgroundResource(R.drawable.announce_info)
                text.text = "Anteater $newer is out. Tap to get it."
                bar.visibility = View.VISIBLE
                bar.setOnClickListener { Site.open(this@MainActivity, "#get", plan) }
                close.setOnClickListener { prefs.edit().putString("update_dismissed", newer).apply(); bar.visibility = View.GONE }
                return@launch
            }
            if (a == null) { bar.visibility = View.GONE; return@launch }
            bar.setBackgroundResource(when (a.type) { "promo" -> R.drawable.announce_promo; "warning" -> R.drawable.announce_warning; else -> R.drawable.announce_info })
            text.text = a.text
            bar.visibility = View.VISIBLE
            bar.setOnClickListener { a.link?.let { l -> runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(l))) } } }
            close.setOnClickListener { Announcements.dismiss(applicationContext, a.id); bar.visibility = View.GONE }
        }
    }

    // ---------------- Payments, batch, tips, sharing ----------------

    private fun openPay() {
        waitingForPayment = true
        Site.open(this, "pay.html", plan)
    }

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

    private fun showBatchDialog() {
        if (plan.paymentsReady && !plan.hasPass) { showPassDialog(); return }
        val view = layoutInflater.inflate(R.layout.dialog_batch, null)
        val dialog = AlertDialog.Builder(this).setView(view).create()
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        val box = view.findViewById<EditText>(R.id.batch_links)
        view.findViewById<Button>(R.id.batch_go).setOnClickListener {
            val links = Regex("""https?://\S+""").findAll(box.text).map { it.value }.distinct()
                .mapNotNull { (Links.check(it) as? Links.Check.Ok) }.toList()
            if (links.isEmpty()) { box.error = getString(R.string.batch_empty); return@setOnClickListener }
            dialog.dismiss()
            val existing = DownloadStore.items.value
            val items = links.map {
                DownloadItem(url = it.url, site = it.site, audioOnly = settings.audioOnly,
                    height = if (settings.audioOnly) 0 else settings.height, audioFormat = settings.audioFormat)
            }.filter { n -> existing.none { it.active && it.sameAs(n) } }
            if (items.isEmpty()) { status("Those links are already in Downloads."); return@setOnClickListener }
            buzz()
            enqueue(items)
            showTab("downloads")
        }
        view.findViewById<Button>(R.id.batch_close).setOnClickListener { dialog.dismiss() }
        dialog.show()
    }

    override fun onResume() {
        super.onResume()
        refreshPill()
        if (plan.paymentsOpen) lifecycleScope.launch {
            try {
                plan.refreshReady()
                val had = plan.hasPass
                val now = plan.refreshPass()
                if (now && !had && waitingForPayment) {
                    waitingForPayment = false
                    status(getString(R.string.pass_done) + "\n" + plan.summary())
                } else if (!now && waitingForPayment) status(getString(R.string.pass_web_wait))
            } catch (_: Exception) { }
            refreshPill()
        }
    }

    private fun shareApp() {
        val text = getString(R.string.share_app_text, Site.SITE_URL)
        startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), getString(R.string.share_app)))
    }

    /** While Anteater is free, the pill under the feed bar is the soda banner (once a tip target is set). */
    private fun refreshPill() {
        planPill.text = if (!PlanConfig.PAYMENTS_ON && Announcements.tip(this).any) getString(R.string.soda_pill) else plan.pill()
    }

    private fun maybeShowTip() {
        if (!Announcements.tip(this).any) return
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
        val tip = Announcements.tip(this)
        if (!tip.any) return
        val view = layoutInflater.inflate(R.layout.dialog_tip, null)
        val dialog = AlertDialog.Builder(this).setView(view).create()
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        val mpesaBox = view.findViewById<View>(R.id.tip_mpesa)
        if (tip.mpesa.isBlank()) mpesaBox.visibility = View.GONE else {
            view.findViewById<TextView>(R.id.tip_mpesa_label).setText(if (tip.isTill) R.string.tip_mpesa_till else R.string.tip_mpesa_send)
            view.findViewById<TextView>(R.id.tip_mpesa_value).text = tip.mpesa
            view.findViewById<Button>(R.id.tip_mpesa_copy).setOnClickListener { copyText("M-Pesa", tip.mpesa) }
        }
        val paypalBox = view.findViewById<View>(R.id.tip_paypal)
        if (tip.paypal.isBlank()) paypalBox.visibility = View.GONE else {
            view.findViewById<TextView>(R.id.tip_paypal_value).text = tip.paypal
            view.findViewById<Button>(R.id.tip_paypal_copy).setOnClickListener { copyText("PayPal", tip.paypal) }
        }
        view.findViewById<Button>(R.id.tip_close).setOnClickListener { dialog.dismiss() }
        dialog.show()
    }

    private fun copyText(label: String, value: String) {
        (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText(label, value))
        toast(getString(R.string.tip_copied))
    }

    // ---------------- Small helpers ----------------

    private fun status(message: String, error: Boolean = false) {
        status.setTextColor(color(if (error) R.color.danger else R.color.text_soft))
        status.text = message
    }

    private fun buzz() {
        if (!settings.haptics) return
        go.performHapticFeedback(if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.VIRTUAL_KEY)
    }

    /** A soft breathing glow on Feed it while Anteater looks a link up. */
    private fun pulse(v: View, on: Boolean) {
        v.animate().cancel()
        if (!on || settings.motion == "off") { v.alpha = 1f; return }
        fun loop(down: Boolean) {
            v.animate().alpha(if (down) 0.6f else 1f).setDuration(550).withEndAction {
                if (sniffJob?.isActive == true) loop(!down) else v.alpha = 1f
            }.start()
        }
        loop(true)
    }

    private fun hideKeyboard() {
        (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).hideSoftInputFromWindow(window.decorView.windowToken, 0)
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()
    private fun color(id: Int) = ContextCompat.getColor(this, id)
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onRequestPermissionsResult(code: Int, perms: Array<out String>, results: IntArray) {
        super.onRequestPermissionsResult(code, perms, results)
        val items = pendingAfterPermission
        pendingAfterPermission = null
        when (code) {
            REQ_STORAGE -> if (results.firstOrNull() == PackageManager.PERMISSION_GRANTED && items != null) enqueue(items)
                else status("Anteater needs storage permission to save files.", error = true)
            REQ_NOTIFY -> if (items != null) { DownloadService.enqueue(applicationContext, items); link.text.clear(); status("Chewing…") }
        }
    }

    companion object {
        private const val REQ_STORAGE = 7
        private const val REQ_NOTIFY = 8
    }
}
