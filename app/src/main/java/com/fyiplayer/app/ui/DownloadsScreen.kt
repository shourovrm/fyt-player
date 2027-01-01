package com.fyiplayer.app.ui

import com.fyiplayer.app.player.PauseGlyph
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.fyiplayer.app.R
import com.fyiplayer.app.core.VideoRef
import com.fyiplayer.app.data.repo.DownloadItem
import com.fyiplayer.app.data.repo.DownloadState
import com.fyiplayer.app.data.repo.PlaylistRepository
import com.fyiplayer.app.data.repo.youtubeThumbnailFor
import com.fyiplayer.app.download.DownloadProgress
import com.fyiplayer.app.download.DownloadQueue
import com.fyiplayer.app.download.FolderCopy
import com.fyiplayer.app.settings.prettyTreeUri
import com.fyiplayer.app.ui.theme.NumeralStyle
import com.fyiplayer.app.player.LabelledIconButton
import com.fyiplayer.app.player.PlaybackSession
import com.fyiplayer.app.player.ShuffleGlyph
import com.fyiplayer.app.ui.theme.NumeralFontFamily
import com.fyiplayer.app.ui.theme.Radius
import com.fyiplayer.app.ui.theme.Sizes
import com.fyiplayer.app.ui.theme.Spacing
import com.fyiplayer.app.ui.theme.fyiExtras
import androidx.core.content.FileProvider
import java.io.File
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/**
 * The download queue: progress per row, pause/resume/cancel/retry, play and delete of finished
 * downloads (one row, or a multi-selection). [DownloadQueue]
 * is a process-scoped singleton (see its doc) so this screen can be entered/left freely without
 * losing track of what's running -- no arguments needed, matching every other bottom-nav tab.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadsScreen(onOpenDetail: (VideoRef) -> Unit) {
    val context = LocalContext.current
    val queue = remember(context) { DownloadQueue.get(context) }
    val rows by queue.rows.collectAsStateWithLifecycle()
    val errors by queue.errors.collectAsStateWithLifecycle()
    val progress by queue.progress.collectAsStateWithLifecycle()
    val folderCopies by queue.folderCopies.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    // No sheet defaults to the destructive choice -- see RemoveSheet.
    var menuTarget by remember { mutableStateOf<DownloadItem?>(null) }
    var removeTarget by remember { mutableStateOf<DownloadItem?>(null) }
    var confirmDeleteSelected by remember { mutableStateOf(false) }
    // Selected downloads waiting for the Add to playlist sheet; null while it is closed.
    var addToPlaylist by remember { mutableStateOf<List<VideoRef>?>(null) }
    val app = rememberFyiApp()
    val treeUri by app.prefs.downloadTreeUri.collectAsStateWithLifecycle(initialValue = null)
    val playlists = remember { PlaylistRepository(app.database.playlistDao(), app.database.playlistItemDao()) }
    // Page URLs of selected finished rows. Saved so a rotation keeps the selection.
    var selection by rememberSaveable { mutableStateOf<Set<String>>(emptySet()) }
    val selecting = selection.isNotEmpty()
    BackHandler(enabled = selecting) { selection = emptySet() }

    // Only a finished download can be played or selected; the rest of the queue has per-row buttons.
    val completed = rows.filter { it.state == DownloadState.COMPLETED }
    val completedVideos = completed.map { it.ref }
    val completedKeys = completedVideos.map { it.pageUrl }
    val downloadsTitle = stringResource(R.string.downloads_title)

    // The whole finished list is the queue, so auto-advance continues past the chosen video.
    fun playFrom(ref: VideoRef) {
        PlaybackSession.play(completedVideos, completedVideos.indexOf(ref), queueTitle = downloadsTitle)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            if (selecting) {
                SelectionTopBar(
                    count = selection.size,
                    onClose = { selection = emptySet() },
                    onSelectAll = { selection = selectAllOrNoneByKey(completedKeys, selection) },
                    allState = selectionStateOf(completedKeys, selection),
                    actions = {
                        IconButton(onClick = {
                            val refs = selectedInOrder(completedVideos, selection)
                            selection = emptySet()
                            if (refs.isNotEmpty()) PlaybackSession.play(refs, 0, queueTitle = downloadsTitle)
                        }) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = stringResource(R.string.downloads_play_selected))
                        }
                        LabelledIconButton(label = stringResource(R.string.downloads_shuffle_selected), onClick = {
                            val refs = selectedInOrder(completedVideos, selection)
                            selection = emptySet()
                            if (refs.isNotEmpty()) PlaybackSession.play(refs.shuffled(), 0, queueTitle = downloadsTitle)
                        }) {
                            ShuffleGlyph(tint = LocalContentColor.current)
                        }
                        LabelledIconButton(label = stringResource(R.string.action_add_to_playlist), onClick = {
                            addToPlaylist = selectedInOrder(completedVideos, selection)
                        }) {
                            Icon(Icons.Filled.Add, contentDescription = null)
                        }
                        IconButton(onClick = { confirmDeleteSelected = true }) {
                            Icon(Icons.Filled.Delete, contentDescription = pluralStringResource(R.plurals.downloads_delete_files, selection.size))
                        }
                    },
                )
            } else {
                TopAppBar(
                    title = { Text(downloadsTitle) },
                    actions = {
                        if (completed.isNotEmpty()) {
                            LabelledIconButton(
                                label = stringResource(R.string.downloads_shuffle_all),
                                onClick = { PlaybackSession.play(completedVideos.shuffled(), 0, queueTitle = downloadsTitle) },
                            ) {
                                ShuffleGlyph(tint = LocalContentColor.current)
                            }
                            IconButton(onClick = { PlaybackSession.play(completedVideos, 0, queueTitle = downloadsTitle) }) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = stringResource(R.string.downloads_play_all))
                            }
                        }
                    },
                )
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            if (rows.isEmpty()) {
                DownloadsEmptyState()
            } else {
                val folderLabel = prettyTreeUri(treeUri, stringResource(R.string.settings_download_folder_default))
                val sections = listOf(
                    R.string.downloads_section_active to rows.filter { it.state in UNFINISHED_STATES },
                    R.string.downloads_section_failed to rows.filter { it.state == DownloadState.FAILED },
                    R.string.downloads_section_finished to completed,
                )
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = Spacing.s8),
                ) {
                    item { SaveLocationStrip(folderLabel) }
                    for ((title, sectionRows) in sections) {
                        if (sectionRows.isEmpty()) continue
                        item(key = "section-$title") { SectionTitle(title, sectionRows.size) }
                        items(sectionRows, key = { it.ref.pageUrl }) { item ->
                        DownloadRow(
                            item = item,
                            error = errors[item.ref.pageUrl],
                            liveProgress = progress[item.ref.pageUrl],
                            folderCopy = folderCopies[item.ref.pageUrl],
                            selected = item.ref.pageUrl in selection,
                            selecting = selecting,
                            onClick = {
                                if (selecting) {
                                    selection = selection.toggled(item.ref.pageUrl)
                                } else {
                                    playFrom(item.ref)
                                    onOpenDetail(item.ref)
                                }
                            },
                            onLongPress = { selection = selection.toggled(item.ref.pageUrl) },
                            onPause = { scope.launch { queue.pause(item.ref.pageUrl) } },
                            onResume = { scope.launch { queue.resume(item.ref.pageUrl) } },
                            onRemove = { removeTarget = item },
                            onRetry = { scope.launch { queue.retry(item.ref.pageUrl) } },
                            onMore = { menuTarget = item },
                        )
                        }
                    }
                }
            }
        }
    }

    menuTarget?.let { item ->
        DownloadMenuSheet(
            item = item,
            onPlay = { playFrom(item.ref); menuTarget = null },
            onOpenWithApp = { openDownloadedFile(context, item.filePath); menuTarget = null },
            onShare = { shareDownloadedFile(context, item.filePath); menuTarget = null },
            onSubtitles = {
                scope.launch { showToast(context, subtitleMessage(context, queue.downloadSubtitles(item.ref))) }
                menuTarget = null
            },
            onAddToPlaylist = { addToPlaylist = listOf(item.ref); menuTarget = null },
            onRemove = { removeTarget = item; menuTarget = null },
            onDismiss = { menuTarget = null },
        )
    }

    removeTarget?.takeIf { it.state != DownloadState.COMPLETED }?.let { item ->
        CancelDownloadSheet(
            onDelete = {
                scope.launch { queue.cancelAndDelete(item.ref.pageUrl) }
                removeTarget = null
            },
            onDismiss = { removeTarget = null },
        )
    }
    removeTarget?.takeIf { it.state == DownloadState.COMPLETED }?.let { item ->
        val fileDeleteFailedMessage = stringResource(R.string.downloads_delete_failed)
        RemoveSheet(
            title = stringResource(R.string.downloads_remove_title),
            body = removeBody(item.totalBytes, fileCount = 1),
            removeLabel = stringResource(R.string.downloads_remove_keep_file),
            deleteLabel = pluralStringResource(R.plurals.downloads_delete_files, 1),
            onRemove = { scope.launch { queue.cancel(item.ref.pageUrl) }; removeTarget = null },
            onDeleteToo = {
                scope.launch {
                    if (!queue.cancelAndDelete(item.ref.pageUrl)) showToast(context, fileDeleteFailedMessage)
                }
                removeTarget = null
            },
            onDismiss = { removeTarget = null },
        )
    }

    addToPlaylist?.let { refs ->
        SavePlaylistSheet(refs = refs, playlists = playlists, onDismiss = { addToPlaylist = null; selection = emptySet() })
    }
    if (confirmDeleteSelected) {
        val selected = completed.filter { it.ref.pageUrl in selection }
        val someFilesNotDeletedMessage = stringResource(R.string.downloads_delete_some_failed)
        RemoveSheet(
            title = pluralStringResource(R.plurals.downloads_remove_selected_title, selected.size, selected.size),
            body = removeBody(selected.sumOf { it.totalBytes }, fileCount = selected.size),
            removeLabel = stringResource(R.string.downloads_remove_keep_file),
            deleteLabel = pluralStringResource(R.plurals.downloads_delete_files, selected.size),
            onRemove = {
                val keys = selected.map { it.ref.pageUrl }
                selection = emptySet()
                confirmDeleteSelected = false
                scope.launch { keys.forEach { queue.cancel(it) } }
            },
            onDeleteToo = {
                val keys = selected.map { it.ref.pageUrl }
                selection = emptySet()
                confirmDeleteSelected = false
                scope.launch {
                    val deleted = keys.map { queue.cancelAndDelete(it) }
                    if (deleted.any { !it }) showToast(context, someFilesNotDeletedMessage)
                }
            },
            onDismiss = { confirmDeleteSelected = false },
        )
    }
}

/** The only empty state on this screen -- no placeholder rows, since there's nothing "loading"
 *  about an empty queue. The glyph is a text character, not an Icon: material-icons-core has no
 *  download-tray shape. */
