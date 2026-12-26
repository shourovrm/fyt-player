package com.fyiplayer.app.source.newpipe

import com.fyiplayer.app.core.ChannelAvatars
import com.fyiplayer.app.core.ChannelProfile
import com.fyiplayer.app.core.ChannelTab
import com.fyiplayer.app.core.Comment
import com.fyiplayer.app.core.ExtractionError
import com.fyiplayer.app.core.Listing
import com.fyiplayer.app.core.ListingPage
import com.fyiplayer.app.core.ResultKind
import com.fyiplayer.app.core.SearchFilter
import com.fyiplayer.app.core.SearchPage
import com.fyiplayer.app.core.SeekThumbnails
import com.fyiplayer.app.core.SpriteSheet
import com.fyiplayer.app.core.TAB_UNAVAILABLE_PREFIX
import com.fyiplayer.app.core.Topic
import com.fyiplayer.app.core.VideoDetail
import com.fyiplayer.app.core.VideoRef
import com.fyiplayer.app.core.VideoSource
import com.fyiplayer.app.source.youtube.YoutubeSource
import com.fyiplayer.app.source.youtube.channelSearchUrl
import java.net.URI
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import java.time.OffsetDateTime
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import org.schabi.newpipe.extractor.InfoItem
import org.schabi.newpipe.extractor.Page
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.channel.ChannelInfo
import org.schabi.newpipe.extractor.channel.ChannelInfoItem
import org.schabi.newpipe.extractor.channel.ChannelTabInfo
import org.schabi.newpipe.extractor.linkhandler.ChannelTabs
import org.schabi.newpipe.extractor.comments.CommentsInfo
import org.schabi.newpipe.extractor.comments.CommentsInfoItem
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandler
import org.schabi.newpipe.extractor.localization.DateWrapper
import org.schabi.newpipe.extractor.playlist.PlaylistInfo
import org.schabi.newpipe.extractor.playlist.PlaylistInfoItem
import org.schabi.newpipe.extractor.search.SearchInfo
import org.schabi.newpipe.extractor.search.filter.Filter
import org.schabi.newpipe.extractor.search.filter.FilterItem
import org.schabi.newpipe.extractor.stream.Description
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import org.schabi.newpipe.extractor.stream.StreamType

private const val SOURCE_ID = "youtube"

// Mirrors YoutubeSource.matches's host set. Wider scope than NewPipeResolver's: this adapter
// claims every YouTube page shape (watch/shorts/channel/playlist/search), not just watch/shorts.
private val HOSTS = setOf("youtube.com", "m.youtube.com", "www.youtube.com", "music.youtube.com", "youtu.be")

/**
 * YouTube [VideoSource] backed by NewPipeExtractor -- replaces the yt-dlp-subprocess-backed
 * [YoutubeSource] for search, channel/playlist listings, detail, comments and seek thumbnails.
 * [id] stays `"youtube"`: subscriptions/history/likes rows and every persisted [VideoRef.pageUrl]
 * carry that sourceId and must keep resolving unchanged.
 *
 * [YoutubeSource] is kept as a private delegate for the channel Courses tab (no NewPipe tab for
 * it) and remains, independently, the download engine.
 */
