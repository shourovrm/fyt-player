package com.fyiplayer.app.source.newpipe

import java.net.URLDecoder
import org.schabi.newpipe.extractor.stream.StreamInfo

/**
 * Spots visionos media URLs that googlevideo will cut off about a minute in. Seen 2026-12-17:
 * YouTube runs an experiment whose arm shows up as an id in the URL's `fexp` param: in that arm
 * every byte range past roughly the first minute answers 403 unless a PO token rides along, and
 * visionos URLs carry none. A resume point past that minute fails on the very first request. The
 * other arm (or no fexp at all) plays to the end. On a desktop the fexp id
 * predicted the outcome for 10 of 10 fresh URLs.
 */
internal object PoTokenGate {
    private const val ENFORCING_EXPERIMENT = "52227522"

    fun isGated(mediaUrl: String): Boolean {
        val fexp = mediaUrl.substringAfter('?', "")
            .split('&')
            .firstOrNull { it.startsWith("fexp=") }
            ?.substringAfter('=')
            ?: return false
        return ENFORCING_EXPERIMENT in URLDecoder.decode(fexp, "UTF-8").split(',')
    }

    /** One player response puts every stream in the same arm, so the first URL decides. */
    fun isGated(streamInfo: StreamInfo): Boolean {
        val urls = (streamInfo.videoOnlyStreams.orEmpty() + streamInfo.videoStreams.orEmpty() + streamInfo.audioStreams.orEmpty())
            .mapNotNull { it.content }
        val first = urls.firstOrNull { it.contains("/videoplayback") } ?: return false
        return isGated(first)
    }
}
