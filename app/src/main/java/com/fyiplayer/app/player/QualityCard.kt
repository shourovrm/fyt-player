package com.fyiplayer.app.player

import androidx.compose.foundation.layout.Arrangement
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
    heights: List<Int>,
    playingHeight: Int?,
    isAuto: Boolean,
    source: PlaybackSource?,
    onSelect: (Int?) -> Unit,
    onSource: (PlaybackSource) -> Unit,
    onDismiss: () -> Unit,
) {
    PlayerCard(placement, onDismiss) {
        CardTitle(stringResource(R.string.player_menu_quality))
        if (source != null) SourceSwitch(source, onSource)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.s8),
            verticalArrangement = Arrangement.spacedBy(Spacing.s8),
            modifier = Modifier.padding(top = Spacing.s8),
        ) {
            if (source == PlaybackSource.DOWNLOAD) {
                ChoiceTile(
                    label = playingHeight?.let { stringResource(R.string.player_quality_downloaded_height, it) }
                        ?: stringResource(R.string.player_quality_downloaded),
                    selected = true,
                    onClick = onDismiss,
                )
                return@FlowRow
            }
            ChoiceTile(
                // On Auto the tile also says what the player is on right now.
                label = if (isAuto && playingHeight != null) {
                    stringResource(R.string.player_quality_auto_height, playingHeight)
                } else {
                    stringResource(R.string.player_quality_auto)
                },
                selected = isAuto,
                onClick = { onSelect(null) },
            )
            for (height in heights) {
                ChoiceTile(
                    label = stringResource(R.string.player_quality_height, height),
                    selected = !isAuto && height == playingHeight,
                    onClick = { onSelect(height) },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SourceSwitch(source: PlaybackSource, onSource: (PlaybackSource) -> Unit) {
    SingleChoiceSegmentedButtonRow(
        Modifier.fillMaxWidth().padding(vertical = Spacing.s8),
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
