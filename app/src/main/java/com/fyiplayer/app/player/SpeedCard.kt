package com.fyiplayer.app.player

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.fyiplayer.app.R
import com.fyiplayer.app.ui.ChoiceTile
import com.fyiplayer.app.ui.TileGrid
import com.fyiplayer.app.ui.theme.ControlShape
import com.fyiplayer.app.ui.theme.NumeralStyle
import com.fyiplayer.app.ui.theme.Sizes
import com.fyiplayer.app.ui.theme.Spacing

// Two full rows of five, 1x closing the first row so normal speed is easy to find.
private val PRESETS = listOf(0.25f, 0.5f, 0.75f, 0.9f, 1f, 1.25f, 1.5f, 1.75f, 2f, 3f)
private const val PRESETS_PER_ROW = 5

/**
 * Playback-speed control as a floating card ([PlayerCard]): live value, nudge buttons around a
 * slider that snaps to 0.25 marks, presets. Every change applies at once through [onChange]; the
 * card stays open so the user hears it.
 */
@Composable
fun SpeedCard(placement: CardPlacement, anchorX: Float, current: Float, onChange: (Float) -> Unit, onDismiss: () -> Unit) {
    val ink = MaterialTheme.colorScheme.onSurface
    val numerals = MaterialTheme.typography.labelLarge.merge(NumeralStyle)
    PlayerCard(placement, anchorX, onDismiss) {
        CardHeader(stringResource(R.string.player_menu_speed), formatSpeed(current), ink) {
            PathGlyph(SPEED_PATH_DATA, ink, Sizes.controlGlyph, Modifier)
        }
        Box(Modifier.padding(top = Spacing.s16)) { SpeedFineTune(current, onChange) }
        CardSectionLabel(stringResource(R.string.player_speed_presets))
        TileGrid(PRESETS_PER_ROW, PRESETS) { preset, cell ->
            ChoiceTile(label = formatSpeed(preset), labelStyle = numerals, selected = current == preset, onClick = { onChange(preset) }, modifier = cell)
        }
    }
}

// Material "speed" icon.
private const val SPEED_PATH_DATA =
    "M20.38 8.57l-1.23 1.85a8 8 0 0 1-.22 7.58H5.07A8 8 0 0 1 15.58 6.85l1.85-1.23A10 10 0 0 0 3.35 19a2 2 0 0 0 1.72 1h13.85a2 2 0 0 0 1.74-1 10 10 0 0 0-.27-10.44zm-9.79 6.84a2 2 0 0 0 2.83 0l5.66-8.49-8.49 5.66a2 2 0 0 0 0 2.83z"
private const val MINUS_PATH_DATA = "M19 13H5v-2h14v2z"
private const val PLUS_PATH_DATA = "M19 13h-6v6h-2v-6H5v-2h6V5h2v6h6v2z"

/** Minus, slider, plus. The buttons keep the slider's ends clear of the system back-gesture edge. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SpeedFineTune(current: Float, onChange: (Float) -> Unit) {
    val sliderLabel = stringResource(R.string.player_menu_speed)
    val sliderState = formatSpeed(current)
    val fraction = (current - SPEED_MIN) / (SPEED_MAX - SPEED_MIN)
    val accent = MaterialTheme.colorScheme.primary
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.s8)) {
        NudgeButton(MINUS_PATH_DATA, R.string.player_speed_slower) { onChange(roundSpeed(current - SPEED_STEP)) }
        Slider(
            value = current,
            onValueChange = { onChange(snapSpeed(it)) },
            valueRange = SPEED_MIN..SPEED_MAX,
            // The player's thin seek-bar look, in the accent colour.
            track = {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(Sizes.progressThin)
                        .clip(RoundedCornerShape(2.dp))
                        .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)),
                ) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(fraction).background(accent))
                }
            },
            thumb = {
                Box(Modifier.size(Spacing.s24), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(Sizes.iconSmall).clip(CircleShape).background(accent))
                }
            },
            modifier = Modifier
                .weight(1f)
                .height(Spacing.s40)
                .semantics { contentDescription = sliderLabel; stateDescription = sliderState },
        )
        NudgeButton(PLUS_PATH_DATA, R.string.player_speed_faster) { onChange(roundSpeed(current + SPEED_STEP)) }
    }
}

// Drawn glyphs: material-icons-core has no Remove icon. Outlined like an unselected tile, so the
// card has one button look.
@Composable
private fun NudgeButton(glyph: String, description: Int, onClick: () -> Unit) {
    val label = stringResource(description)
    Surface(
        onClick = onClick,
        shape = ControlShape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.size(Sizes.touchTarget).semantics { contentDescription = label },
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            PathGlyph(glyph, MaterialTheme.colorScheme.onSurface, Sizes.iconSmall, Modifier)
        }
    }
}