class NewPipeYoutubeSource(
    // ponytail: a second OkHttpClient, distinct from FyiApp's NewPipeResolver client. Harmless:
    // NewPipeInit.ensure() is a one-shot global singleton init, so only whichever client calls it
    // FIRST is ever actually used by NewPipeExtractor -- this one goes idle if NewPipeResolver
    // wins the race (or vice versa). Worth wiring through DI only if that duplication ever matters.
    private val client: OkHttpClient = OkHttpClient(),
) : VideoSource {
    override val id = SOURCE_ID
    override val displayName = "YouTube"
    override val providesShorts = true
    override val providesComments = true

    private val delegate = YoutubeSource()
    // Shorts-tab items (shortsLockupViewModel) carry no uploader; continuation pages reuse the
    // name the first page's ChannelInfo gave rather than refetching it. Memory only.
    private val channelNames = java.util.concurrent.ConcurrentHashMap<String, String>()

    override fun matches(url: String): Boolean {
        val host = runCatching { URI(url).host }.getOrNull()?.lowercase() ?: return false
        return host in HOSTS
    }

    override val providesSearchFilters = true

    override suspend fun search(query: String, page: String?): SearchPage = search(query, page, SearchFilter())

    override suspend fun search(query: String, page: String?, filter: SearchFilter): SearchPage = withContext(Dispatchers.IO) {
        NewPipeInit.ensure(client)
        guardedWithRetry {
            // getFilterItem(0) is the registered "all" filter -- the fork's filter engine REQUIRES
            // a registered item (an empty list throws), same default PipePipe's own client passes.
            val factory = ServiceList.YouTube.searchQHFactory
            val items = resolveSearchFilter(
                filter,
                contentFilters = factory.availableContentFilter,
                sortFilters = factory.availableSortFilter,
                defaultContent = factory.getFilterItem(0),
            )
            // The handler is rebuilt from the same filter on every page, so a continuation token
            // always belongs to the query it was minted for.
            val handler = factory.fromQuery(query, items.content, items.sort)
            if (page == null) {
                val info = SearchInfo.getInfo(ServiceList.YouTube, handler)
                SearchPage(items = info.relatedItems.mapNotNull { it.toSearchVideoRef() }, nextPage = info.nextPage.tokenOrNull())
            } else {
                val more = SearchInfo.getMoreItems(ServiceList.YouTube, handler, page.toPage())
                SearchPage(items = more.items.mapNotNull { it.toSearchVideoRef() }, nextPage = more.nextPage.tokenOrNull())
            }
        }
    }

    override suspend fun channelTab(channelUrl: String, tab: ChannelTab, page: String?): SearchPage =
        withContext(Dispatchers.IO) {
            NewPipeInit.ensure(client)
            val filter = tab.contentFilter() ?: throw tabUnavailableError(tab)
            guardedWithRetry {
                if (page == null) {
                    val channelInfo = ChannelInfo.getInfo(ServiceList.YouTube, channelUrl)
                    channelNames[channelUrl] = channelInfo.name
                    ChannelAvatars.record(channelUrl, channelInfo.avatarUrl.takeIf { it.isNotBlank() })
                    val handler = channelTabHandler(channelInfo, filter, tab)
                    val info = ChannelTabInfo.getInfo(ServiceList.YouTube, handler)
                    val items = info.relatedItems.mapNotNull { it.toStreamVideoRef()?.withChannel(channelInfo.name, channelUrl) }
                    SearchPage(items = items, nextPage = info.nextPage.tokenOrNull(), channelProfile = channelInfo.toProfile())
                } else {
                    val handler = ServiceList.YouTube.channelTabLHFactory.fromQuery(channelUrl, listOf(tabFilter(filter)), emptyList())
                    val more = ChannelTabInfo.getMoreItems(ServiceList.YouTube, handler, page.toPage())
                    val items = more.items.mapNotNull { it.toStreamVideoRef()?.withChannel(channelNames[channelUrl], channelUrl) }
                    SearchPage(items = items, nextPage = more.nextPage.tokenOrNull())
                }
            }
        }

    override suspend fun channelContainers(channelUrl: String, tab: ChannelTab, page: String?): ListingPage =
        withContext(Dispatchers.IO) {
            NewPipeInit.ensure(client)
            // COURSES has no NewPipe equivalent (ChannelTabs has no such constant) -- yt-dlp still
            // supports it, so delegate whole. [page] here is only ever a token this same delegate
            // call minted (an integer offset, see YoutubeSource.channelContainers), so it round-trips
            // back into the delegate untouched -- no risk of feeding it a NewPipe Page token instead.
            if (tab == ChannelTab.COURSES) return@withContext delegate.channelContainers(channelUrl, tab, page)
            if (tab != ChannelTab.PLAYLISTS) throw tabUnavailableError(tab)
            guardedWithRetry {
                if (page == null) {
                    val handler = channelTabHandler(ChannelInfo.getInfo(ServiceList.YouTube, channelUrl), ChannelTabs.PLAYLISTS, tab)
                    val info = ChannelTabInfo.getInfo(ServiceList.YouTube, handler)
                    ListingPage(items = info.relatedItems.filterIsInstance<PlaylistInfoItem>().mapNotNull { it.toPlaylistListing() }, nextPage = info.nextPage.tokenOrNull())
                } else {
                    val handler = ServiceList.YouTube.channelTabLHFactory.fromQuery(channelUrl, listOf(tabFilter(ChannelTabs.PLAYLISTS)), emptyList())
                    val more = ChannelTabInfo.getMoreItems(ServiceList.YouTube, handler, page.toPage())
                    ListingPage(items = more.items.filterIsInstance<PlaylistInfoItem>().mapNotNull { it.toPlaylistListing() }, nextPage = more.nextPage.tokenOrNull())
                }
            }
        }

    override suspend fun listing(listing: Listing, page: String?): SearchPage = when (listing.kind) {
        Listing.Kind.CHANNEL -> channelTab(listing.key, ChannelTab.VIDEOS, page)
        Listing.Kind.PLAYLIST -> withContext(Dispatchers.IO) {
            NewPipeInit.ensure(client)
            guardedWithRetry {
                if (page == null) {
                    val info = PlaylistInfo.getInfo(ServiceList.YouTube, listing.key)
                    SearchPage(items = info.relatedItems.mapNotNull { it.toVideoRef() }, nextPage = info.nextPage.tokenOrNull(), title = info.name)
                } else {
                    val more = PlaylistInfo.getMoreItems(ServiceList.YouTube, listing.key, page.toPage())
                    SearchPage(items = more.items.mapNotNull { it.toVideoRef() }, nextPage = more.nextPage.tokenOrNull())
                }
            }
        }
    }

    // The PipePipe fork has a SEARCH channel tab (upstream NewPipe does not): the extractor reads
    // the query off the handler's ORIGINAL url, so the handler must be built from the full
    // `<channel>/search?query=` url -- fromQuery would lose it. Rides the same StreamInfoItem mapper
    // as global search, so isShort/isLive land the same way (yt-dlp's flat JSON carries no short flag).
    override suspend fun searchChannel(channelUrl: String, query: String, page: String?): SearchPage =
        withContext(Dispatchers.IO) {
            NewPipeInit.ensure(client)
            guardedWithRetry {
                val handler = ServiceList.YouTube.channelTabLHFactory.fromUrl(channelSearchUrl(channelUrl, query))
                if (page == null) {
                    val info = ChannelTabInfo.getInfo(ServiceList.YouTube, handler)
                    SearchPage(items = info.relatedItems.mapNotNull { it.toStreamVideoRef()?.shortByDuration() }, nextPage = info.nextPage.tokenOrNull())
                } else {
                    val more = ChannelTabInfo.getMoreItems(ServiceList.YouTube, handler, page.toPage())
                    SearchPage(items = more.items.mapNotNull { it.toStreamVideoRef()?.shortByDuration() }, nextPage = more.nextPage.tokenOrNull())
                }
            }
        }

    override suspend fun detail(ref: VideoRef): VideoDetail = withContext(Dispatchers.IO) {
        NewPipeInit.ensure(client)
        // Shared with NewPipeResolver.resolve/seekThumbnails: one StreamInfo fetch per video url,
        // not three (see StreamInfoCache).
        val info = try {
            guardedWithRetry { StreamInfoCache.get(ref.pageUrl) }
        } catch (wall: ExtractionError.AccessChallenge) {
            // Same second chance as NewPipeResolver.resolve, else the page falls back to the
            // listing's few fields while playback recovers.
            if (!wall.reason.otherClientMayHelp()) throw wall
            fetchAfterWall(ref.pageUrl) ?: throw wall
        } catch (refusal: ExtractionError.ContentUnavailable) {
            fetchAfterRefusal(ref.pageUrl) ?: throw refusal
        }
        val uploaderListing = info.uploaderUrl?.let {
            Listing(
                sourceId = SOURCE_ID,
                kind = Listing.Kind.CHANNEL,
                key = it,
                title = info.uploaderName ?: "",
                thumbnailUrl = info.uploaderAvatarUrl.takeIf { url -> url.isNotBlank() },
            )
        }
        val resolvedRef = ref.copy(
            title = info.name ?: ref.title,
            thumbnailUrl = info.thumbnails.lastOrNull()?.url ?: ref.thumbnailUrl,
            durationSeconds = info.duration.takeIf { it > 0 }?.toInt() ?: ref.durationSeconds,
            uploader = info.uploaderName ?: ref.uploader,
            uploaderUrl = info.uploaderUrl ?: ref.uploaderUrl,
            viewCountText = compactCount(info.viewCount)?.let { "$it views" } ?: ref.viewCountText,
            uploadedText = info.textualUploadDate ?: ref.uploadedText,
        )
        VideoDetail(
            ref = resolvedRef,
            related = info.relatedItems.orEmpty().filterIsInstance<StreamInfoItem>().mapNotNull { it.toVideoRef() },
            uploader = uploaderListing,
            description = info.description?.content,
            // MARKDOWN or plain text both render as plain -- only HTML needs a parser, so that's the
            // only case worth flagging (honest degradation for MARKDOWN, not a lie).
            descriptionIsHtml = info.description?.type == Description.HTML,
            // The raw microformat date is ISO-8601 with the uploader's offset: DetailScreen shows that
            // local day, and parseUploadEpochMs (shorts feed slots) reads the same string.
            uploadDate = info.textualUploadDate,
            likeCount = info.likeCount.takeIf { it >= 0 },
            // -1 unless the user opted in (NewPipeInit.updateFetchDislike) and the lookup answered.
            dislikeCount = info.dislikeCount.takeIf { it >= 0 },
            viewCount = info.viewCount.takeIf { it >= 0 },
            chapters = toChapters(info.streamSegments),
            uploaderSubscriberCount = info.uploaderSubscriberCount.takeIf { it >= 0 },
            uploaderHandle = info.uploaderHandle.takeIf { it.isNotBlank() },
        )
    }

    override suspend fun comments(ref: VideoRef, max: Int): List<Comment> = withContext(Dispatchers.IO) {
        NewPipeInit.ensure(client)
        guardedWithRetry { fetchComments(ref.pageUrl, max) }
    }

    // Threading: top-level comments (parentId null) plus one page of replies per top-level comment
    // that has any -- NewPipe's reply Page is "load one page of replies", there is no single call
    // that returns a whole thread the way yt-dlp's extractor-args (max_comments=...,repliesPerThread)
    // did in one engine invocation. Paginates top-level pages until `max` is reached or the
    // extractor runs out; a reply fetch failure drops that thread's replies rather than the page.
    private fun fetchComments(videoUrl: String, max: Int): List<Comment> {
        val out = mutableListOf<Comment>()
        val info = CommentsInfo.getInfo(ServiceList.YouTube, videoUrl)
        var items: List<CommentsInfoItem> = info.relatedItems.orEmpty()
        var nextTopLevel: Page? = info.nextPage
        while (out.size < max) {
            for (item in items) {
                if (out.size >= max) break
                out += item.toComment(parentId = null)
                val repliesPage = item.replies
                if (repliesPage != null && out.size < max) {
                    val replies = runCatching { CommentsInfo.getMoreItems(ServiceList.YouTube, videoUrl, repliesPage) }.getOrNull()
                    replies?.items.orEmpty().forEach { reply ->
                        if (out.size < max) out += reply.toComment(parentId = item.commentId)
                    }
                }
            }
            val np = nextTopLevel
            if (out.size >= max || np == null || !Page.isValid(np)) break
            val more = CommentsInfo.getMoreItems(ServiceList.YouTube, videoUrl, np)
            items = more.items
            nextTopLevel = more.nextPage
        }
        return out
    }

    override suspend fun seekThumbnails(ref: VideoRef): SeekThumbnails? = withContext(Dispatchers.IO) {
        NewPipeInit.ensure(client)
        val info = guardedWithRetry { StreamInfoCache.get(ref.pageUrl) }
        // Largest TILE wins, not most frames: the level with the most frames is the smallest
        // tiles (80x45 for a 16:9 long video, 25x45 for a short -- seen live), and blown up to
        // card size that was the "unclear" preview. PipePipe picks by resolution the same way.
        val best = info.previewFrames.orEmpty()
            .maxWithOrNull(compareBy({ it.frameWidth }, { it.totalCount })) ?: return@withContext null
        try {
            // Counts only, never URLs. Storyboard shape from this client changes with the fork's
            // player client; a wrong grid renders the whole sheet as a mini grid in the scrub card.
            android.util.Log.d(
                "SeekThumbs",
                "levels=${info.previewFrames.size} best: total=${best.totalCount} grid=${best.framesPerPageX}x${best.framesPerPageY} " +
                    "tile=${best.frameWidth}x${best.frameHeight} pages=${best.urls.size} frameMs=${best.durationPerFrame}",
            )
        } catch (logError: Throwable) {
            // unmocked Log under plain JUnit
        }
        val sprites = best.urls.map { url ->
            SpriteSheet(
                url = url,
                cols = best.framesPerPageX,
                rows = best.framesPerPageY,
                tileWidth = best.frameWidth,
                tileHeight = best.frameHeight,
                count = best.framesPerPageX * best.framesPerPageY,
            )
        }
        SeekThumbnails(intervalSeconds = best.durationPerFrame / 1000.0, sprites = sprites)
    }

    override suspend fun topic(topic: Topic): SearchPage = withContext(Dispatchers.IO) {
        NewPipeInit.ensure(client)
        // YoutubeTopicFeed.fetch is not suspend, so it cannot sit inside guardedWithRetry; the
        // retry wraps the whole call instead (its own guarded() throws the Network it retries on).
        if (topic == Topic.LOCAL) localFeed() else withTransportRetry { YoutubeTopicFeed.fetch(topic) }
    }

    /** "Local" chip: song / movie / drama searches in the content country's language
     *  (LocalQueries), first pages interleaved round-robin so the three kinds mix instead of
     *  stacking. One failing search drops silently; all three failing surfaces the last error. */
    private suspend fun localFeed(): SearchPage = coroutineScope {
        val country = NewPipe.getPreferredContentCountry().countryCode
        val pages = LocalQueries.forCountry(country).map { q -> async { runCatching { search(q, null).items } } }.awaitAll()
        val lists = pages.mapNotNull { it.getOrNull() }
        if (lists.isEmpty()) throw pages.first().exceptionOrNull()!!
        val seen = HashSet<String>()
        val merged = ArrayList<VideoRef>()
        for (i in 0 until (lists.maxOf { it.size })) for (l in lists) l.getOrNull(i)?.let { if (seen.add(it.pageUrl)) merged.add(it) }
        SearchPage(items = merged)
    }

    // previewThumbnails(ref): left at the VideoSource default (null, no I/O) -- there is nothing
    // in a VideoRef alone to build a preview strip from, per the interface's no-I/O contract.
    // homepage(): left at the default Unsupported throw -- Home is subscription-built, see DECISIONS.md.

    /** Structural tab-availability check: [ChannelInfo.getTabs] only ever lists tabs the channel
     *  actually has, so an absent [filter] IS "no such tab" -- no text-sniffing an error message. */
    private fun channelTabHandler(channelInfo: ChannelInfo, filter: String, tab: ChannelTab): ListLinkHandler {
        return channelInfo.tabs.find { handler -> handler.contentFilters.any { it.name == filter } }
            ?: throw tabUnavailableError(tab)
    }
}

