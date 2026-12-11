package com.fyiplayer.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import coil.compose.AsyncImage
import com.fyiplayer.app.R
import com.fyiplayer.app.ui.theme.NumeralStyle
import com.fyiplayer.app.ui.theme.Radius
import com.fyiplayer.app.ui.theme.Sizes
import com.fyiplayer.app.ui.theme.Spacing
import com.fyiplayer.app.ui.theme.fyiExtras
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fyiplayer.app.core.Listing
import com.fyiplayer.app.core.SourceRegistry
import com.fyiplayer.app.core.VideoDetail
import com.fyiplayer.app.core.VideoRef
import com.fyiplayer.app.data.repo.HistoryRepository
import com.fyiplayer.app.download.DownloadOption
import com.fyiplayer.app.player.PlaybackSession
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.text.NumberFormat
import kotlin.math.roundToInt

/**
 * Pinned player header + metadata + related (DESIGN.md §5). [pageUrl] is the decoded canonical
 * page URL from the `detail/{pageUrl}` route; the full [VideoRef] a list row already had comes
 * from [RefCache] when available, so the header isn't blank while the network resolve is in
 * flight. [playerSurface] is a slot: the live playback surface is owned by a parallel unit of
 * work and is never imported here.
 *
 * Fullscreen is owned HERE, not by the player slot: this screen is the one that knows the LAYOUT
 * fullscreen implies (skip the whole page, render only the player at full size), and a player
 * composable one layer down can't make that call for its own parent. [FullscreenChrome] (same
 * package, `ui/AppScaffold.kt`) is told about it explicitly, and back exits fullscreen before it
 * ever reaches the nav back stack.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(
    pageUrl: String,
    returning: Boolean,
    onOpenDetail: (VideoRef) -> Unit,
    onOpenListing: (Listing) -> Unit,
    onOpenShorts: (List<VideoRef>, Int) -> Unit,
    onBack: () -> Unit,
    playerSurface: @Composable (ref: VideoRef, fullscreen: Boolean, onToggleFullscreen: () -> Unit, similarSuggestion: VideoRef?) -> Unit = { _, _, _, _ -> },
) {
    val app = rememberFyiApp()
    val similarLayout by app.prefs.similarLayout.collectAsStateWithLifecycle(initialValue = HomeLayout.FULL_CARD)
    val ref = remember(pageUrl) { RefCache.getOrBare(pageUrl) }
    val source = remember(pageUrl) { SourceRegistry.bySourceId(ref.sourceId) }
    val tabsVm: DetailTabsViewModel = viewModel()
    val showCommentsTab = source?.providesComments == true
    // Held by tabsVm, not remember(pageUrl): this composable restarts on every back-return from a
    // deeper Similar hop, which refetched the detail and recorded history again.
    val detail = remember(tabsVm.detail, ref) { tabsVm.detail ?: VideoDetail(ref) }
    // Gates the SIMILAR fetch below: Similar reads detail.related, which is only meaningful once
    // this resolves (success or fallback placeholder) -- firing earlier would search on an empty
    // related list and latch (similarLoadedFor), so the real related list would never load.
    val detailLoaded = tabsVm.detailLoaded
    var actionSheetRef by remember(pageUrl) { mutableStateOf<VideoRef?>(null) }
    // NOT keyed on pageUrl: this screen's own lifetime is the right scope for it, not a per-video
    // reset. Toggled by the player slot's own fullscreen button, or by the BackHandler below.
    var fullscreen by remember { mutableStateOf(false) }
    // Words for the pill under the action row. The text is kept after the timer hides the pill,
    // so the fade-out still shows what was said; visibility is a separate flag for that reason.
    var actionMessage by remember { mutableStateOf<ActionMessage?>(null) }
    var actionMessageVisible by remember { mutableStateOf(false) }
    LaunchedEffect(actionMessage) {
        if (actionMessage == null) return@LaunchedEffect
        actionMessageVisible = true
        delay(ACTION_MESSAGE_MILLIS)
        actionMessageVisible = false
    }
    // Y values in the root Box's coordinate space. They are written from layout callbacks, not
    // composition, so a scroll moves the pill without recomposing this screen. The pill is hidden
    // while the action row is above the list's top edge: the row is scrolled out, and the pill
    // would otherwise sit over the header.
    var rootTopPx by remember { mutableFloatStateOf(0f) }
    var listTopPx by remember { mutableFloatStateOf(0f) }
    var actionRowBottomPx by remember { mutableFloatStateOf(0f) }
    val actionMessageInView by remember { derivedStateOf { actionRowBottomPx > listTopPx } }

    BackHandler(enabled = fullscreen) { fullscreen = false }
    // AppScaffold reads this to drop the nav bar and its inset padding for exactly as long as
    // fullscreen lasts — restored on every exit path, including this composable leaving
    // composition outright (e.g. navigating away without explicitly toggling back first).
    // Decide on the key, never re-read `fullscreen` inside onDispose: by the time the old effect
    // disposes the state already reads false, so a guard there skipped the release and the claim
    // leaked (nav bar gone + page under the status bar on every route after a fullscreen exit).
    DisposableEffect(fullscreen) {
        if (!fullscreen) return@DisposableEffect onDispose {}
        FullscreenChrome.acquire()
        onDispose { FullscreenChrome.release() }
    }

    // Being on a watch page means "this page's video plays": on every entry -- fresh open OR
    // back-return from deeper in a Similar chain -- a session playing anything else switches
    // here. The old once-per-nav-entry latch left the deeper video running over this page's
    // description (user-reported mismatch). Same-video re-entry stays a no-op, so reopening the
    // mini player's detail never restarts it; error state replays (retry-on-reopen).
    // The first start of this page's video is a fresh open (saved position offered); every later
    // entry is a return to it and resumes where it was left. Saveable: it must outlive the back
    // stack and process restore, where this composable is built anew.
    // Compares the queue slot, not `current`: play() clears `current` until its resolve lands, so a
    // queue started just before navigating here would otherwise be replaced by this one video.
    // A page put back under the mini player's video counts as started: its video played before.
    var startedOnce by rememberSaveable { mutableStateOf(returning) }
    LaunchedEffect(pageUrl) {
        val st = PlaybackSession.state.value
        if (st.queue.getOrNull(st.index)?.pageUrl != ref.pageUrl || st.error != null) {
            if (startedOnce) PlaybackSession.playContinuing(ref) else PlaybackSession.play(listOf(ref), 0)
        }
        startedOnce = true
    }

    // Playback moved to another video without a page tap (autoplay, auto-advance, Next / Previous):
    // open that video's page so the page and the player never disagree. Keyed on the counter, not
    // on `current`, so a user tapping a Similar row (which already navigates) can't double-push.
    LaunchedEffect(pageUrl) {
        PlaybackSession.state.map { it.videoMoves }.drop(1).distinctUntilChanged().collect {
            // queue[index], not `current`: play() publishes the queue synchronously but `current`
            // only once the resolve lands, and the counter bumps right after play().
            val st = PlaybackSession.state.value
            val cur = st.queue.getOrNull(st.index) ?: return@collect
            if (cur.pageUrl != pageUrl) onOpenDetail(cur)
        }
    }

    LaunchedEffect(pageUrl) { tabsVm.ensureDetailLoaded(source, ref) }

    // Recorded once the enriched ref has a real title, and only when the setting is on -- the
    // setting must actually do something, or it's a lying row in Settings.
    LaunchedEffect(detail) {
        if (detail.ref.title.isNotBlank() && app.prefs.recordWatchHistory.first() && tabsVm.claimHistoryRecord()) {
            HistoryRepository(app.database.watchHistoryDao()).record(detail.ref)
        }
    }

    val shownRef = detail.ref.takeIf { it.title.isNotBlank() } ?: ref
    // A bare-URL open (share) started playback with title="" -- hand the enriched ref to the
    // session so the mini player / notification stop showing an empty title.
    LaunchedEffect(shownRef) { if (shownRef.title.isNotBlank()) PlaybackSession.updateCurrentMeta(shownRef) }
    // Keyed on the page the player plays (shownRef), so the player only applies these when that
    // page is the one playing. Runs before Play too; the session holds them until then.
    LaunchedEffect(shownRef.pageUrl, detail.chapters) {
        PlaybackSession.setChapters(shownRef.pageUrl, detail.chapters)
    }

    // Only the selected tab fetches, and only once per video -- ensureXLoaded is idempotent
    // (DetailTabsViewModel), so re-running this on every recomposition (e.g. re-entering from
    // fullscreen) never refetches. Similar waits on detailLoaded so it sees the real
    // detail.related instead of firing early on an empty list and latching onto a search fallback
    // for good; Comments doesn't need detail at all. Keeps loading even while fullscreen so
    // content is ready the moment the user exits it.
    LaunchedEffect(tabsVm.selectedTab, shownRef.pageUrl, shownRef.title, detailLoaded) {
        when (tabsVm.selectedTab) {
            DetailTab.SIMILAR -> if (detailLoaded && shownRef.title.isNotBlank()) {
                tabsVm.ensureSimilarLoaded(source, shownRef, detail.related)
            }
            DetailTab.DESCRIPTION -> {} // reads straight off `detail`, already fetched above
            DetailTab.COMMENTS -> if (showCommentsTab) tabsVm.ensureCommentsLoaded(source, shownRef)
        }
    }

    // Fullscreen: render ONLY the player, full size -- the top bar, metadata and related list are
    // not composed at all, so there is nothing left for AppScaffold's own chrome to compete with
    // for screen edges.
    // The Similar list is loaded per entry, so this is the page's own top suggestion. Empty until the
    // Similar tab's fetch lands, which leaves the player's Next disabled rather than guessing.
    val similarSuggestion = tabsVm.similarItems.firstOrNull { !it.isShort }
    if (fullscreen) {
        playerSurface(shownRef, true, { fullscreen = false }, similarSuggestion)
        return
    }

    // No top bar (neither YouTube nor PipePipe has one): the title lives once, under the video,
    // and close/minimise are the player's own top-left buttons. Scaffold still pads the status bar.
    Scaffold { padding ->
        // Shared root for the page and the message pill: the pill is drawn after the Column, so it
        // sits on top of the list, and it is positioned against this Box's own top edge.
        Box(Modifier.fillMaxSize().padding(padding).onGloballyPositioned { rootTopPx = it.positionInRoot().y }) {
            Column(Modifier.fillMaxSize()) {
                // A fixed-height pinned header (not LazyColumn item 0): it never scrolls away and is
                // never recycled by scroll, so the player surface underneath keeps its identity.
                val headerHeight = LocalConfiguration.current.screenWidthDp.dp * 9 / 16
                Box(Modifier.fillMaxWidth().height(headerHeight).background(MaterialTheme.colorScheme.surfaceVariant)) {
                    playerSurface(shownRef, false, { fullscreen = true }, similarSuggestion)
                }

                LazyColumn(
                    Modifier.fillMaxWidth().weight(1f).onGloballyPositioned { listTopPx = it.positionInRoot().y },
                ) {
                    item {
                        // Long-press opens the same action sheet Similar rows use (below) -- picked
                        // over a 5th action-row column so "Download subtitles" doesn't squeeze Like/
                        // Save/Download/Share; tap is a no-op since the title has nowhere else to go.
                        Text(
                            shownRef.title,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier
                                .combinedClickable(onClick = {}, onLongClick = { actionSheetRef = shownRef })
                                .padding(start = Spacing.pageMargin, end = Spacing.pageMargin, top = 10.dp),
                        )
                    }
                    // Before detail() lands (or when it fails), the ref itself often already knows the
                    // channel URL (listings + playlist rows persist it) -- link from that instead of
                    // degrading to plain text for the whole wait.
                    val uploaderListing = detail.uploader ?: shownRef.uploaderUrl?.let {
                        Listing(sourceId = shownRef.sourceId, kind = Listing.Kind.CHANNEL, key = it, title = shownRef.uploader ?: "")
                    }
                    item {
                        when {
                            uploaderListing != null -> ChannelRow(
                                channel = uploaderListing,
                                handle = detail.uploaderHandle,
                                subscriberCount = detail.uploaderSubscriberCount,
                                tabsVm = tabsVm,
                                onOpen = { onOpenListing(uploaderListing) },
                            )
                            shownRef.uploader != null -> Text(
                                shownRef.uploader,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(horizontal = Spacing.pageMargin, vertical = Spacing.s8),
                            )
                        }
                    }
                    item {
                        val meta = listOfNotNull(
                            detail.viewCount?.let { pluralStringResource(R.plurals.detail_meta_views, it.toPluralQuantity(), formatCount(it)) }
                                ?: shownRef.viewCountText,
                            detail.likeCount?.let { pluralStringResource(R.plurals.detail_meta_likes, it.toPluralQuantity(), formatCount(it)) },
                            detail.dislikeCount?.let { pluralStringResource(R.plurals.detail_meta_dislikes, it.toPluralQuantity(), formatCount(it)) },
                            detail.uploadDate?.let(::formatUploadDate),
                        ).joinToString(" · ")
                        if (meta.isNotBlank()) {
                            Text(
                                meta,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall.merge(NumeralStyle),
                                modifier = Modifier.padding(horizontal = Spacing.pageMargin, vertical = 4.dp),
                            )
                        }
                    }
                    item {
                        // SponsorBlock exceptions are per YouTube channel, so other sources get no toggle.
                        val sponsorChannelUrl = if (shownRef.sourceId == "youtube") uploaderListing?.key else null
                        VideoActionRow(
                            rememberVideoActions(shownRef),
                            likeCount = detail.likeCount,
                            sponsorChannelUrl = sponsorChannelUrl,
                            onMessage = { text -> actionMessage = ActionMessage(text) },
                            // Reports the row's bottom edge so the pill can float under it. Written on
                            // every placement, so it follows the row while the list scrolls.
                            modifier = Modifier.onGloballyPositioned { coordinates ->
                                actionRowBottomPx = coordinates.positionInRoot().y + coordinates.size.height
                            },
                        )
                    }
                    // Always at least SIMILAR + DESCRIPTION, so the tab row is never a bar with one
                    // option (the old showCommentsTab-only gate no longer applies).
                    item {
                        PrimaryTabRow(selectedTabIndex = tabsVm.selectedTab.ordinal, modifier = Modifier.padding(top = Spacing.s16)) {
                            Tab(
                                selected = tabsVm.selectedTab == DetailTab.SIMILAR,
                                onClick = { tabsVm.selectedTab = DetailTab.SIMILAR },
                                text = { Text(stringResource(R.string.detail_tab_similar)) },
                            )
                            Tab(
                                selected = tabsVm.selectedTab == DetailTab.DESCRIPTION,
                                onClick = { tabsVm.selectedTab = DetailTab.DESCRIPTION },
                                text = { Text(stringResource(R.string.detail_tab_description)) },
                            )
                            if (showCommentsTab) {
                                Tab(
                                    selected = tabsVm.selectedTab == DetailTab.COMMENTS,
                                    onClick = { tabsVm.selectedTab = DetailTab.COMMENTS },
                                    text = {
                                        Text(
                                            tabsVm.commentsCount?.let { stringResource(R.string.detail_tab_comments_count, it) }
                                                ?: stringResource(R.string.detail_tab_comments),
                                        )
                                    },
                                )
                            }
                        }
                    }
                    when (tabsVm.selectedTab) {
                        DetailTab.SIMILAR -> similarVideosSection(
                            results = tabsVm.similarItems,
                            layout = similarLayout,
                            loading = tabsVm.similarLoading,
                            error = tabsVm.similarError,
                            retryEnabled = !tabsVm.similarBlocked,
                            onRetry = { tabsVm.retrySimilar(source, shownRef, detail.related) },
                            // Just opens Detail -- Detail autoplays the single video (PipePipe queue
                            // model, CLAUDE.md), so a chain of Similar taps unwinds one video per back.
                            onClick = onOpenDetail,
                            onLongPress = { actionSheetRef = it },
                            onOpenShorts = onOpenShorts,
                        )
                        DetailTab.DESCRIPTION -> descriptionTabSection(detail, onOpenDetail, onOpenListing)
                        DetailTab.COMMENTS -> item {
                            CommentsSection(
                                comments = tabsVm.comments,
                                loading = tabsVm.commentsLoading,
                                error = tabsVm.commentsError,
                                retryEnabled = !tabsVm.commentsBlocked,
                                onRetry = { tabsVm.retryComments(source, shownRef) },
                                currentRef = detail.ref,
                                onOpenDetail = onOpenDetail,
                                onOpenListing = onOpenListing,
                                modifier = Modifier.padding(top = 10.dp),
                            )
                        }
                    }
                }
            }
            // Last child of the root Box, so it is drawn over the list and the tabs. It takes no
            // layout space, which is why the tabs never move while the message shows.
            AnimatedVisibility(
                visible = actionMessageVisible && actionMessageInView,
                modifier = Modifier.fillMaxWidth().offset {
                    IntOffset(0, (actionRowBottomPx - rootTopPx + Spacing.s8.toPx()).roundToInt())
                },
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    ActionMessagePill(actionMessage?.text.orEmpty())
                }
            }
        }
    }

    actionSheetRef?.let { target -> VideoActionSheet(target, onDismiss = { actionSheetRef = null }) }
}

/**
 * Like / Save (add to playlist) / Download / Share, plus the channel's SponsorBlock toggle when it
 * applies, as one row of icon buttons under the title (no Queue: the page's own video is already the
 * queue). The handlers are the ones [VideoActionSheet]'s long-press sheet uses ([VideoActions],
 * `ui/VideoActionSheet.kt`). Buttons spread evenly across the width, so the row never scrolls. Each
 * button's spoken label is its full name. Like shows the video's like count beside its icon, and
 * the Skips toggle and Like confirm with a short message under the row ([onMessage], shown by
 * [ActionMessagePill]). Like, Save and Share always carry their own icon colour; Like fills while
 * liked, read from [VideoActions.likedFlow], so a toggle from elsewhere is never stale. Download
 * takes its colour only once the video is downloaded ([VideoActions.downloadedFlow]).
 */