@Composable
private fun DownloadsEmptyState() {
    val extras = MaterialTheme.fyiExtras
    Column(
        Modifier.fillMaxSize().padding(top = Spacing.s64, start = Spacing.s32, end = Spacing.s32),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(Spacing.s56).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            Text("⬇", style = MaterialTheme.typography.titleMedium, color = extras.ink3)
        }
        Spacer(Modifier.height(Spacing.s16))
        Text(stringResource(R.string.downloads_empty_title), style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun removeBody(totalBytes: Long, fileCount: Int): String {
    if (totalBytes <= 0) return pluralStringResource(R.plurals.downloads_remove_body, fileCount)
    return stringResource(R.string.downloads_remove_frees, formatBytes(totalBytes))
}

/**
 * The shared sheet for both destructive removals (per-row and clear-completed). The safe "remove
 * from list" row sits first, the file-deleting row second in error colour: deleting a file is
 * irreversible, so it is never the default and never the first thing a thumb lands on.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RemoveSheet(
    title: String,
    body: String,
    removeLabel: String,
    deleteLabel: String,
    onRemove: () -> Unit,
    onDeleteToo: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth()) {
            Text(
                title,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = Spacing.pageMargin, vertical = Spacing.s8),
            )
            Text(
                body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Spacing.pageMargin),
            )
            SheetRow(label = removeLabel, color = MaterialTheme.colorScheme.onSurface, onClick = onRemove)
            SheetRow(label = deleteLabel, color = MaterialTheme.colorScheme.error, onClick = onDeleteToo) {
                Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
            }
            SheetRow(label = stringResource(R.string.action_cancel), color = MaterialTheme.colorScheme.onSurface, onClick = onDismiss)
        }
    }
}

/** The per-row menu for a finished download: its file name, then the actions. Remove is the only red one. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DownloadMenuSheet(
    item: DownloadItem,
    onPlay: () -> Unit,
    onOpenWithApp: () -> Unit,
    onShare: () -> Unit,
    onSubtitles: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
) {
    val onSurface = MaterialTheme.colorScheme.onSurface
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth()) {
            Text(item.ref.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = Spacing.pageMargin))
            // The app's own copy: the one the app plays. The folder copy carries the same name.
            item.filePath?.let { path ->
                Text(
                    File(path).name,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = Spacing.pageMargin, vertical = Spacing.s8),
                )
            }
            SheetRow(label = stringResource(R.string.downloads_play), color = onSurface, onClick = onPlay)
            SheetRow(label = stringResource(R.string.downloads_open_with), color = onSurface, onClick = onOpenWithApp)
            SheetRow(label = stringResource(R.string.downloads_share_file), color = onSurface, onClick = onShare)
            SheetRow(label = stringResource(R.string.detail_download_captions), color = onSurface, onClick = onSubtitles)
            SheetRow(label = stringResource(R.string.action_add_to_playlist), color = onSurface, onClick = onAddToPlaylist)
            SheetRow(label = stringResource(R.string.action_remove), color = MaterialTheme.colorScheme.error, onClick = onRemove)
        }
    }
}

/** The only way out of an unfinished download: its partial file goes with it, so nothing is
 *  left in the app's folder that the list no longer knows about. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CancelDownloadSheet(onDelete: () -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth()) {
            Text(
                stringResource(R.string.downloads_cancel_title),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = Spacing.pageMargin, vertical = Spacing.s8),
            )
            Text(
                stringResource(R.string.downloads_cancel_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Spacing.pageMargin),
            )
            SheetRow(label = stringResource(R.string.downloads_cancel_delete), color = MaterialTheme.colorScheme.error, onClick = onDelete) {
                Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
            }
            SheetRow(label = stringResource(R.string.action_cancel), color = MaterialTheme.colorScheme.onSurface, onClick = onDismiss)
        }
    }
}

/** Where downloads end up, once above the list instead of on every row. */
@Composable
private fun SaveLocationStrip(folderLabel: String) {
    Text(
        stringResource(R.string.downloads_saved_to, folderLabel),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.pageMargin, vertical = Spacing.s8)
            .clip(RoundedCornerShape(Radius.s))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(horizontal = 10.dp, vertical = Spacing.s8),
    )
}

@Composable
private fun SectionTitle(title: Int, count: Int) {
    Row(
        Modifier.fillMaxWidth().padding(start = Spacing.pageMargin, end = Spacing.pageMargin, top = Spacing.s16, bottom = Spacing.s8),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(title), style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
        Text(count.toString(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SheetRow(label: String, color: Color, onClick: () -> Unit, trailing: @Composable () -> Unit = {}) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = Sizes.listOneLine)
            .padding(horizontal = Spacing.pageMargin),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = color, modifier = Modifier.weight(1f))
        trailing()
    }
}

@Composable
private fun DownloadRow(
    item: DownloadItem,
    error: String?,
    liveProgress: DownloadProgress?,
    folderCopy: FolderCopy?,
    selected: Boolean,
    selecting: Boolean,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRemove: () -> Unit,
    onRetry: () -> Unit,
    onMore: () -> Unit,
) {
    val extras = MaterialTheme.fyiExtras
    val unfinished = item.state in UNFINISHED_STATES
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
            // Only a finished download opens or selects; every other state is controlled by its own buttons.
            .combinedClickable(
                enabled = item.state == DownloadState.COMPLETED,
                onClick = onClick,
                onLongClick = onLongPress,
            )
            .semantics { if (selecting) this.selected = selected }
            .heightIn(min = Sizes.listTwoLine)
            .padding(horizontal = Spacing.pageMargin, vertical = Spacing.s8),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The row is the click target, so the box only shows state. An unfinished row gets a disabled box.
        if (selecting) {
            Checkbox(
                checked = selected,
                onCheckedChange = null,
                enabled = item.state == DownloadState.COMPLETED,
                modifier = Modifier.padding(end = Spacing.s16),
            )
        }
        DownloadThumbnail(item)
        Column(Modifier.padding(start = Spacing.s16).weight(1f)) {
            Text(
                item.ref.title,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (unfinished) {
                LinearProgressIndicator(
                    progress = { progressFraction(item) },
                    color = if (item.state == DownloadState.RUNNING) MaterialTheme.colorScheme.onSurface else extras.ink3,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    drawStopIndicator = {},
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                )
            }
            Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                if (item.audioOnly) StateTag(stringResource(R.string.downloads_tag_audio), MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.colorScheme.onSurface)
                if (item.state == DownloadState.COMPLETED) FolderTag(folderCopy)
                Text(
                    statusLine(item, error, liveProgress),
                    style = MaterialTheme.typography.bodySmall,
                    color = when (item.state) {
                        DownloadState.FAILED -> MaterialTheme.colorScheme.error
                        DownloadState.WAITING_NETWORK -> extras.warning
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            when (item.state) {
                DownloadState.RUNNING -> {
                    RoundAction(stringResource(R.string.downloads_pause), onPause) { PauseGlyph(tint = MaterialTheme.colorScheme.onSurface) }
                    RemoveButton(onRemove)
                }
                DownloadState.QUEUED, DownloadState.WAITING_NETWORK -> RemoveButton(onRemove)
                DownloadState.PAUSED -> {
                    RoundAction(stringResource(R.string.downloads_resume), onResume) { Icon(Icons.Filled.PlayArrow, contentDescription = null) }
                    RemoveButton(onRemove)
                }
                DownloadState.FAILED -> {
                    RoundAction(stringResource(R.string.action_retry), onRetry) { Icon(Icons.Filled.Refresh, contentDescription = null) }
                    RemoveButton(onRemove)
                }
                DownloadState.COMPLETED -> if (!selecting) {
                    IconButton(onClick = onMore) {
                        Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.action_more))
                    }
                }
            }
        }
    }
}

/** Thumbnail with the video's length in its corner, or a note glyph for an audio-only file. */
@Composable
private fun DownloadThumbnail(item: DownloadItem) {
    val extras = MaterialTheme.fyiExtras
    Box(
        Modifier.size(Sizes.thumbWidth, Sizes.thumbHeight).clip(RoundedCornerShape(Radius.m)).background(extras.surface3),
        contentAlignment = Alignment.Center,
    ) {
        // Same fallback ResultsList.kt's ResultRow uses for a Library/History row with no
        // stored thumbnail -- youtubeThumbnailFor no-ops for a non-YouTube pageUrl.
        val thumbnailUrl = item.ref.thumbnailUrl ?: youtubeThumbnailFor(item.ref.pageUrl)
        if (item.audioOnly) {
            Text(stringResource(R.string.download_glyph_audio), style = MaterialTheme.typography.headlineSmall, color = extras.icons.audio)
        } else if (thumbnailUrl != null) {
            AsyncImage(model = thumbnailUrl, contentDescription = null, modifier = Modifier.fillMaxSize())
        }
        item.ref.durationSeconds?.let { seconds ->
            Text(
                formatDuration(seconds),
                style = MaterialTheme.typography.labelSmall.merge(NumeralStyle),
                color = extras.onVideo,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(4.dp)
                    .clip(RoundedCornerShape(Radius.xs))
                    .background(extras.videoScrim)
                    .padding(horizontal = 4.dp),
            )
        }
    }
}

/** Whether the finished file is in the user's folder yet. Nothing when no folder is picked. */
@Composable
private fun FolderTag(folderCopy: FolderCopy?) {
    val extras = MaterialTheme.fyiExtras
    when (folderCopy) {
        FolderCopy.Copied -> StateTag(stringResource(R.string.downloads_tag_in_folder), extras.positive, MaterialTheme.colorScheme.surface)
        is FolderCopy.Copying -> StateTag(
            stringResource(R.string.downloads_tag_copying, (folderCopy.fraction * 100).roundToInt()),
            extras.warning,
            extras.onWarning,
        )
        FolderCopy.Failed -> StateTag(stringResource(R.string.downloads_tag_copy_failed), MaterialTheme.colorScheme.error, MaterialTheme.colorScheme.onError)
        null -> Unit
    }
}

/** A small filled label before the status line. Colour goes on a tag, not on body text. */
@Composable
private fun StateTag(text: String, fill: Color, ink: Color) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = ink,
        maxLines = 1,
        modifier = Modifier
            .padding(end = 6.dp)
            .clip(RoundedCornerShape(Radius.xs))
            .background(fill)
            .padding(horizontal = 4.dp, vertical = 1.dp),
    )
}

