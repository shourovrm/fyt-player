package com.fyiplayer.app.player

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fyiplayer.app.R
import com.fyiplayer.app.ui.ChoiceTile
import com.fyiplayer.app.ui.TileGrid
import com.fyiplayer.app.ui.theme.ControlShape
import com.fyiplayer.app.ui.theme.NumeralStyle
import com.fyiplayer.app.ui.theme.Sizes
import com.fyiplayer.app.ui.theme.Spacing

// One row of common speeds; every other speed is behind More, in SpeedCard. Four and More is the
// most that fits a phone's width at font scale 1.3 without cutting "1.25x" short.
private val QUICK_SPEEDS = listOf(1f, 1.25f, 1.5f, 2f)

/**
 * The portrait ⋮ menu: the settings that left the bottom row. Loop, Autoplay and the common speeds
 * change in place, so the sheet stays open and shows the result; Sleep timer, More, Quality and
 * Chapters open their own sheet or card and close this one first.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlayerMenuSheet(controls: PlayerControls, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        MenuTiles(controls, onDismiss)
        QuickSpeeds(controls, onDismiss)
        MenuRow(
            label = stringResource(R.string.player_menu_quality),
            value = controls.qualityText,
            icon = { PathGlyph(QUALITY_PATH_DATA, LocalContentColor.current, Sizes.icon, Modifier) },
        ) { onDismiss(); controls.onOpenQuality() }
        if (controls.chapters.isNotEmpty()) {
            MenuRow(
                label = stringResource(R.string.player_chapters),
                value = null,
                icon = { Icon(Icons.AutoMirrored.Filled.List, contentDescription = null) },
            ) { onDismiss(); controls.onOpenChapters() }
        }
    }
}

@Composable
private fun MenuTiles(controls: PlayerControls, onDismiss: () -> Unit) {
    val timer = SleepTimer.running.collectAsState().value
    val pausesAtEndOfVideo by SleepTimer.pausesAtEndOfVideo.collectAsState()
    Row(Modifier.padding(horizontal = Spacing.s16), horizontalArrangement = Arrangement.spacedBy(Spacing.s8)) {
        MenuTile(
            label = stringResource(R.string.player_loop),
            state = onOffLabel(controls.looping),
            active = controls.looping,
            onClick = controls.onToggleLoop,
            modifier = Modifier.weight(1f),
        ) { RepeatGlyph(tint = LocalContentColor.current) }
        MenuTile(
            label = stringResource(R.string.player_autoplay),
            state = onOffLabel(controls.autoplayNext),
            active = controls.autoplayNext,
            onClick = controls.onToggleAutoplayNext,
            modifier = Modifier.weight(1f),
            // A looping video never ends, so Autoplay has nothing to do until Loop is off.
            enabled = !controls.looping,
        ) { Icon(painterResource(R.drawable.ic_playlist_play), contentDescription = null) }
        MenuTile(
            label = stringResource(R.string.player_sleep_timer),
            state = when {
                timer != null -> formatSleepTimerRemaining(timer.remainingMs)
                pausesAtEndOfVideo -> stringResource(R.string.sleep_timer_video_end)
                else -> stringResource(R.string.sleep_timer_off)
            },
            active = timer != null || pausesAtEndOfVideo,
            onClick = { onDismiss(); controls.onOpenSleepTimer() },
            modifier = Modifier.weight(1f),
        ) { MoonGlyph(LocalContentColor.current, Sizes.icon) }
    }
}

@Composable
private fun onOffLabel(on: Boolean): String =
    stringResource(if (on) R.string.player_toggle_on else R.string.player_toggle_off)

/** One setting as a tile: icon, name, and its state in words. Solid ink while [active], the same
 *  selection cue as [ChoiceTile]. */
@Composable
private fun MenuTile(
    label: String,
    state: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
    enabled: Boolean = true,
    icon: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = ControlShape,
        color = if (active) colors.primary else colors.surface,
        contentColor = if (active) colors.onPrimary else colors.onSurface,
        border = BorderStroke(1.dp, if (active) colors.primary else colors.outline),
        // Surface does not dim its content when disabled.
        modifier = modifier.alpha(if (enabled) 1f else 0.38f).semantics { selected = active },
    ) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(Spacing.s8)) {
            icon()
            Column {
                Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(state, style = MaterialTheme.typography.bodySmall, maxLines = 1, modifier = Modifier.alpha(0.72f))
            }
        }
    }
}

@Composable
private fun QuickSpeeds(controls: PlayerControls, onDismiss: () -> Unit) {
    val numerals = MaterialTheme.typography.labelMedium.merge(NumeralStyle)
    val customSpeed = controls.speed !in QUICK_SPEEDS
    Column(Modifier.padding(horizontal = Spacing.s16, vertical = Spacing.s8)) {
        CardSectionLabel(stringResource(R.string.player_menu_speed))
        // null is the More tile: the last cell of the same grid.
        TileGrid(QUICK_SPEEDS.size + 1, QUICK_SPEEDS + null) { speed, cell ->
            if (speed == null) {
                ChoiceTile(
                    label = stringResource(R.string.player_speed_more),
                    labelStyle = MaterialTheme.typography.labelMedium,
                    detail = controls.speedLabel.takeIf { customSpeed },
                    selected = customSpeed,
                    onClick = { onDismiss(); controls.onOpenSpeed() },
                    modifier = cell,
                )
            } else {
                ChoiceTile(
                    label = formatSpeed(speed),
                    labelStyle = numerals,
                    selected = controls.speed == speed,
                    onClick = { controls.onSetSpeed(speed) },
                    modifier = cell,
                )
            }
        }
    }
}

@Composable
private fun MenuRow(label: String, value: String?, icon: @Composable () -> Unit, onClick: () -> Unit) {
    ListItem(
        leadingContent = icon,
        headlineContent = { Text(label) },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (value != null) {
                    Text(value, style = MaterialTheme.typography.labelLarge.merge(NumeralStyle), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
            }
        },
        modifier = Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick),
    )
}
