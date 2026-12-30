package com.fyiplayer.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fyiplayer.app.player.CaptionsGlyph
import com.fyiplayer.app.settings.prettyTreeUri
import com.fyiplayer.app.ui.theme.NumeralStyle
import com.fyiplayer.app.ui.theme.Radius
import com.fyiplayer.app.ui.theme.Sizes
import com.fyiplayer.app.ui.theme.fyiExtras
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import com.fyiplayer.app.R
import com.fyiplayer.app.ui.theme.ControlShape
import com.fyiplayer.app.ui.theme.Spacing
import com.fyiplayer.app.download.DownloadOption
import com.fyiplayer.app.download.DownloadQueue
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/** What [VideoActionSheet]'s "Download" action is doing right now. Plain UI state, never a
 *  [com.fyiplayer.app.core.MediaFormat] -- [DownloadOption] already strips that down to a label,
 *  an approximate size and an opaque selector string. */
sealed class DownloadPickerState {
    /** [engineFallback] is true while the slower engine lookup runs (17-24 s); the first lookup
     *  came back with no downloadable track, so the wait needs a reason on screen. */
    data class Resolving(val engineFallback: Boolean = false) : DownloadPickerState()
    data class Options(val options: List<DownloadOption>) : DownloadPickerState()
    data class Error(val message: String) : DownloadPickerState()
}

/**
 * Shown every time "Download" is tapped -- the app never falls back to a stored resolution
 * preference for a download. The choices are a floating card ([DownloadPickerCard]); resolving and
 * error are plain [AlertDialog]s since there is nothing to list yet in either case.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadQualityDialog(
    state: DownloadPickerState,
    onSelect: (DownloadOption) -> Unit,
    onSubtitles: () -> Unit,
    onDismiss: () -> Unit,
) {
    when (state) {
        is DownloadPickerState.Resolving -> AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.detail_download_checking)) },
            text = {
                Column(
                    Modifier.fillMaxWidth().padding(vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    CircularProgressIndicator()
                    if (state.engineFallback) {
                        Text(
                            stringResource(R.string.detail_download_checking_more),
                            modifier = Modifier.padding(top = Spacing.s8),
                        )
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = onDismiss, shape = ControlShape) { Text(stringResource(R.string.action_cancel)) }
            },
        )
        is DownloadPickerState.Options -> DownloadPickerCard(state.options, onSelect, onSubtitles, onDismiss)
        is DownloadPickerState.Error -> AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.detail_download_failed_title)) },
            text = { Text(state.message) },
            confirmButton = {
                TextButton(onClick = onDismiss, shape = ControlShape) { Text(stringResource(R.string.action_close)) }
            },
        )
    }
}

/**
 * The choices as a floating card in three marked sections: Video heights, Audio only, Subtitles.
 * A tap only selects (or clears) a choice; the Download button starts everything selected.
 * Only one of video or audio per video: the queue keeps one row per page URL, so picking one
 * replaces the other. Subtitles can go with either, or alone.
 */
