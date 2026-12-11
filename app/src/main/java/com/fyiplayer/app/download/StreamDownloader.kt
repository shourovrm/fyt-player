package com.fyiplayer.app.download

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaMuxer
import com.fyiplayer.app.core.MediaFormat
import com.fyiplayer.app.core.Protocol
import com.fyiplayer.app.player.FormatSelection
import com.fyiplayer.app.player.FormatSelector
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Direct-stream download path for sources the extractor (tier0) resolves: video-only + audio-only
 * parts fetched over the app's [OkHttpClient] with Range resume, then merged sample-by-sample with
 * [MediaMuxer] — no engine subprocess, no re-extraction, so it downloads exactly what the signed-in
 * extractor session can see. Signed URLs live only in memory for the duration of the run.
 *
 * Cancellation is cooperative via [CancelSignal]: pause/cancel flips the flag and aborts the live
 * HTTP call; a later resume re-resolves fresh URLs and continues from the `.part` sizes on disk.
 */
internal class StreamDownloader(private val client: OkHttpClient) {

    class CancelSignal {
        @Volatile var cancelled = false
            private set

        @Volatile internal var activeCall: Call? = null

        fun cancel() {
            cancelled = true
            activeCall?.cancel()
        }
    }

    sealed class Outcome {
        data class Done(val file: File) : Outcome()
        object Cancelled : Outcome()
        data class Failed(val message: String) : Outcome()
    }

    /**
     * [selector] is the stored engine-style format choice ("137+140" or a single id) from
     * [deriveDownloadOptions]; it is re-matched against the FRESH [formats] by formatId. For a
     * pair, the audio may be swapped for a mux-compatible one — the selector's audio was picked
     * by bitrate alone, and [MediaMuxer] cannot write e.g. opus into mp4.
     */
    suspend fun download(
        formats: List<MediaFormat>,
        selector: String,
        dir: File,
        baseName: String,
        signal: CancelSignal,
        onProgress: (DownloadProgress) -> Unit,
        reResolve: suspend () -> List<MediaFormat>? = { null },
    ): Outcome = withContext(Dispatchers.IO) {
        val recovery = UrlRecovery(reResolve)
        try {
            val ids = selector.split('+')
            val found = if (selector == BEST_AUDIO_SELECTOR) bestAudio(formats) else formats.firstOrNull { it.formatId == ids[0] }
            val first = found ?: return@withContext Outcome.Failed("this quality is no longer offered — pick again")
            // A manifest URL is a playlist, not a media file: fetching it "succeeds" instantly
            // and writes an .m3u8/.mpd as the finished video. Only concrete streams download.
            if (first.protocol != Protocol.PROGRESSIVE) {
                return@withContext Outcome.Failed("this quality is no longer offered — pick again")
            }
            if (ids.size == 1) {
                downloadSingle(first, dir, baseName, signal, recovery, onProgress)
            } else {
                val audio = muxCompatibleAudio(first, formats, ids[1])
                    ?: return@withContext Outcome.Failed("no audio track can be merged with this video")
                downloadPair(first, audio, dir, baseName, signal, recovery, onProgress)
            }
        } catch (e: CancelledDownload) {
            Outcome.Cancelled
        } catch (e: HttpStatusException) {
            if (signal.cancelled) Outcome.Cancelled
            else Outcome.Failed(refusalMessage(e.statusCode))
        } catch (e: IOException) {
            if (signal.cancelled) Outcome.Cancelled
            else Outcome.Failed("network error while downloading").also { logFailure(e) }
        } catch (e: Exception) {
            // Message never surfaced raw: it can echo a signed CDN URL.
            Outcome.Failed("download failed").also { logFailure(e) }
        }
    }

    // Class + frames only, never messages -- an exception message here can echo a signed CDN URL.
    private fun logFailure(e: Exception) {
        try {
            val frames = e.stackTrace.take(5).joinToString(" | ") {
                "${it.className.substringAfterLast('.')}.${it.methodName}:${it.lineNumber}"
            }
            android.util.Log.d("StreamDownloader", "failed: ${e::class.simpleName} @ $frames")
        } catch (logError: Throwable) {
            // unmocked android.util.Log under plain JUnit
        }
    }

    private class CancelledDownload : Exception()

    /** The part file is kept in every case, so a later retry resumes from it. */
    private fun refusalMessage(statusCode: Int): String =
        if (isExpiredUrlStatus(statusCode)) {
            "the download link expired and could not be renewed — retry to resume"
        } else {
            "network error while downloading"
        }

