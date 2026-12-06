package com.fyiplayer.app.player

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.fyiplayer.app.R
import com.fyiplayer.app.ui.theme.ControlShape
import com.fyiplayer.app.ui.theme.NumeralStyle
import com.fyiplayer.app.ui.theme.Sizes
import com.fyiplayer.app.ui.theme.Spacing

/**
 * Resolution picker for the item currently playing. [heights] is
 * [PlaybackSession.state]'s `availableHeights` — derived by [PlaybackSession] from that item's
 * actual resolved formats, so this can never offer a height nothing here has. [onSelect] null
 * means "Auto" (the player picks at or under the configured ceiling); a height pins that
 * rendition via [PlaybackSession.selectQuality]. A downloaded video ([source] not null) gets a
 * Downloaded / Online switch on top; the file has one rendition, so the heights list is Online's.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QualitySheet(
    heights: List<Int>,
    playingHeight: Int?,
    isAuto: Boolean,
    source: PlaybackSource?,
    onSelect: (Int?) -> Unit,
    onSource: (PlaybackSource) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        LazyColumn(modifier = Modifier.padding(bottom = Spacing.s16)) {
            item { SheetTitleRow(stringResource(R.string.player_menu_quality), onClose = onDismiss) }
            if (source != null) {
                item { SourceSwitch(source, onSource) }
            }
            if (source == PlaybackSource.DOWNLOAD) {
                item {
                    ChoiceListItem(
                        headline = playingHeight?.let { stringResource(R.string.player_quality_downloaded_height, it) }
                            ?: stringResource(R.string.player_quality_downloaded),
                        selected = true,
                        onSelect = onDismiss,
                    )
                }
                return@LazyColumn
            }
            item {
                ChoiceListItem(
                    // On Auto the row also says what the player is on right now.
                    headline = if (isAuto && playingHeight != null) {
                        stringResource(R.string.player_quality_auto_height, playingHeight)
                    } else {
                        stringResource(R.string.player_quality_auto)
                    },
                    selected = isAuto,
                    onSelect = { onSelect(null) },
                )
            }
            items(heights) { height ->
                ChoiceListItem(
                    headline = stringResource(R.string.player_quality_height, height),
                    selected = !isAuto && height == playingHeight,
                    onSelect = { onSelect(height) },
                    headlineStyle = MaterialTheme.typography.bodyLarge.merge(NumeralStyle),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SourceSwitch(source: PlaybackSource, onSource: (PlaybackSource) -> Unit) {
    SingleChoiceSegmentedButtonRow(
        Modifier.fillMaxWidth().padding(horizontal = Spacing.pageMargin, vertical = Spacing.s8),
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