internal inline fun <T> guarded(block: () -> T): T = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (e: ExtractionError) {
    throw e
} catch (e: Exception) {
    throw mapNewPipeError(e)
}

private fun Page?.tokenOrNull(): String? = this?.takeIf { Page.isValid(it) }?.toToken()

/** The fork's tab factories match content filters by [FilterItem.getName] only, so a bare
 *  unregistered item carrying the tab name is the whole requirement. */
private fun tabFilter(name: String) = FilterItem(Filter.ITEM_IDENTIFIER_UNKNOWN, name)

private fun ChannelTab.contentFilter(): String? = when (this) {
    ChannelTab.VIDEOS -> ChannelTabs.VIDEOS
    ChannelTab.SHORTS -> ChannelTabs.SHORTS
    ChannelTab.LIVE -> ChannelTabs.LIVESTREAMS
    ChannelTab.PLAYLISTS -> ChannelTabs.PLAYLISTS
    // Guards channelTab() (video entries) only; channelContainers() delegates COURSES to yt-dlp.
    ChannelTab.COURSES -> null
}

/** Own message, never raw platform text (that could echo the channel URL) -- same convention as
 *  YoutubeSource.tabUnavailableError, duplicated here since the two sources are in different
 *  packages and neither owns the other's internals. */
private fun tabUnavailableError(tab: ChannelTab): ExtractionError.Unsupported {
    val name = when (tab) {
        ChannelTab.VIDEOS -> "videos"
        ChannelTab.SHORTS -> "shorts"
        ChannelTab.PLAYLISTS -> "playlists"
        ChannelTab.COURSES -> "courses"
        ChannelTab.LIVE -> "live"
    }
    return ExtractionError.Unsupported("$TAB_UNAVAILABLE_PREFIX this channel has no $name tab")
}

