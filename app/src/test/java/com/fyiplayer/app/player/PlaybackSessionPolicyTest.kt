package com.fyiplayer.app.player

import androidx.media3.common.Player
import com.fyiplayer.app.core.VideoRef
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackSessionPolicyTest {

    @Test fun `a rebuffer is not a stop`() {
        assertFalse(shouldPersistOnStop(playWhenReady = true, playbackState = Player.STATE_BUFFERING))
    }

    @Test fun `a user pause persists`() {
        assertTrue(shouldPersistOnStop(playWhenReady = false, playbackState = Player.STATE_READY))
        assertTrue(shouldPersistOnStop(playWhenReady = false, playbackState = Player.STATE_BUFFERING))
    }

    @Test fun `ended and idle persist`() {
        assertTrue(shouldPersistOnStop(playWhenReady = true, playbackState = Player.STATE_ENDED))
        assertTrue(shouldPersistOnStop(playWhenReady = true, playbackState = Player.STATE_IDLE))
    }

    @Test fun `sponsor guard holds while at or past the skipped segment`() {
        assertEquals(10_000L, sponsorSkipGuardAfter(10_000L, positionMs = 10_000L)) // still inside after the seek lands late
        assertEquals(10_000L, sponsorSkipGuardAfter(10_000L, positionMs = 45_000L))
    }

    @Test fun `sponsor guard resets once playback is back before the segment`() {
        // Loop restart or a seek back: the segment must be skippable again.
        assertNull(sponsorSkipGuardAfter(10_000L, positionMs = 0L))
        assertNull(sponsorSkipGuardAfter(10_000L, positionMs = 9_999L))
    }

    @Test fun `sponsor guard stays null when nothing was skipped`() {
        assertNull(sponsorSkipGuardAfter(null, positionMs = 5_000L))
    }

    private val listed = VideoRef(sourceId = "youtube", pageUrl = "https://www.youtube.com/watch?v=abc", remoteId = "abc", title = "Listed title")
    private val resolved = listed.copy(title = "Resolved title", uploader = "Resolved", uploaderUrl = "https://www.youtube.com/channel/UCresolved")

    @Test fun `a short listed without a channel takes only the channel from its resolve`() {
        val expected = listed.copy(uploader = resolved.uploader, uploaderUrl = resolved.uploaderUrl)
        assertEquals(expected, withResolvedChannel(listed, resolved))
        assertEquals(expected, withResolvedChannel(listed.copy(uploader = "", uploaderUrl = ""), resolved))
    }

    @Test fun `a listed channel is kept`() {
        val withChannel = listed.copy(uploader = "Listed", uploaderUrl = "https://www.youtube.com/channel/UClisted")
        assertEquals(withChannel, withResolvedChannel(withChannel, resolved))
    }

    @Test fun `a resolve without a channel changes nothing`() {
        assertEquals(listed, withResolvedChannel(listed, listed.copy(uploaderUrl = "")))
    }
}
