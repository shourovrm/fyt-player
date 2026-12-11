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
fun SpeedCard(placement: CardPlacement, current: Float, onChange: (Float) -> Unit, onDismiss: () -> Unit) {
    PlayerCard(placement, onDismiss) {
        SpeedValue(current)
        SpeedFineTune(current, onChange)
        SectionLabel(R.string.player_speed_presets)
        SpeedPresets(current, onChange)
    }
}

@Composable
private fun SpeedValue(current: Float) {
    Text(
        formatSpeed(current),
        style = MaterialTheme.typography.headlineMedium.merge(NumeralStyle),
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun SectionLabel(text: Int) {
    Text(
        stringResource(text),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = Spacing.s16, bottom = Spacing.s8),
    )
}

/** Minus, slider, plus. The buttons keep the slider's ends clear of the system back-gesture edge. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SpeedFineTune(current: Float, onChange: (Float) -> Unit) {
    val sliderLabel = stringResource(R.string.player_menu_speed)
    val sliderState = formatSpeed(current)
    val fraction = (current - SPEED_MIN) / (SPEED_MAX - SPEED_MIN)
    val accent = MaterialTheme.colorScheme.primary
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.s8)) {
        NudgeButton(R.string.player_speed_minus, R.string.player_speed_slower) { onChange(roundSpeed(current - SPEED_STEP)) }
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
        NudgeButton(R.string.player_speed_plus, R.string.player_speed_faster) { onChange(roundSpeed(current + SPEED_STEP)) }
    }
}

/** Equal tiles, [PRESETS_PER_ROW] to a row. Material chips packed from the left edge and needed a
 *  scroll at 360 dp; the selected tile is outlined, not filled, so it does not glare. */
@Composable
private fun SpeedPresets(current: Float, onChange: (Float) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s8)) {
        for (row in PRESETS.chunked(PRESETS_PER_ROW)) {
            SpeedPresetRow(row, current, onChange)
        }
    }
}

@Composable
private fun SpeedPresetRow(presets: List<Float>, current: Float, onChange: (Float) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s8)) {
        presets.forEach { preset ->
            val selected = current == preset
            val borderColor = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline
            Surface(
                onClick = { onChange(preset) },
                shape = ControlShape,
                color = if (selected) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface,
                border = BorderStroke(1.dp, borderColor),
                modifier = Modifier.weight(1f).height(Sizes.touchTarget).semantics { this.selected = selected },
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        formatSpeed(preset),
                        style = MaterialTheme.typography.labelMedium.merge(NumeralStyle),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

// A text glyph: material-icons-core has no Remove icon. A square tile, not FilledTonalIconButton,
// whose shape is a circle.
@Composable
private fun NudgeButton(glyph: Int, description: Int, onClick: () -> Unit) {
    val label = stringResource(description)
    Surface(
        onClick = onClick,
        shape = ControlShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.size(Sizes.touchTarget).semantics { contentDescription = label },
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(stringResource(glyph), style = MaterialTheme.typography.titleLarge)
        }
    }
}