@Composable
private fun VideoActionRow(
    actions: VideoActions,
    likeCount: Long?,
    sponsorChannelUrl: String?,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val liked by actions.likedFlow.collectAsState(initial = false)
    val downloaded by actions.downloadedFlow.collectAsState(initial = false)
    var showPlaylistPicker by remember(actions.ref.pageUrl) { mutableStateOf(false) }
    val context = LocalContext.current
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val likeAddedMessage = stringResource(R.string.detail_like_added)
    val likeRemovedMessage = stringResource(R.string.detail_like_removed)
    val likeLabel = stringResource(if (liked) R.string.action_unlike else R.string.action_like)
    val saveLabel = stringResource(R.string.action_add_to_playlist)
    val downloadLabel = stringResource(R.string.action_download)
    val shareLabel = stringResource(R.string.action_share)
    // Theme F: each action icon has its own fixed colour; state shows in the glyph (filled heart).
    val icons = MaterialTheme.fyiExtras.icons
    val likeTint = icons.like

    Row(
        modifier.fillMaxWidth().padding(horizontal = Spacing.pageMargin, vertical = Spacing.s8),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Not an IconButton: its fixed 40 dp state layer would clip the count beside the icon.
        Row(
            Modifier
                .defaultMinSize(minWidth = Sizes.touchTarget, minHeight = Sizes.touchTarget)
                .clickable {
                    actions.toggleLike(liked)
                    // The message names the state the tap switches to, so it is chosen from the current value.
                    onMessage(if (liked) likeRemovedMessage else likeAddedMessage)
                }
                .semantics { contentDescription = likeLabel },
            horizontalArrangement = Arrangement.spacedBy(Spacing.s8, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                if (liked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                contentDescription = null,
                tint = likeTint,
                modifier = Modifier.size(Sizes.icon),
            )
            if (likeCount != null) {
                Text(formatCount(likeCount), color = likeTint, style = MaterialTheme.typography.labelLarge.merge(NumeralStyle))
            }
        }
        IconButton(
            onClick = { showPlaylistPicker = true },
            modifier = Modifier.semantics { contentDescription = saveLabel },
        ) {
            SaveGlyph(tint = icons.save, size = Sizes.icon)
        }
        // Neutral like the others; accent colour only once the file is saved, as Like does.
        IconButton(
            onClick = { actions.startDownload() },
            modifier = Modifier.semantics { contentDescription = downloadLabel },
        ) {
            DownloadTrayGlyph(tint = if (downloaded) icons.download else onSurfaceVariant, size = Sizes.icon)
        }
        IconButton(
            onClick = { actions.share() },
            modifier = Modifier.semantics { contentDescription = shareLabel },
        ) {
            Icon(Icons.Filled.Share, contentDescription = null, tint = icons.share, modifier = Modifier.size(Sizes.icon))
        }
        SponsorChannelToggle(sponsorChannelUrl, onMessage = onMessage)
    }

    if (showPlaylistPicker) {
        PlaylistPickerDialog(ref = actions.ref, playlists = actions.playlists, onDismiss = { showPlaylistPicker = false })
    }
    actions.downloadPicker?.let { state ->
        DownloadQualityDialog(
            state = state,
            onSelect = { option: DownloadOption -> actions.confirmDownload(option) { message -> showToast(context, message) } },
            onSubtitles = { actions.downloadSubtitles() },
            onDismiss = { actions.dismissDownloadPicker() },
        )
    }
}

/** One message on screen. A plain class, not a data class: each tap makes a new instance, so a
 *  repeat of the same words still changes the state and restarts the timer. */
internal class ActionMessage(val text: String)

/** Long enough to read a four-word message, short enough not to linger over the tabs. */
internal const val ACTION_MESSAGE_MILLIS = 2000L

/** The short confirmation under the action row. Inverse colours make it read as a passing
 *  message rather than page content; [liveRegion] makes TalkBack read each new text aloud. */
@Composable
internal fun ActionMessagePill(text: String) {
    Surface(
        shape = RoundedCornerShape(Radius.s),
        color = MaterialTheme.colorScheme.inverseSurface,
        contentColor = MaterialTheme.colorScheme.inverseOnSurface,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            modifier = Modifier
                .padding(horizontal = Spacing.s16, vertical = Spacing.s8)
                .semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}

/** `material-icons-core` has neither a bookmark nor a download glyph (CLAUDE.md's own gotcha);
 *  drawn by hand the same way the player's Pause/Skip/Fullscreen glyphs solve the same gap
 *  (`player/PlayerOverlays.kt`). */
@Composable
private fun SaveGlyph(tint: Color, size: Dp = Sizes.iconSmall, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val path = Path().apply {
            moveTo(w * 0.22f, h * 0.06f)
            lineTo(w * 0.78f, h * 0.06f)
            lineTo(w * 0.78f, h * 0.95f)
            lineTo(w * 0.5f, h * 0.72f)
            lineTo(w * 0.22f, h * 0.95f)
            close()
        }
        drawPath(path, tint, style = Stroke(width = w * 0.09f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun DownloadTrayGlyph(tint: Color, size: Dp = Sizes.iconSmall, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = w * 0.09f
        drawLine(tint, Offset(w * 0.5f, h * 0.08f), Offset(w * 0.5f, h * 0.6f), stroke, cap = StrokeCap.Round)
        val arrow = Path().apply {
            moveTo(w * 0.26f, h * 0.42f)
            lineTo(w * 0.5f, h * 0.68f)
            lineTo(w * 0.74f, h * 0.42f)
        }
        drawPath(arrow, tint, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawLine(tint, Offset(w * 0.14f, h * 0.88f), Offset(w * 0.86f, h * 0.88f), stroke, cap = StrokeCap.Round)
    }
}

/** Plural rules only need the small counts to pick a form; clamp so a huge count cannot overflow. */
/**
 * YouTube-style channel row under the title. Avatar and name open the channel page; the bell
 * toggles the subscription. The second line lists only what the platform published.
 */
@Composable
private fun ChannelRow(
    channel: Listing,
    handle: String?,
    subscriberCount: Long?,
    tabsVm: DetailTabsViewModel,
    onOpen: () -> Unit,
) {
    val subscribed by remember(channel.key) { tabsVm.isSubscribed(channel.key) }.collectAsState(initial = false)
    val subscriberText = subscriberCount?.takeIf { it >= 0 }?.let { stringResource(R.string.results_subscribers, compactCount(it)) }
    val detailLine = listOfNotNull(handle?.takeIf { it.isNotBlank() }, subscriberText).joinToString(" · ")
    Row(
        Modifier.fillMaxWidth().padding(start = Spacing.pageMargin, end = Spacing.s8),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.weight(1f).clickable(onClick = onOpen).padding(vertical = Spacing.s8),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ChannelAvatar(channel)
            Column(Modifier.padding(start = Spacing.s16)) {
                Text(
                    channel.title,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (detailLine.isNotEmpty()) {
                    Text(
                        detailLine,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        IconButton(onClick = { tabsVm.toggleSubscription(channel) }) {
            Icon(
                if (subscribed) Icons.Filled.Notifications else Icons.Outlined.Notifications,
                contentDescription = stringResource(if (subscribed) R.string.action_unsubscribe else R.string.action_subscribe),
                tint = if (subscribed) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Round avatar; until an image URL is known, the channel's first letter on a flat circle. */
@Composable
private fun ChannelAvatar(channel: Listing) {
    Box(
        Modifier.size(Spacing.s40).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        val avatarUrl = channel.thumbnailUrl
        if (avatarUrl != null) {
            AsyncImage(
                model = avatarUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Text(
                channel.title.take(1).uppercase(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.titleMedium,
            )
        }
    }
}

private fun Long.toPluralQuantity(): Int = coerceAtMost(Int.MAX_VALUE.toLong()).toInt()

private fun formatCount(n: Long): String = NumberFormat.getIntegerInstance().format(n)

/** yt-dlp's `upload_date` is `YYYYMMDD`; anything else (or a parse miss) is shown as-is rather
 *  than guessed at. */
private fun formatUploadDate(input: String): String {
    // Two shapes reach here: yt-dlp's "20260805" and NewPipe's ISO-8601
    // "2026-08-05T04:00:27-07:00". Reduce the second to the first, then one code path.
    val raw = if (input.length >= 10 && input[4] == '-' && input[7] == '-') {
        input.take(10).replace("-", "")
    } else {
        input
    }
    if (raw.length != 8 || raw.any { !it.isDigit() }) return input
    val year = raw.substring(0, 4)
    val month = raw.substring(4, 6).toIntOrNull() ?: return input
    val day = raw.substring(6, 8).toIntOrNull() ?: return input
    val months = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
    val name = months.getOrNull(month - 1) ?: return input
    return "$name $day, $year"
}
