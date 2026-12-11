package com.fyiplayer.app.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.fyiplayer.app.R
import com.fyiplayer.app.ui.ChoiceTile
import com.fyiplayer.app.ui.TileGrid
import com.fyiplayer.app.ui.theme.Sizes
import com.fyiplayer.app.ui.theme.fyiExtras
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import com.fyiplayer.app.ui.theme.Spacing

/**
 * Audio-language (dub) picker for the item currently playing, as a floating card ([PlayerCard]).
 * [tracks] is [PlayerState.availableAudioTracks], already in picker order with the original
 * first ([orderAudioFormats]), so it only offers languages the item published. [selectedTrackId]
 * is the track playing now. [onSelect] gets the id [PlaybackSession.selectAudioTrack] takes.
 * More tracks than [CARD_TRACK_LIMIT] adds "All languages", which calls [onShowAll].
 */
@Composable
fun AudioTrackCard(
    placement: CardPlacement,
    anchorX: Float,
    tracks: List<AudioTrackOption>,
    selectedTrackId: String?,
    onSelect: (String) -> Unit,
    onShowAll: () -> Unit,
    onDismiss: () -> Unit,
) {
    val selected = tracks.firstOrNull { it.trackId == selectedTrackId }
    val shown = cardTracks(tracks, selected, CARD_TRACK_LIMIT)
    val accent = MaterialTheme.fyiExtras.icons.audio
    PlayerCard(placement, anchorX, onDismiss) {
        CardHeader(stringResource(R.string.player_audio_language), selected?.let { splitTrackLabel(it.label).name }, accent) {
            GlobeGlyph(tint = accent, size = Sizes.controlGlyph)
        }
        TileGrid(2, shown, Modifier.padding(top = Spacing.s16)) { track, cell ->
            val label = splitTrackLabel(track.label)
            ChoiceTile(
                label = label.name,
                detail = label.note,
                selected = track.trackId == selectedTrackId,
                onClick = { onSelect(track.trackId) },
                modifier = cell,
            )
        }
        if (shown.size < tracks.size) AllLanguagesRow(tracks.size, onShowAll)
    }
}

/** Every dub, behind the card's "All languages" ([PlayerPanel]): a search box, then the list. */
@Composable
fun AudioLanguagePanel(
    placement: CardPlacement,
    tracks: List<AudioTrackOption>,
    selectedTrackId: String?,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val matches = tracks.filter { it.label.contains(query, ignoreCase = true) }
    PlayerPanel(placement, stringResource(R.string.player_audio_language), onDismiss) {
        item { LanguageSearchField(query) { query = it } }
        items(matches, key = { it.trackId }) { track ->
            ChoiceListItem(headline = track.label, selected = track.trackId == selectedTrackId, onSelect = { onSelect(track.trackId) })
        }
    }
}
