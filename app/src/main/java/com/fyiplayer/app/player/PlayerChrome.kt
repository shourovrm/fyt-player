package com.fyiplayer.app.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.zIndex
import kotlin.math.roundToInt
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.fyiplayer.app.R
import com.fyiplayer.app.core.Chapter
import com.fyiplayer.app.core.SeekThumbnails
import com.fyiplayer.app.ui.theme.ControlShape
import com.fyiplayer.app.ui.theme.NumeralStyle
import com.fyiplayer.app.ui.theme.Sizes
import com.fyiplayer.app.ui.theme.Spacing
import com.fyiplayer.app.ui.theme.fyiExtras

/**
 * All the bottom chrome there is. Two states, one composable, so a drag can begin on the idle
 * bar without a tap first:
 *  - collapsed (controls hidden, portrait only): a thin progress line on the video's bottom edge
 *    with a dot -- the shorts bar's shape. Touching it reports scrubbing, which the caller
 *    turns into "show the controls" as the same gesture.
 *  - expanded: a bottom gradient, then in portrait the 48dp control row ABOVE the bar (time left;
 *    icon buttons right) and the bar on the video's edge, full width (YouTube); in fullscreen the
 *    bar 24dp in from the screen sides with the row BELOW it (PipePipe -- the thumb otherwise sits
 *    under the rounded screen corner).
 * The row is the time label, then targets of at least 40dp: Sleep timer, Speed, Quality, Loop,
 * Fullscreen. Captions moved to the top-right corner (PlayerTopActions). The budget below predates
 * the Sleep timer's 40dp; check font scale 1.3 with an hour-long video after changing the row. Speed and Quality both draw their
 * current value as text: Quality is an outlined badge with the playing height or "Auto", and
 * it is the only target wider than 40dp. Budget at the default font scale: the three 40dp targets
 * are 120dp, the badge is about 45dp for a four-digit height, and the label is about 105dp (an
 * hour-long "1:02:03 / 1:41:12"). That is about 270dp of the 340dp between the 10dp side paddings
 * on a 360dp-wide row, leaving about 70dp. The badge is estimated, not measured. Fullscreen
 * drops that 10dp gutter (the 24dp inset is already there): a portrait video keeps a portrait
 * fullscreen, and at 360dp the 10dp gutter on top of the inset left only 292dp for the same row. The bar stays
 * on its own full-width line so the thumb never shifts sideways when a drag on the idle line
 * expands the chrome.
 * The thumb is bigger under the finger; the 40dp-tall touch target never changes.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ControlBar(
    seekThumbs: SeekThumbnails?,
    fullscreen: Boolean,
    expanded: Boolean,
    onToggleFullscreen: () -> Unit,
    onOpenQuality: () -> Unit,
    qualityButtonText: String,
    qualitySource: PlaybackSource?,
    speedLabel: String,
    speedChanged: Boolean,
    onOpenSpeed: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    looping: Boolean,
    onToggleLoop: () -> Unit,
    autoplayNext: Boolean,
    onToggleAutoplayNext: () -> Unit,
    chapters: List<Chapter>,
    onScrubbingChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    // Collected HERE, not by the caller (PlayerScreen) -- this is the one 500ms-ticking read in
    // the whole player screen; keeping it local to the seek bar means the tick recomposes just
    // this Column, not the entire player chrome tree (CLAUDE.md perf task).
    val progress by PlaybackSession.progress.collectAsState()
    val sponsorMarkers by PlaybackSession.sponsorMarkers.collectAsState()
    val resumeOffer by PlaybackSession.resumeOffer.collectAsState()
    var sliderWidthPx by remember { mutableStateOf(0) }
    // The whole seek row, not the inset slider: the scrub label may reach into the side insets
    // but must stay inside the row's edges.
    var containerWidthPx by remember { mutableStateOf(0) }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubValueMs by remember { mutableStateOf(0L) }
    val shownMs = if (isScrubbing) scrubValueMs else progress.positionMs
    val durationMs = progress.durationMs.coerceAtLeast(1L)
    val fraction = (shownMs.toFloat() / durationMs).coerceIn(0f, 1f)
    val sideInset = seekSideInset(fullscreen)
    val extras = MaterialTheme.fyiExtras
    // White, not the accent: the accent is the ink colour, which vanishes over dark video.
    val playedColor = extras.onVideo
    val currentChapterTitle: String = chapterAt(chapters, shownMs)?.title ?: ""
    // Fullscreen already sits 24dp in for the rounded corners. The 10dp portrait gutter on top of
    // that is what runs a 360dp fullscreen row out of room, so fullscreen drops it.
    val rowGutter = if (fullscreen) 0.dp else 10.dp

    val slider: @Composable () -> Unit = {
        // Height pinned to the slider's own 40dp -- NOT left to wrap its children. The preview
        // is a sibling shown only while scrubbing; an unbounded Box would size itself to that
        // preview's natural height the instant a drag starts, shoving the slider up the screen
        // mid-drag so the thumb jumped out from under the finger (reported: several times).
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(Spacing.s40)
                // Gesture navigation otherwise takes a drag that starts at the screen edge as Back.
                .systemGestureExclusion()
                .onGloballyPositioned { containerWidthPx = it.size.width },
        ) {
            Slider(
                value = shownMs.toFloat(),
                valueRange = 0f..durationMs.toFloat(),
                onValueChange = { value ->
                    // The caller must know too: PlayerScreen's 3s auto-hide otherwise unmounts
                    // this whole bar mid-drag and the disposal releases the drag (reported:
                    // "released after around 4 sec"); in the collapsed state it is also what
                    // brings the rest of the controls up.
                    if (!isScrubbing) onScrubbingChange(true)
                    isScrubbing = true
                    scrubValueMs = value.toLong()
                },
                onValueChangeFinished = {
                    PlaybackSession.seekTo(scrubValueMs)
                    isScrubbing = false
                    onScrubbingChange(false)
                },
                // Custom track/thumb slots (material3 1.4's Slider supports both) draw the thin
                // line the chrome calls for -- SliderDefaults' own Track/Thumb have no parameter
                // for a track this thin. Drag hit-testing is Slider's own layout bounds, not the
                // thumb's, so the 40dp modifier height is the real grab area.
                track = {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(if (expanded) Sizes.progressThin else Sizes.progressTrack)
                            .clip(RoundedCornerShape(2.dp))
                            .background(extras.onVideo.copy(alpha = 0.3f)),
                    ) {
                        Box(
                            Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(fraction)
                                .background(playedColor),
                        )
                        // Over the fill, so a segment stays visible on the part already played.
                        SponsorMarkers(sponsorMarkers, durationMs, Modifier.matchParentSize())
                        ChapterMarkers(chapters, durationMs, Modifier.matchParentSize())
                    }
                },
                thumb = {
                    // The 24dp box is the grab target; the dot inside is all that's drawn --
                    // 10dp on the idle line, 16dp with controls up (an always-visible thumb was
                    // the easiest to grab of the three apps compared), 24dp under the finger.
                    val dotSize = when {
                        isScrubbing -> Spacing.s24
                        expanded -> Sizes.iconSmall
                        else -> 10.dp
                    }
                    Box(Modifier.size(Spacing.s24), contentAlignment = Alignment.Center) {
                        Box(
                            Modifier
                                .size(dotSize)
                                .clip(CircleShape)
                                .background(playedColor),
                        )
                    }
                },
                modifier = Modifier
                    .height(Spacing.s40)
                    .padding(horizontal = sideInset)
                    .onGloballyPositioned { sliderWidthPx = it.size.width },
            )
            resumeOffer?.let { offerMs ->
                ResumeDot(
                    fraction = (offerMs.toFloat() / durationMs).coerceIn(0f, 1f),
                    sideInset = sideInset,
                    modifier = Modifier.matchParentSize(),
                )
            }
            if (isScrubbing) {
                val density = LocalDensity.current
                val previewWidth = Sizes.seekPreviewWidth
                val previewWidthPx = with(density) { previewWidth.roundToPx() }
                val gapPx = with(density) { Spacing.s8.roundToPx() }
                val insetPx = with(density) { sideInset.roundToPx() }
                // Measured, not guessed: the card drops its thumbnail box when no image is
                // available yet (see SeekThumbnailPreview), so its real height varies -- a fixed
                // lift only fit one of the two cases. Seeded with a close estimate so the very
                // first scrub frame doesn't visibly pop once the real measurement lands.
                var previewHeightPx by remember {
                    mutableStateOf(with(density) { (Sizes.seekPreviewHeight + Spacing.s40).roundToPx() })
                }
                // Clamped to the slider's own width so the card never pokes past either edge
                // instead of centering blindly on the thumb.
                val xPx = (insetPx + fraction * sliderWidthPx - previewWidthPx / 2)
                    .toInt()
                    .coerceIn(insetPx, (insetPx + sliderWidthPx - previewWidthPx).coerceAtLeast(insetPx))
                val seekLabel = seekPreviewLabel(
                    positionMs = scrubValueMs,
                    durationMs = progress.durationMs,
                    chapter = chapterAt(chapters, scrubValueMs),
                )
                SeekThumbnailPreview(
                    image = seekThumbs?.imageFor(scrubValueMs / 1000.0),
                    timestampText = seekLabel.timeText,
                    trailingText = seekLabel.trailingText,
                    labelPlacement = SeekLabelPlacement(
                        cardLeftPx = xPx,
                        containerWidthPx = containerWidthPx,
                        marginPx = with(density) { Spacing.pageMargin.roundToPx() },
                    ),
                    width = previewWidth,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        // unbounded: the 40dp Box above would otherwise clamp the card to what's
                        // left after the timestamp -- the 79dp frame came out ~27dp tall, a 3x
                        // vertical squash (reported: "too wide").
                        .wrapContentHeight(align = Alignment.Top, unbounded = true)
                        .offset { IntOffset(xPx, -(previewHeightPx + gapPx)) }
                        .onGloballyPositioned { previewHeightPx = it.size.height },
                )
            }
        }
    }

    // Fullscreen idle shows nothing at all (YouTube); portrait idle keeps the thin line so
    // progress stays visible and a drag can start without a tap.
    if (!expanded && fullscreen) return

    val row: @Composable () -> Unit = {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (fullscreen) Sizes.touchTarget else Spacing.s40)
                .padding(horizontal = rowGutter + sideInset),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                formatPosition(progress.positionMs, progress.durationMs),
                color = extras.onVideo,
                style = MaterialTheme.typography.labelMedium.merge(NumeralStyle),
            )
            Box(modifier = Modifier.weight(1f))
            ControlIcon(description = stringResource(R.string.player_sleep_timer), onClick = onOpenSleepTimer) {
                SleepTimerGlyph(tint = extras.onVideo, size = Sizes.controlGlyph)
            }
            ControlIcon(description = stringResource(R.string.player_menu_speed), onClick = onOpenSpeed) {
                // An outline marks any non-default speed. A filled pill was the brightest thing
                // on the bar (reported: "too white").
                if (speedChanged) {
                    // The gap keeps this outline from touching the quality badge's outline.
                    Box(Modifier.padding(horizontal = 4.dp)) { QualityBadge(speedLabel) }
                } else {
                    Text(
                        speedLabel,
                        color = extras.onVideo,
                        style = MaterialTheme.typography.labelMedium.merge(NumeralStyle),
                        maxLines = 1,
                    )
                }
            }
            ControlIcon(description = stringResource(R.string.player_menu_quality), onClick = onOpenQuality) {
                QualityBadge(qualityButtonText, qualitySource)
            }
            AutoplaySwitch(checked = autoplayNext, onToggle = onToggleAutoplayNext)
            ControlIcon(
                description = stringResource(if (looping) R.string.player_loop_stop else R.string.player_loop),
                onClick = onToggleLoop,
            ) {
                // Outlined while on, the same mark the Speed button uses for a non-default value:
                // a colour change alone vanished, since every glyph on the bar is already white.
                val loopMark = if (looping) {
                    Modifier.border(Sizes.badgeBorder, extras.onVideo, ControlShape).padding(4.dp)
                } else {
                    Modifier
                }
                Box(loopMark) { RepeatGlyph(tint = extras.onVideo, size = Sizes.controlGlyph) }
            }
            ControlIcon(
                description = stringResource(
                    if (fullscreen) R.string.player_fullscreen_exit else R.string.player_fullscreen_enter,
                ),
                onClick = onToggleFullscreen,
            ) {
                FullscreenGlyph(fullscreen = fullscreen, tint = extras.onVideo, size = Sizes.controlGlyph)
            }
        }
    }

    // ONE call site for the slider in every state. A drag that starts on the collapsed line
    // expands the bar mid-gesture; if the slider were composed from a different branch for each
    // state it would be a new Slider instance and the old one's drag would never finish --
    // isScrubbing stuck true, preview frozen on screen (seen live). Only the modifiers and the
    // conditional row around it change.
    val chrome = if (expanded) {
        Modifier
            .fillMaxWidth()
            // Gradient, not a solid band: the bottom fifth of the video stays visible through it.
            .background(Brush.verticalGradient(listOf(Color.Transparent, extras.videoScrim)))
            .padding(top = Spacing.s24)
    } else {
        Modifier.fillMaxWidth()
    }
    Column(modifier = modifier.then(chrome)) {
        // Portrait: the chapter title and the row are pushed down into the slider box's touch-only
        // top area, so the row sits close above the line. The row's buttons reach 8dp into that
        // area; zIndex puts them above the slider there, or a tap on a button's lower edge would
        // seek instead. The slider keeps the 16dp just above the line and every gap between buttons.
        Column(Modifier.zIndex(1f).offset(y = if (fullscreen) 0.dp else Spacing.s24)) {
            // Above the row, not between row and line: the row then sits equally close to the line
            // with and without chapters. Shown for the whole of a chaptered video, empty before the
            // first chapter starts, so the bar does not jump when the first chapter begins.
            if (expanded && chapters.isNotEmpty()) {
                Text(
                    currentChapterTitle,
                    color = extras.onVideo,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = rowGutter + sideInset),
                )
            }
            if (expanded && !fullscreen) row()
        }
        // Portrait: pushed down so the line sits on the video's bottom edge; the touch box keeps
        // its full 40dp, the overflow is only the invisible lower half of the thumb. Same push idle
        // and expanded, so the bar never jumps when controls appear.
        Box(Modifier.fillMaxWidth().height(Spacing.s40).offset(y = if (fullscreen) 0.dp else Spacing.s16)) { slider() }
        if (expanded && fullscreen) Box(Modifier.padding(bottom = 6.dp)) { row() }
    }
}

/** A control for the bottom row, 40dp minimum and wider only when its content needs it (the
 *  quality badge). Plain clickable box, not [IconButton]: IconButton enforces a 48dp minimum
 *  interactive size, and five of them would overflow a 360dp row. */
