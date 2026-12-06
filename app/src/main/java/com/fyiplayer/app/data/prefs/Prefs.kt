package com.fyiplayer.app.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.fyiplayer.app.core.SponsorCategory
import com.fyiplayer.app.core.SponsorMode
import com.fyiplayer.app.core.canonicalChannelKey
import com.fyiplayer.app.player.CaptionSize
import com.fyiplayer.app.ui.HomeLayout
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsStore by preferencesDataStore(name = "settings")

// One store: every setting here is small and read together on app start, none big or
// write-heavy enough to earn its own file the way a Room table does.
class Prefs(private val context: Context) {
    private val data: Flow<Preferences> get() = context.settingsStore.data
    private suspend fun <T> set(key: Preferences.Key<T>, value: T) {
        context.settingsStore.edit { it[key] = value }
    }
    private fun <T> flow(key: Preferences.Key<T>, default: T): Flow<T> = data.map { it[key] ?: default }

    private companion object {
        val ENABLED_SOURCES = stringSetPreferencesKey("enabled_sources")
        val EXPLORE_TOPICS = stringSetPreferencesKey("explore_topics")
        val SHOW_FOR_YOU = booleanPreferencesKey("show_for_you")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val MAX_RES_WIFI = intPreferencesKey("max_res_wifi")
        val MAX_RES_MOBILE = intPreferencesKey("max_res_mobile")
        val RECORD_WATCH_HISTORY = booleanPreferencesKey("record_watch_history")
        val RECORD_SEARCH_HISTORY = booleanPreferencesKey("record_search_history")
        val GESTURE_BRIGHTNESS = booleanPreferencesKey("gesture_brightness")
        val GESTURE_VOLUME = booleanPreferencesKey("gesture_volume")
        val BACKGROUND_PLAYBACK = booleanPreferencesKey("background_playback")
        val CONTENT_LANGUAGE = stringPreferencesKey("content_language")
        val CONTENT_COUNTRY = stringPreferencesKey("content_country")
        val DOWNLOAD_TREE_URI = stringPreferencesKey("download_tree_uri")
        val SPONSOR_BLOCK = booleanPreferencesKey("sponsor_block")
        val SPONSOR_WHITELIST = stringSetPreferencesKey("sponsor_whitelist")
        fun sponsorModeKey(category: SponsorCategory) = stringPreferencesKey("sponsor_mode_${category.apiName}")
        val SHOW_DISLIKE_COUNTS = booleanPreferencesKey("show_dislike_counts")
        val AUTOPLAY_NEXT = booleanPreferencesKey("autoplay_next")
        val SAVE_PLAY_POSITION = booleanPreferencesKey("save_play_position")
        val CAPTION_SIZE_VIDEO = stringPreferencesKey("caption_size_video")
        val CAPTION_SIZE_SHORTS = stringPreferencesKey("caption_size_shorts")
        val DISMISSED_UPDATE_VERSION = stringPreferencesKey("dismissed_update_version")
        val LAST_PLAYED_PAGE_URL = stringPreferencesKey("last_played_page_url")
        val LAST_PLAYED_TITLE = stringPreferencesKey("last_played_title")
        val HOME_LAYOUT = stringPreferencesKey("home_layout")
        val SIMILAR_LAYOUT = stringPreferencesKey("similar_layout")
    }

    // only platform live today; default matches SourceRegistry without this file naming it
    val enabledSources: Flow<Set<String>> = flow(ENABLED_SOURCES, setOf("youtube"))
    suspend fun setEnabledSources(v: Set<String>) = set(ENABLED_SOURCES, v)

    /** Topic names ([com.fyiplayer.app.core.Topic.name]) shown as Home's Explore chips. Live is
     *  opt-in: PipePipe's "trending" kiosk is really this feed and it reads as noise next to News. */
    val exploreTopics: Flow<Set<String>> = flow(EXPLORE_TOPICS, setOf("LOCAL", "NEWS", "MOVIES", "SPORTS", "MUSIC"))
    suspend fun setExploreTopics(v: Set<String>) = set(EXPLORE_TOPICS, v)