/** Pause, Resume or Retry: one outlined round button, the row's main action. */
@Composable
private fun RoundAction(label: String, onClick: () -> Unit, glyph: @Composable () -> Unit) {
    OutlinedIconButton(
        onClick = onClick,
        modifier = Modifier.size(Sizes.touchTarget).semantics { contentDescription = label },
    ) { glyph() }
}

@Composable
private fun RemoveButton(onRemove: () -> Unit) {
    IconButton(onClick = onRemove) {
        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.downloads_cancel_title))
    }
}

private fun progressFraction(item: DownloadItem): Float =
    if (item.totalBytes > 0) (item.bytesDownloaded.toFloat() / item.totalBytes).coerceIn(0f, 1f) else 0f

/** Words in the UI face, numbers in the numeral face, joined with a middle dot. */
private fun statusText(word: String?, numbers: List<String>): AnnotatedString = buildAnnotatedString {
    if (word != null) append(word)
    numbers.forEachIndexed { index, number ->
        if (word != null || index > 0) append(" · ")
        withStyle(SpanStyle(fontFamily = NumeralFontFamily)) { append(number) }
    }
}

/** "42%" and "88 MB of 210 MB" (or just the bytes while the total is unknown). */
@Composable
private fun amountSoFar(item: DownloadItem): List<String> {
    val percent = "${(progressFraction(item) * 100).roundToInt()}%"
    if (item.totalBytes <= 0) return listOf(formatBytes(item.bytesDownloaded))
    return listOf(percent, stringResource(R.string.downloads_progress_of, formatBytes(item.bytesDownloaded), formatBytes(item.totalBytes)))
}

