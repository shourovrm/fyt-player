@file:androidx.annotation.OptIn(UnstableApi::class)

package com.fyiplayer.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.media3.common.util.UnstableApi
import com.fyiplayer.app.R
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fyiplayer.app.core.Listing
import com.fyiplayer.app.core.SourceRegistry
import com.fyiplayer.app.core.VideoRef
import com.fyiplayer.app.player.CAPTIONS_AT_TOP
import com.fyiplayer.app.player.CaptionSize
import com.fyiplayer.app.player.PlaybackSession
import com.fyiplayer.app.player.SharedVideoSurface
import com.fyiplayer.app.player.asActivity
import com.fyiplayer.app.player.setKeepScreenOn
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

/**
 * The Shorts tab: a thumbnail grid first, not an immediately-playing pager. Tapping a tile opens
 * the full-screen vertical pager (DESIGN.md §5) at that tile, swipe still moves between clips,
 * and back returns to the grid at the same scroll position. Grid vs. pager is local state on
 * [ShortsViewModel] rather than a second nav route -- the NavHost lives in `AppShell.kt`, out of
 * this task's allowed files -- so [BackHandler] below intercepts the system back button only
 * while the pager is showing.
 *
 * Playback goes through the one process-scoped [PlaybackSession] -- this file owns no player and
 * no resolver of its own, only the grid/pager <-> session bookkeeping.
 *
 * The feed itself is composed here, not by any [com.fyiplayer.app.core.VideoSource]: YouTube
 * publishes no global shorts feed (source/youtube/YoutubeSource.kt), so [ShortsViewModel] unions
 * the shorts tab of every subscribed channel instead -- see [ShortsFeed.kt], same shape as
 * [HomeFeed.kt]'s watch-history feed.
 *
 * The pager reuses [FullscreenChrome] — the same seam `DetailScreen`'s fullscreen zoom uses — so
 * `AppScaffold` drops the nav bar and its system-bar inset padding for exactly as long as the
 * pager is showing, and hides the mini player/queue bar too (`AppScaffold.isFullPlayerRoute`).
 * The grid gets both back the moment `showPlayer` flips false, same as any other listing route.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShortsScreen(onOpenDetail: (String) -> Unit, onOpenChannel: (Listing) -> Unit, onOpenSettings: () -> Unit) {
    val app = rememberFyiApp()
    val vm: ShortsViewModel = viewModel()
    val enabledIds by app.prefs.enabledSources.collectAsStateWithLifecycle(initialValue = emptySet())
    // Every enabled, browsable source -- not shortsSourcesFor: no source needs to opt into a global
    // shorts feed anymore, the feed is composed per subscribed channel regardless.
    val sources = remember(enabledIds) { SourceRegistry.browseSourcesFor(enabledIds) }

    LaunchedEffect(sources) { vm.loadFeedIfNeeded(sources) }
    // Minimised from a Detail opened out of the pager: show the grid. Set during composition, not
    // in an effect, because the pager would otherwise compose for one frame and restart its clips
    // over the minimised video.
    if (vm.showPlayer && MinimizedTrail.active) vm.showPlayer = false

    // Hoisted above the grid/pager branch below, not inside it: a `remember` inside a
    // conditionally-composed branch is torn down every time that branch stops composing, which
    // would reset the grid's scroll position on every trip into the pager and back.
    val gridState = rememberLazyGridState()
    val scope = rememberCoroutineScope()
    var actionSheetRef by remember { mutableStateOf<VideoRef?>(null) }
    // Back out of the pager stops playback too: a vertical clip must not keep playing into the
    // mini player, which would reopen it in the landscape detail player with no swipe navigation.
    BackHandler(enabled = vm.showPlayer) { vm.showPlayer = false; PlaybackSession.closeShorts() }

    val feed = vm.feed
    // Channels land one by one and newer clips are inserted above older ones. A keyed grid keeps
    // its first visible tile in place, so it would scroll the newest clips off-screen above it.
    // Must run before the grid measures the new list.
    if (feed.loading && gridState.firstVisibleItemIndex == 0) gridState.requestScrollToItem(0)
    // The app bar is part of the grid, not the pager: the pager is full-bleed and must reach every edge.
    Column(Modifier.fillMaxSize()) {
        if (!vm.showPlayer) {
            TopAppBar(
                title = { Text(stringResource(R.string.shorts_title), style = MaterialTheme.typography.titleLarge) },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.shell_tab_settings))
                    }
                },
            )
        }
        Box(Modifier.weight(1f)) {
            when {
                sources.isEmpty() -> EmptyStateScreen(
                    title = stringResource(R.string.shorts_title),
                    message = stringResource(R.string.home_no_sources),
                )
                // Items first: the pager is the ONLY branch that may reach ShortsPager, so it can never be
                // composed with an empty list (rememberPagerState would coerce into an empty range).
                feed.items.isNotEmpty() -> if (vm.showPlayer) {
                    ShortsPager(
                        items = feed.items,
                        page = vm.pagerPage,
                        onPageChange = { vm.pagerPage = it },
                        onOpenDetail = onOpenDetail,
                        onOpenChannel = onOpenChannel,
                        onLoadMore = vm::loadMore,
                        onPageSettled = vm::recordShown,
                    )
                } else {
                    PullToRefreshBox(
                        isRefreshing = feed.loading,
                        onRefresh = {
                            vm.pagerPage = 0
                            vm.refreshFeed(sources)
                            // The hoisted grid state would otherwise restore the old scroll offset over
                            // a feed that is new from its first item.
                            scope.launch { gridState.scrollToItem(0) }
                        },
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        ShortsGrid(
                            items = feed.items,
                            gridState = gridState,
                            onOpenPlayer = { tapped, paintedIndex ->
                                vm.pagerPage = pagerPageForTap(vm.feed.items, tapped.pageUrl, paintedIndex)
                                MinimizedTrail.parkForShorts()
                                vm.showPlayer = true
                            },
                            onLongPress = { actionSheetRef = it },
                            hasMore = feed.hasMore,
                            loadingMore = feed.loadingMore,
                            exhausted = feed.exhausted,
                            onLoadMore = vm::loadMore,
                        )
                    }
                }
                !feed.loaded -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                // Onboarding, not an error: nothing has gone wrong, there's just nothing to build a feed from yet.
                feed.loaded && !feed.hasSubscriptions -> EmptyStateScreen(
                    title = stringResource(R.string.shorts_empty_no_subscriptions),
                )
                // A fetch failure is NOT evidence that a channel posts no shorts — say which happened.
                feed.loaded && feed.items.isEmpty() && feed.failedChannels > 0 -> EmptyStateScreen(
                    title = if (feed.channelsWithoutShorts == 0) {
                        stringResource(R.string.shorts_failed_all)
                    } else {
                        pluralStringResource(R.plurals.shorts_failed_some, feed.failedChannels, feed.failedChannels)
                    },
                )
                else -> EmptyStateScreen(
                    title = stringResource(R.string.shorts_empty),
                )
            }
        }
    }

    // Grid long-press -> the same shared action sheet every other result row in the app opens.
    actionSheetRef?.let { ref -> VideoActionSheet(ref, onDismiss = { actionSheetRef = null }) }
}

/** [page]/[onPageChange] are hoisted (ShortsViewModel here, route-local state in
 *  [ShortsPlayerScreen]) so the same pager serves both the Shorts tab and any shorts listing. */