private fun InfoItem.toSearchVideoRef(): VideoRef? = when (this) {
    is StreamInfoItem -> toVideoRef()
    is ChannelInfoItem -> toChannelRef()
    is PlaylistInfoItem -> toPlaylistVideoRef()
    else -> null // anything else: no VideoRef shape fits a mixed search hit
}

internal fun InfoItem.toStreamVideoRef(): VideoRef? = (this as? StreamInfoItem)?.toVideoRef()

/** Every item in a channel tab belongs to that channel -- fill what the listing left blank. */
internal fun VideoRef.withChannel(name: String?, channelUrl: String): VideoRef = copy(
    uploader = uploader?.takeIf { it.isNotBlank() } ?: name?.takeIf { it.isNotBlank() },
    uploaderUrl = uploaderUrl?.takeIf { it.isNotBlank() } ?: channelUrl,
)

/** Channel-search rows carry NO shorts signal from the platform (verified live 2026-08-22: every
 *  hit is a plain `videoRenderer`, `/watch` url, `WEB_PAGE_TYPE_WATCH`, overlay style DEFAULT,
 *  16:9 thumbnail) -- duration is the only field that separates them. Channel-search only; every
 *  other listing keeps the fork's real flag.
 *  ponytail: <=60s heuristic. Shorts may run to 3 min now; widen if users hit 1-3 min shorts. */
