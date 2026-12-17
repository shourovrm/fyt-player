package com.fyiplayer.app.source.newpipe

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PoTokenGateTest {
    private val base = "https://rr1---sn-x.googlevideo.com/videoplayback?expire=1&itag=397&c=VISIONOS"

    @Test fun `the enforcing arm is gated`() {
        assertTrue(PoTokenGate.isGated("$base&fexp=51565115%2C52227522%2C52338434&sig=x"))
    }

    @Test fun `the other arm is not gated`() {
        assertFalse(PoTokenGate.isGated("$base&fexp=51565115%2C52227521&sig=x"))
    }

    @Test fun `no fexp param is not gated`() {
        assertFalse(PoTokenGate.isGated("$base&sig=x"))
    }

    @Test fun `an id that only contains the enforcing one is not gated`() {
        assertFalse(PoTokenGate.isGated("$base&fexp=152227522"))
    }
}