    private suspend fun downloadSingle(
        format: MediaFormat,
        dir: File,
        baseName: String,
        signal: CancelSignal,
        recovery: UrlRecovery,
        onProgress: (DownloadProgress) -> Unit,
    ): Outcome {
        val part = File(dir, partFileName(baseName, "dl", format.formatId))
        deleteStaleParts(dir, baseName, keep = setOf(part.name))
        val totalBytes = format.filesizeBytes ?: headContentLength(client, format)
        val meter = ProgressMeter(totalBytes)
        val confirmedTotal = fetchRecovering(format, totalBytes, part, signal, recovery) { done -> onProgress(meter.progress(done)) }
        incompleteFailure(part, confirmedTotal)?.let { return it }
        val out = File(dir, "$baseName.${extensionOf(format)}")
        if (!part.renameTo(out)) return Outcome.Failed("could not write the finished file")
        return Outcome.Done(out)
    }

    private suspend fun downloadPair(
        video: MediaFormat,
        audio: MediaFormat,
        dir: File,
        baseName: String,
        signal: CancelSignal,
        recovery: UrlRecovery,
        onProgress: (DownloadProgress) -> Unit,
    ): Outcome {
        val videoPart = File(dir, partFileName(baseName, "video", video.formatId))
        val audioPart = File(dir, partFileName(baseName, "audio", audio.formatId))
        deleteStaleParts(dir, baseName, keep = setOf(videoPart.name, audioPart.name))
        // visionos URLs often carry no clen, and range= windows answer 200 with no Content-Range,
        // so without this probe the total stayed unknown and the row sat at 0% until done.
        val videoBytes = video.filesizeBytes ?: headContentLength(client, video)
        val audioBytes = audio.filesizeBytes ?: headContentLength(client, audio)
        val grandTotal = if (videoBytes != null && audioBytes != null) videoBytes + audioBytes else null
        val meter = ProgressMeter(grandTotal)

        val confirmedVideoBytes = fetchRecovering(video, videoBytes, videoPart, signal, recovery) { done -> onProgress(meter.progress(done)) }
        incompleteFailure(videoPart, confirmedVideoBytes)?.let { return it }
        val videoDone = videoPart.length()
        val confirmedAudioBytes = fetchRecovering(audio, audioBytes, audioPart, signal, recovery) { done -> onProgress(meter.progress(videoDone + done)) }
        incompleteFailure(audioPart, confirmedAudioBytes)?.let { return it }

        val webm = isWebmFamily(video)
        val out = File(dir, "$baseName.${if (webm) "webm" else "mp4"}")
        mux(videoPart, audioPart, out, webm, signal)
        videoPart.delete()
        audioPart.delete()
        return Outcome.Done(out)
    }

    /** [fetch] plus the run's single URL recovery. A refused window after the URLs had served
     *  bytes (expiry mid-file) re-resolves once, takes the same format from the fresh result and
     *  continues from the part on disk. A vanished format, a failed re-resolve or a fresh URL
     *  refused too rethrows the refusal, which download() reports honestly with the part kept.
     *  Pause/cancel is checked as soon as the re-resolve returns, before any request goes out. */
    private suspend fun fetchRecovering(
        format: MediaFormat,
        expected: Long?,
        part: File,
        signal: CancelSignal,
        recovery: UrlRecovery,
        onProgress: (Long) -> Unit,
    ): Long? {
        var source = recovery.current(format)
        var stallsInARow = 0
        while (true) {
            val bytesBefore = part.length()
            try {
                return fetch(source, expected, part, signal, { recovery.urlsServedBytes = true }, onProgress)
            } catch (refused: HttpStatusException) {
                if (signal.cancelled) throw CancelledDownload()
                if (!shouldRecoverExpiredUrl(refused.statusCode, recovery.urlsServedBytes, recovery.used)) throw refused
                val fresh = recovery.recover(source)
                if (signal.cancelled) throw CancelledDownload()
                source = fresh ?: throw refused
            } catch (dropped: IOException) {
                // The media host stalls for 10-70 s on a healthy connection (socket timeout) or
                // drops the connection. Wait and carry on from the bytes on disk, like NewPipe;
                // only a run of stalls with no new bytes in between gives up.
                if (signal.cancelled) throw CancelledDownload()
                stallsInARow = if (part.length() > bytesBefore) 1 else stallsInARow + 1
                if (stallsInARow > STALL_RETRY_DELAYS_MS.size) throw dropped
                delay(STALL_RETRY_DELAYS_MS[stallsInARow - 1])
                if (signal.cancelled) throw CancelledDownload()
            }
        }
    }

