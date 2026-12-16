package com.atlasllc.anteater

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.webkit.MimeTypeMap
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import kotlinx.coroutines.delay
import android.widget.ProgressBar
import android.widget.RadioGroup
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class MainActivity : AppCompatActivity() {

    private lateinit var link: EditText
    private lateinit var tagline: TextView
    private lateinit var quality: Spinner
    private lateinit var format: RadioGroup
    private lateinit var go: Button
    private lateinit var cancel: Button
    private lateinit var progress: ProgressBar
    private lateinit var status: TextView
    private lateinit var rings: RingsView
    private lateinit var rain: MatrixRainView

    private var engineReady = false
    private var busy = false
    private var processId: String? = null
    private lateinit var plan: Plan
    /** Links still waiting in a batch download. */
    private val queue = ArrayDeque<String>()
    private var xmasClosed = false

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean("xmasClosed", xmasClosed)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        link = findViewById(R.id.link)
        tagline = findViewById(R.id.tagline)
        quality = findViewById(R.id.quality)
        format = findViewById(R.id.format)
        go = findViewById(R.id.go)
        cancel = findViewById(R.id.cancel)
        progress = findViewById(R.id.progress)
        status = findViewById(R.id.status)
        rings = findViewById(R.id.rings)
        rain = findViewById(R.id.rain)
        plan = Plan(this)
        findViewById<Button>(R.id.batch).setOnClickListener { showBatchDialog() }
        findViewById<Button>(R.id.soda).setOnClickListener { showTipDialog() }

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

        quality.adapter = ArrayAdapter(
            this, R.layout.spinner_item, resources.getStringArray(R.array.qualities)
        ).also { it.setDropDownViewResource(R.layout.spinner_dropdown_item) }

        findViewById<Button>(R.id.paste).setOnClickListener { pasteFromClipboard() }
        go.setOnClickListener { startDownload() }
        cancel.setOnClickListener { stopDownload() }
        link.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_GO) { startDownload(); true } else false
        }
        format.setOnCheckedChangeListener { _, id ->
            quality.isEnabled = id == R.id.format_mp4
            quality.alpha = if (quality.isEnabled) 1f else 0.4f
        }

        readSharedLink(intent)
        prepareEngine()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        readSharedLink(intent)
    }

    /** Picks up a link shared from another app, like YouTube or TikTok. */
    private fun readSharedLink(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND) return
        val text = intent.getStringExtra(Intent.EXTRA_TEXT) ?: return
        val url = Regex("https?://\\S+").find(text)?.value ?: return
        link.setText(url)
        if (engineReady && !busy) startDownload()
    }

    /** Unpacks yt-dlp, Python and ffmpeg on first run, then fetches the newest yt-dlp. */
    private fun prepareEngine() {
        setBusyUi(true, getString(R.string.app_name) + " is waking up…")
        lifecycleScope.launch {
            val error = withContext(Dispatchers.IO) {
                try {
                    YoutubeDL.getInstance().init(applicationContext)
                    FFmpeg.getInstance().init(applicationContext)
                    null
                } catch (e: Exception) {
                    e.message ?: "unknown error"
                }
            }
            if (error != null) {
                setBusyUi(false, "Could not start the downloader: $error", isError = true)
                go.isEnabled = false
                return@launch
            }
            engineReady = true
            setBusyUi(false, "Ready. Paste a link and feed it.\n" + plan.summary())
            if (link.text.isNotBlank()) startDownload()

            // Sites change often, so keep yt-dlp fresh. Failing here is fine.
            withContext(Dispatchers.IO) {
                try {
                    YoutubeDL.getInstance().updateYoutubeDL(
                        applicationContext, YoutubeDL.UpdateChannel._STABLE
                    )
                } catch (_: Exception) { }
            }
        }
    }

    private fun pasteFromClipboard() {
        val clip = (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).primaryClip
        val text = clip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(this)?.toString()
        if (text.isNullOrBlank()) {
            status.text = "Nothing to paste. Copy a video link first."
            return
        }
        link.setText(Regex("https?://\\S+").find(text)?.value ?: text.trim())
    }

    private fun startDownload() {
        if (busy || !engineReady) return
        val url = link.text.toString().trim()
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            status.setTextColor(ContextCompat.getColor(this, R.color.danger))
            status.text = "That is not a full link. It should start with https://"
            return
        }
        if (!plan.canDownload()) {
            queue.clear()
            showPassDialog()
            return
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE)
            != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(
                this, arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE), REQ_STORAGE
            )
            return
        }

        val audioOnly = format.checkedRadioButtonId == R.id.format_mp3
        val height = when (quality.selectedItemPosition) {
            1 -> 1080; 2 -> 720; 3 -> 480; 4 -> 360; else -> 0
        }
        val workDir = File(cacheDir, "anteater_" + System.currentTimeMillis()).apply { mkdirs() }
        val request = YoutubeDLRequest(url).apply {
            addOption("--no-playlist")
            addOption("--no-mtime")
            addOption("-P", workDir.absolutePath)
            addOption("-o", "%(title).80B.%(ext)s")
            if (audioOnly) {
                addOption("-f", "bestaudio/best")
                addOption("-x")
                addOption("--audio-format", "mp3")
                addOption("--audio-quality", "0")
            } else {
                val h = if (height > 0) "[height<=$height]" else ""
                addOption("-f", "bv*$h[ext=mp4]+ba[ext=m4a]/b$h[ext=mp4]/bv*$h+ba/b$h/b")
                addOption("--merge-output-format", "mp4")
            }
        }

        val id = UUID.randomUUID().toString()
        processId = id
        setBusyUi(true, "Chewing…")
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                try {
                    YoutubeDL.getInstance().execute(request, id) { pct, eta, _ ->
                        runOnUiThread {
                            if (pct >= 0) {
                                progress.isIndeterminate = false
                                progress.progress = pct.toInt()
                                status.text = if (eta > 0) "Chewing… ${pct.toInt()}% (${eta}s left)"
                                else "Chewing… ${pct.toInt()}%"
                            }
                        }
                    }
                    val files = workDir.listFiles()?.filter { it.isFile && !it.name.endsWith(".part") }
                    if (files.isNullOrEmpty()) Result.failure<List<String>>(Exception("No file came out"))
                    else Result.success(files.map { saveToDownloads(it) })
                } catch (e: YoutubeDL.CanceledException) {
                    Result.failure<List<String>>(Exception("Stopped."))
                } catch (e: Exception) {
                    Result.failure<List<String>>(e)
                } finally {
                    workDir.deleteRecursively()
                }
            }
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            processId = null
            result.onSuccess { names ->
                plan.recordDownload()
                link.text.clear()
                if (queue.isNotEmpty()) {
                    nextInQueue("Saved " + names.joinToString(", ") + ".")
                    return@launch
                }
                setBusyUi(false, "Done! Saved to Downloads/Anteater:\n" + names.joinToString("\n") +
                    "\n" + plan.summary())
                tagline.text = resources.getStringArray(R.array.taglines).random()
                maybeShowTip()
            }.onFailure { e ->
                if (queue.isNotEmpty() && e.message != "Stopped.") {
                    nextInQueue("Skipped one link: " + friendlyError(e.message).lines().first())
                    return@launch
                }
                queue.clear()
                setBusyUi(false, friendlyError(e.message), isError = true)
            }
        }
    }

    /** Starts the next link of a batch. */
    private fun nextInQueue(note: String) {
        val next = queue.removeFirst()
        setBusyUi(false, note)
        link.setText(next)
        status.text = note + "\n" + queue.size.plus(1) + " link(s) to go."
        startDownload()
    }

    /** Pay KES 20 with M-Pesa for a day of unlimited downloads. */
    private fun showPassDialog() {
        val view = layoutInflater.inflate(R.layout.dialog_pass, null)
        val dialog = AlertDialog.Builder(this).setView(view).create()
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        view.findViewById<TextView>(R.id.pass_body).text = getString(
            R.string.pass_body, PlanConfig.FREE_DOWNLOADS, PlanConfig.DAY_PASS_KES, PlanConfig.PASS_HOURS
        )
        val phone = view.findViewById<EditText>(R.id.pass_phone)
        val pay = view.findViewById<Button>(R.id.pass_pay)
        val note = view.findViewById<TextView>(R.id.pass_note)
        pay.text = getString(R.string.pass_pay, PlanConfig.DAY_PASS_KES)
        if (!plan.paymentsOpen) {
            phone.visibility = View.GONE
            pay.isEnabled = false
            pay.alpha = 0.4f
            note.text = getString(R.string.pass_soon)
        }
        pay.setOnClickListener {
            val number = phone.text.toString().filter { it.isDigit() }
            if (!Regex("^(?:254|0)?[17]\\d{8}$").matches(number)) {
                note.text = getString(R.string.pass_bad_phone)
                return@setOnClickListener
            }
            pay.isEnabled = false
            note.text = getString(R.string.pass_sending)
            lifecycleScope.launch {
                try {
                    plan.requestPayment(number)
                    note.text = getString(R.string.pass_check_phone)
                    // Wait up to two minutes for M-Pesa to confirm.
                    repeat(24) {
                        delay(5000)
                        if (plan.refreshPass()) {
                            dialog.dismiss()
                            setBusyUi(false, getString(R.string.pass_done) + "\n" + plan.summary())
                            return@launch
                        }
                    }
                    note.text = getString(R.string.pass_no_answer)
                } catch (e: Exception) {
                    note.text = getString(R.string.pass_failed) + " " + (e.message ?: "")
                }
                pay.isEnabled = true
            }
        }
        view.findViewById<Button>(R.id.pass_close).setOnClickListener { dialog.dismiss() }
        dialog.show()
    }

    /** Several links at once. Needs an Anteater account and a day pass. */
    private fun showBatchDialog() {
        if (busy) return
        if (!plan.signedIn) {
            AlertDialog.Builder(this)
                .setTitle(R.string.batch_title)
                .setMessage(getString(R.string.batch_sign_in, PlanConfig.DAY_PASS_KES))
                .setPositiveButton(android.R.string.ok, null)
                .show()
            return
        }
        if (!plan.hasPass) { showPassDialog(); return }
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
            queue.clear()
            queue.addAll(links.drop(1))
            link.setText(links.first())
            startDownload()
        }
        view.findViewById<Button>(R.id.batch_close).setOnClickListener { dialog.dismiss() }
        dialog.show()
    }

    override fun onResume() {
        super.onResume()
        if (plan.paymentsOpen && !busy) lifecycleScope.launch {
            try { plan.refreshPass() } catch (_: Exception) { }
        }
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

    private fun stopDownload() {
        processId?.let { YoutubeDL.getInstance().destroyProcessById(it) }
    }

    /** Moves the finished file into the phone's public Downloads/Anteater folder. */
    private fun saveToDownloads(file: File): String {
        val ext = file.extension.lowercase()
        val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
            ?: "application/octet-stream"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, file.name)
                put(MediaStore.Downloads.MIME_TYPE, mime)
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Anteater")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw Exception("Could not save the file")
            contentResolver.openOutputStream(uri)!!.use { out -> file.inputStream().use { it.copyTo(out) } }
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            contentResolver.update(uri, values, null, null)
        } else {
            @Suppress("DEPRECATION")
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "Anteater")
            dir.mkdirs()
            file.copyTo(File(dir, file.name), overwrite = true)
        }
        return file.name
    }

    private fun friendlyError(raw: String?): String {
        val msg = raw.orEmpty()
        return when {
            msg == "Stopped." -> "Stopped."
            msg.contains("Unsupported URL", true) -> "Anteater can't eat this kind of link yet."
            msg.contains("Private video", true) || msg.contains("login", true) ->
                "This video is private or needs a login."
            msg.contains("Unable to download webpage", true) || msg.contains("network", true) ->
                "No internet, or the site didn't answer. Try again."
            else -> "Could not download this link.\n" + msg.lines().lastOrNull { it.isNotBlank() }.orEmpty().take(200)
        }
    }

    private fun setBusyUi(isBusy: Boolean, message: String, isError: Boolean = false) {
        busy = isBusy
        go.isEnabled = !isBusy
        link.isEnabled = !isBusy
        cancel.visibility = if (isBusy && processId != null) View.VISIBLE else View.GONE
        progress.visibility = if (isBusy) View.VISIBLE else View.INVISIBLE
        if (isBusy) { progress.isIndeterminate = true; progress.progress = 0 }
        // Rings and rain race while a video downloads, and calm down after.
        val downloading = isBusy && processId != null
        rings.setFast(downloading)
        rain.setFast(downloading)
        status.setTextColor(ContextCompat.getColor(this, if (isError) R.color.danger else R.color.text_soft))
        status.text = message
    }

    override fun onRequestPermissionsResult(code: Int, perms: Array<out String>, results: IntArray) {
        super.onRequestPermissionsResult(code, perms, results)
        if (code == REQ_STORAGE && results.firstOrNull() == PackageManager.PERMISSION_GRANTED) startDownload()
        else if (code == REQ_STORAGE) status.text = "Anteater needs storage permission to save videos."
    }

    companion object { private const val REQ_STORAGE = 7 }
}
