package com.fyiplayer.app

import android.app.Application
import android.net.ConnectivityManager
import androidx.core.content.getSystemService
import com.fyiplayer.app.core.SourceRegistry
import com.fyiplayer.app.core.VideoRef
import com.fyiplayer.app.data.db.AppDatabase
import com.fyiplayer.app.data.repo.DownloadState
import com.fyiplayer.app.data.repo.DownloadRepository
import com.fyiplayer.app.data.repo.FeedCache
import java.io.File
import android.net.NetworkCapabilities
import com.fyiplayer.app.data.prefs.Prefs
import com.fyiplayer.app.data.repo.PositionsRepository
import com.fyiplayer.app.engine.ChainResolver
import com.fyiplayer.app.engine.EngineGate
import com.fyiplayer.app.engine.EngineResolver
import com.fyiplayer.app.engine.WebViewResolver
import com.fyiplayer.app.player.PlaybackSession
import com.fyiplayer.app.core.SponsorPolicy
import com.fyiplayer.app.source.newpipe.NewPipeInit
import com.fyiplayer.app.source.newpipe.NewPipeResolver
import com.fyiplayer.app.source.newpipe.WebViewJsDecoder
import com.fyiplayer.app.source.newpipe.YoutubeAuth
import com.fyiplayer.app.update.UpdateCheck
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.combine
import com.fyiplayer.app.download.DownloadQueue
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient

/**
 * Process-scoped wiring. Everything here outlives every screen: playback must survive navigation,
 * and the extraction engine unpacks its native payload once per process, not once per Activity.
 */
class FyiApp : Application() {

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    // Lazy: cheap until first real use, but constructed once so DataStore and Room state is shared.
    val prefs: Prefs by lazy { Prefs(this) }
    val database: AppDatabase by lazy { AppDatabase.get(this) }
    val feedCache: FeedCache by lazy { FeedCache(File(filesDir, "home_feed.json"), maxItems = 60) }
    // Larger than Home's: every saved short carries its upload date, and a short missing from
    // the file costs one date lookup at the next refresh.
    val shortsFeedCache: FeedCache by lazy { FeedCache(File(filesDir, "shorts_feed.json"), maxItems = 240) }

    // Shared by NewPipeResolver only -- distinct from MediaItemFactory's playback client, a
    // different concern (metadata fetch vs. media datasource).
    private val newPipeHttpClient: OkHttpClient by lazy { OkHttpClient() }

    /** The one resolver seam: NewPipeExtractor fast path for YouTube watch/shorts, engine next,
     *  read-only headless capture last. */
    val resolver: ChainResolver by lazy {
        ChainResolver(
            EngineResolver(),
            WebViewResolver(this), NewPipeResolver(newPipeHttpClient),
        )
    }

    // Format selection runs on the player thread and cannot suspend, so the two preference flows
    // are mirrored into plain fields and the ceiling is picked per call by connection type.
    @Volatile private var maxHeightWifi = 1080
    @Volatile private var maxHeightMobile = 720
    // Mirrored the same way; DownloadQueue is a plain singleton with no DataStore access of its
    // own, so it reads this through a lambda handed to it in DownloadQueue.get.
    @Volatile private var downloadTreeUri: String? = null
    // Mirrored the same way; PlaybackSession's skip check runs on the player thread and cannot
    // suspend on a DataStore read.
    @Volatile private var sponsorPolicy = SponsorPolicy()
    // Mirrored the same way; read synchronously inside autoplayNextFor before it does any work.
    @Volatile private var autoplayNextEnabled = false
    // Mirrored the same way; position load/save check it before touching the database.
    @Volatile private var savePlayPositionEnabled = true

    private val positionsRepo by lazy { PositionsRepository(database.playbackPositionDao()) }