    /** Ranged, resumable fetch in 10 MB windows. googlevideo paces one long open request down to
     *  roughly realtime; the web player (and yt-dlp, via http_chunk_size) reads bounded ranges
     *  instead, and each window rides the client's rn/UA shaping (MediaHttp.kt). A server that
     *  ignores Range (HTTP 200) just streams the whole body through the first window.
     *  Returns the total size if it is known (given or learned from Content-Range), so the caller
     *  can compare it with the part: this function returns on EOF-like signals (416, empty window)
     *  and does not itself prove the part is complete. */
    private fun fetch(
        format: MediaFormat,
        expected: Long?,
        part: File,
        signal: CancelSignal,
        onUrlServed: () -> Unit,
        onProgress: (Long) -> Unit,
    ): Long? {
        var offset = part.length()
        if (expected != null && offset >= expected && offset > 0) return expected // already finished
        var knownTotal = expected
        var lastTick = 0L

        while (true) {
            if (signal.cancelled) throw CancelledDownload()
            val end = offset + CHUNK_BYTES - 1
            // googlevideo windows ride the range= QUERY PARAM (official-client shape; header-ranged
            // requests from non-web clients intermittently 403 -- same rule as ChunkedRangeDataSource).
            // Other hosts keep the standard Range header.
            val googleRanged = android.net.Uri.parse(format.url).encodedPath
                ?.startsWith("/videoplayback") == true
            val url =
                if (googleRanged) {
                    format.url.toHttpUrl().newBuilder()
                        .removeAllQueryParameters("range")
                        .addQueryParameter("range", "$offset-$end").build().toString()
                } else {
                    format.url
                }
            val builder = Request.Builder().url(url)
            format.headers.forEach { (k, v) -> builder.header(k, v) }
            if (!googleRanged) builder.header("Range", "bytes=$offset-$end")

            val call = client.newCall(builder.build())
            signal.activeCall = call
            var windowStart = offset
            var declaredLength = -1L
            try {
                call.execute().use { resp ->
                    if (signal.cancelled) throw CancelledDownload()
                    if (resp.code == 416 && offset > 0) return knownTotal // ranged past EOF
                    if (!resp.isSuccessful) throw HttpStatusException(resp.code)
                    onUrlServed()
                    // range= param windows answer 200, not 206 -- still bounded windows
                    val ranged = resp.code == 206 || googleRanged
                    if (!ranged && offset > 0) {
                        // server ignored Range: the full body follows, start the part over
                        part.delete()
                        offset = 0
                        windowStart = 0
                    }
                    if (ranged && knownTotal == null) {
                        // Content-Range: bytes X-Y/TOTAL
                        knownTotal = resp.header("Content-Range")
                            ?.substringAfter('/')?.toLongOrNull()?.takeIf { it > 0 }
                    }
                    val body = resp.body ?: throw IOException("empty body")
                    declaredLength = body.contentLength()
                    java.io.FileOutputStream(part, offset > 0).buffered().use { sink ->
                        val source = body.byteStream()
                        val buf = ByteArray(256 * 1024)
                        while (true) {
                            if (signal.cancelled) throw CancelledDownload()
                            val n = source.read(buf)
                            if (n < 0) break
                            sink.write(buf, 0, n)
                            offset += n
                            val now = System.currentTimeMillis()
                            if (now - lastTick >= 500) {
                                lastTick = now
                                onProgress(offset)
                            }
                        }
                        sink.flush()
                    }
                    if (!ranged) {
                        onProgress(offset)
                        // whole body already streamed -- unless the connection cut it short
                        if (declaredLength >= 0 && offset - windowStart < declaredLength) {
                            throw IOException("connection closed before the body ended")
                        }
                        return knownTotal
                    }
                }
            } finally {
                signal.activeCall = null
            }
            onProgress(offset)
            val step = windowStep(
                knownTotal = knownTotal,
                offset = offset,
                windowStart = windowStart,
                windowSize = CHUNK_BYTES,
                declaredLength = declaredLength,
                bytesRead = offset - windowStart,
            )
            when (step) {
                // bytes already on disk stay: a retry resumes from them
                WindowStep.TRUNCATED -> throw IOException("connection closed before the window ended")
                WindowStep.FINISHED -> return knownTotal
                WindowStep.CONTINUE -> Unit
            }
        }
    }

