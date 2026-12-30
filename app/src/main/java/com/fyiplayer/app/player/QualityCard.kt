package com.fyiplayer.app.player

import androidx.compose.foundation.layout.Arrangement
import com.fyiplayer.app.ui.theme.NumeralStyle
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.fyiplayer.app.R
import com.fyiplayer.app.ui.ChoiceTile
import com.fyiplayer.app.ui.TileGrid
import com.fyiplayer.app.ui.theme.ControlShape
import com.fyiplayer.app.ui.theme.Sizes
import com.fyiplayer.app.ui.theme.Spacing

/**
 * Resolution picker for the item currently playing, as a floating card ([PlayerCard]). [heights]
 * is [PlaybackSession.state]'s `availableHeights`, derived from that item's resolved formats, so
 * this can never offer a height nothing here has. [onSelect] null means "Auto" (the player picks
 * at or under the configured ceiling); a height pins that rendition via
 * [PlaybackSession.selectQuality]. A downloaded video ([source] not null) gets a Downloaded /
 * Online switch on top; the file has one rendition, so the heights list is Online's. Every height
 * is a tile, so the card never needs a scroll.
 */
@Composable
fun QualityCard(
    placement: CardPlacement,
    anchorX: Float,
    heights: List<Int>,
    playingHeight: Int?,
    isAuto: Boolean,
    source: PlaybackSource?,
    onSelect: (Int?) -> Unit,
    onSource: (PlaybackSource) -> Unit,
    onDismiss: () -> Unit,
) {
    val ink = MaterialTheme.colorScheme.onSurface
    val numerals = MaterialTheme.typography.labelLarge.merge(NumeralStyle)
    val playing = playingHeight?.let { stringResource(R.string.player_quality_height, it) }
    val auto = stringResource(R.string.player_quality_auto)
    PlayerCard(placement, anchorX, onDismiss) {
        CardHeader(stringResource(R.string.player_menu_quality), if (isAuto) listOfNotNull(auto, playing).joinToString(" · ") else playing, ink) {
            PathGlyph(QUALITY_PATH_DATA, ink, Sizes.controlGlyph, Modifier)
        }
        if (source != null) SourceSwitch(source, onSource)
        if (source == PlaybackSource.DOWNLOAD) {
            ChoiceTile(
                label = playing?.let { stringResource(R.string.player_quality_downloaded_height, playingHeight) }
                    ?: stringResource(R.string.player_quality_downloaded),
                selected = true,
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
            )
            return@PlayerCard
        }
        // null is the Auto tile, first in the grid; on Auto it also says what is playing now.
        TileGrid(QUALITY_COLUMNS, listOf(null) + heights, Modifier.padding(top = Spacing.s16)) { height, cell ->
            if (height == null) {
                ChoiceTile(label = auto, detail = playing?.takeIf { isAuto }, selected = isAuto, onClick = { onSelect(null) }, modifier = cell)
            } else {
                ChoiceTile(
                    label = stringResource(R.string.player_quality_height, height),
                    labelStyle = numerals,
                    selected = !isAuto && height == playingHeight,
                    onClick = { onSelect(height) },
                    modifier = cell,
                )
            }
        }
    }
}

private const val QUALITY_COLUMNS = 3

// Material "hd" icon.
internal const val QUALITY_PATH_DATA =
    "M19 3H5c-1.11 0-2 .9-2 2v14c0 1.1.89 2 2 2h14c1.1 0 2-.9 2-2V5c0-1.1-.9-2-2-2zm-8 12H9.5v-2h-2v2H6V9h1.5v2.5h2V9H11v6zm2-6h4c.55 0 1 .45 1 1v4c0 .55-.45 1-1 1h-4V9zm1.5 4.5h2v-3h-2v3z"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SourceSwitch(source: PlaybackSource, onSource: (PlaybackSource) -> Unit) {
    SingleChoiceSegmentedButtonRow(
        Modifier.fillMaxWidth().padding(top = Spacing.s16),
    ) {
        PlaybackSource.entries.forEachIndexed { index, option ->
            SegmentedButton(
                selected = option == source,
                onClick = { if (option != source) onSource(option) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = PlaybackSource.entries.size, baseShape = ControlShape),
                modifier = Modifier.height(Sizes.touchTarget),
                colors = SegmentedButtonDefaults.colors(
                    activeContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                    activeContentColor = MaterialTheme.colorScheme.onSurface,
                ),
                icon = { PlaybackSourceGlyph(option, tint = LocalContentColor.current) },
                label = { Text(stringResource(sourceLabel(option))) },
            )
        }
    }
}

private fun sourceLabel(source: PlaybackSource): Int = when (source) {
    PlaybackSource.DOWNLOAD -> R.string.player_quality_downloaded
    PlaybackSource.ONLINE -> R.string.player_source_online
}
