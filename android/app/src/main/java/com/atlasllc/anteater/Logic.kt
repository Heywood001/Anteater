package com.atlasllc.anteater

import java.util.Locale

/**
 * Small pure helpers with no Android parts, so they can be unit tested on GitHub.
 */
object Links {
    private val urlRegex = Regex("""https?://[^\s<>"']+""", RegexOption.IGNORE_CASE)
    private val privateHost = Regex(
        """^(localhost|.*\.local|127\.\d+\.\d+\.\d+|10\.\d+\.\d+\.\d+|192\.168\.\d+\.\d+|172\.(1[6-9]|2\d|3[01])\.\d+\.\d+|0\.0\.0\.0|\[?::1]?)$""",
        RegexOption.IGNORE_CASE
    )

    /** Sites Anteater knows well. Others may still work: yt-dlp knows about 1,800 sites. */
    private val known = listOf(
        "youtube.com" to "YouTube", "youtu.be" to "YouTube", "tiktok.com" to "TikTok",
        "instagram.com" to "Instagram", "facebook.com" to "Facebook", "fb.watch" to "Facebook",
        "x.com" to "X", "twitter.com" to "X", "vimeo.com" to "Vimeo", "dailymotion.com" to "Dailymotion",
        "soundcloud.com" to "SoundCloud", "reddit.com" to "Reddit", "pinterest.com" to "Pinterest",
        "threads.net" to "Threads", "snapchat.com" to "Snapchat", "twitch.tv" to "Twitch",
    )

    /** Pulls the first web link out of any text, like a shared caption. */
    fun extract(text: String?): String? =
        text?.let { urlRegex.find(it)?.value?.trimEnd('.', ',', ')', ']', '!', '?') }

    sealed class Check {
        data class Ok(val url: String, val site: String?) : Check()
        data class Bad(val reason: String) : Check()
    }

    /** Checks a link before Anteater feeds it to the downloader. */
    fun check(raw: String?): Check {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty()) return Check.Bad("Paste a link first.")
        if (text.startsWith("magnet:", true)) return Check.Bad("Torrent links aren't eaten here yet.")
        val url = extract(text) ?: return Check.Bad("That is not a full link. It should start with https://")
        if (url.length > 2048) return Check.Bad("That link is too long.")
        val afterScheme = url.substringAfter("://")
        val authority = afterScheme.substringBefore('/').substringBefore('?').substringBefore('#')
        if (authority.contains('@')) return Check.Bad("Links with a user name in them aren't allowed.")
        val host = authority.substringBeforeLast(':').lowercase(Locale.ROOT)
        if (host.isBlank() || !host.contains('.')) return Check.Bad("That link has no website in it.")
        if (privateHost.matches(host)) return Check.Bad("Anteater only eats links from the public internet.")
        return Check.Ok(url, siteName(host))
    }

    /**
     * A YouTube playlist: a /playlist page, or a video opened from a playlist (watch?v=…&list=…).
     * Mixes and radio lists (list=RD…) never end, so they don't count.
     */
    fun playlistKind(url: String): Playlist {
        val host = url.substringAfter("://").substringBefore('/').substringBefore('?').lowercase(Locale.ROOT)
        val site = siteName(host)
        if (site != "YouTube") return Playlist.NONE
        val list = Regex("""[?&]list=([A-Za-z0-9_-]+)""").find(url)?.groupValues?.get(1) ?: return Playlist.NONE
        if (list.startsWith("RD") || list.startsWith("UL") || list == "WL" || list == "LL") return Playlist.NONE
        val path = url.substringAfter("://").substringAfter('/', "").substringBefore('?')
        return if (path.startsWith("playlist")) Playlist.WHOLE else Playlist.VIDEO_IN_LIST
    }

    enum class Playlist { NONE, WHOLE, VIDEO_IN_LIST }

    /** The playlist page for a link like watch?v=…&list=…, so the whole list can be read. */
    fun playlistUrl(url: String): String? =
        Regex("""[?&]list=([A-Za-z0-9_-]+)""").find(url)?.groupValues?.get(1)
            ?.let { "https://www.youtube.com/playlist?list=$it" }

    /** Reads yt-dlp's "--print url<TAB>title" lines into (url, title) pairs, skipping junk. */
    fun parsePlaylistLines(out: String, max: Int = 50): List<Pair<String, String?>> =
        out.lineSequence().map { it.trim() }.filter { it.startsWith("http") }
            .map { line ->
                val url = line.substringBefore('\t').trim()
                val title = line.substringAfter('\t', "").trim().takeIf { it.isNotBlank() && it != "NA" }
                url to title
            }.distinctBy { it.first }.take(max).toList()

    fun siteName(host: String): String? {
        val h = host.removePrefix("www.").removePrefix("m.").removePrefix("vm.").removePrefix("mobile.")
        return known.firstOrNull { (d, _) -> h == d || h.endsWith(".$d") }?.second
    }
}