@Composable
private fun ControlIcon(
    description: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .defaultMinSize(minWidth = Spacing.s40, minHeight = Spacing.s40)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

/** The centred 64dp play/pause control -- the only play affordance now that the bottom row is
 *  scrub-track-only. [playing] false draws the play triangle, true the pause bars; [ended] wins
 *  over both and draws Replay. */
@Composable
internal fun CenterPlayButton(onClick: () -> Unit, playing: Boolean, ended: Boolean = false, modifier: Modifier = Modifier) {
    val extras = MaterialTheme.fyiExtras
    val description = stringResource(
        when {
            ended -> R.string.player_replay
            playing -> R.string.player_pause
            else -> R.string.action_play
        },
    )
    IconButton(
        onClick = onClick,
        modifier = modifier
            .size(Sizes.transportButton)
            .clip(CircleShape)
            .background(extras.videoScrimLight)
            .semantics { contentDescription = description },
    ) {
        if (ended) {
            Icon(Icons.Filled.Refresh, contentDescription = null, tint = extras.onVideo, modifier = Modifier.size(Sizes.transportGlyph))
        } else if (playing) {
            PauseGlyph(tint = extras.onVideo, size = Sizes.iconLarge)
        } else {
            Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = extras.onVideo, modifier = Modifier.size(Sizes.transportGlyph))
        }
    }
}


