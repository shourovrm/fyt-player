package com.fyiplayer.app.player

import org.junit.Assert.assertEquals
import org.junit.Test

class TrackLabelTest {
    @Test fun `the bracketed note moves to its own line`() {
        assertEquals(TrackLabel("English", "auto"), splitTrackLabel("English (auto)"))
        assertEquals(TrackLabel("English", "original"), splitTrackLabel("English (original)"))
    }

    @Test fun `a plain name has no note`() {
        assertEquals(TrackLabel("Chinese 2", null), splitTrackLabel("Chinese 2"))
    }

    @Test fun `only a trailing bracket counts`() {
        assertEquals(TrackLabel("Portuguese (Brazil)", "auto"), splitTrackLabel("Portuguese (Brazil) (auto)"))
    }
}