internal const val SHORT_MAX_SECONDS = 60
internal fun VideoRef.shortByDuration(): VideoRef =
    if (!isShort && durationSeconds?.let { it in 1..SHORT_MAX_SECONDS } == true) copy(isShort = true) else this

/** [YoutubeSource]'s convention, kept exactly: remoteId is the bare video id, pageUrl is always
 *  the canonical watch URL -- never NewPipe's raw item.url, which can be a /shorts/ path. */
private fun StreamInfoItem.toVideoRef(): VideoRef? {
    val videoId = runCatching { ServiceList.YouTube.streamLHFactory.getId(url) }.getOrNull() ?: return null
    return VideoRef(
        sourceId = SOURCE_ID,
        pageUrl = "https://www.youtube.com/watch?v=$videoId",
        remoteId = videoId,
        title = name,
        thumbnailUrl = thumbnailUrl,
        durationSeconds = duration.takeIf { it > 0 }?.toInt(),
        // The extractor says "" when it does not know the channel; null leaves it off the meta line.
        uploader = uploaderName?.takeIf { it.isNotBlank() },
        uploaderUrl = uploaderUrl,
        viewCountText = compactCount(viewCount)?.let { "$it views" },
        uploadedText = englishAge(uploadDate) ?: textualUploadDate,
        // DateWrapper may be an approximation (service only gave "2 weeks ago") -- fine for a sort
        // key, exact ordering within the same day was never promised.
        uploadEpochMs = uploadDate?.offsetDateTime()?.toInstant()?.toEpochMilli(),
        // Fork's own flag first; /shorts/ path fallback covers any listing shape it left unset.
        isShort = isShortFormContent || url.contains("/shorts/"),
        isLive = streamType == StreamType.LIVE_STREAM || streamType == StreamType.AUDIO_LIVE_STREAM,
        // Premieres report their future start time as the "upload" date (see YoutubeStreamInfoItemExtractor
        // .isPremiere/getDateFromPremiere) -- a date in the future means it hasn't gone live yet.
        isUpcoming = isUpcoming(uploadDate),
    )
}