/** [forceHours] widens m:ss to h:mm:ss even when this value's own hours digit is zero, so a
 *  position label stays the same width as its duration ("0:05:12 / 1:41:12") instead of the
 *  label reflowing as the clock crosses the hour mark. */
internal fun mmss(ms: Long, forceHours: Boolean = false): String {
    val totalSec = ms / 1000
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return if (h > 0 || forceHours) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

/**
 * Hint at the earlier position, drawn over the slider. Canvas takes no pointer input, so touches
 * fall through to the Slider; the tappable control is [ResumeButton].
 */
@Composable
private fun ResumeDot(fraction: Float, sideInset: Dp, modifier: Modifier = Modifier) {
    val color = MaterialTheme.fyiExtras.warning
    Canvas(modifier) {
        drawCircle(
            color = color,
            radius = Sizes.resumeDot.toPx() / 2,
            center = Offset(resumeDotCenterX(fraction, size.width, sideInset.toPx(), SLIDER_THUMB.toPx() / 2), size.height / 2),
        )
    }
}

private val SLIDER_THUMB = Spacing.s24

/** The seek row's inset from the player's side edges. */
private fun seekSideInset(fullscreen: Boolean): Dp = if (fullscreen) Spacing.s24 else 0.dp

/** X of the resume dot's centre on a seek row [rowWidthPx] wide. The slider keeps half a thumb
 *  clear at each end of its track, so the track is narrower than the row. */
internal fun resumeDotCenterX(fraction: Float, rowWidthPx: Float, sideInsetPx: Float, thumbHalfPx: Float): Float {
    val trackStart = sideInsetPx + thumbHalfPx
    return trackStart + fraction * (rowWidthPx - 2 * trackStart)
}

/** Left edge of a pill centred on [dotCenterX], moved sideways only as far as needed to stay
 *  [marginPx] inside the row: near either end the dot is no longer under the pill's middle. */
internal fun resumePillLeft(dotCenterX: Float, pillWidthPx: Int, rowWidthPx: Int, marginPx: Int): Int {
    val rightmost = (rowWidthPx - pillWidthPx - marginPx).coerceAtLeast(marginPx)
    return (dotCenterX - pillWidthPx / 2f).roundToInt().coerceIn(marginPx, rightmost)
}

/** "Resume" (spoken: "Resume from 12:34"), shown while [PlaybackSession.resumeOffer] is set, centred over the
 *  [ResumeDot] it belongs to. A real button, not a target on the seek bar: a tap on the bar would
 *  seek to wherever the finger landed. Takes the player's full width and places the pill in it. */
@Composable
internal fun ResumeButton(fullscreen: Boolean, modifier: Modifier = Modifier) {
    val offerMs = PlaybackSession.resumeOffer.collectAsState().value ?: return
    // Collected here, not by PlayerScreen, so the 500ms tick recomposes only this button.
    val durationMs = PlaybackSession.progress.collectAsState().value.durationMs
    val fraction = (offerMs.toFloat() / durationMs.coerceAtLeast(1L)).coerceIn(0f, 1f)
    val sideInset = seekSideInset(fullscreen)
    val extras = MaterialTheme.fyiExtras
    val description = stringResource(R.string.player_resume_from, positionClock(offerMs, durationMs))
    // A plain box, not a Material Button: that is 40dp tall at least, and the gap between the
    // play button and the control row in the portrait player is under 28dp.
    Box(
        modifier = modifier.layout { measurable, constraints ->
            val pill = measurable.measure(constraints.copy(minWidth = 0))
            val rowWidth = constraints.maxWidth
            val dotCenterX = resumeDotCenterX(fraction, rowWidth.toFloat(), sideInset.toPx(), SLIDER_THUMB.toPx() / 2)
            val margin = (sideInset + Spacing.s16).roundToPx()
            layout(rowWidth, pill.height) {
                pill.place(resumePillLeft(dotCenterX, pill.width, rowWidth, margin), 0)
            }
        }
            .clip(CircleShape)
            // The dot's colour, so the pill reads as belonging to it.
            .background(extras.warning)
            .clickable(role = Role.Button, onClick = PlaybackSession::acceptResumeOffer)
            .semantics { contentDescription = description }
            .padding(horizontal = Spacing.s16, vertical = 2.dp),
    ) {
        Text(stringResource(R.string.player_resume), color = extras.onWarning, style = MaterialTheme.typography.labelLarge)
    }
}

/** The playhead clock. Hours appear for every position once the VIDEO is an hour or longer, so the
 *  position and the total always share one format. */
internal fun positionClock(positionMs: Long, durationMs: Long): String =
    mmss(positionMs, forceHours = durationMs / 1000 >= 3600)

internal fun formatPosition(positionMs: Long, durationMs: Long): String =
    "${positionClock(positionMs, durationMs)} / ${mmss(durationMs)}"