@Composable
internal fun ShortsPager(
    items: List<VideoRef>,
    page: Int,
    onPageChange: (Int) -> Unit,
    onOpenDetail: (String) -> Unit,
    onOpenChannel: (Listing) -> Unit,
    /** Called when the swipe nears the end of [items]; no-op for finite listings (channel tab). */
    onLoadMore: () -> Unit = {},
    /** Called with the clip the pager has settled on. Default no-op: the Shorts channel-tab route
     *  passes nothing, so its clips are not written to watch history. */
    onPageSettled: (VideoRef) -> Unit = {},
) {
    val playerState by PlaybackSession.state.collectAsState()
    val captionSize by rememberFyiApp().prefs.captionSizeShorts.collectAsStateWithLifecycle(initialValue = CaptionSize.DEFAULT)
    val pagerState = rememberPagerState(initialPage = page.coerceIn(0, items.size - 1)) { items.size }

    // This composable's own lifetime IS "the pager is showing" -- ShortsScreen only reaches this
    // branch while vm.showPlayer is true. Same DisposableEffect shape as DetailScreen's fullscreen
    // toggle: restored false on every exit path, including leaving the Shorts tab entirely.
    DisposableEffect(Unit) {
        FullscreenChrome.acquire()
        onDispose { FullscreenChrome.release() }
    }

    // Same contract as PlayerScreen: hold the screen awake only while actually playing. Without
    // this the display timed out mid-short — the detail player was setKeepScreenOn's only caller.
    val activity = LocalContext.current.asActivity()
    DisposableEffect(playerState.isPlaying) {
        activity?.let { setKeepScreenOn(it, playerState.isPlaying) }
        onDispose { activity?.let { setKeepScreenOn(it, false) } }
    }

    // Start (or resync) the shared session on this feed. A returning composition -- nav back from
    // Detail with nothing else having taken the player -- finds the same queue already loaded and
    // is a no-op; clips the feed gained since are appended (matched by page URL: the feed
    // re-orders as channels land, so "the tail" is not the new part), never re-played from the top.
    LaunchedEffect(items) {
        if (items.isEmpty()) return@LaunchedEffect
        val sessionQueue = PlaybackSession.state.value.queue
        if (!sessionHoldsFeed(sessionQueue, items)) {
            PlaybackSession.play(items, page.coerceIn(items.indices))
            return@LaunchedEffect
        }
        feedItemsMissingFromSession(sessionQueue, items).forEach { PlaybackSession.enqueue(it) }
    }

    // Swipe -> playback. The pager is what the user's finger drives; skipNext/skipPrevious reuse
    // whatever PlaybackSession already resolved one ahead, playAt re-resolves for a farther fling.
    LaunchedEffect(pagerState, items) {
        snapshotFlow { pagerState.settledPage }.collect { page ->
            onPageChange(page)
            onPageSettled(items[page])
            // Near the tail: ask for more. The pageCount lambda above reads items.size live, so
            // appended clips extend the pager in place; LaunchedEffect(items) enqueues them.
            if (page >= items.size - 3) onLoadMore()
            // The session index of THIS page's clip, by page URL -- page N is not always session
            // index N (see sessionIndexForPage). A clip the session does not hold yet is skipped;
            // this flow restarts when `items` grows, after the sync effect above enqueued it.
            val live = PlaybackSession.state.value
            val target = sessionIndexForPage(live.queue, items, page) ?: return@collect
            when (shortsNavAction(target, live.index)) {
                ShortsNavAction.NEXT -> PlaybackSession.skipNext()
                ShortsNavAction.PREVIOUS -> PlaybackSession.skipPrevious()
                ShortsNavAction.JUMP -> PlaybackSession.playAt(target)
                ShortsNavAction.NONE -> {}
            }
        }
    }

    // Playback -> pager. A clip ending auto-advances PlaybackSession's own index (its
    // onPlaybackStateChanged) with nothing driving the pager -- follow it back, per DESIGN.md §8's
    // "a nav route does not track a queue that advances underneath it" (this reads the state
    // directly via collectAsState above; only the *reaction* -- animating the pager -- runs here).
    // Read the LIVE session index, never the `playerState` snapshot this effect is keyed on: on
    // first composition that snapshot still holds the previous queue's index (Detail's 0, or a
    // prior pager's last page) while play()/playAt() above already moved the session to the
    // tapped page -- following the stale value scrolled the pager to the wrong short, whose
    // settle then JUMPed playback there too. The page is found by the current clip's page URL, so
    // a queue that isn't this feed (or a clip the feed doesn't hold) maps to null and is not followed.
    LaunchedEffect(playerState.index) {
        val live = PlaybackSession.state.value
        val followPage = pageForSessionIndex(live.queue, live.index, items) ?: return@LaunchedEffect
        if (pagerState.currentPage != followPage) pagerState.animateScrollToPage(followPage)
    }

    // FullscreenChrome.active (set above) is what makes AppScaffold stop consuming system-bar
    // insets for this frame, so fillMaxSize here really does reach every edge -- no manual inset
    // math needed on this end.
    // ONE surface host, mounted once UNDER the pager, not one per page: moving the shared
    // PlayerView between page hosts re-created its SurfaceTexture on every swipe, which reset
    // the decoder's output surface twice per swipe ("setting surface generation" in logcat) and
    // dropped its queued frames -- the ~0.5s black gap between clips. Pages are overlays now:
    // the active page is transparent so the video shows through, inactive pages draw their
    // thumbnail over it and slide across during the swipe.
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim)) {
        SharedVideoSurface(
            player = PlaybackSession.exoPlayer,
            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT,
            captionSize = captionSize,
            modifier = Modifier.fillMaxSize(),
            // The bottom of a Short holds the title, channel and action buttons.
            captionBottomPadding = CAPTIONS_AT_TOP,
        )
        VerticalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
            val listed = items[page]
            // The session's copy has the channel its resolve found; search and Similar list none.
            val ref = playerState.queue.find { it.pageUrl == listed.pageUrl } ?: listed
            // Read state.index (collected above), not a mirrored copy: which page is "live" must
            // never lag a frame behind the session or the wrong clip's title flashes.
            ShortsPage(
                ref = ref,
                isActive = playerState.current?.pageUrl == ref.pageUrl,
                playerState = playerState,
                onOpenDetail = { RefCache.put(ref); onOpenDetail(ref.pageUrl) },
                onOpenChannel = ref.uploaderUrl?.let { url ->
                    {
                        // Stop, don't leak the vertical clip into the mini player; back re-enters
                        // this pager, which finds the session empty and replays the same page.
                        // (With a parked video the mini player takes it back and Back skips the pager.)
                        PlaybackSession.closeShorts()
                        onOpenChannel(Listing(sourceId = ref.sourceId, kind = Listing.Kind.CHANNEL, key = url, title = ref.uploader.orEmpty()))
                    }
                },
            )
        }
    }
}
