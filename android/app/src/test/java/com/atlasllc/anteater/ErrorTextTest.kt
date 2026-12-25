package com.atlasllc.anteater

import org.junit.Assert.assertTrue
import org.junit.Test

class ErrorTextTest {
    private fun says(raw: String, part: String) =
        assertTrue("\"$raw\" should mention \"$part\"", DownloadService.friendlyError(raw).contains(part, true))

    @Test fun robotCheck() = says("ERROR: [youtube] abc: Sign in to confirm you're not a bot", "robots")
    @Test fun forbidden() = says("ERROR: unable to download video data: HTTP Error 403: Forbidden", "refused")
    @Test fun age() = says("ERROR: Sign in to confirm your age. This video may be inappropriate", "age-restricted")
    @Test fun country() = says("The uploader has not made this video available in your country", "Kenya")
    @Test fun drm() = says("ERROR: This video is DRM protected", "DRM")
    @Test fun privateVideo() = says("ERROR: Private video. Sign in if you've been granted access", "private")
    @Test fun offline() = says("Unable to download webpage: timed out", "internet")
}
