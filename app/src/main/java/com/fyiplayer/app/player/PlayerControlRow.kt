package com.fyiplayer.app.player

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.fyiplayer.app.R
import com.fyiplayer.app.core.Chapter
import com.fyiplayer.app.ui.theme.ControlShape
import com.fyiplayer.app.ui.theme.NumeralStyle
import com.fyiplayer.app.ui.theme.Sizes
import com.fyiplayer.app.ui.theme.Spacing
import com.fyiplayer.app.ui.theme.fyiExtras

/**
 * Everything the player's settings buttons show and do, in one place, so the bottom row (either
 * set) and the portrait ⋮ menu (PlayerMenuSheet) read the same values.
 */
internal class PlayerControls(
    val chapters: List<Chapter>,
    val onOpenChapters: () -> Unit,
    val captionsAvailable: Boolean,
    val captionsSelected: Boolean,
    val onOpenCaptions: () -> Unit,
    val audioTracks: List<AudioTrackOption>,
    val onOpenAudioTracks: () -> Unit,
    val qualityText: String,
    val qualitySource: PlaybackSource?,
    val onOpenQuality: () -> Unit,
    val speed: Float,
    val speedLabel: String,
    val onSetSpeed: (Float) -> Unit,
    val onOpenSpeed: () -> Unit,
    val onOpenSleepTimer: () -> Unit,
    val looping: Boolean,
    val onToggleLoop: () -> Unit,
    val autoplayNext: Boolean,
    val onToggleAutoplayNext: () -> Unit,
    val fullscreen: Boolean,
    val onToggleFullscreen: () -> Unit,
    /** Gets the tapped button's centre (window x, px) before its action runs, so a card can point at it. */
    val onAnchor: (Float) -> Unit,
)

/** Portrait (and a portrait fullscreen): Captions and Dub when the video has them, then
 *  Fullscreen. The rest live in the ⋮ menu. */
@Composable
internal fun CompactControlButtons(controls: PlayerControls) {
    CaptionsButton(controls)
    DubButton(controls)
    FullscreenButton(controls)
}

/** Landscape fullscreen has the width for every button, so nothing hides behind a menu. */
@Composable
internal fun FullControlButtons(controls: PlayerControls) {
    val extras = MaterialTheme.fyiExtras
    if (controls.chapters.isNotEmpty()) {
        ControlIcon(onAnchor = controls.onAnchor, description = stringResource(R.string.player_chapters), onClick = controls.onOpenChapters) {
            Icon(Icons.AutoMirrored.Filled.List, contentDescription = null, tint = extras.onVideo)
        }
    }
    CaptionsButton(controls)
    DubButton(controls)
    ControlIcon(onAnchor = controls.onAnchor, description = stringResource(R.string.player_sleep_timer), onClick = controls.onOpenSleepTimer) {
        SleepTimerGlyph(tint = extras.onVideo, size = Sizes.controlGlyph)
    }
    ControlIcon(onAnchor = controls.onAnchor, description = stringResource(R.string.player_menu_speed), onClick = controls.onOpenSpeed) {
        // An outline marks any non-default speed. A filled pill was the brightest thing
        // on the bar (reported: "too white").
        if (controls.speed != 1f) {
            // The gap keeps this outline from touching the quality badge's outline.
            Box(Modifier.padding(horizontal = 4.dp)) { QualityBadge(controls.speedLabel) }
        } else {
            Text(
                controls.speedLabel,
                color = extras.onVideo,
                style = MaterialTheme.typography.labelMedium.merge(NumeralStyle),
                maxLines = 1,
            )
        }
    }
    ControlIcon(onAnchor = controls.onAnchor, description = stringResource(R.string.player_menu_quality), onClick = controls.onOpenQuality) {
        QualityBadge(controls.qualityText, controls.qualitySource)
    }
    AutoplaySwitch(checked = controls.autoplayNext, onToggle = controls.onToggleAutoplayNext)
    ControlIcon(
        onAnchor = controls.onAnchor,
        description = stringResource(if (controls.looping) R.string.player_loop_stop else R.string.player_loop),
        onClick = controls.onToggleLoop,
    ) {
        // Outlined while on, the same mark the Speed button uses for a non-default value:
        // a colour change alone vanished, since every glyph on the bar is already white.
        val loopMark = if (controls.looping) {
            Modifier.border(Sizes.badgeBorder, extras.onVideo, ControlShape).padding(4.dp)
        } else {
            Modifier
        }
        Box(loopMark) { RepeatGlyph(tint = extras.onVideo, size = Sizes.controlGlyph) }
    }
    FullscreenButton(controls)
}

/** Filled while a subtitle language is selected, so the state reads without a sheet. */
@Composable
private fun CaptionsButton(controls: PlayerControls) {
    if (!controls.captionsAvailable) return
    ControlIcon(onAnchor = controls.onAnchor, description = stringResource(R.string.player_menu_captions), onClick = controls.onOpenCaptions) {
        // One size up: the CC box fills only three quarters of its square.
        CaptionsGlyph(tint = MaterialTheme.fyiExtras.onVideo, size = Sizes.icon, filled = controls.captionsSelected)
    }
}

/** Only when there is more than one audio language to switch between. */
@Composable
private fun DubButton(controls: PlayerControls) {
    if (controls.audioTracks.size <= 1) return
    ControlIcon(onAnchor = controls.onAnchor, description = stringResource(R.string.player_audio_language), onClick = controls.onOpenAudioTracks) {
        GlobeGlyph(tint = MaterialTheme.fyiExtras.onVideo, size = Sizes.controlGlyph)
    }
}

@Composable
private fun FullscreenButton(controls: PlayerControls) {
    ControlIcon(
        onAnchor = controls.onAnchor,
        description = stringResource(
            if (controls.fullscreen) R.string.player_fullscreen_exit else R.string.player_fullscreen_enter,
        ),
        onClick = controls.onToggleFullscreen,
    ) {
        FullscreenGlyph(fullscreen = controls.fullscreen, tint = MaterialTheme.fyiExtras.onVideo, size = Sizes.controlGlyph)
    }
}

/** A control for the bottom row, 40dp minimum and wider only when its content needs it (the
 *  quality badge). Plain clickable box, not [IconButton]: IconButton enforces a 48dp minimum
 *  interactive size, and five of them would overflow a 360dp row. */
@Composable
private fun ControlIcon(
    description: String,
    onClick: () -> Unit,
    onAnchor: (Float) -> Unit,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    var centreX by remember { mutableFloatStateOf(Float.NaN) }
    Box(
        modifier = Modifier
            .defaultMinSize(minWidth = Spacing.s40, minHeight = Spacing.s40)
            .onGloballyPositioned { centreX = it.boundsInWindow().center.x }
            .clickable(enabled = enabled, role = Role.Button) { onAnchor(centreX); onClick() }
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

