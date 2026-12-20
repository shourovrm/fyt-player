package com.fyiplayer.app.player

import com.fyiplayer.app.core.CaptionTrack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CaptionSelectionTest {

    private fun track(language: String) = CaptionTrack(url = "", mimeType = "text/vtt", languageCode = language, label = language)

    @Test fun `Off stays Off`() {
        assertNull(captionLanguageFor(null, listOf(track("en"))))
    }

    @Test fun `the chosen language is kept when the item has it`() {
        assertEquals("en", captionLanguageFor("en", listOf(track("fr"), track("en"))))
    }

    @Test fun `a missing language falls back to the first track`() {
        assertEquals("fr", captionLanguageFor("en", listOf(track("fr"), track("de"))))
    }

    @Test fun `an item without captions plays without them`() {
        assertNull(captionLanguageFor("en", emptyList()))
    }
}