    override fun onCreate() {
        super.onCreate()
        CrashLog.install(this) // first thing: must observe every crash from here on
        DiagLog.init(this)

        prefs.maxResolutionWifi.onEach { maxHeightWifi = it }.launchIn(appScope)
        prefs.maxResolutionMobile.onEach { maxHeightMobile = it }.launchIn(appScope)
        // Each new folder (and the first value at start) gets every finished download it lacks.
        prefs.downloadTreeUri.onEach {
            downloadTreeUri = it
            appScope.launch { DownloadQueue.get(this@FyiApp).copyMissingToFolder() }
        }.launchIn(appScope)
        combine(prefs.sponsorBlock, prefs.sponsorModes, prefs.sponsorWhitelist) { enabled, modes, whitelist ->
            SponsorPolicy(enabled = enabled, modes = modes, whitelistedChannels = whitelist)
        }.onEach { sponsorPolicy = it }.launchIn(appScope)
        prefs.autoplayNext.onEach {
            autoplayNextEnabled = it
            PlaybackSession.refreshSessionCommands() // the shade's Next button follows the toggle
        }.launchIn(appScope)
        prefs.savePlayPosition.onEach { savePlayPositionEnabled = it }.launchIn(appScope)

        // Latched in NewPipeInit (off until the setting says otherwise) so the extractor never
        // contacts the dislike service on its own default.
        prefs.showDislikeCounts.onEach { NewPipeInit.updateFetchDislike(it) }.launchIn(appScope)

        // Once per process; silent offline. The top banner appears if a newer release exists.
        if (BuildConfig.SELF_UPDATE) appScope.launch { UpdateCheck.autoCheck() }

        // Latches into NewPipeInit before the first extractor call and re-applies on every
        // settings change, so language/country needs no app restart.
        combine(prefs.contentLanguage, prefs.contentCountry) { lang, country -> lang to country }
            .onEach { (lang, country) -> NewPipeInit.updateLocalization(lang, country) }
            .launchIn(appScope)

        // Local sig/n decoder: without it every ciphered-signature video depends on the remote
        // api.pipepipe.dev decoder, which this device's network cannot always resolve -- an
        // undecoded sig/n is a guaranteed googlevideo 403. Full prewarm (player fetch + WebView
        // create + upload + compile) 1s after first resume, off the main thread, so it never
        // competes with first-frame rendering and the first ciphered video pays nothing for it.
        val jsDecoder = WebViewJsDecoder(this, newPipeHttpClient)
        org.schabi.newpipe.extractor.services.youtube.YoutubeApiDecoder.setLocalDecoder(jsDecoder)
        // PO-token minter for SABR playback; registers the resolver, mints lazily.
        com.fyiplayer.app.source.newpipe.SabrRuntime.initialize(this)
        registerActivityLifecycleCallbacks(object : android.app.Application.ActivityLifecycleCallbacks {
            private var scheduled = false
            override fun onActivityResumed(activity: android.app.Activity) {
                if (scheduled) return
                scheduled = true
                unregisterActivityLifecycleCallbacks(this)
                activity.window.decorView.postDelayed({
                    appScope.launch(Dispatchers.IO) { runCatching { jsDecoder.prewarm() } }
                }, 1_000)
            }
            override fun onActivityCreated(a: android.app.Activity, b: android.os.Bundle?) {}
            override fun onActivityStarted(a: android.app.Activity) {}
            override fun onActivityPaused(a: android.app.Activity) {}
            override fun onActivityStopped(a: android.app.Activity) {}
            override fun onActivitySaveInstanceState(a: android.app.Activity, b: android.os.Bundle) {}
            override fun onActivityDestroyed(a: android.app.Activity) {}
        })

        YoutubeAuth.init(this)
        PlaybackSession.init(
            this, resolver, maxHeight = ::currentMaxHeight,
            sponsorPolicy = { sponsorPolicy }, autoplayNext = ::autoplayNextFor,
            autoplayEnabled = { autoplayNextEnabled },
            loadPosition = ::loadPositionFor, savePosition = ::savePositionFor,
            saveLastPlayed = prefs::setLastPlayed, loadLastPlayed = ::lastPlayedRef,
            downloadedFile = ::downloadedFileFor, isOnline = ::hasWorkingConnection,
        )

        // Native init takes seconds on a cold install; resolves await EngineGate rather than
        // blocking startup on it.
        appScope.launch { EngineGate.init(this@FyiApp) }
    }

