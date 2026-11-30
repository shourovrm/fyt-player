package com.fyiplayer.app.source.newpipe

import com.fyiplayer.app.DiagLog
import com.fyiplayer.app.core.AccessChallengeReason
import com.fyiplayer.app.core.ExtractionError
import java.io.IOException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException
import org.schabi.newpipe.extractor.exceptions.AgeRestrictedContentException
import org.schabi.newpipe.extractor.exceptions.ContentNotAvailableException
import org.schabi.newpipe.extractor.exceptions.ExtractionException
import org.schabi.newpipe.extractor.exceptions.GeographicRestrictionException
import org.schabi.newpipe.extractor.exceptions.PaidContentException
import org.schabi.newpipe.extractor.exceptions.ParsingException
import org.schabi.newpipe.extractor.exceptions.AntiBotException
import org.schabi.newpipe.extractor.exceptions.NeedLoginException
import org.schabi.newpipe.extractor.exceptions.PrivateContentException
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException

/**
 * One when-chain, most specific first: several of these types extend [ContentNotAvailableException]
 * (itself a [ParsingException]), so order -- not type hierarchy -- decides the bucket. Shared by
 * every NewPipe call site in this package ([NewPipeResolver], [NewPipeYoutubeSource]) -- moved out
 * of [NewPipeResolver] once a second caller needed it.
 */
internal fun mapNewPipeError(e: Exception): ExtractionError = when (e) {
    // Logged: "shorts say age/CAPTCHA but PipePipe plays them" needs the exact wall class.
    is AntiBotException, // the fork's name for the sign-in-to-confirm bot wall
    is ReCaptchaException, // NewPipeDownloader also throws this for HTTP 429
    is AgeRestrictedContentException,
    is PaidContentException,
    is GeographicRestrictionException,
    is NeedLoginException,
    -> ExtractionError.AccessChallenge("access challenge", wallReason(e)).also { logged(e, "wall") }

    is PrivateContentException,
    is ContentNotAvailableException,
    -> ExtractionError.ContentUnavailable("content unavailable")

    // The extractor throws plain IOException for malformed responses and JSON decode failures
    // too, not just transport trouble -- only a genuine transport failure (in [e] itself or its
    // cause chain, e.g. an OkHttp wrapper) is actually "no connection".
    is IOException ->
        if (isTransportFailure(e)) ExtractionError.Network("network error", e).also { logNetworkClasses(e) }
        else ExtractionError.Unsupported("platform changed", logged(e))

    is ParsingException,
    is ExtractionException,
    -> ExtractionError.Unsupported("platform changed", logged(e))

    else -> ExtractionError.Unsupported("unknown newpipe failure", logged(e))
}

// Reason is read from the exception class, not its message. ReCaptchaException extends
// AntiBotException, so it is tested first or a rate limit would read as a bot check.
private fun wallReason(e: Exception): AccessChallengeReason = when (e) {
    is ReCaptchaException -> AccessChallengeReason.RATE_LIMIT
    is AntiBotException -> AccessChallengeReason.BOT_CHECK
    is AgeRestrictedContentException -> AccessChallengeReason.AGE_RESTRICTION
    is NeedLoginException -> AccessChallengeReason.LOGIN_REQUIRED
    is GeographicRestrictionException -> AccessChallengeReason.GEO_BLOCK
    is PaidContentException -> AccessChallengeReason.PAID
    else -> AccessChallengeReason.UNKNOWN
}

/** Only these two walls are about the account; a signed-in session can clear them. Sending the
 *  cookie through a rate limit or a bot check would tie the account to the flagged request. */
internal fun AccessChallengeReason.signedInRetryMayHelp(): Boolean =
    this == AccessChallengeReason.AGE_RESTRICTION || this == AccessChallengeReason.LOGIN_REQUIRED

/** YouTube walls one client while another plays (TubePipe falls back visionos -> mweb on any
 *  failure). Region and payment walls hold for every client, so retrying them only costs time. */
internal fun AccessChallengeReason.otherClientMayHelp(): Boolean =
    this != AccessChallengeReason.GEO_BLOCK && this != AccessChallengeReason.PAID

/** Bounded cause-chain walk (8 deep, same spirit as [logged]'s 6-frame cap) so a cyclic or very
 *  deep chain can't hang this check. */
private fun isTransportFailure(e: Throwable): Boolean =
    generateSequence(e as Throwable?) { it.cause }.take(8).any {
        // SocketException covers refused connections and "Connection reset" alike.
        it is SocketTimeoutException || it is UnknownHostException || it is SocketException || it is SSLException
    }

// Class names only, outer to inner: the wrapper is usually plain IOException, and the cause
// that matched isTransportFailure is the part that says which failure it was.
private fun logNetworkClasses(e: Throwable) {
    val chain = generateSequence(e) { it.cause }.take(8).joinToString(" > ") { it::class.simpleName ?: "anonymous" }
    DiagLog.log("NewPipeErrors", "network: $chain")
}

// Class name only -- messages can echo page URLs. Same lesson as ChainResolver's logHardStop:
// a silent Unsupported mapping cost a debugging session.
private fun logged(e: Exception, kind: String = "unsupported"): Exception {
    // Frames only, never the message -- messages can echo page URLs.
    val frames = e.stackTrace.take(6).joinToString(" | ") { "${it.className.substringAfterLast('.')}.${it.methodName}:${it.lineNumber}" }
    DiagLog.log("NewPipeErrors", "$kind: ${e::class.simpleName} @ $frames")
    return e
}
