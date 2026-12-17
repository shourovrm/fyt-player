@file:OptIn(UnstableApi::class)

package com.fyiplayer.app.player

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.mutableFloatStateOf
import androidx.annotation.OptIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.background
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.layout.ContentScale
import androidx.media3.common.util.UnstableApi
import coil.compose.AsyncImage
import com.fyiplayer.app.core.VideoRef
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.fyiplayer.app.R
import com.fyiplayer.app.ui.theme.Sizes
import com.fyiplayer.app.ui.theme.Spacing
import com.fyiplayer.app.ui.theme.fyiExtras
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.media3.ui.AspectRatioFrameLayout
import com.fyiplayer.app.core.ExtractionError
import com.fyiplayer.app.core.SeekThumbnails
import kotlinx.coroutines.delay
import com.fyiplayer.app.settings.WallSignInButton
import com.fyiplayer.app.ui.retryHelps
import com.fyiplayer.app.ui.signInHelps
import com.fyiplayer.app.ui.userMessage

/** One friendly line per failure kind -- never a stack trace, never the dead signed URL a
 *  Network/Expired message could otherwise carry. */
@Composable
private fun friendlyMessage(e: ExtractionError): String = when (e) {
    is ExtractionError.Network -> stringResource(R.string.error_no_connection)
    is ExtractionError.ContentUnavailable -> stringResource(R.string.error_content_unavailable)
    is ExtractionError.AccessChallenge -> e.userMessage()
    // Never claim a retry here: by the time this renders, the one permitted re-resolve is spent.
    is ExtractionError.Expired -> stringResource(R.string.error_link_expired)
    is ExtractionError.Unsupported ->
        if (e.message.orEmpty().startsWith(DOWNLOAD_MISSING_PREFIX)) stringResource(R.string.player_error_download_missing)
        else stringResource(R.string.player_error_cannot_play)
}

/**
 * The full player: shared surface, gesture layer, HUDs, centred transport and the one-row bottom
 * chrome, driven end to end by [PlaybackSession.state]. Works both embedded (pinned atop a
 * scrollable detail page) and fullscreen — [fullscreen] only changes chrome/gesture scaling,
 * system-bar visibility and orientation, never which item is playing, so toggling it never
 * interrupts playback.
 *
 * [fullscreen] is a parameter, not local state: the caller (`ui/DetailScreen.kt`) owns it because
 * it also owns the LAYOUT decision fullscreen implies (an early return to a bare full-size player,
 * skipping the rest of the page) — that can't happen from in here, one layer down.
 *
 * Reads [PlaybackSession.state] straight through [collectAsState] rather than mirroring it into a
 * `LaunchedEffect`-driven copy: a queue can advance underneath a route pinned to one video, and
 * any indirection here is exactly the one-frame "wrong title" flicker CLAUDE.md's pitfalls call out.
 *
 * [gestureBrightness]/[gestureVolume], [captionSize]/[onCaptionSizeSelect] and [onDownload] are the seams the caller wires from
 * `data/prefs/Prefs.kt` and the (not yet built) download queue — this file imports neither.
 */