    /** Home's "For you" tab. Its own key, not a name in [exploreTopics]: existing installs have no
     *  such name stored, so they would read it as switched off. Home still hides the tab until a
     *  channel is subscribed. */
    val showForYou: Flow<Boolean> = flow(SHOW_FOR_YOU, true)
    suspend fun setShowForYou(v: Boolean) = set(SHOW_FOR_YOU, v)

    /** First-run language/country prompt (Home shows it until this flips). */
    val onboardingDone: Flow<Boolean> = flow(ONBOARDING_DONE, false)
    suspend fun setOnboardingDone() = set(ONBOARDING_DONE, true)

    // Default Home layout, stored by enum name. Unknown or missing names read as FULL_CARD.
    val homeLayout: Flow<HomeLayout> = data.map { HomeLayout.fromName(it[HOME_LAYOUT]) }
    suspend fun setHomeLayout(v: HomeLayout) = set(HOME_LAYOUT, v.name)

    // Similar tab layout, same storage as homeLayout. Settings offers only FULL_CARD and COMPACT.
    val similarLayout: Flow<HomeLayout> = data.map { HomeLayout.fromName(it[SIMILAR_LAYOUT]) }
    suspend fun setSimilarLayout(v: HomeLayout) = set(SIMILAR_LAYOUT, v.name)

    val maxResolutionWifi: Flow<Int> = flow(MAX_RES_WIFI, 1080)
    suspend fun setMaxResolutionWifi(v: Int) = set(MAX_RES_WIFI, v)

    val maxResolutionMobile: Flow<Int> = flow(MAX_RES_MOBILE, 720)
    suspend fun setMaxResolutionMobile(v: Int) = set(MAX_RES_MOBILE, v)

    val recordWatchHistory: Flow<Boolean> = flow(RECORD_WATCH_HISTORY, true)
    suspend fun setRecordWatchHistory(v: Boolean) = set(RECORD_WATCH_HISTORY, v)

    val recordSearchHistory: Flow<Boolean> = flow(RECORD_SEARCH_HISTORY, true)
    suspend fun setRecordSearchHistory(v: Boolean) = set(RECORD_SEARCH_HISTORY, v)

    val gestureBrightness: Flow<Boolean> = flow(GESTURE_BRIGHTNESS, true)
    suspend fun setGestureBrightness(v: Boolean) = set(GESTURE_BRIGHTNESS, v)

    val gestureVolume: Flow<Boolean> = flow(GESTURE_VOLUME, true)
    suspend fun setGestureVolume(v: Boolean) = set(GESTURE_VOLUME, v)

    val backgroundPlayback: Flow<Boolean> = flow(BACKGROUND_PLAYBACK, true)
    suspend fun setBackgroundPlayback(v: Boolean) = set(BACKGROUND_PLAYBACK, v)

    // ISO 639-1 / ISO 3166-1 alpha-2, fed straight to NewPipe's Localization/ContentCountry.
    val contentLanguage: Flow<String> = flow(CONTENT_LANGUAGE, "en")
    suspend fun setContentLanguage(v: String) = set(CONTENT_LANGUAGE, v)

    val contentCountry: Flow<String> = flow(CONTENT_COUNTRY, "US")
    suspend fun setContentCountry(v: String) = set(CONTENT_COUNTRY, v)

    // Off by default: skipping content is an opt-in, and the lookup calls a third-party API.
    // (No originalTitles pref: the extractor fork forces non-localized titles unconditionally.)
    val sponsorBlock: Flow<Boolean> = flow(SPONSOR_BLOCK, false)
    suspend fun setSponsorBlock(v: Boolean) = set(SPONSOR_BLOCK, v)

