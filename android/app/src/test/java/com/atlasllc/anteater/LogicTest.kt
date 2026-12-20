package com.atlasllc.anteater

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LogicTest {

    // ---- Links ----
    @Test fun extractsLinkFromSharedCaption() {
        assertEquals("https://youtu.be/abc123", Links.extract("Watch this! https://youtu.be/abc123 so good"))
        assertEquals("https://www.tiktok.com/@a/video/1", Links.extract("(https://www.tiktok.com/@a/video/1)."))
        assertNull(Links.extract("no link here"))
    }

    @Test fun acceptsGoodLinksAndNamesSites() {
        val c = Links.check("https://www.youtube.com/watch?v=dQw4w9WgXcQ")
        assertTrue(c is Links.Check.Ok)
        assertEquals("YouTube", (c as Links.Check.Ok).site)
        assertEquals("TikTok", (Links.check("https://vm.tiktok.com/ZM123/") as Links.Check.Ok).site)
        assertNull((Links.check("https://example.org/video.mp4") as Links.Check.Ok).site)
    }

    @Test fun rejectsBadLinks() {
        assertTrue(Links.check("") is Links.Check.Bad)
        assertTrue(Links.check("hello") is Links.Check.Bad)
        assertTrue(Links.check("ftp://example.com/file") is Links.Check.Bad)
        assertTrue(Links.check("magnet:?xt=urn:btih:abc") is Links.Check.Bad)
        assertTrue(Links.check("https://localhost/x") is Links.Check.Bad)
        assertTrue(Links.check("http://192.168.1.1/admin") is Links.Check.Bad)
        assertTrue(Links.check("http://10.0.0.5/") is Links.Check.Bad)
        assertTrue(Links.check("https://user:pass@example.com/") is Links.Check.Bad)
        assertTrue(Links.check("https://nodot/") is Links.Check.Bad)
        assertTrue(Links.check("https://example.com/" + "a".repeat(3000)) is Links.Check.Bad)
    }

    @Test fun longValidLinkIsKept() {
        val url = "https://www.youtube.com/watch?v=abc&list=" + "x".repeat(500)
        assertEquals(url, (Links.check(url) as Links.Check.Ok).url)
    }

    // ---- Progress line ----
    @Test fun parsesYtDlpProgress() {
        val p = ProgressLine.parse("[download]  45.3% of ~ 12.34MiB at  1.50MiB/s ETA 00:10 (frag 3/9)")
        assertEquals((12.34 * 1024 * 1024).toLong(), p.totalBytes)
        assertEquals((1.5 * 1024 * 1024).toLong(), p.bytesPerSecond)
        val q = ProgressLine.parse("[download] 100% of 850.00KiB in 00:00:01 at 600.00KiB/s")
        assertEquals((850.0 * 1024).toLong(), q.totalBytes)
        assertEquals(0L, ProgressLine.parse(null).totalBytes)
        assertEquals(0L, ProgressLine.parse("[youtube] abc: Downloading webpage").bytesPerSecond)
    }

    @Test fun humanSizesAndTimes() {
        assertEquals("1.5 MB", Sizes.human((1.5 * 1024 * 1024).toLong()))
        assertEquals("27 MB", Sizes.human(27L * 1024 * 1024))
        assertEquals("850 KB", Sizes.human(850L * 1024))
        assertEquals("?", Sizes.human(0))
        assertEquals("45s", Sizes.time(45))
        assertEquals("2m 5s", Sizes.time(125))
        assertEquals("1h 1m", Sizes.time(3660))
    }

    // ---- Qualities from the real source ----
    @Test fun qualitiesComeFromTheSource() {
        val f = listOf(
            SourceFormat(1080, true, false, 50_000_000), SourceFormat(720, true, false, 25_000_000),
            SourceFormat(360, true, true, 8_000_000), SourceFormat(0, false, true, 3_000_000),
        )
        val c = Qualities.choices(f)
        assertEquals(listOf("Best", "1080p", "720p", "360p"), c.map { it.label })
        assertEquals(53_000_000L, c[0].bytes) // best video + audio
        assertEquals(28_000_000L, c.first { it.height == 720 }.bytes)
        assertEquals(8_000_000L, c.first { it.height == 360 }.bytes) // already has sound
        assertEquals(3_000_000L, Qualities.audioBytes(f))
    }

    @Test fun audioOnlySourceGivesJustBest() {
        val c = Qualities.choices(listOf(SourceFormat(0, false, true, 4_000_000)))
        assertEquals(1, c.size)
        assertEquals("Best", c[0].label)
    }

    @Test fun unknownSizesStayZero() {
        val c = Qualities.choices(listOf(SourceFormat(720, true, true, 0)))
        assertEquals(0L, c.first { it.height == 720 }.bytes)
    }

    // ---- Safe names ----
    @Test fun fileNamesCannotEscapeTheFolder() {
        assertFalse(Names.safe("../../etc/passwd").contains("/"))
        assertFalse(Names.safe("..\\..\\x.mp4").contains("\\"))
        assertFalse(Names.safe(".hidden.mp4").startsWith("."))
        assertEquals("anteater-file", Names.safe("   "))
        assertTrue(Names.safe("a".repeat(300) + ".mp4").length <= 120)
        assertTrue(Names.safe("a".repeat(300) + ".mp4").endsWith(".mp4"))
        assertEquals("My Song.mp3", Names.safe("My Song.mp3"))
    }

    // ---- Versions ----
    @Test fun versionCompare() {
        assertTrue(Versions.isNewer("0.4", "0.3"))
        assertTrue(Versions.isNewer("0.10", "0.9"))
        assertFalse(Versions.isNewer("0.3", "0.3"))
        assertFalse(Versions.isNewer("0.2.1", "0.3"))
    }

    // ---- Duplicates ----
    @Test fun findsDuplicates() {
        val d = Library.duplicateIds(listOf(
            Triple("a", "Song.mp3", 1000L), Triple("b", "Song (1).mp3", 1000L),
            Triple("c", "Song.mp3", 2000L), Triple("d", "Other.mp4", 0L), Triple("e", "Other.mp4", 0L),
        ))
        assertEquals(setOf("a", "b"), d)
    }

    // ---- Announcements ----
    @Test fun announcementsParseAndExpire() {
        val json = """{"announcements":[
            {"id":"a","type":"promo","text":"Hello","starts":0,"ends":2000},
            {"id":"b","type":"weird","text":"Typed","ends":5000,"link":"https://evil.example.com/x"},
            {"id":"","text":"no id","ends":5000},
            {"id":"c","text":"no end"}
        ]}"""
        val list = Announcements.parse(json)
        assertEquals(listOf("a", "b"), list.map { it.id })
        assertEquals("info", list[1].type)          // unknown type falls back to info
        assertNull(list[1].link)                     // untrusted link dropped
        assertEquals("a", Announcements.pick(list, emptySet(), 1000)?.id)
        assertEquals("b", Announcements.pick(list, setOf("a"), 1000)?.id)
        assertEquals("b", Announcements.pick(list, emptySet(), 3000)?.id) // a expired
        assertNull(Announcements.pick(list, emptySet(), 6000))           // all expired
        assertTrue(Announcements.parse("not json").isEmpty())
    }

    @Test fun builtInChristmasEnds() {
        assertNull(Announcements.pick(Announcements.builtIn, emptySet(), 1798923600000L))
    }

    // ---- Download items ----
    @Test fun downloadItemRoundTripAndSameness() {
        val a = DownloadItem(url = "https://youtu.be/x", site = "YouTube", height = 720, status = DlStatus.DONE,
            savedName = "x.mp4", mime = "video/mp4", sizeBytes = 99, favourite = true, finishedAt = 5)
        val b = DownloadItem.fromJson(a.toJson())
        assertEquals(a.copy(percent = -1f), b.copy(percent = -1f))
        assertTrue(a.sameAs(a.copy(id = "other")))
        assertFalse(a.sameAs(a.copy(height = 480)))
        assertEquals("video", a.kind)
        assertEquals("music", a.copy(mime = "audio/mpeg").kind)
    }
}
