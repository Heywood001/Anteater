package com.atlasllc.anteater

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.IBinder
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Eats queued links in the background with a progress notification, up to the number set in
 * Settings at a time. Downloads keep going when Anteater is closed, can be paused and resumed
 * (yt-dlp carries on from its partial file), and come back after a restart.
 */
class DownloadService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val schedule = Mutex()
    private var lastNotify = 0L
    private var finishedThisRun = mutableListOf<String>()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        DownloadStore.load(applicationContext)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startInForeground(summary())
        scope.launch { fill() }
        return START_NOT_STICKY
    }

    private fun startInForeground(n: Notification) {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0
        ServiceCompat.startForeground(this, NOTE_ID, n, type)
    }

    /** Starts queued links until the parallel limit is reached; stops the service when all is done. */
    private suspend fun fill(): Unit = schedule.withLock {
        try {
            ensureEngine(applicationContext)
        } catch (e: Exception) {
            DownloadStore.items.value.filter { it.status == DlStatus.QUEUED }.forEach { item ->
                DownloadStore.update(item.id) { it.copy(status = DlStatus.FAILED, note = "The downloader could not start: ${e.message}") }
            }
        }
        val limit = Settings(applicationContext).parallel
        while (running.size < limit) {
            val next = DownloadStore.nextQueued() ?: break
            running[next.id] = ""
            DownloadStore.update(next.id) { it.copy(status = DlStatus.RUNNING, note = null, percent = -1f) }
            scope.launch {
                runJob(next.id)
                running.remove(next.id)
                fill()
            }
        }
        if (running.isEmpty()) {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            if (finishedThisRun.isNotEmpty()) showDoneNotification(finishedThisRun.toList())
            finishedThisRun.clear()
            stopSelf()
        } else notify(summary())
    }

    private fun workDir(id: String) = File(filesDir, "work/$id")

    private fun runJob(id: String) {
        val job = DownloadStore.get(id) ?: return
        val dir = workDir(id).apply { mkdirs() }
        val request = YoutubeDLRequest(job.url).apply {
            addOption("--ignore-config")
            addOption("--no-playlist")
            addOption("--no-mtime")
            addOption("--windows-filenames")
            addOption("--retries", "10")
            addOption("--fragment-retries", "10")
            addOption("--socket-timeout", "20")
            addOption("--continue")
            addOption("-P", dir.absolutePath)
            addOption("-o", "%(title).80B.%(ext)s")
            if (job.audioOnly) {
                if (job.audioFormat == "m4a") {
                    addOption("-f", "bestaudio[ext=m4a]/bestaudio/best")
                    addOption("-x"); addOption("--audio-format", "m4a")
                } else {
                    addOption("-f", "bestaudio/best")
                    addOption("-x"); addOption("--audio-format", "mp3"); addOption("--audio-quality", "0")
                }
            } else {
                val h = if (job.height > 0) "[height<=${job.height}]" else ""
                addOption("-f", "bv*$h[ext=mp4]+ba[ext=m4a]/b$h[ext=mp4]/bv*$h+ba/b$h/b")
                addOption("--merge-output-format", "mp4")
            }
        }
        val pid = "dl-$id"
        try {
            YoutubeDL.getInstance().execute(request, pid) { pct, eta, line ->
                val p = ProgressLine.parse(line)
                DownloadStore.update(id, persist = false) {
                    it.copy(
                        percent = if (pct >= 0) pct else it.percent, etaSeconds = eta,
                        speed = if (p.bytesPerSecond > 0) p.bytesPerSecond else it.speed,
                        totalBytes = if (p.totalBytes > 0) p.totalBytes else it.totalBytes,
                    )
                }
                val now = System.currentTimeMillis()
                if (now - lastNotify > 800) { lastNotify = now; notify(summary()) }
            }
            val files = dir.listFiles()?.filter { it.isFile && !it.name.endsWith(".part") && !it.name.endsWith(".ytdl") }
            if (files.isNullOrEmpty()) throw Exception("No file came out")
            val main = files.maxByOrNull { it.length() }!!
            val size = main.length()
            val (uri, mime) = saveToDownloads(main)
            Plan(applicationContext).recordDownload()
            finishedThisRun += Names.safe(main.name)
            DownloadStore.update(id) {
                it.copy(
                    status = DlStatus.DONE, percent = 100f, speed = 0, etaSeconds = 0, note = null,
                    savedUri = uri.toString(), savedName = Names.safe(main.name), mime = mime,
                    sizeBytes = size, title = it.title ?: main.nameWithoutExtension,
                    finishedAt = System.currentTimeMillis(),
                )
            }
            dir.deleteRecursively()
        } catch (e: YoutubeDL.CanceledException) {
            when (requested.remove(id)) {
                "pause" -> DownloadStore.update(id) { it.copy(status = DlStatus.PAUSED, speed = 0, note = "Paused") }
                else -> { DownloadStore.remove(id); dir.deleteRecursively() }
            }
        } catch (e: Exception) {
            when (requested.remove(id)) {
                "pause" -> DownloadStore.update(id) { it.copy(status = DlStatus.PAUSED, speed = 0, note = "Paused") }
                "cancel" -> { DownloadStore.remove(id); dir.deleteRecursively() }
                else -> DownloadStore.update(id) { it.copy(status = DlStatus.FAILED, speed = 0, note = friendlyError(e.message)) }
            }
        }
    }

    /** Copies the finished file into Downloads/Anteater through MediaStore, never by a raw path. */
    private fun saveToDownloads(file: File): Pair<Uri, String> {
        val name = Names.safe(file.name)
        val ext = file.extension.lowercase()
        val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, name)
                put(MediaStore.Downloads.MIME_TYPE, mime)
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Anteater")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw Exception("Could not save the file")
            try {
                contentResolver.openOutputStream(uri)!!.use { out -> file.inputStream().use { it.copyTo(out) } }
            } catch (e: Exception) {
                // Don't leave a half-written, hidden entry behind (for example when the phone is full).
                runCatching { contentResolver.delete(uri, null, null) }
                throw e
            }
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            contentResolver.update(uri, values, null, null)
            return uri to mime
        }
        @Suppress("DEPRECATION")
        val folder = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "Anteater")
        folder.mkdirs()
        val dest = File(folder, name)
        if (dest.canonicalPath.startsWith(folder.canonicalPath + File.separator).not()) throw Exception("Bad file name")
        file.copyTo(dest, overwrite = true)
        return Uri.fromFile(dest) to mime
    }

    private fun summary(): Notification {
        ensureChannel(this)
        val all = DownloadStore.items.value
        val active = all.filter { it.status == DlStatus.RUNNING }
        val queued = all.count { it.status == DlStatus.QUEUED }
        val pct = active.filter { it.percent >= 0 }.map { it.percent }.average().takeIf { !it.isNaN() } ?: -1.0
        val speed = active.sumOf { it.speed }
        val text = buildString {
            append("Chewing ${active.size} link${if (active.size == 1) "" else "s"}")
            if (pct >= 0) append(" · ${pct.toInt()}%")
            if (speed > 0) append(" · ${Sizes.human(speed)}/s")
            if (queued > 0) append(" · $queued waiting")
        }
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java).putExtra(EXTRA_TAB, "downloads")
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stop = PendingIntent.getBroadcast(
            this, 1, Intent(this, StopReceiver::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("Anteater is eating")
            .setContentText(text)
            .setProgress(100, pct.coerceAtLeast(0.0).toInt(), pct < 0)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(open)
            .addAction(0, "Stop all", stop)
            .build()
    }

    private fun showDoneNotification(names: List<String>) {
        ensureChannel(this)
        val open = PendingIntent.getActivity(
            this, 2, Intent(this, MainActivity::class.java).putExtra(EXTRA_TAB, "library"),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle(if (names.size == 1) "Saved to Downloads/Anteater" else "${names.size} files saved to Downloads/Anteater")
            .setContentText(names.joinToString(", "))
            .setAutoCancel(true)
            .setContentIntent(open)
            .build()
        notify(n, DONE_ID)
    }

    private fun notify(n: Notification, id: Int = NOTE_ID) {
        try {
            (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).notify(id, n)
        } catch (_: SecurityException) { /* notifications off: downloads still run */ }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL = "downloads"
        private const val NOTE_ID = 41
        private const val DONE_ID = 42
        const val EXTRA_TAB = "tab"

        /** Items whose process is running now. */
        private val running = ConcurrentHashMap<String, String>()
        /** What the person asked for a running item: "pause" or "cancel". */
        private val requested = ConcurrentHashMap<String, String>()
        private val engineLock = Mutex()
        @Volatile private var engineReady = false

        /** Wakes the service so it starts whatever is queued. */
        fun kick(ctx: Context) {
            if (DownloadStore.nextQueued() == null) return
            val i = Intent(ctx, DownloadService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) ctx.startForegroundService(i) else ctx.startService(i)
        }

        fun enqueue(ctx: Context, items: List<DownloadItem>) {
            DownloadStore.add(items)
            kick(ctx)
        }

        fun pause(id: String) {
            val item = DownloadStore.get(id) ?: return
            when (item.status) {
                DlStatus.RUNNING -> { requested[id] = "pause"; YoutubeDL.getInstance().destroyProcessById("dl-$id") }
                DlStatus.QUEUED -> DownloadStore.update(id) { it.copy(status = DlStatus.PAUSED, note = "Paused") }
                else -> {}
            }
        }

        fun resume(ctx: Context, id: String) {
            DownloadStore.update(id) { it.copy(status = DlStatus.QUEUED, note = null) }
            kick(ctx)
        }

        fun retry(ctx: Context, id: String) = resume(ctx, id)

        /** Stops one download and throws away its partial file. */
        fun cancel(ctx: Context, id: String) {
            val item = DownloadStore.get(id) ?: return
            if (item.status == DlStatus.RUNNING) {
                requested[id] = "cancel"
                YoutubeDL.getInstance().destroyProcessById("dl-$id")
            } else {
                DownloadStore.remove(id)
                File(ctx.filesDir, "work/$id").deleteRecursively()
            }
        }

        /** The notification's Stop all: pauses everything, so nothing downloaded is lost. */
        fun stopAll() {
            DownloadStore.items.value.filter { it.active }.forEach { pause(it.id) }
        }

        suspend fun ensureEngine(ctx: Context) = engineLock.withLock {
            if (engineReady) return@withLock
            YoutubeDL.getInstance().init(ctx)
            FFmpeg.getInstance().init(ctx)
            engineReady = true
        }

        fun ensureChannel(ctx: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CHANNEL) == null) {
                nm.createNotificationChannel(NotificationChannel(CHANNEL, "Downloads", NotificationManager.IMPORTANCE_LOW))
            }
        }

        fun friendlyError(raw: String?): String {
            val msg = raw.orEmpty()
            return when {
                msg.contains("DRM", true) -> "This video is protected (DRM). Anteater doesn't get around that."
                msg.contains("Unsupported URL", true) -> "Anteater can't eat this kind of link yet."
                msg.contains("not a bot", true) || msg.contains("HTTP Error 429", true) ->
                    "The site is checking for robots and paused Anteater. Try again later or on another network."
                msg.contains("HTTP Error 403", true) ->
                    "The site refused the download. Tap Retry; if it keeps failing, Tools > Update the downloader."
                msg.contains("age-restrict", true) || msg.contains("age restrict", true) || msg.contains("confirm your age", true) ->
                    "This video is age-restricted and needs a login. Anteater can't open it."
                msg.contains("available in your country", true) || msg.contains("geo-restrict", true) || msg.contains("geo restrict", true) ->
                    "This video isn't available in Kenya."
                msg.contains("Private video", true) || msg.contains("login", true) || msg.contains("sign in", true) ->
                    "This video is private or needs a login."
                msg.contains("Unable to download webpage", true) || msg.contains("network", true) ||
                    msg.contains("timed out", true) || msg.contains("resolve", true) ->
                    "No internet, or the site didn't answer. Tap Retry."
                msg.contains("No space", true) -> "Your phone is out of space."
                else -> "Could not download this link.\n" + msg.lines().lastOrNull { it.isNotBlank() }.orEmpty().take(160)
            }
        }
    }
}

/** The notification's "Stop all" button. */
class StopReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        DownloadStore.load(context.applicationContext)
        DownloadService.stopAll()
    }
}