    /** Failure for a part that does not match the known total, or null when it is complete. A short
     *  part is kept so the next attempt resumes it; an oversize one cannot be resumed, so it goes. */
    private fun incompleteFailure(part: File, total: Long?): Outcome.Failed? =
        when (completionCheck(part.length(), total)) {
            CompletionCheck.COMPLETE -> null
            CompletionCheck.SHORT -> Outcome.Failed("download incomplete — retry to resume")
            CompletionCheck.OVERSIZE -> {
                part.delete()
                Outcome.Failed("download size mismatch — retry to start over")
            }
        }

    private fun deleteStaleParts(dir: File, baseName: String, keep: Set<String>) {
        val fileNames = dir.list()?.toList() ?: return
        stalePartFileNames(fileNames, baseName, keep).forEach { File(dir, it).delete() }
    }

    /** Compressed-sample copy of two single-track inputs into one container. No re-encode. */
    private fun mux(videoIn: File, audioIn: File, out: File, webm: Boolean, signal: CancelSignal) {
        if (out.exists()) out.delete()
        val outputFormat = if (webm) {
            MediaMuxer.OutputFormat.MUXER_OUTPUT_WEBM
        } else {
            MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4
        }
        val muxer = MediaMuxer(out.absolutePath, outputFormat)
        val extractors = listOf(videoIn, audioIn).map { file ->
            MediaExtractor().apply { setDataSource(file.absolutePath) }
        }
        try {
            val tracks = extractors.map { ex ->
                ex.selectTrack(0) // each input is one elementary stream
                muxer.addTrack(ex.getTrackFormat(0))
            }
            muxer.start()
            val buffer = ByteBuffer.allocateDirect(1 shl 20)
            val info = MediaCodec.BufferInfo()
            extractors.forEachIndexed { i, ex ->
                while (true) {
                    if (signal.cancelled) throw CancelledDownload()
                    val size = ex.readSampleData(buffer, 0)
                    if (size < 0) break
                    val flags = if (ex.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC != 0) {
                        MediaCodec.BUFFER_FLAG_KEY_FRAME
                    } else {
                        0
                    }
                    info.set(0, size, ex.sampleTime, flags)
                    muxer.writeSampleData(tracks[i], buffer, info)
                    ex.advance()
                }
            }
            muxer.stop()
        } finally {
            extractors.forEach { runCatching { it.release() } }
            runCatching { muxer.release() }
            if (signal.cancelled) out.delete() // never leave a half-muxed file behind
        }
    }
}

private const val CHUNK_BYTES = 10L * 1024 * 1024

/** Longest format-id text kept in a part name; [safeBaseName] reserves room for exactly this. */
internal const val MAX_FORMAT_TAG_CHARS = 24

private val UNSAFE_FORMAT_TAG_CHARS = Regex("[^A-Za-z0-9_-]")

/** Part names carry the format id because `part.length()` is the resume offset: bytes of a 1080p
 *  stream resumed against a 720p URL mux into a corrupt file. [role] is "dl", "video" or "audio". */
internal fun partFileName(baseName: String, role: String, formatId: String): String {
    val formatTag = formatId.replace(UNSAFE_FORMAT_TAG_CHARS, "_").take(MAX_FORMAT_TAG_CHARS)
    return "$baseName.$role.$formatTag.part"
}

/** Part files of [baseName] that the current run will not use: other formats of the same video,
 *  and the format-less names older versions wrote. Everything else (finished files, subtitles,
 *  other rows -- note the dot after [baseName]) is left alone. */
internal fun stalePartFileNames(fileNames: List<String>, baseName: String, keep: Set<String>): List<String> =
    fileNames.filter { it.startsWith("$baseName.") && it.endsWith(".part") && it !in keep }

internal enum class CompletionCheck { COMPLETE, SHORT, OVERSIZE }

/** [expectedBytes] null means the server never told us the size; then only an empty part is wrong. */
internal fun completionCheck(actualBytes: Long, expectedBytes: Long?): CompletionCheck = when {
    expectedBytes == null -> if (actualBytes > 0) CompletionCheck.COMPLETE else CompletionCheck.SHORT
    actualBytes < expectedBytes -> CompletionCheck.SHORT
    actualBytes > expectedBytes -> CompletionCheck.OVERSIZE
    else -> CompletionCheck.COMPLETE
}

internal enum class WindowStep { CONTINUE, FINISHED, TRUNCATED }