// A channel has no video id of its own -- pageUrl IS the identity, same remoteId=pageUrl fallback
// already used for entities that were never a video (see Contracts.kt Gotchas in DECISIONS.md).
private fun ChannelInfoItem.toChannelRef(): VideoRef = VideoRef(
    sourceId = SOURCE_ID,
    pageUrl = url,
    remoteId = url,
    title = name,
    thumbnailUrl = thumbnailUrl,
    kind = ResultKind.CHANNEL,
    subscriberCount = subscriberCount,
)

private fun PlaylistInfoItem.toPlaylistListing(): Listing =
    Listing(sourceId = SOURCE_ID, kind = Listing.Kind.PLAYLIST, key = url, title = name, thumbnailUrl = thumbnailUrl)

// ponytail: playlists in search results are a VideoRef, same stopgap as toChannelRef -- a typed
// search-result shape is the real fix (see DECISIONS.md Next), not earned by one row kind yet.
private val LIST_ID = Regex("[?&]list=([^&]+)")

/** A playlist has no video id of its own -- pageUrl IS the identity, same remoteId=pageUrl
 *  convention as [toChannelRef]. [url] is already `playlist?list=ID` for a normal playlist hit but
 *  can be a mix/radio "shareUrl" (`watch?v=X&list=RDX`) from the lockup search shape; pull the
 *  `list=` id out of either and rebuild the canonical playlist page URL so HomeScreen's
 *  `playlist?list=` routing heuristic always matches. */
