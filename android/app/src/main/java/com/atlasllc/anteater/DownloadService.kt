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
import java.util.UUID

/**
 * Eats links in the background with a progress notification, so a download
 * keeps going when Anteater is closed, the screen turns off or the phone rotates.
 */
class DownloadService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var running = false
    private var lastNotify = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopCurrent()
            return START_NOT_STICKY
        }
        startInForeground(notification("Getting ready…", -1f))
        if (!running) {
            running = true
            scope.launch { drain() }
        }
        return START_NOT_STICKY
    }

    private fun startInForeground(n: Notification) {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0
        ServiceCompat.startForeground(this, NOTE_ID, n, type)
    }

    /** Works through the queue one link at a time, then stops. */
    private suspend fun drain() {
        try {
            ensureEngine(applicationContext)
            while (true) {
                val job = synchronized(queue) { queue.removeFirstOrNull() } ?: break
                DownloadHub.update { it.copy(waiting = queueSize()) }
                runJob(job)
            }
        } catch (e: Exception) {
            DownloadHub.update { it.copy(busy = false, message = friendlyError(e.message), isError = true) }
        } finally {
            running = false
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            val s = DownloadHub.state.value
            if (!s.isError && s.lastSaved.isNotEmpty()) showDoneNotification(s.lastSaved)
            stopSelf()
        }
    }

    private fun runJob(job: Job) {
        val workDir = File(cacheDir, "anteater_" + System.currentTimeMillis()).apply { mkdirs() }
        val request = YoutubeDLRequest(job.url).apply {
            addOption("--no-playlist")
            addOption("--no-mtime")
            addOption("-P", workDir.absolutePath)
            addOption("-o", "%(title).80B.%(ext)s")
            if (job.audioOnly) {
                addOption("-f", "bestaudio/best")
                addOption("-x")
                addOption("--audio-format", "mp3")
                addOption("--audio-quality", "0")
            } else {
                val h = if (job.height > 0) "[height<=${job.height}]" else ""
                addOption("-f", "bv*$h[ext=mp4]+ba[ext=m4a]/b$h[ext=mp4]/bv*$h+ba/b$h/b")
                addOption("--merge-output-format", "mp4")
            }
        }
        val id = UUID.randomUUID().toString()
        currentId = id
        DownloadHub.update {
            it.copy(busy = true, percent = -1f, etaSeconds = 0, isError = false, message = "Chewing…")
        }
        notify(notification("Chewing…", -1f))
        try {
            YoutubeDL.getInstance().execute(request, id) { pct, eta, _ ->
                DownloadHub.update { it.copy(percent = pct, etaSeconds = eta) }
                val now = System.currentTimeMillis()
                if (pct >= 0 && now - lastNotify > 700) {
                    lastNotify = now
                    notify(notification("Chewing… ${pct.toInt()}%", pct))
                }
            }
            val files = workDir.listFiles()?.filter { it.isFile && !it.name.endsWith(".part") }
            if (files.isNullOrEmpty()) throw Exception("No file came out")
            val saved = files.map { saveToDownloads(it, job.audioOnly) }
            Plan(applicationContext).recordDownload()
            DownloadHub.update {
                it.copy(
                    busy = queueSize() > 0, percent = -1f, isError = false,
                    message = "Done! Saved to Downloads/Anteater:\n" + saved.joinToString("\n"),
                    finishedCount = it.finishedCount + 1, lastSaved = saved,
                )
            }
        } catch (e: YoutubeDL.CanceledException) {
            synchronized(queue) { queue.clear() }
            DownloadHub.update { it.copy(busy = false, percent = -1f, message = "Stopped.", isError = false, waiting = 0) }
        } catch (e: Exception) {
            val msg = friendlyError(e.message)
            val more = queueSize() > 0
            DownloadHub.update {
                it.copy(
                    busy = more, percent = -1f, isError = !more,
                    message = if (more) "Skipped one link: " + msg.lines().first() else msg,
                )
            }
        } finally {
            currentId = null
            workDir.deleteRecursively()
        }
    }

    /** Moves the finished file into Downloads/Anteater and remembers it in History. */
    private fun saveToDownloads(file: File, audio: Boolean): String {
        val ext = file.extension.lowercase()
        val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
        val uri: Uri
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, file.name)
                put(MediaStore.Downloads.MIME_TYPE, mime)
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Anteater")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            uri = contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw Exception("Could not save the file")
            contentResolver.openOutputStream(uri)!!.use { out -> file.inputStream().use { it.copyTo(out) } }
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            contentResolver.update(uri, values, null, null)
        } else {
            @Suppress("DEPRECATION")
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "Anteater")
            dir.mkdirs()
            val dest = File(dir, file.name)
            file.copyTo(dest, overwrite = true)
            uri = Uri.fromFile(dest)
        }
        History(applicationContext).add(file.name, uri.toString(), mime, audio)
        return file.name
    }

    private fun notification(text: String, pct: Float): Notification {
        ensureChannel(this)
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stop = PendingIntent.getService(
            this, 1, Intent(this, DownloadService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val waiting = queueSize()
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("Anteater is eating")
            .setContentText(if (waiting > 0) "$text · $waiting more waiting" else text)
            .setProgress(100, pct.coerceAtLeast(0f).toInt(), pct < 0)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(open)
            .addAction(0, "Stop", stop)
            .build()
    }

    private fun showDoneNotification(names: List<String>) {
        ensureChannel(this)
        val open = PendingIntent.getActivity(
            this, 2, Intent(this, MainActivity::class.java).putExtra(EXTRA_SHOW_HISTORY, true),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("Saved to Downloads/Anteater")
            .setContentText(names.joinToString(", "))
            .setAutoCancel(true)
            .setContentIntent(open)
            .build()
        notify(n, DONE_ID)
    }

    private fun notify(n: Notification, id: Int = NOTE_ID) {
        try {
            (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).notify(id, n)
        } catch (_: SecurityException) { /* notifications turned off: the download still runs */ }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL = "downloads"
        private const val NOTE_ID = 41
        private const val DONE_ID = 42
        const val ACTION_STOP = "com.atlasllc.anteater.STOP"
        const val EXTRA_SHOW_HISTORY = "show_history"

        private val queue = ArrayDeque<Job>()
        @Volatile private var currentId: String? = null
        private val engineLock = Mutex()
        @Volatile private var engineReady = false

        fun queueSize() = synchronized(queue) { queue.size }

        /** Adds links to the queue and makes sure the service is eating. */
        fun enqueue(ctx: Context, jobs: List<Job>) {
            synchronized(queue) { queue.addAll(jobs) }
            DownloadHub.update { it.copy(busy = true, waiting = queueSize(), isError = false, message = "Chewing…") }
            val i = Intent(ctx, DownloadService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) ctx.startForegroundService(i) else ctx.startService(i)
        }

        fun stopCurrent() {
            synchronized(queue) { queue.clear() }
            currentId?.let { YoutubeDL.getInstance().destroyProcessById(it) }
        }

        /** Unpacks yt-dlp, Python and ffmpeg once. Safe to call many times. */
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
                nm.createNotificationChannel(
                    NotificationChannel(CHANNEL, "Downloads", NotificationManager.IMPORTANCE_LOW)
                )
            }
        }

        fun friendlyError(raw: String?): String {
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
    }
}
