package com.fyiplayer.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.fyiplayer.app.ui.theme.ControlShape
import com.fyiplayer.app.ui.theme.NumeralStyle
import com.fyiplayer.app.ui.theme.Sizes
import com.fyiplayer.app.ui.theme.Spacing

/**
 * One choice in a compact picker card (fullscreen Quality, Download): a tile with [label] and an
 * optional smaller [detail] line under it, such as a file size. Same look as the Speed presets:
 * the selected tile is outlined, not filled, so it does not glare.
 */
@Composable
fun ChoiceTile(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    detail: String? = null,
    selected: Boolean = false,
    enabled: Boolean = true,
) {
    val borderColor = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = ControlShape,
        color = if (selected) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.surfaceContainerHigh,
        // Full-strength text on every available tile: a grey label read as "switched off".
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, borderColor),
        // Surface does not dim its content when disabled, so the alpha says "not available now".
        // A selected tile stays bright: it is the choice already made.
        modifier = modifier
            .heightIn(min = Sizes.touchTarget)
            .alpha(if (enabled || selected) 1f else 0.38f)
            .semantics { this.selected = selected },
    ) {
        // Surface passes its 48dp minimum height down, so Center keeps a one-line tile's label in the middle.
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = Spacing.s16, vertical = Spacing.s8),
        ) {
            Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
            if (detail != null) {
                Text(
                    detail,
                    style = MaterialTheme.typography.labelSmall.merge(NumeralStyle),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}
