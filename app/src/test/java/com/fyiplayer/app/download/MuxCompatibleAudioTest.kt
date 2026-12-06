package com.fyiplayer.app.download

import com.fyiplayer.app.core.MediaFormat
import com.fyiplayer.app.core.Protocol
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

// Which audio stream gets muxed next to a video-only download. The language must survive a codec swap.
private fun audio(id: String, codec: String, track: String?, original: Boolean, bitrate: Long) = MediaFormat(
    formatId = id, url = "https://example.invalid/$id", container = "", protocol = Protocol.PROGRESSIVE,
    audioCodec = codec, bitrate = bitrate, audioTrackId = track, isOriginalAudio = original,
)

private val MP4_VIDEO = MediaFormat(
    formatId = "137", url = "https://example.invalid/137", container = "mp4",
    protocol = Protocol.PROGRESSIVE, height = 1080, videoCodec = "avc1.640028",
)

class MuxCompatibleAudioTest {

    private val formats = listOf(
        audio("en-opus", "opus", "en.4", original = true, bitrate = 160_000),
        audio("en-aac", "mp4a.40.2", "en.4", original = true, bitrate = 128_000),
        audio("hi-aac", "mp4a.40.2", "hi.3", original = false, bitrate = 256_000),
    )

    @Test fun `the selector's audio is kept when it fits the container`() {
        assertEquals("en-aac", muxCompatibleAudio(MP4_VIDEO, formats, "en-aac")?.formatId)
    }

    @Test fun `a codec swap stays on the same language even when a dub has a higher bitrate`() {
        assertEquals("en-aac", muxCompatibleAudio(MP4_VIDEO, formats, "en-opus")?.formatId)
    }

    @Test fun `an unknown selector id falls back to the original track, not a dub`() {
        assertEquals("en-aac", muxCompatibleAudio(MP4_VIDEO, formats, "gone")?.formatId)
    }

    @Test fun `no compatible stream in the chosen language gives null instead of a dub`() {
        val onlyDubFits = formats.filter { it.formatId != "en-aac" }
        assertNull(muxCompatibleAudio(MP4_VIDEO, onlyDubFits, "en-opus"))
    }

    @Test fun `single-language videos without track ids still find their audio`() {
        val plain = listOf(
            audio("a-opus", "opus", null, original = true, bitrate = 160_000),
            audio("a-aac", "mp4a.40.2", null, original = true, bitrate = 128_000),
        )
        assertEquals("a-aac", muxCompatibleAudio(MP4_VIDEO, plain, "a-opus")?.formatId)
    }
}