@Composable
private fun statusLine(item: DownloadItem, error: String?, liveProgress: DownloadProgress?): AnnotatedString {
    return when (item.state) {
        DownloadState.QUEUED -> statusText(stringResource(R.string.downloads_state_queued), emptyList())
        DownloadState.RUNNING -> {
            val speed = liveProgress?.speedBytesPerSecond?.takeIf { it > 0 }
                ?.let { stringResource(R.string.downloads_speed, formatBytes(it.toLong())) }
            val remaining = liveProgress?.etaSeconds?.takeIf { it > 0 }
                ?.let { stringResource(R.string.downloads_time_left, formatDuration(it.toInt())) }
            statusText(null, amountSoFar(item) + listOfNotNull(speed, remaining))
        }
        DownloadState.PAUSED -> statusText(stringResource(R.string.downloads_state_paused), amountSoFar(item))
        DownloadState.WAITING_NETWORK -> statusText(stringResource(R.string.downloads_state_waiting), amountSoFar(item))
        // Quality and size only. The download's own wall-clock time read like the video's length.
        DownloadState.COMPLETED -> {
            val size = if (item.totalBytes > 0) formatBytes(item.totalBytes) else null
            statusText(null, listOfNotNull(item.qualityLabel?.takeIf { !item.audioOnly }, size))
        }
        DownloadState.FAILED -> AnnotatedString(error ?: stringResource(R.string.downloads_state_failed))
    }
}