/** Reads yt-dlp's progress line, like "[download]  45.3% of ~ 12.34MiB at 1.23MiB/s ETA 00:10". */
object ProgressLine {
    private val total = Regex("""of\s+~?\s*([\d.]+)\s*([KMGT]?i?B)""")
    private val speed = Regex("""at\s+([\d.]+)\s*([KMGT]?i?B)/s""")

    data class Parsed(val totalBytes: Long, val bytesPerSecond: Long)

    fun parse(line: String?): Parsed {
        if (line == null) return Parsed(0, 0)
        val t = total.find(line)?.let { toBytes(it.groupValues[1], it.groupValues[2]) } ?: 0L
        val s = speed.find(line)?.let { toBytes(it.groupValues[1], it.groupValues[2]) } ?: 0L
        return Parsed(t, s)
    }

    fun toBytes(num: String, unit: String): Long {
        val n = num.toDoubleOrNull() ?: return 0
        val mult = when (unit.uppercase(Locale.ROOT).replace("I", "")) {
            "KB" -> 1024.0; "MB" -> 1024.0 * 1024; "GB" -> 1024.0 * 1024 * 1024; "TB" -> 1024.0 * 1024 * 1024 * 1024
            else -> 1.0
        }
        return (n * mult).toLong()
    }
}

object Sizes {
    /** "12.3 MB", "850 KB". */
    fun human(bytes: Long): String {
        if (bytes <= 0) return "?"
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        val gb = mb / 1024.0
        return when {
            gb >= 1 -> String.format(Locale.US, "%.2f GB", gb)
            mb >= 10 -> String.format(Locale.US, "%.0f MB", mb)
            mb >= 1 -> String.format(Locale.US, "%.1f MB", mb)
            else -> String.format(Locale.US, "%.0f KB", kb)
        }
    }

    fun time(seconds: Long): String = when {
        seconds <= 0 -> ""
        seconds < 60 -> "${seconds}s"
        seconds < 3600 -> "${seconds / 60}m ${seconds % 60}s"
        else -> "${seconds / 3600}h ${(seconds % 3600) / 60}m"
    }
}

/** One format a source offers, as yt-dlp reports it. */
data class SourceFormat(val height: Int, val hasVideo: Boolean, val hasAudio: Boolean, val bytes: Long)

/** The quality choices to show for a link, with an estimated size for each. */
data class QualityChoice(val height: Int, val label: String, val bytes: Long)

object Qualities {
    private val steps = listOf(2160, 1440, 1080, 720, 480, 360, 240, 144)

    /** Picks the heights the source really has, plus "Best", each with an estimated size (video + audio). */
    fun choices(formats: List<SourceFormat>): List<QualityChoice> {
        val audio = formats.filter { it.hasAudio && !it.hasVideo }.maxOfOrNull { it.bytes } ?: 0L
        val video = formats.filter { it.hasVideo && it.height > 0 }
        if (video.isEmpty()) return listOf(QualityChoice(0, "Best", 0))
        fun sizeAt(maxH: Int): Long {
            val best = video.filter { it.height <= maxH }.maxByOrNull { it.height * 10_000_000_000L + it.bytes }
                ?: return 0
            if (best.bytes <= 0) return 0
            return best.bytes + if (best.hasAudio) 0 else audio
        }
        val top = video.maxOf { it.height }
        val list = mutableListOf(QualityChoice(0, "Best", sizeAt(Int.MAX_VALUE)))
        steps.filter { s -> s < top + 10 && video.any { it.height in (s - 40)..s } }.take(5)
            .forEach { list += QualityChoice(it, "${it}p", sizeAt(it)) }
        return list
    }

    /** Best audio size, for MP3 / M4A. */
    fun audioBytes(formats: List<SourceFormat>): Long =
        formats.filter { it.hasAudio && !it.hasVideo }.maxOfOrNull { it.bytes } ?: 0L
}

object Names {
    private val bad = Regex("""[\\/:*?"<>|\u0000-\u001F]""")

    /** Makes a file name safe to show and save: no folders, no hidden-file dot, not too long. */
    fun safe(name: String): String {
        val cleaned = bad.replace(name, "_").replace("..", "_").trim().trimStart('.')
        val base = cleaned.ifBlank { "anteater-file" }
        return if (base.length <= 120) base else {
            val ext = base.substringAfterLast('.', "")
            base.take(110) + if (ext.isNotEmpty() && ext.length <= 5) ".$ext" else ""
        }
    }
}

object Versions {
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

object Library {
    /** Files that are probably the same thing saved twice: same type, same size, same title. */
    fun duplicateIds(items: List<Triple<String, String, Long>>): Set<String> =
        items.filter { it.third > 0 }
            .groupBy { it.second.lowercase(Locale.ROOT).replace(Regex("""\s*\(\d+\)(?=\.\w+$)|\s*\(\d+\)$"""), "") + "|" + it.third }
            .values.filter { it.size > 1 }.flatten().map { it.first }.toSet()
}
