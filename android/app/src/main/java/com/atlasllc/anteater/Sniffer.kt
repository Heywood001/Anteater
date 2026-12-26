package com.atlasllc.anteater

import android.content.Context
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What a link offers, looked up before downloading: title, length and real qualities with sizes. */
data class Sniffed(val title: String?, val durationSec: Int, val formats: List<SourceFormat>)

object Sniffer {
    suspend fun sniff(ctx: Context, url: String): Sniffed = withContext(Dispatchers.IO) {
        DownloadService.ensureEngine(ctx.applicationContext)
        val req = YoutubeDLRequest(url).apply {
            addOption("--ignore-config")
            addOption("--no-playlist")
            addOption("--socket-timeout", "15")
        }
        val info = YoutubeDL.getInstance().getInfo(req)
        val formats = info.formats.orEmpty().map { f ->
            val v = f.vcodec != null && f.vcodec != "none"
            val a = f.acodec != null && f.acodec != "none"
            SourceFormat(
                height = f.height, hasVideo = v || (f.vcodec == null && f.height > 0),
                hasAudio = a, bytes = if (f.fileSize > 0) f.fileSize else f.fileSizeApproximate,
            )
        }
        Sniffed(info.title, info.duration, formats)
    }
}
