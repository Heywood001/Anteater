package com.atlasllc.anteater

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlaylistTest {
    @Test fun kinds() {
        assertEquals(Links.Playlist.WHOLE, Links.playlistKind("https://www.youtube.com/playlist?list=PLabc123"))
        assertEquals(Links.Playlist.VIDEO_IN_LIST, Links.playlistKind("https://www.youtube.com/watch?v=dQw4w9WgXcQ&list=PLabc123&index=2"))
        assertEquals(Links.Playlist.VIDEO_IN_LIST, Links.playlistKind("https://m.youtube.com/watch?v=x&list=OLAK5uy_abc"))
        assertEquals(Links.Playlist.NONE, Links.playlistKind("https://www.youtube.com/watch?v=dQw4w9WgXcQ"))
        assertEquals(Links.Playlist.NONE, Links.playlistKind("https://www.youtube.com/watch?v=x&list=RDx"), )
        assertEquals(Links.Playlist.NONE, Links.playlistKind("https://www.tiktok.com/@a/video/1?list=PLx"))
    }

    @Test fun listUrl() {
        assertEquals("https://www.youtube.com/playlist?list=PLabc", Links.playlistUrl("https://youtu.be/x?list=PLabc&t=3"))
        assertNull(Links.playlistUrl("https://youtu.be/x"))
    }

    @Test fun parseLines() {
        val out = "WARNING: something\nhttps://www.youtube.com/watch?v=a\tFirst song\nhttps://www.youtube.com/watch?v=b\tNA\n" +
            "https://www.youtube.com/watch?v=a\tFirst song\n\n"
        val got = Links.parsePlaylistLines(out)
        assertEquals(2, got.size)
        assertEquals("First song", got[0].second)
        assertNull(got[1].second)
        assertEquals(50, Links.parsePlaylistLines((1..80).joinToString("\n") { "https://y.com/watch?v=$it\tt" }).size)
    }
}
