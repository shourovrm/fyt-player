package com.fyiplayer.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fyiplayer.app.ui.theme.ControlShape
import com.fyiplayer.app.ui.theme.Sizes
import com.fyiplayer.app.ui.theme.Spacing

/**
 * One choice in a picker card (player settings, Download): [label], and an optional smaller
 * [detail] line under it ("auto", a file size). One selection cue, as the design system asks:
 * the selected tile is solid ink with light text; the others are the surface with a hairline.
 * Width comes from [modifier]; in a [TileGrid] every tile of a row is the same width.
 */
@Composable
fun ChoiceTile(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    detail: String? = null,
    selected: Boolean = false,
    enabled: Boolean = true,
    labelStyle: TextStyle = MaterialTheme.typography.labelLarge,
    detailStyle: TextStyle = MaterialTheme.typography.labelSmall,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = ControlShape,
        color = if (selected) colors.primary else colors.surface,
        contentColor = if (selected) colors.onPrimary else colors.onSurface,
        border = BorderStroke(1.dp, if (selected) colors.primary else colors.outline),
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
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
        ) {
            Text(label, style = labelStyle, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (detail != null) {
                Text(detail, style = detailStyle, maxLines = 1, modifier = Modifier.alpha(0.72f))
            }
        }
    }
}

/**
 * [items] in rows of [columns] equal-width cells, 8 dp apart. A short last row keeps the same
 * cell width as the full rows above it, so the grid never goes ragged.
 */
@Composable
fun <T> TileGrid(columns: Int, items: List<T>, modifier: Modifier = Modifier, tile: @Composable (T, Modifier) -> Unit) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.s8)) {
        for (row in items.chunked(columns)) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s8)) {
                for (item in row) {
                    tile(item, Modifier.weight(1f))
                }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}