@Composable
private fun DownloadPickerCard(
    options: List<DownloadOption>,
    onSelect: (DownloadOption) -> Unit,
    onSubtitles: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val queue = remember(context) { DownloadQueue.get(context) }
    val app = rememberFyiApp()
    val treeUri by app.prefs.downloadTreeUri.collectAsStateWithLifecycle(initialValue = null)
    var selected by remember(options) { mutableStateOf<DownloadOption?>(null) }
    var subtitlesSelected by remember(options) { mutableStateOf(false) }

    // Sizes the card fetches itself, one HEAD probe per option that had none up front --
    // "…" until each resolves, blank if the probe itself came back empty.
    val sizes = remember(options) { mutableStateMapOf<String, Long?>() }
    LaunchedEffect(options) {
        coroutineScope {
            options.filter { it.approxBytes == null }.forEach { option ->
                launch { sizes[option.formatId] = queue.fetchApproxBytes(option) }
            }
        }
    }
    val loadingLabel = stringResource(R.string.detail_download_size_loading)
    fun detailFor(option: DownloadOption): String? {
        val bytes = option.approxBytes ?: sizes[option.formatId]
        if (bytes != null) return formatBytes(bytes)
        return if (sizes.containsKey(option.formatId)) null else loadingLabel
    }
    fun toggle(option: DownloadOption) {
        selected = if (option == selected) null else option
    }
    fun download() {
        selected?.let(onSelect)
        if (subtitlesSelected) onSubtitles()
        onDismiss()
    }

    val (audio, video) = options.partition { it.audioOnly }
    val icons = MaterialTheme.fyiExtras.icons
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(Radius.l), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.padding(Spacing.s16)) {
                // Only the choices scroll, so the buttons stay in reach on a short screen.
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                    Text(stringResource(R.string.download_picker_title), style = MaterialTheme.typography.titleLarge)
                    if (video.isNotEmpty()) {
                        SectionHeader(R.string.download_section_video, MaterialTheme.colorScheme.onSurface) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = MaterialTheme.colorScheme.surface, modifier = Modifier.size(Sizes.iconSmall))
                        }
                        TileGrid(VIDEO_TILES_PER_ROW, video) { option, cell ->
                            ChoiceTile(
                                label = option.label,
                                detail = detailFor(option),
                                selected = option == selected,
                                onClick = { toggle(option) },
                                labelStyle = MaterialTheme.typography.labelLarge.merge(NumeralStyle),
                                detailStyle = MaterialTheme.typography.labelSmall.merge(NumeralStyle),
                                modifier = cell,
                            )
                        }
                    }
                    for (option in audio) {
                        SectionHeader(R.string.download_section_audio, icons.audio) {
                            Text(stringResource(R.string.download_glyph_audio), color = MaterialTheme.colorScheme.surface, style = MaterialTheme.typography.labelLarge)
                        }
                        ChoiceTile(
                            label = stringResource(R.string.download_audio_best),
                            detail = detailFor(option),
                            selected = option == selected,
                            onClick = { toggle(option) },
                            detailStyle = MaterialTheme.typography.labelSmall.merge(NumeralStyle),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    SectionHeader(R.string.download_section_subtitles, icons.subtitles) {
                        CaptionsGlyph(tint = MaterialTheme.colorScheme.surface, size = Sizes.controlGlyph)
                    }
                    ChoiceTile(
                        label = stringResource(R.string.download_subtitles_srt),
                        selected = subtitlesSelected,
                        onClick = { subtitlesSelected = !subtitlesSelected },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    HorizontalDivider(Modifier.padding(top = Spacing.s16, bottom = Spacing.s8))
                    Text(
                        stringResource(
                            R.string.download_saves_to,
                            prettyTreeUri(treeUri, stringResource(R.string.settings_download_folder_default)),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(
                    Modifier.fillMaxWidth().padding(top = Spacing.s16),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.s8, Alignment.End),
                ) {
                    TextButton(onClick = onDismiss, shape = ControlShape) { Text(stringResource(R.string.action_cancel)) }
                    Button(
                        onClick = ::download,
                        enabled = selected != null || subtitlesSelected,
                        shape = ControlShape,
                    ) { Text(stringResource(R.string.action_download)) }
                }
            }
        }
    }
}

/** A section's label with its coloured square mark before it and a rule after it. */
@Composable
private fun SectionHeader(label: Int, markColour: Color, mark: @Composable () -> Unit) {
    Row(
        Modifier.padding(top = Spacing.s16, bottom = Spacing.s8),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.s8),
    ) {
        Box(
            Modifier.size(Sizes.icon).clip(ControlShape).background(markColour),
            contentAlignment = Alignment.Center,
        ) { mark() }
        Text(stringResource(label), style = MaterialTheme.typography.labelLarge)
        HorizontalDivider(Modifier.weight(1f))
    }
}

private const val VIDEO_TILES_PER_ROW = 3