    private suspend fun lastPlayedRef(): VideoRef? {
        val (pageUrl, title) = prefs.lastPlayed.first() ?: return null
        val sourceId = SourceRegistry.forUrl(pageUrl)?.id ?: ""
        return VideoRef(sourceId = sourceId, pageUrl = pageUrl, remoteId = pageUrl, title = title)
    }

    /** The file of a finished download of [pageUrl], or null when there is none. The file itself may
     *  since have been deleted: the player checks. */
    private suspend fun downloadedFileFor(pageUrl: String): File? {
        val row = DownloadRepository(database.downloadDao()).get(pageUrl) ?: return null
        if (row.state != DownloadState.COMPLETED) return null
        return row.filePath?.let(::File)
    }

    /** A network that the system has checked reaches the internet, not just a joined Wi-Fi. */
    private fun hasWorkingConnection(): Boolean {
        val connectivity = getSystemService<ConnectivityManager>() ?: return false
        val capabilities = connectivity.getNetworkCapabilities(connectivity.activeNetwork) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    /** Metered is the question that matters, not the radio: a metered hotspot must not burn data. */
    private fun currentMaxHeight(): Int {
        val metered = getSystemService<ConnectivityManager>()?.isActiveNetworkMetered ?: false
        return if (metered) maxHeightMobile else maxHeightWifi
    }

    /** Not private, unlike [currentMaxHeight]: [com.fyiplayer.app.download.DownloadQueue]'s
     *  companion reads this cross-package via a method reference. */
    fun currentDownloadTreeUri(): String? = downloadTreeUri

    /** [PlaybackSession]'s autoplay-on-end lookup: first candidate from [ref]'s own Similar list
     *  ([VideoDetail.related] -- cached, so re-fetching detail for the video that just ended is
     *  free), same source YouTube itself would play next. Falls back to a title search only when
     *  related is empty (no recommendations, e.g. non-YouTube sources). Any failure means null,
     *  same as the pref being off: autoplay must never surface an error of its own. */
    private suspend fun autoplayNextFor(ref: VideoRef): VideoRef? {
        if (!autoplayNextEnabled) return null
        return try {
            val source = SourceRegistry.bySourceId(ref.sourceId) ?: return null
            source.detail(ref).related.firstOrNull { isAutoplayCandidate(it, ref) }
                ?: source.search(ref.title).items.firstOrNull { isAutoplayCandidate(it, ref) }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e // cancellation is control flow, not an autoplay failure
        } catch (e: Exception) {
            null
        }
    }

    /** Resume point for [pageUrl], or null when the pref is off, nothing useful is saved, or the
     *  video was (nearly) finished -- restarting a done video at 95% would be worse than at 0. */
    private suspend fun loadPositionFor(pageUrl: String): Long? {
        if (!savePlayPositionEnabled) return null
        val p = positionsRepo.get(pageUrl) ?: return null
        if (p.durationMs <= 0) return null
        return p.positionMs.takeIf { it > RESUME_MIN_MS && it < p.durationMs * 9 / 10 }
    }

    /** Near the end counts as watched: stored as a FULL position so rows show a full red bar
     *  (YouTube idiom) -- [loadPositionFor] ignores >=90%, so playback still restarts from 0.
     *  Sub-[RESUME_MIN_MS] positions aren't worth a database row. */
    private suspend fun savePositionFor(pageUrl: String, positionMs: Long, durationMs: Long) {
        if (!savePlayPositionEnabled || durationMs <= 0) return
        when {
            positionMs >= durationMs * 9 / 10 -> positionsRepo.save(pageUrl, durationMs, durationMs)
            positionMs > RESUME_MIN_MS -> positionsRepo.save(pageUrl, positionMs, durationMs)
        }
    }
}

private const val RESUME_MIN_MS = 5_000L

/** A search hit [autoplayNextFor] may play next: a plain video page (not a channel/playlist
 *  stopgap ref), not live, not an unstarted premiere, not a short, and not the video that just
 *  ended. Pure and top-level so it's unit-testable without an Application instance. */
internal fun isAutoplayCandidate(candidate: VideoRef, current: VideoRef): Boolean =
    candidate.pageUrl != current.pageUrl &&
        candidate.pageUrl.contains("watch") &&
        !candidate.isShort && !candidate.isLive && !candidate.isUpcoming