private fun PlaylistInfoItem.toPlaylistVideoRef(): VideoRef? {
    val listId = LIST_ID.find(url)?.groupValues?.get(1) ?: return null
    // RD* = mix/radio: the extractor rejects them ("Unable to recognize playlist"), so a row
    // would only ever open a broken listing. Drop the hit instead.
    if (listId.startsWith("RD")) return null
    val pageUrl = "https://www.youtube.com/playlist?list=$listId"
    return VideoRef(
        sourceId = SOURCE_ID,
        pageUrl = pageUrl,
        remoteId = pageUrl,
        title = name,
        thumbnailUrl = thumbnailUrl,
        uploader = uploaderName?.takeIf { it.isNotBlank() },
        viewCountText = streamCount.takeIf { it > 0 }?.let { "$it videos" },
        kind = ResultKind.PLAYLIST,
    )
}

private fun CommentsInfoItem.toComment(parentId: String?): Comment = Comment(
    id = commentId,
    author = uploaderName ?: "",
    text = commentText?.content ?: "", // 5.5.0: getCommentText() returns a Description
    likeCount = likeCount.takeIf { it != CommentsInfoItem.NO_LIKE_COUNT }?.toLong(),
    timeText = englishAge(uploadDate) ?: textualUploadDate,
    parentId = parentId,
    // The fork's comment item carries no author==channel-owner flag; false is the honest default.
    isUploader = false,
    isHearted = isHeartedByUploader,
    authorAvatarUrl = uploaderAvatarUrl,
    authorUrl = uploaderUrl?.takeIf { it.isNotBlank() },
    isHtml = commentText?.type == Description.HTML,
)