// internal, not private: [DownloadQualityDialog] (same package) formats approximate sizes too.
internal fun formatBytes(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val units = listOf("KB", "MB", "GB")
    var value = bytes / 1024.0
    var unitIndex = 0
    while (value >= 1024 && unitIndex < units.lastIndex) {
        value /= 1024
        unitIndex++
    }
    return "%.1f %s".format(value, units[unitIndex])
}

/**
 * Hand a finished download to an app the user picks from the chooser. The file lives in this app's own
 * external files dir, so it can only cross a process boundary as a content:// Uri with a
 * read grant — ACTION_VIEW on a file:// Uri throws FileUriExposedException on this targetSdk.
 */
private fun openDownloadedFile(context: Context, filePath: String?) {
    val file = filePath?.let(::File)
    if (file == null || !file.exists()) {
        Toast.makeText(context, context.getString(R.string.downloads_file_missing), Toast.LENGTH_LONG).show()
        return
    }
    try {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "video/*")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(intent, null))
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(context, context.getString(R.string.downloads_no_app), Toast.LENGTH_LONG).show()
    } catch (e: IllegalArgumentException) {
        // getUriForFile throws when the file sits outside every declared provider root.
        Toast.makeText(context, context.getString(R.string.downloads_cannot_open), Toast.LENGTH_LONG).show()
    }
}

/** The states that belong in the Downloading section: started or waiting to, not yet a file. */
private val UNFINISHED_STATES = setOf(
    DownloadState.QUEUED,
    DownloadState.RUNNING,
    DownloadState.PAUSED,
    DownloadState.WAITING_NETWORK,
)

/** Same content:// route as [openDownloadedFile], handed to the share sheet instead of a viewer. */
private fun shareDownloadedFile(context: Context, filePath: String?) {
    val file = filePath?.let(::File)
    if (file == null || !file.exists()) {
        Toast.makeText(context, context.getString(R.string.downloads_file_missing), Toast.LENGTH_LONG).show()
        return
    }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    val intent = Intent(Intent.ACTION_SEND)
        .setType("video/*")
        .putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    context.startActivity(Intent.createChooser(intent, null))
}