@Composable
fun PlayerScreen(
    fullscreen: Boolean,
    onToggleFullscreen: () -> Unit,
    gestureBrightness: Boolean = true,
    gestureVolume: Boolean = true,
    onDownload: (() -> Unit)? = null,
    captionSize: CaptionSize,
    onCaptionSizeSelect: (CaptionSize) -> Unit,
    // Top-left buttons, portrait only: [onClose] = stop playback + leave the page (PipePipe's X),
    // [onMinimize] = leave with playback continuing into the mini player (YouTube's chevron).
    onClose: (() -> Unit)? = null,
    onMinimize: (() -> Unit)? = null,
    // Watch trail (ui/WatchTrail.kt): Previous/Next over the videos opened one after another from
    // Detail. Only read while the queue holds at most one item. A null [onTrailPrevious] or
    // [onTrailNext] hides that button (no Detail page below / nothing to open yet).
    watchTrailEnabled: Boolean = false,
    onTrailPrevious: (() -> Unit)? = null,
    onTrailNext: (() -> Unit)? = null,
    // Autoplay-next pref, shown as a toggle in the top-right corner; the caller owns the pref.
    autoplayNext: Boolean,
    onToggleAutoplayNext: () -> Unit,
    // The watch page's own video, when embedded in one: with the session cleared (notification
    // Close) the surface shows this ref's poster + replay instead of a dead "Nothing playing".
    pageRef: VideoRef? = null,
    modifier: Modifier = Modifier,
) {
    val state by PlaybackSession.state.collectAsState()
    val pageChapters by PlaybackSession.chapterSource.collectAsState()
    val chapters = chaptersForPage(state.current?.pageUrl, pageChapters)
    val context = LocalContext.current
    val activity = context.asActivity()

    var showQualitySheet by remember { mutableStateOf(false) }
    var showSpeedSheet by remember { mutableStateOf(false) }
    var showCaptionSheet by remember { mutableStateOf(false) }
    var showSleepTimerSheet by remember { mutableStateOf(false) }
    var showAudioSheet by remember { mutableStateOf(false) }
    var showCaptionList by remember { mutableStateOf(false) }
    var showAudioList by remember { mutableStateOf(false) }
    // Centre of the button that opened the current card, so the card can point at it.
    var cardAnchorX by remember { mutableFloatStateOf(Float.NaN) }
    var showChaptersSheet by remember { mutableStateOf(false) }
    var showMenuSheet by remember { mutableStateOf(false) }
    var seekThumbs by remember { mutableStateOf<SeekThumbnails?>(null) }

    LaunchedEffect(state.current?.pageUrl) {
        seekThumbs = state.current?.let { fetchSeekThumbnails(it) }
    }

    // Exiting fullscreen (button, or back — handled one level up in DetailScreen, which owns the
    // state) always tears down and rebuilds this composable at a different call site, so onDispose
    // here is what guarantees the bars come back on every exit path, not just this one.
    DisposableEffect(fullscreen) {
        activity?.let { setFullscreen(it, fullscreen) }
        onDispose {
            activity?.let {
                setFullscreen(it, false)
                // The brightness gesture only exists in fullscreen, so its level ends with it.
                clearWindowBrightness(it)
            }
        }
    }
    // Portrait video must stay portrait fullscreen, not get force-landscaped into a letterbox —
    // narrows the sensor-default lock above once the decoder reports real dimensions.
    LaunchedEffect(fullscreen, state.videoWidth, state.videoHeight) {
        activity?.let { applyAspectOrientation(it, fullscreen, state.videoWidth, state.videoHeight) }
    }
    // This OEM re-shows the hidden bars on its own after two events: the in-process rotation
    // that follows fullscreen entry, and returning to the app (background/screen-off). Re-assert
    // the hide at exactly those moments — bounded and fullscreen-scoped, NOT the per-controls
    // bars-follow-chrome churn from DECISIONS "Tried / rejected" (that wedged inset delivery;
    // PipePipe re-asserts the same way, made safe there and here by layout never depending on
    // bar visibility while fullscreen).
    val orientation = LocalConfiguration.current.orientation
    // Only a landscape fullscreen is wide enough for every button; a portrait video's fullscreen
    // stays portrait and keeps the compact row plus the ⋮ menu.
    val allButtonsOnRow = fullscreen && orientation == Configuration.ORIENTATION_LANDSCAPE
    LaunchedEffect(fullscreen, orientation) {
        if (fullscreen) activity?.let { setSystemBarsVisible(it, false) }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (fullscreen) activity?.let { setSystemBarsVisible(it, false) }
    }
    DisposableEffect(state.isPlaying) {
        activity?.let { setKeepScreenOn(it, state.isPlaying) }
        onDispose { activity?.let { setKeepScreenOn(it, false) } }
    }

    val accumulator = remember { FastSeekAccumulator(stepSeconds = 10) }
    var fastSeekTotal by remember { mutableStateOf<Int?>(null) }
    var fastSeekToken by remember { mutableStateOf(0) }
    var seekBurstBaseMs by remember { mutableStateOf(0L) }
    var brightnessPercent by remember { mutableStateOf(activity?.let(::currentBrightnessPercent) ?: 50) }
    var volumePercent by remember { mutableStateOf(currentStreamVolumePercent(context)) }
    // Float accumulators, not the displayed Ints directly: playerGestures reports a percent delta
    // per pointer-move frame, and most frames move well under 1% -- rounding each one to Int before
    // adding it back would silently drop small drags instead of letting them add up.
    var brightnessAccum by remember { mutableStateOf(brightnessPercent.toFloat()) }
    var volumeAccum by remember { mutableStateOf(volumePercent.toFloat()) }
    var showBrightnessHud by remember { mutableStateOf(false) }
    var showVolumeHud by remember { mutableStateOf(false) }
    var seekPreviewMs by remember { mutableStateOf<Long?>(null) }
    var controlsVisible by remember { mutableStateOf(true) }
    var controlsToken by remember { mutableStateOf(0) }
    fun interact() { controlsVisible = true; controlsToken++ }
    // Fullscreen lock: only the brightness and volume drags still work; a tap shows just the
    // lock button, and Back shows it too instead of leaving fullscreen.
    var screenLocked by remember { mutableStateOf(false) }
    BackHandler(enabled = screenLocked) { interact() }

    // Entering fullscreen drops the chrome immediately -- controlsVisible defaults true, and
    // without this the bars-follow-chrome effect below would re-show system bars right after
    // the entry hide (forever, when paused: the 3s auto-hide only runs while playing).
    LaunchedEffect(fullscreen) {
        if (fullscreen) controlsVisible = false
        screenLocked = false
    }
    // DELIBERATELY no bars-follow-chrome: the hide/show churn wedges this OEM's inset delivery
    // (the "page shifted right" bug) and even the latched-restore trick didn't hold on device.
    // The only bar calls are setFullscreen's entry/exit pair plus the bounded re-hides above
    // (rotation, resume — both fullscreen-scoped); the status bar stays reachable via the system
    // edge swipe. Do not re-add bars-follow-chrome without a device-verified fix for the wedge.

    LaunchedEffect(fastSeekToken) {
        if (fastSeekTotal == null) return@LaunchedEffect
        delay(800)
        if (!accumulator.isActive()) { fastSeekTotal = null; accumulator.reset() }
    }
    LaunchedEffect(showBrightnessHud, brightnessPercent) {
        if (!showBrightnessHud) return@LaunchedEffect
        delay(800); showBrightnessHud = false
    }
    LaunchedEffect(showVolumeHud, volumePercent) {
        if (!showVolumeHud) return@LaunchedEffect
        delay(800); showVolumeHud = false
    }
    // scrubbing is a key, not just a guard: lifting the finger restarts the countdown from zero
    // instead of resuming a timer that expired mid-drag and would yank the chrome away -- a hide
    // during a seekbar drag unmounts the bar and releases the drag under the user's finger.
    var scrubbing by remember { mutableStateOf(false) }
    // The end of the video brings the controls up so Replay is one tap, not two.
    LaunchedEffect(state.ended) {
        if (state.ended) interact()
    }
    LaunchedEffect(controlsToken, state.isPlaying, scrubbing) {
        if (!state.isPlaying || scrubbing) return@LaunchedEffect
        delay(3000); controlsVisible = false
    }

    val extras = MaterialTheme.fyiExtras
    Box(modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim)) {
        val ref = state.current
        val error = state.error
        when {
            ref == null && pageRef != null -> {
                pageRef.thumbnailUrl?.let {
                    AsyncImage(
                        model = it,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                IconButton(
                    onClick = { PlaybackSession.play(listOf(pageRef), 0) },
                    modifier = Modifier.align(Alignment.Center).size(Sizes.transportButton),
                ) {
                    Icon(
                        Icons.Filled.PlayArrow,
                        contentDescription = stringResource(R.string.action_play),
                        tint = extras.onVideo,
                        modifier = Modifier.size(Sizes.transportGlyph),
                    )
                }
            }
            ref == null -> Text(
                stringResource(R.string.player_nothing_playing),
                color = extras.onVideo,
                modifier = Modifier.align(Alignment.Center),
            )
            error != null -> Column(
                modifier = Modifier.align(Alignment.Center).padding(Spacing.s32),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(friendlyMessage(error), color = extras.onVideo)
                // An AccessChallenge is an honest wall: Sign in only where signing in can lift it,
                // Retry only where waiting can (rate limit, unknown). Geo and paid walls get neither.
                val wall = (error as? ExtractionError.AccessChallenge)?.reason
                if (wall == null || wall.retryHelps()) {
                    Spacer(Modifier.height(Spacing.s16))
                    // The reported "stuck play button": an error used to render dead-end text with
                    // no way forward short of leaving the screen. retryCurrent() re-resolves the
                    // same item from where it left off -- not a bypass of whatever stopped it.
                    OutlinedButton(
                        onClick = { PlaybackSession.retryCurrent() },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = extras.onVideo),
                        border = BorderStroke(1.dp, extras.onVideoDim),
                    ) { Text(stringResource(R.string.action_retry)) }
                } else if (wall.signInHelps()) {
                    Spacer(Modifier.height(Spacing.s16))
                    WallSignInButton(onSignedIn = { PlaybackSession.retryCurrent() })
                }
            }
            else -> {
                SharedVideoSurface(
                    player = PlaybackSession.exoPlayer,
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT,
                    captionSize = captionSize,
                    modifier = Modifier
                        .fillMaxSize()
                        .playerGestures(
                            fullscreen = fullscreen,
                            gestureBrightness = gestureBrightness,
                            gestureVolume = gestureVolume,
                            accumulator = accumulator,
                            onBrightnessDrag = { deltaPercent ->
                                brightnessAccum = (brightnessAccum + deltaPercent).coerceIn(0f, 100f)
                                brightnessPercent = brightnessAccum.toInt()
                                showBrightnessHud = true
                                activity?.let { setWindowBrightness(it, brightnessPercent) }
                            },
                            onVolumeDrag = { deltaPercent ->
                                volumeAccum = (volumeAccum + deltaPercent).coerceIn(0f, 100f)
                                volumePercent = volumeAccum.toInt()
                                showVolumeHud = true
                                setStreamVolumePercent(context, volumePercent)
                            },
                            // .value, not collectAsState: these fire from a gesture callback, not
                            // composition, so a plain read gets the freshest position without
                            // subscribing this whole screen to the 500ms tick (CLAUDE.md perf task).
                            onSeekDrag = { deltaPx ->
                                if (screenLocked) return@playerGestures
                                val deltaMs = (deltaPx * 200).toLong()
                                val progressNow = PlaybackSession.progress.value
                                val base = seekPreviewMs ?: progressNow.positionMs
                                seekPreviewMs = (base + deltaMs).coerceIn(0L, progressNow.durationMs.coerceAtLeast(1L))
                            },
                            onSeekDragEnd = {
                                seekPreviewMs?.let { PlaybackSession.seekTo(it) }
                                seekPreviewMs = null
                            },
                            onDoubleTapSeek = { total, isBurstStart ->
                                if (screenLocked) return@playerGestures
                                val progressNow = PlaybackSession.progress.value
                                if (isBurstStart) seekBurstBaseMs = progressNow.positionMs
                                fastSeekTotal = total
                                fastSeekToken++
                                val target = (seekBurstBaseMs + total * 1000L).coerceIn(0L, progressNow.durationMs.coerceAtLeast(1L))
                                PlaybackSession.seekTo(target)
                            },
                            onSingleTap = { if (controlsVisible) controlsVisible = false else interact() },
                        ),
                )

                if (state.isBuffering) {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center), color = extras.onVideo)
                }
                if (showBrightnessHud) {
                    GestureHud(brightnessPercent, isBrightness = true, modifier = Modifier.align(Alignment.CenterStart).padding(Spacing.s24))
                }
                if (showVolumeHud) {
                    GestureHud(volumePercent, isBrightness = false, modifier = Modifier.align(Alignment.CenterEnd).padding(Spacing.s24))
                }
                seekPreviewMs?.let {
                    SeekPreviewHud(
                        formatPosition(it, PlaybackSession.progress.value.durationMs),
                        modifier = Modifier.align(Alignment.TopCenter).padding(top = Spacing.s48),
                    )
                }
                fastSeekTotal?.let { total ->
                    val side = if (total >= 0) Alignment.CenterEnd else Alignment.CenterStart
                    FastSeekOverlay(total, modifier = Modifier.align(side).padding(Spacing.s24))
                }

                if (fullscreen && controlsVisible && !scrubbing) {
                    // Above the seek bar and the chapter title, so it stays put when the lock hides them.
                    ScreenLockButton(
                        locked = screenLocked,
                        onToggle = { screenLocked = !screenLocked; interact() },
                        modifier = Modifier.align(Alignment.BottomStart).padding(start = Spacing.s16, bottom = Spacing.s64 + Spacing.s48),
                    )
                }
                if (controlsVisible && !scrubbing && !screenLocked) {
                    // Prev / play / next, centred as one row. Prev only when there IS a previous
                    // item, next only when there is a next one -- independently, PipePipe's rule
                    // (index != 0 / index+1 != size), not "queue has more than one".
                    // A one-item queue has no neighbours, so the watch trail takes over its buttons.
                    val trailActive = watchTrailEnabled && state.queueSize <= 1
                    Row(
                        modifier = Modifier.align(Alignment.Center),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.s24),
                    ) {
                        if (trailActive) {
                            if (onTrailPrevious != null) {
                                TransportSkipButton(forward = false) { onTrailPrevious(); interact() }
                            }
                        } else if (state.index > 0) {
                            TransportSkipButton(forward = false) { PlaybackSession.skipPrevious(); interact() }
                        }
                        CenterPlayButton(onClick = { PlaybackSession.togglePlayPause(); interact() }, playing = state.isPlaying, ended = state.ended)
                        if (trailActive) {
                            if (onTrailNext != null) {
                                TransportSkipButton(forward = true) { onTrailNext(); interact() }
                            }
                        } else if (state.index + 1 < state.queueSize) {
                            TransportSkipButton(forward = true) { PlaybackSession.skipNext(); interact() }
                        }
                    }
                    // Top-right ⋮, hidden with the rest of the controls. A landscape fullscreen has
                    // every button on the bottom row, so it needs no menu.
                    if (!allButtonsOnRow) {
                        PlayerTopActions(onOpenMenu = { interact(); showMenuSheet = true }, onAnchor = { cardAnchorX = it }, modifier = Modifier.align(Alignment.TopEnd))
                    }
                    // Fullscreen hides the Detail page, so the video title and channel go here.
                    state.current?.takeIf { fullscreen }?.let { video ->
                        Column(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .fillMaxWidth()
                                .background(Brush.verticalGradient(listOf(extras.videoScrimLight, Color.Transparent)))
                                .padding(start = Spacing.s24, top = Spacing.s8, end = Spacing.s64 * 3, bottom = Spacing.s16),
                        ) {
                            Text(video.title, style = MaterialTheme.typography.titleMedium, color = extras.onVideo, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            video.uploader?.let {
                                Text(it, style = MaterialTheme.typography.bodySmall, color = extras.onVideoDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    // Top-left close / minimize, portrait only (PipePipe hides its X in
                    // fullscreen too). Fullscreen has the exit-fullscreen button instead.
                    if (!fullscreen && (onClose != null || onMinimize != null)) {
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .fillMaxWidth()
                                .background(Brush.verticalGradient(listOf(extras.videoScrimLight, Color.Transparent)))
                                .padding(4.dp),
                        ) {
                            if (onClose != null) {
                                IconButton(onClick = onClose, modifier = Modifier.size(Sizes.touchTarget)) {
                                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.action_close), tint = extras.onVideo)
                                }
                            }
                            if (onMinimize != null) {
                                IconButton(onClick = onMinimize, modifier = Modifier.size(Sizes.touchTarget)) {
                                    Icon(Icons.Filled.KeyboardArrowDown, contentDescription = stringResource(R.string.player_minimize), tint = extras.onVideo)
                                }
                            }
                        }
                    }
                }
                // Always mounted: collapsed it is the thin idle line whose dot starts a drag
                // (and brings the controls up), expanded it is the full bottom chrome.
                val controls = PlayerControls(
                    chapters = chapters,
                    onOpenChapters = { interact(); showChaptersSheet = true },
                    captionsAvailable = state.availableCaptions.isNotEmpty(),
                    captionsSelected = state.selectedCaptionLanguage != null,
                    onOpenCaptions = { interact(); showCaptionSheet = true },
                    audioTracks = state.availableAudioTracks,
                    onOpenAudioTracks = { interact(); showAudioSheet = true },
                    qualityText = qualityLabel(
                        selectedHeight = state.selectedHeight,
                        isAuto = state.qualityIsAuto,
                        autoText = stringResource(R.string.player_quality_auto),
                    ),
                    qualitySource = state.source,
                    onOpenQuality = { interact(); showQualitySheet = true },
                    speedLabel = formatSpeed(state.speed),
                    speedChanged = state.speed != 1f,
                    onOpenSpeed = { interact(); showSpeedSheet = true },
                    onOpenSleepTimer = { interact(); showSleepTimerSheet = true },
                    looping = state.repeatMode == RepeatMode.ONE,
                    onToggleLoop = { interact(); PlaybackSession.toggleLoop() },
                    autoplayNext = autoplayNext,
                    onToggleAutoplayNext = { interact(); onToggleAutoplayNext() },
                    fullscreen = fullscreen,
                    onToggleFullscreen = { interact(); onToggleFullscreen() },
                    onAnchor = { cardAnchorX = it },
                )
                ControlBar(
                    seekThumbs = seekThumbs,
                    fullscreen = fullscreen,
                    expanded = controlsVisible && !screenLocked,
                    chapters = chapters,
                    onScrubbingChange = { scrubbing = it; if (it) interact() },
                    modifier = Modifier.align(Alignment.BottomStart),
                ) {
                    if (allButtonsOnRow) FullControlButtons(controls) else CompactControlButtons(controls)
                }
                if (showMenuSheet) {
                    PlayerMenuSheet(controls, onDismiss = { showMenuSheet = false })
                }

                val sponsorOffer by PlaybackSession.sponsorOffer.collectAsState()
                if (!screenLocked) sponsorOffer?.let { offer ->
                    // Above the bottom chrome (control row + seekbar), clear of the fullscreen side inset.
                    SponsorSkipButton(
                        offer,
                        modifier = Modifier.align(Alignment.BottomEnd).padding(end = Spacing.s24, bottom = Spacing.s64 + Spacing.s16),
                    )
                }

                // Between the play button and the control row, at the same height whether the controls are up or
                // not: they hide 3 s into a video, and a button that dropped then moved from under
                // the finger.
                if (!screenLocked) ResumeButton(
                    fullscreen = fullscreen,
                    modifier = Modifier.align(Alignment.BottomStart).padding(bottom = Spacing.s56),
                )

                val cardPlacement = if (fullscreen) CardPlacement.ABOVE_CONTROLS else CardPlacement.BELOW_VIDEO
                if (showQualitySheet) {
                    QualityCard(
                        placement = cardPlacement,
                        anchorX = cardAnchorX,
                        heights = state.availableHeights,
                        playingHeight = state.selectedHeight,
                        isAuto = state.qualityIsAuto,
                        source = state.source,
                        onSelect = { PlaybackSession.selectQuality(it); showQualitySheet = false },
                        onSource = { PlaybackSession.switchSource(it); showQualitySheet = false },
                        onDismiss = { showQualitySheet = false },
                    )
                }
                if (showSpeedSheet) {
                    SpeedCard(
                        placement = cardPlacement,
                        anchorX = cardAnchorX,
                        current = state.speed,
                        onChange = PlaybackSession::setSpeed,
                        onDismiss = { showSpeedSheet = false },
                    )
                }
                if (showSleepTimerSheet) {
                    SleepTimerSheet(onDismiss = { showSleepTimerSheet = false })
                }
                if (showCaptionSheet) {
                    CaptionCard(
                        placement = cardPlacement,
                        anchorX = cardAnchorX,
                        tracks = state.availableCaptions,
                        selectedLanguage = state.selectedCaptionLanguage,
                        onSelect = PlaybackSession::selectCaption,
                        captionSize = captionSize,
                        onCaptionSizeSelect = onCaptionSizeSelect,
                        onShowAll = { showCaptionSheet = false; showCaptionList = true },
                        onDismiss = { showCaptionSheet = false },
                    )
                }
                if (showCaptionList) {
                    CaptionLanguagePanel(
                        placement = cardPlacement,
                        tracks = state.availableCaptions,
                        selectedLanguage = state.selectedCaptionLanguage,
                        onSelect = { PlaybackSession.selectCaption(it); showCaptionList = false },
                        captionSize = captionSize,
                        onCaptionSizeSelect = onCaptionSizeSelect,
                        onDismiss = { showCaptionList = false },
                    )
                }
                if (showAudioSheet) {
                    AudioTrackCard(
                        placement = cardPlacement,
                        anchorX = cardAnchorX,
                        tracks = state.availableAudioTracks,
                        selectedTrackId = state.selectedAudioTrackId,
                        onSelect = { PlaybackSession.selectAudioTrack(it); showAudioSheet = false },
                        onShowAll = { showAudioSheet = false; showAudioList = true },
                        onDismiss = { showAudioSheet = false },
                    )
                }
                if (showAudioList) {
                    AudioLanguagePanel(
                        placement = cardPlacement,
                        tracks = state.availableAudioTracks,
                        selectedTrackId = state.selectedAudioTrackId,
                        onSelect = { PlaybackSession.selectAudioTrack(it); showAudioList = false },
                        onDismiss = { showAudioList = false },
                    )
                }
                if (showChaptersSheet) {
                    ChaptersSheet(
                        chapters = chapters,
                        onSelect = {
                            PlaybackSession.seekTo(it.startSeconds * 1000L)
                            showChaptersSheet = false
                        },
                        onDismiss = { showChaptersSheet = false },
                    )
                }
            }
        }
    }
}

/** Prev/next glyph button for the centre transport row. Smaller than the 64dp play button, which
 *  stays the row's focus. Callers show it only when there is somewhere to go. */
@Composable
private fun TransportSkipButton(forward: Boolean, onClick: () -> Unit) {
    val extras = MaterialTheme.fyiExtras
    // Same scrim circle as CenterPlayButton, so a bright frame cannot wash out the glyph.
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(Sizes.touchTarget)
            .clip(CircleShape)
            .background(extras.videoScrimLight),
    ) {
        SkipGlyph(forward = forward, tint = extras.onVideo, size = Sizes.iconLarge)
    }
}