/** True when [date] is in the future -- a premiere reports its scheduled start time as its
 *  "upload" date (see YoutubeStreamInfoItemExtractor.isPremiere/getDateFromPremiere), so a future
 *  date means the video hasn't gone live yet. [now] is a parameter for tests, same convention as
 *  [englishAge]. */
internal fun isUpcoming(
    date: DateWrapper?,
    now: OffsetDateTime = OffsetDateTime.now(),
): Boolean = date?.offsetDateTime()?.isAfter(now) == true

/** The fork pins YouTube extraction to Zulu (hl=zu, its always-on non-localized-titles trick), so
 *  every TEXTUAL date arrives in Zulu ("2 izinyanga ezedlule"). The parsed [DateWrapper] is
 *  locale-free -- format the age in English ourselves and fall back to the raw text only when
 *  parsing failed. [now] is a parameter for tests. */
internal fun englishAge(
    date: DateWrapper?,
    now: OffsetDateTime = OffsetDateTime.now(),
): String? {
    val then = date?.offsetDateTime() ?: return null
    val days = ChronoUnit.DAYS.between(then, now)
    fun unit(n: Long, word: String) = "$n $word${if (n == 1L) "" else "s"} ago"
    return when {
        days >= 365 -> unit(days / 365, "year")
        days >= 30 -> unit(days / 30, "month")
        days >= 1 -> unit(days, "day")
        else -> {
            val hours = ChronoUnit.HOURS.between(then, now)
            if (hours >= 1) unit(hours, "hour") else "just now"
        }
    }
}

/** The extractor reports an unknown subscriber count as -1. */
private fun ChannelInfo.toProfile() = ChannelProfile(
    name = name,
    avatarUrl = avatarUrl?.takeIf { it.isNotBlank() },
    subscriberCount = subscriberCount.takeIf { it >= 0 },
    description = description?.takeIf { it.isNotBlank() },
)

/** 1_234_567 -> "1.2M". Negative (NewPipe's "unknown count" sentinel is -1) -> null, never
 *  invented. No ".0" suffix on a round number, matching YouTube's own compacting. */
internal fun compactCount(count: Long): String? {
    if (count < 0) return null
    if (count < 1000) return count.toString()
    val (divisor, suffix) = when {
        count < 1_000_000 -> 1_000.0 to "K"
        count < 1_000_000_000 -> 1_000_000.0 to "M"
        else -> 1_000_000_000.0 to "B"
    }
    val tenths = (count / divisor * 10).roundToInt()
    val text = if (tenths % 10 == 0) (tenths / 10).toString() else "%.1f".format(Locale.US, tenths / 10.0)
    return "$text$suffix"
}