/** What one finished request window means. [declaredLength] is the response Content-Length, -1 when
 *  absent. A body shorter than its declared length is a dropped connection, never an EOF. Without a
 *  known total, a short window only counts as the end when the server declared its length (so the
 *  short body is what it meant to send); otherwise the next, empty window confirms EOF. */
internal fun windowStep(
    knownTotal: Long?,
    offset: Long,
    windowStart: Long,
    windowSize: Long,
    declaredLength: Long,
    bytesRead: Long,
): WindowStep = when {
    declaredLength >= 0 && bytesRead < declaredLength -> WindowStep.TRUNCATED
    knownTotal != null && offset >= knownTotal -> WindowStep.FINISHED
    // range= past EOF answers 200 with an empty body, never 416
    offset == windowStart -> WindowStep.FINISHED
    knownTotal == null && declaredLength >= 0 && bytesRead < windowSize -> WindowStep.FINISHED
    else -> WindowStep.CONTINUE
}

/** Percent, speed and ETA for one download. Speed is averaged over bytes fetched since the first
 *  report, so a resumed download's existing part file doesn't count as instant speed. */
private class ProgressMeter(private val totalBytes: Long?) {
    private val startedAtMillis = System.currentTimeMillis()
    private var baselineBytes: Long? = null

    fun progress(doneBytes: Long): DownloadProgress {
        val baseline = baselineBytes ?: doneBytes.also { baselineBytes = it }
        val elapsedSeconds = (System.currentTimeMillis() - startedAtMillis) / 1000.0
        val speed = if (elapsedSeconds >= 1) (doneBytes - baseline) / elapsedSeconds else null
        val percent = totalBytes?.takeIf { it > 0 }?.let { doneBytes * 100f / it }
        val eta = if (speed != null && speed > 0 && totalBytes != null) {
            ((totalBytes - doneBytes).coerceAtLeast(0) / speed).toLong()
        } else {
            null
        }
        return DownloadProgress(percent, doneBytes, totalBytes, etaSeconds = eta, speedBytesPerSecond = speed)
    }
}

private val MP4_VIDEO = Regex("^(avc|h264|hev|h265|hvc|av01|mp4v).*")
private val WEBM_VIDEO = Regex("^(vp8|vp9|vp09).*")

private fun isWebmFamily(video: MediaFormat): Boolean =
    WEBM_VIDEO.matches(video.videoCodec.orEmpty().lowercase())

/** mp4 output takes aac (mp4a); webm takes opus/vorbis. The selector's own audio wins when it
 *  already fits; otherwise the best-bitrate compatible stream of the SAME language track is
 *  substituted. Substituting from every track saved a dub instead of the original (seen on device). */
internal fun muxCompatibleAudio(
    video: MediaFormat,
    formats: List<MediaFormat>,
    selectorAudioId: String,
): MediaFormat? {
    val webm = isWebmFamily(video)
    fun compatible(f: MediaFormat): Boolean {
        val codec = f.audioCodec.orEmpty().lowercase()
        return if (webm) codec.startsWith("opus") || codec.startsWith("vorbis")
        else codec.startsWith("mp4a") || codec.startsWith("aac")
    }
    val chosen = formats.firstOrNull { it.formatId == selectorAudioId }
    if (chosen != null && chosen.isAudioOnly && compatible(chosen)) return chosen
    val candidates = formats.filter { it.isAudioOnly && compatible(it) }
    val sameTrack = if (chosen != null) {
        candidates.filter { it.audioTrackId == chosen.audioTrackId }
    } else {
        candidates.filter { it.isOriginalAudio }
    }
    return sameTrack.maxByOrNull { it.bitrate ?: 0 }
}

private fun extensionOf(format: MediaFormat): String =
    format.container.ifBlank { if (format.isAudioOnly) "m4a" else "mp4" }

/** Waits before each retry after a stall or dropped connection; one more stall than this fails the download. */
private val STALL_RETRY_DELAYS_MS = listOf(2_000L, 5_000L, 10_000L, 20_000L, 30_000L)

/** The same pick the picker offered as "Audio only", made again from a fresh resolve. */
private fun bestAudio(formats: List<MediaFormat>): MediaFormat? {
    val downloadable = formats.filter { it.protocol == Protocol.PROGRESSIVE }
    val selection = FormatSelector.select(downloadable, Int.MAX_VALUE, audioOnly = true).selection
    return (selection as? FormatSelection.Single)?.format
}