    /** Per-category SponsorBlock behaviour. An unset category reads as its own default (sponsor =
     *  skip automatically, the rest off), which is what installs did before categories existed. */
    val sponsorModes: Flow<Map<SponsorCategory, SponsorMode>> = data.map { stored ->
        SponsorCategory.entries.associateWith { category ->
            stored[sponsorModeKey(category)]
                ?.let { name -> SponsorMode.entries.firstOrNull { it.name == name } }
                ?: category.defaultMode
        }
    }
    suspend fun setSponsorMode(category: SponsorCategory, mode: SponsorMode) =
        set(sponsorModeKey(category), mode.name)

    /** Canonical channel keys ([canonicalChannelKey]) SponsorBlock leaves alone. Channel URLs
     *  only, like every other persisted identity here. */
    val sponsorWhitelist: Flow<Set<String>> = flow(SPONSOR_WHITELIST, emptySet())
    suspend fun setSponsorChannelWhitelisted(channelUrl: String, whitelisted: Boolean) {
        val key = canonicalChannelKey(channelUrl) ?: return
        context.settingsStore.edit {
            val current = it[SPONSOR_WHITELIST].orEmpty()
            it[SPONSOR_WHITELIST] = if (whitelisted) current + key else current - key
        }
    }

    // Off by default: the count comes from returnyoutubedislike.com, a third party that is told
    // the id of every video opened while this is on.
    val showDislikeCounts: Flow<Boolean> = flow(SHOW_DISLIKE_COUNTS, false)
    suspend fun setShowDislikeCounts(v: Boolean) = set(SHOW_DISLIKE_COUNTS, v)

    // Off by default: there is no real recommendation system here, only a title search against
    // the current video -- opt-in so it never surprises someone who just wants the queue to stop.
    val autoplayNext: Flow<Boolean> = flow(AUTOPLAY_NEXT, false)
    suspend fun setAutoplayNext(v: Boolean) = set(AUTOPLAY_NEXT, v)
    val savePlayPosition: Flow<Boolean> = flow(SAVE_PLAY_POSITION, true)
    suspend fun setSavePlayPosition(v: Boolean) = set(SAVE_PLAY_POSITION, v)

    // Stored by enum name. Separate per host: the Shorts frame is portrait, so one size reads
    // differently there than in the 16:9 player.
    val captionSizeVideo: Flow<CaptionSize> = data.map { CaptionSize.fromName(it[CAPTION_SIZE_VIDEO]) }
    suspend fun setCaptionSizeVideo(v: CaptionSize) = set(CAPTION_SIZE_VIDEO, v.name)

    val captionSizeShorts: Flow<CaptionSize> = data.map { CaptionSize.fromName(it[CAPTION_SIZE_SHORTS]) }
    suspend fun setCaptionSizeShorts(v: CaptionSize) = set(CAPTION_SIZE_SHORTS, v.name)

    /** Update banner's per-version dismissal: hides the banner for this release only, so the
     *  next release banners again. */
    val dismissedUpdateVersion: Flow<String> = flow(DISMISSED_UPDATE_VERSION, "")
    suspend fun setDismissedUpdateVersion(v: String) = set(DISMISSED_UPDATE_VERSION, v)

    // What a headset/Bluetooth play press resumes after the player was torn down. Canonical page
    // URL + title only -- the media URL is re-resolved, never stored.
    val lastPlayed: Flow<Pair<String, String>?> = data.map { stored ->
        stored[LAST_PLAYED_PAGE_URL]?.let { pageUrl -> pageUrl to (stored[LAST_PLAYED_TITLE] ?: "") }
    }
    suspend fun setLastPlayed(pageUrl: String, title: String) {
        context.settingsStore.edit {
            it[LAST_PLAYED_PAGE_URL] = pageUrl
            it[LAST_PLAYED_TITLE] = title
        }
    }

    // SAF tree URI finished downloads get COPIED into; unset means app-private storage only, so
    // this has no default and bypasses the flow()/set() helpers, which require a non-null T.
    val downloadTreeUri: Flow<String?> = data.map { it[DOWNLOAD_TREE_URI] }
    suspend fun setDownloadTreeUri(v: String?) = context.settingsStore.edit {
        if (v == null) it.remove(DOWNLOAD_TREE_URI) else it[DOWNLOAD_TREE_URI] = v
    }
}
