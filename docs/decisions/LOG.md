# Log

Append-only: `YYYY-MM-DD | decision | why`. Grep this file; do not read it whole.

- 2026-08-08 | Retry button on player errors EXCEPT AccessChallenge | Re-resolving can't pass an
  honest wall; ResultsList already sets onRetry = null for the same reason.
- 2026-08-08 | Search playlist hits: RD* (mix/radio) list ids dropped at mapping | Extractor
  rejects mixes ("Unable to recognize playlist"); a row would only open a broken listing.
- 2026-08-08 | Row tap = single-item play everywhere; whole-list play only behind explicit
  Play All/Background | PipePipe queue model the user asked for: queue holds only what was
  deliberately enqueued. Shorts pager keeps its list — swipe nav needs it.
- 2026-08-08 | Crash log records exception class names + frames, never messages | Extractor
  exception messages embed signed URLs; redaction rule beats debuggability.

- 2026-07-30 | Single `:app` module, no multi-module split | Four layers are enforced by package
  boundaries and review, not by Gradle. Module wiring costs build time and buys nothing yet.
- 2026-07-30 | yt-dlp-class engine as the only YouTube path | No selectors to rot, no signature
  work, and search/detail/formats come from one JSON surface.
- 2026-07-30 | arm64-v8a only, release-only builds | Sideload target is one device class; a debug
  variant would double build output on a disk already at 91%.
- 2026-07-30 | Own signing key generated, 0600, gitignored | Sideloaded updates must keep a stable
  signature; the key never enters git.
- 2026-07-30 | Shorts feed left off (`providesShorts = false`) | No feed URL could be verified
  without a live run. An honest empty state beats a feed that silently returns the wrong thing.
- 2026-07-30 | Playback pairs video-only + audio-only via `MergingMediaSource` | The platform caps
  muxed streams low; playing only muxed would be a permanent, visible quality regression.
- 2026-07-30 | Resolution ceiling picked by metered-ness, not radio type | A metered hotspot is
  billed like mobile data even though it reports as wifi.
- 2026-07-31 | Backup carries no timestamps, only page URLs and display text | Skipping them is
  what makes re-import strictly idempotent: match on page URL, skip if present, never overwrite.
- 2026-07-31 | Playlist reorder writes `sortIndex` in place | Delete-and-re-add rewrote `addedAt`
  for every row and cost two writes per item per tap.
- 2026-07-31 | Shorts pager shipped without a feed | The pager is finished and correct; the source
  side stays off until a feed URL can be checked against a live run. It renders an honest empty
  state, which is the same thing it would render if the platform stopped publishing one.
- 2026-07-31 | Home feed = newest uploads from watched channels, not trending | Trending is dead
  platform-side (verified live); watch history already tells us what a user actually cares about.
- 2026-07-31 | `watch_history.thumbnailUrl` stripped to bare path before insert | Listing
  thumbnails carry a signature query that expires; only the unsigned path form is worth persisting.
- 2026-07-31 | Fullscreen button fixed: `fullscreen` hoisted from `PlayerScreen` to `DetailScreen` |
  It was local player state inside a fixed-height 16:9 header `Box` — toggling it only rescaled
  chrome, the box never grew. `DetailScreen` now owns the bool, early-returns to a bare
  `Modifier.fillMaxSize()` player when true (top bar/list not composed), and tells
  `AppScaffold.FullscreenChrome` so the nav bar and system-bar padding drop too. `PlaybackSession`
  gained `videoWidth`/`videoHeight` off `onVideoSizeChanged`; fullscreen orientation locks to
  match once known, so a portrait video no longer gets force-landscaped into a letterbox.
- 2026-08-06 | NewPipeExtractor v0.26.4 as tier-0 resolver, yt-dlp fallback | On-device yt-dlp costs
  3-15 s per resolve (Python spin-up + pure-Python JS); NewPipe does the same job in well under 1 s.
  Fall through only on Unsupported/Network; AccessChallenge/ContentUnavailable stay hard stops.
- 2026-08-06 | Captions off by default, selection per session | Matches the mockup and avoids
  surprising data use; choice survives quality switches, resets per new video.
- 2026-08-06 | Detail action row replaces long-press-only actions on the detail page | Long-press
  sheet stays for list rows; the row reuses its extracted `VideoActions` logic.
- 2026-08-06 | Meta line is text-only (option A) | No avatar fetch per visible row — the no-I/O
  rule for list items decides this, not taste. `shortAge()` transforms platform text, never dates.
- 2026-08-06 | POST_NOTIFICATIONS runtime prompt skipped | Media-session notifications are exempt;
  a permission dialog would be pure friction. Assumption flagged in Gotchas for device test.
- 2026-08-06 | NewPipe is the YouTube VideoSource, yt-dlp keeps downloads + searchChannel | Listings
  now carry views/upload-age/uploader (yt-dlp flat listings never did); resolve + listing latency
  drops from seconds to sub-second. sourceId stays "youtube" so persisted rows keep resolving.
- 2026-08-06 | Followed remote playlists = bookmark row, not item copy | A follow stores only the
  canonical playlist page URL + title; opening it re-fetches live. Copying items would go stale
  and duplicate paging logic.
- 2026-08-07 | Sign-in is app-layer header injection, not an extractor fork | The user authenticates
  with Google directly in a WebView; we only read the session cookie the browser already holds and
  sign requests with Google's own SAPISIDHASH scheme, youtube.com hosts only. No wall is worked
  around — an account either has access or it does not.
- 2026-08-07 | Closing the queue clears it but never stops playback | Queue ≠ player: dismissing
  upcoming items should not kill the video being watched. Enqueue then re-grows it to two items,
  which is what makes the bar reappear showing just the added video.
- 2026-08-07 | Description became a tab instead of an inline block | Descriptions are HTML and full
  of links; a 3-line collapsible with raw markup in it was the worst of both. As a tab it gets the
  room to render properly and joins the Similar/Comments row the screen already had.
- 2026-08-06 | Caption cues stripped of embedded positioning at the renderer | Platform TTML/VTT
  regions rendered at the TOP of the surface; SubtitleView's default (bottom-centered) is what
  users expect. One TextOutput wrapper, format-independent.
- 2026-08-07 | Back from any shorts pager stops playback (`PlaybackSession.clear()`) | A vertical
  clip surviving into the mini player reopens in the landscape detail player with no swipe nav —
  worse than honest silence. User asked for exactly this.
- 2026-08-07 | Channel Shorts tab opens `Routes.SHORTS_PLAYER` (reused `ShortsPager`) | Any shorts
  listing should page with swipe up/down; refs are canonical watch URLs so the TAB context, not
  the URL, is what identifies a short.
- 2026-08-07 | Resolve failure stops the player and drops the stale prefetch | The old item kept
  playing under the guardrail and later auto-advanced over it — root cause of "shows login wall
  but starts playing after some time".
- 2026-08-07 | Signed-in AccessChallenge retries tier1-with-cookie then tier2, rethrows ORIGINAL
  wall | The user's own account may pass an age wall the anonymous extractor cannot; no wall is
  dismissed anywhere. Confirmed insufficient for YouTube age-gate on device (engine ignores the
  bare Cookie header; tier2 captures SABR segments) — kept as chain shape, real fix landed same
  day (next entry).
- 2026-08-07 | Extractor swapped to PipePipeExtractor, composite-built from the local sibling
  checkout | Upstream NewPipeExtractor has no logged-in player client, so age-gated videos can
  never play for a signed-in user; PipePipe's `tv_downgraded` client + service tokens is the
  proven mechanism (its own client ships it). jitpack has no usable artifact, hence
  includeBuild. Verified on device: gated video resolves tier0 <2 s and plays; search, channel
  tabs, shorts grid, comments, home feed all live on the fork.
- 2026-08-07 | Opening any detail page plays that video, once per nav entry | History/Library
  rows only navigated, dead-ending at "Nothing playing"; and with something else playing the
  page showed the wrong video. `rememberSaveable` autoplay latch = pop-back never hijacks
  playback that legitimately moved on; mini-player tap (same ref, no error) never restarts.
- 2026-08-07 | Media requests shaped like NewPipe's YoutubeHttpDataSource: rn counter + real
  browser UA + TE:trailers, one OkHttp interceptor shared by playback and downloads
  (`player/MediaHttp.kt`) | googlevideo paces unshapen clients to ~realtime; a 30 MB download
  took 20+ minutes and playback starved. With shaping + 10 MB ranged chunks the same download
  finished in seconds (device-verified).
- 2026-08-07 | YouTube downloads = extractor resolve + OkHttp ranged fetch + MediaMuxer merge,
  never yt-dlp | yt-dlp is anonymous, so gated downloads could never work; the extractor is the
  signed-in path and MediaMuxer merges without any new dependency. Mux container follows the
  video codec (avc/hevc->mp4, vp8/vp9->webm) with the audio swapped to a compatible codec when
  the pairing crossed families.
- 2026-08-07 | Similar tab tops up from continuations (cap: 2 extra pages, target 8 videos) |
  Niche titles return mostly channels; after the video-only filter 2-3 rows looked broken.
- 2026-08-07 | Scrub UX: slider box height-pinned, auto-hide paused while scrubbing, preview =
  ORIGINAL-size decode + single-tile source-rect crop, card follows tile aspect | Three separate
  drag-release bugs (box inflation, 3s auto-hide unmount, scaled-cache mis-crop) each looked
  like "the drag randomly releases"; all device-verified fixed (8s synthetic drag lands at 85%).
- 2026-08-07 | Notification Close = media3 custom SessionCommand (ICON_STOP, SLOT_OVERFLOW) ->
  PlaybackSession.clear() | media3 1.9.4 facts verified against the artifact bytecode, not
  memory: notification renders from mediaButtonPreferences, setCustomLayout is not what System
  UI reads. Watch page left open after Close shows the ref's poster + replay (PlayerScreen
  pageRef param), never "Nothing playing".
- 2026-08-07 | Shorts scrub thumbnail (YouTube-style portrait card) with LAZY storyboard fetch |
  Fetch costs a full extractor call; most shorts are swiped past, never scrubbed — first drag
  triggers it, page deactivation drops it.
- 2026-08-07 | Shorts "Details" opens a ModalBottomSheet over the pager, not a nav world-switch |
  `ui/ShortsDetailsSheet.kt` reuses `DetailTabsViewModel`/`descriptionTabSection`/`CommentsSection`
  verbatim (Description + Comments only, no Similar) with its own `source.detail(ref)` fetch,
  ~50% screen height so the short stays visible. Tap pauses via `togglePlayPause()` (no plain
  `pause()` on `PlaybackSession`); dismiss never auto-resumes -- existing tap-to-toggle on the
  video surface resumes it. Description links to ANOTHER video/channel/playlist are a no-op
  inside the sheet: `ShortsPage.onOpenDetail` is `() -> Unit`, already curried to the page's own
  ref by `ShortsPager`, so there is no callback here that can route to an arbitrary linked target
  without threading a new nav callback through files outside this task's scope. Same-video
  timestamp links still seek in place (no callback needed).
- 2026-08-08 | Search Shorts shelf reuses `ShortsPager` via `AppShell.openShortsPlayer`, seeded
  with only the loaded shelf list (no swipe-past-end paging) | Same handoff idiom the channel
  Shorts tab already uses; a second paging path for one shelf isn't earned yet.
- 2026-08-08 | Resolver results cached in memory (LRU 60, TTL 60 min) with an `invalidate` seam |
  PipePipe's InfoCache proves the pattern; replay/back-nav now starts instantly, and the player
  invalidates before every expiry re-resolve so a dead URL can't be served back.
- 2026-08-08 | 401/403/410 load errors never retried by ExoPlayer (custom LoadErrorHandlingPolicy) |
  Default backoff burned 30-90 s before onPlayerError's re-resolve; a dead signed URL can't heal.
- 2026-08-08 | SharedSurface ownership = explicit registry, detach re-homes to the surviving host |
  Compose disposal order between hosts is not guaranteed; ordering-dependent detach left the view
  parentless (intermittent black screen after fullscreen exit).
- 2026-08-08 | googlevideo progressive read in 10 MB ranged windows (ChunkedRangeDataSource) |
  One open-ended /videoplayback request is paced to ~realtime; bounded ranges arrive full speed
  (downloader already proved it). PipePipe achieves the same via synthesized-DASH range fetches.
- 2026-08-09 | Similar recommendations reverted same day | User explicitly wants title search,
  not YouTube's recommendation feed. Don't re-attempt.
- 2026-08-09 | Home merged feed sorted by new VideoRef.uploadEpochMs desc, nulls last | Cross-
  channel recency order; DateWrapper approximation fine for a sort key. Home merge point only.
- 2026-08-09 | playlist_items gained uploaderUrl (schema v6) | Same bug class as WatchHistory
  v1→2; without it playlist-opened videos showed uploader as dead text.
- 2026-08-09 | Share-with/open-with via singleTask + PendingSharedUrl seam into nav.openDetail |
  Reuses the host-agnostic resolver chain; zero per-host wiring beyond the manifest filter.
- 2026-08-09 | PlaybackSession.play() stops+clears before starting a new queue | Old item kept
  rendering into the shared surface during the async resolve (shorts-entry flash); clearMediaItems
  needed, stop() alone can leave PlayerView's shutter open.
- 2026-08-10 | R8 + resource shrinking on release, conservative keep rules | 74→59.5 MB; rest is
  Python/ffmpeg .so bulk R8 can't touch. Search/playback/downloads exercised on device.
- 2026-08-10 | Canonical thumbnails at every persist seam (canonicalThumbnailUrl) | Likes and
  playlist items stored signed ytimg URLs — rot + identify; history already stripped, now shared.
- 2026-08-10 | Shuffle order remapped in playNext/enqueue/move/removeAt (QueueMath helpers) |
  Mutators edited `queue` but not `order`; stale indices desynced next/previous under shuffle.
- 2026-08-10 | Backup parse stops unescaping < | JSON string escapes decode natively;
  the extra unescape corrupted titles containing the literal text.
- 2026-08-10 | Typed channel search results (ResultKind + subscriberCount on VideoRef) | Replaces
  the viewCountText="N subscribers" stopgap; UI formats display, source stays typed.
- 2026-08-10 | ChunkedRangeDataSource range=0-0 probe gated to query-style URLs | HLS segment
  URLs are path-encoded and 400 any range= query param — ungated probe cost one wasted request
  per segment (seen live before the gate).
- 2026-08-10 | Detail re-entry takes playback; FullscreenChrome claim-counted | Similar-chain
  back mismatch + nav bar over shorts-from-Similar, both user-reported, both device-verified.
- 2026-08-10 | YouTube download options exclude manifests; StreamDownloader refuses them | 1080p
  mapped to the HLS master and saved a .m3u8 as the finished video.
- 2026-08-22 | channel search via fork ChannelTabs.SEARCH + shorts shelf in channel Search tab | yt-dlp flat JSON had no short flag; fork handler built from full `/search?query=` url (extractor reads query off originalUrl). Shorts flagged by <=60 s heuristic — platform gives none.
- 2026-08-22 | Shorts tab pages: per-channel `ChannelShortsCursor` (buffer + token), `loadMore` appends an interleaved round, never re-merges | first page leftovers were thrown away by the per-channel cap; re-interleaving over shown items would reshuffle under the pager. Honest end footer when all cursors dry.
- 2026-08-22 | share-with plays FB (Detail) + TikTok (shorts pager); cookie header + muxed-unknown-codec fixes; cutout inset consumed | FB public videos + TikTok routing device-verified; TikTok playback blocked by upstream IP rate-limit, honest error.
- 2026-08-22 | v0.2.5 | share/play Facebook & TikTok, landscape border fix
2026-08-23 | v0.2.6: FullscreenChrome release decided on key, not re-read state | onDispose saw fullscreen=false after exit, claim leaked (nav bar gone, page under status bar)
2026-08-23 | v0.2.7: pager follow-effect reads live PlaybackSession.state, not keyed snapshot | stale index (Detail 0 / prior pager page) scrolled pager + JUMPed playback to wrong short on shelf tap
2026-08-23 | v0.2.8: rename to FYT Player is label-only, applicationId unchanged | new applicationId = new app, no in-place update, library/settings/downloads lost
2026-08-23 | LICENSE: MIT for this repo, APK effectively GPL-3.0 via PipePipeExtractor | user choice; README states both
2026-08-23 | v0.2.9 perf wave: single StreamInfo fetch, LoadControl 2s, probe folded into first window, progress StateFlow split, decoder prewarm, 64MB media cache | measured ~1.5-2s slower than PipePipe per start; three concurrent StreamInfo fetches + HLS were the bulk
2026-08-23 | FormatSelector: progressive pair beats HLS manifest; manifest only as fallback | HLS start = master+variant playlist RTTs before first byte and no range chunking; 4.5s->3.2s cold measured
2026-08-23 | Media disk cache keys: yt|id|itag|lmt for googlevideo, sha256(url) otherwise | SimpleCache index persists keys; a raw signed URL on disk would break the persist-canonical-only rule
2026-08-24 | keep org.apache.commons.compress.archivers.zip.** in R8 | ExtraFieldUtils registers classes by reflection; shrunk build crashed first-run python unzip on FRESH install only (adb install -r over old data skipped unzip, masked it). Verify releases with uninstall + install. v0.2.10
2026-08-24 | Fullscreen bar re-hide: bounded re-asserts (rotation + resume, fullscreen-scoped) via setSystemBarsVisible | OEM re-shows bars after in-process rotation and return-to-app; safe unlike bars-follow-chrome because fullscreen layout ignores bar visibility, so no inset churn. v0.2.13
2026-08-24 | ShortsPager gets isPlaying-keyed setKeepScreenOn | screen timed out mid-short; detail player was the only caller
2026-08-24 | In-app update via GitHub releases/latest + DownloadManager install (visit-logs port) | sideloaded app, releases page is the only channel; per-version banner dismissal, manual check in Settings > App
2026-08-25 | Shorts pager: one surface host under the pager, pages are overlays; thumbnail until firstFrameRendered | reparenting the TextureView per page reset the decoder surface twice per swipe; shutter is black until first frame regardless. v0.2.14
2026-08-25 | warmNext(): resolve N+1 in parallel with N's load | swipe before prefetch landed or a fling (playAt) paid two serial resolves
2026-08-25 | Media HTTP 8s/8s timeouts, transport errors skip backoff, one auto re-prepare on network error | 29s spinner then dead on WiFi->LTE handover; PipePipe reloads from saved position for the same codes
2026-08-25 | youtube /shorts/ share links route to the pager | landed in the landscape Detail player before
2026-08-25 | Seek preview: unbounded height, largest storyboard tile, 160/200dp card, timestamp above, growing thumb | squashed+blurry card vs YouTube/PipePipe; the 40dp slider Box clamped the child, most-frames level = smallest tiles
2026-08-25 | Shorts seekbar: always-visible 10dp dot | YouTube's red dot makes grab-and-drag discoverable; the thin line alone hid the handle
2026-08-25 | Detail: no top bar/⋮; player gets ✕/⌄ top-left, PipePipe prev/next rule, bottom row with quality+speed, gradient, red bar on the video edge | user design after YouTube/PipePipe comparison; the title bar duplicated the body title and the ⋮ sheet duplicated the action row. v0.2.15
2026-08-25 | ControlBar: ONE Slider call site for collapsed+expanded | a drag starting on the idle line expands the bar mid-gesture; two call sites = new Slider instance, old drag never finished
2026-08-25 | PlaybackSession.updateCurrentMeta from DetailScreen | share/open-with starts playback on a title-less ref; mini player + notification showed no title
2026-08-25 | Home Music chip = charts.youtube.com VIDEOS chart (WEEKLY) per content country | the Music topic channel is a global editorial feed, ignored the country setting (always US). VIDEOS 400s without chart_params_period_type. v0.2.16
2026-08-25 | Music chip = charts VIDEOS period DAILY (was WEEKLY) | user picked "Daily top music videos"; more local, moves faster
2026-08-25 | QueueBar inside Detail LazyColumn; sheet rows unkeyed; row tap opens watch page; playAt publishes current before startAt | queue invisible on watch page, duplicate-key crash, tap only swapped media then Detail guard wiped queue
2026-08-25 | queue dedup by pageUrl; enqueue false + toast, playNext moves existing entry after current | user rule: same video never queued twice
2026-08-25 | queue bar docked in AppScaffold bottom on Detail too (not a LazyColumn item); inset spacer when nav hidden | user wants queue at bottom above nav, alone when nav hides; docked bars sat under gesture pill
2026-08-25 | Local chip = language-phrased searches, not a chart | no YouTube chart ranks local artists first (BD charts = Bollywood + global; YT Music charts page for BD has no Trending shelf); "নতুন গান" gl=BD returns BD artists, "new song" returns Hindi
2026-08-25 | Music chip = US: topic-channel trending; else global daily chart | user: keep the old trending feed for US, worldwide elsewhere; Local covers the country
2026-08-25 | Detail ✕ pops to Routes.HOME | user: close = leave the video page entirely, not unwind one
2026-08-30 | Similar = YouTube related, title search fallback | user: PipePipe parity; old search-only decision superseded
2026-08-30 | bare VideoRef enriched at persist time (like/playlist/download) | share opens hand a title-less ref; one detail() at a user action is fine, per-row fetch is not
2026-08-30 | download row size/path from media file, not newest file | subtitle sidecar written last stole findProducedFile
2026-08-30 | extractor local patches live on branch fyt-patches, recorded here | uncommitted search-shorts patch would have been lost on the next bump
2026-08-30 | subtitles = separate long-press action, always .srt | user: not a checkbox in the quality list; English else first
2026-08-30 | Detail follows autoplay/auto-advance via autoAdvances counter | page showed A while B played; counter (not `current`) avoids double-push on user taps

2026-08-30 | watched bar red 3dp on dark track; finished video stored as full position | blue 2dp invisible; a cleared row hid "fully watched"
2026-09-03 | Home feed: all subscriptions, watched kept, pin top while loading | user: 2-day-old IndyDevDan upload unfindable (channel outside the 8 cap); refresh landed weeks back (key-retained scroll under progressive inserts)
- 2026-09-24 | Shorts feed uncapped, gated by FEED_CONCURRENCY | newest-8 cap hid older subscriptions' shorts (Squat University report).
- 2026-09-24 | Loop is per video, resets on play() | YouTube shape; a global repeat flag desynced state (OFF) from player (ONE).
- 2026-09-24 | Extractor rebased to PipePipe v5.3.1 (not shipped) | downloads 403 on it; 0.2.21 ships on v5.2.5 (user choice).
- 2026-09-27 | shorts channel link: fill uploader at source, clear playback on open | shorts-tab listings have no uploader; vertical clip must not leak into mini player
- 2026-09-27 | resume after long pause just plays; dead URL recovers via onPlayerError | proactive 50-min re-resolve slowed resume (user-reported); PipePipe v5.4.0 keeps the source prepared, re-extracts only on error
- 2026-10-06 | DECISIONS.md = index; knowledge split into docs/decisions/ topic files | whole file was ~15k tokens read at every session start
- 2026-10-06 | waves.md folded into topic files; closed Open items moved to Current state, 4 resolved ones dropped | a topic file must be complete on its own; stale open items mislead
- 2026-10-06 | signed-in retry only for age/login walls; yt-dlp 429/403 = hard stop | retrying a rate-limit or bot wall with the account cookie breaks the no-bypass rule and doubled time-to-error
- 2026-10-06 | persistent playback trace (DiagLog) in Settings | user-reported slow start + error not reproducible in 14 device starts; logcat holds ~20 min
- 2026-10-06 | retry budget re-arms after 30 s healthy playback | a second blip late in a long video went straight to the error screen
- 2026-10-06 | PO-token theory for v5.3.1 403s dropped | upstream reads the resolver only in the mweb/SABR path
- 2026-10-06 | resume restarts PlaybackService | device: 25 min paused left no service or media session, process alive
- 2026-10-06 | MediaButtonReceiver NOT added | would start the service as FGS before a multi-second resolve; known FGS-timeout crash
- 2026-10-06 | backup import accepts any https video URL, not only registered sources | owner-only rule dropped saved Facebook/TikTok/X videos
- 2026-10-06 | account cookie no longer sent to yt-dlp | header applied to every request of an extraction; engine ignored it for auth
- 2026-10-06 | dislike fetch off by default, opt-in setting | fork default sent every opened video id to a third party
- 2026-10-06 | slow resumed start measured: HTTP/1.1-only CDN + aborted 10 MB probe window + exact seek at 1080p | user-reported slowness; extraction and age wall ruled out by ~45 timed starts
- 2026-10-06 | SponsorBlock whitelist in DataStore, not Room | avoids a schema migration
- 2026-10-06 | YouTube pairs play as local-manifest DASH (v0.2.24) | bounded requests complete and reuse the HTTP/1.1 connection; user chose it over Cronet/HTTP3
- 2026-10-07 | resume snaps to the containing video segment's start (v0.2.25) | exact resume downloads+decodes keyframe->position first; Media3 SeekParameters do not apply to the initial position
2026-10-18 | UI follows Material 3 via docs/design-system.md | audit: 54 distinct raw dp values, off-scale type, no gate; M3 is what Compose ships
2026-10-18 | v0.2.26: UI rebuilt on Material 3 tokens, strings to resources, gate tests | 54 distinct raw dp values and ~190 Kotlin strings had drifted; a spec plus a failing test is what holds
2026-10-18 | v0.2.27: Settings hub-and-spoke, hints and explanatory copy deleted app-wide | 12 sections / ~50 controls on one scroll; "explaining everything is peak AI slop" (owner)
2026-10-26 | Shorts feed: 4/channel, shuffled pool per refresh | round-robin by subscription order hid late subscriptions; no upload date to sort by
2026-10-28 | shorts feed: 3-day slots, seen last | newest short date orders channels (one detail call each); watched clips stay but sink, so the feed never empties
2026-10-28 | Shorts grid tap resolves clip by pageUrl; feed order frozen while pager open (new landings append) | index into a re-ordering live list opened the wrong clip
2026-10-28 | Shorts rail gets a Captions button (CaptionSheet, filled C when a track is on) | parity with the video player
2026-10-28 | Channel Subscribe buttons replaced by a heart at the end of the name row; tap toggles and shows the Detail ActionMessagePill overlay | user-chosen design
2026-10-28 | Player captions button moved to top-right (Chapters, Captions, Dub); icon is a C in a rounded box, filled when a track is selected | user-chosen design
2026-10-28 | Channel heart moved into the app bar left of Play-all; name row under the bar removed | user-chosen layout
2026-10-28 | Channel Play-all starts the queue then opens the first video's Detail page; Detail entry guard compares queue[index] not current | play() clears current until resolve, guard would replace the queue
2026-10-28 | Queue sheet rows wrap titles to 2 lines | long titles were cut at one line
2026-10-28 | Central transport retry in extraction: 3 attempts, 1 s/2 s waits, only ExtractionError.Network (timeout/DNS/connect/SSL); never walls/429; Network branch logs exception class names | one blip showed 'No connection' on channel/video pages; resolve (resume after long pause) inherits it
2026-10-28 | Queue sheet rows show a 64x36 thumbnail after the position number | user request
2026-10-28 | Queue sheet header: queue title (playlist/channel name) + small (n/N) + current channel line, icon-only blue Shuffle and Clear-all (hand-drawn path glyphs), 8 dp drag handle replaces the tall default | user-chosen variant 2
2026-10-28 | Queue title: channel Play-all = 'Uploads'; playlist/listing Play-all, selection play and add-to-queue pass the playlist name; a row tap opens a one-video queue (title 'Queue') | channel name was shown twice; playlist showed 'Queue'
2026-10-28 | Playlist Play-all/Shuffle/selection play (ListingScreen, PlaylistDetailScreen) start the queue then open the first video's Detail page, like channel Play-all | user request
2026-10-28 | SUPERSEDES 2026-08-08 row-tap rule for PLAYLIST pages only: a row tap queues the whole playlist from that position (ListingScreen, PlaylistDetailScreen); channel/search/home/likes keep single-video taps | user chose it; PipePipe-style single tap kept for non-playlist lists
2026-10-28 | SUPERSEDES 2026-08-25 Detail X pops to Home: X now clears playback and pops the Detail chain back to the origin screen (playlist/channel/library) | user: X sent them Home from a playlist page; Home skipped the origin
2026-10-28 | Detail ⌄ now also pops the whole Detail chain to the origin screen (playback keeps running); X additionally clears playback | one-level pop landed on the previous Detail whose entry guard restarted that video over the playing one; user: ⌄ should follow the same logic as X
2026-10-28 | Quality button is an outlined badge showing the played height or 'Auto' (qualityLabel); Auto radio highlights via qualityIsAuto; same badge on the Shorts rail | static 'HD' was wrong for most streams
2026-10-28 | Watch trail (ui/WatchTrail.kt): single-video queues get prev/next in the player: prev = pop to the Detail below, next = forward trail else first Similar item; no queue list shown; playlist queues keep queue prev/next | user chose option 1
2026-10-28 | Transport buttons (prev/play/next) all sit in scrim circles | prev/next vanished on bright frames
2026-10-28 | Caption size setting: four steps, separate prefs for videos and Shorts, Settings group + chips in the caption sheet; applied via SubtitleView fractional text size | user request
2026-10-28 | "No access-control bypass" rule dropped from CLAUDE.md and DESIGN.md | user: it blocked needed manoeuvres (PO token / SABR for kids videos); older rejections citing it are historical
2026-10-28 | Kids-video >360p route = extractor 5.5.0 + TubePipe SABR/PO-token port (3 steps in extraction.md Open items) | visionos is capped at itag 18 for kids content; only mweb/SABR gives 1080p; TubePipe needs no extractor patch
2026-10-28 | Vendored extractor v5.2.5 -> v5.5.0 (1a09d20e) | SABR/PO-token API the TubePipe port needs; same pin as TubePipe
2026-10-28 | SABR playback + in-app PO token for 360p-only results (mweb retry) | kids videos cap at itag 18 on visionos; TubePipe port, Media3 1.9.4 kept
2026-10-28 | FormatSelector: SABR beats a strictly shorter progressive stream, never an equal one | SABR is the ladder for kids videos; keeps the progressive-first startup win elsewhere
2026-10-28 | PO-token warm-up moved from Application.onCreate to the first resolve (after NewPipeInit.ensure); failure logs the exception class | at launch the downloader did not exist, the cached failure made the first mweb retry throw SabrProtocolException in 2 ms and kids videos stayed 360p; device-verified: Grizzy kids video now source=sabr 1080p
2026-10-29 | YouTube downloads fall back to the bundled yt-dlp when the extractor result has no downloadable track (made-for-kids videos resolve to SABR only); playback unchanged | 0.2.31 regression: kids downloads failed with "No downloadable video or audio track found"; device-verified yt-dlp gives 144-1080p for XqZsoesa55w and downloads+merges in ~43 s
2026-10-31 | Next on a single video = forward trail, or first Similar only while autoplay is on; player gets an autoplay toggle; skip buttons smaller | supersedes 2026-10-28 "Watch trail": Next always offering Similar looked like forced autoplay
2026-10-31 | Comments render YouTube HTML via the Description tab's fromHtml and link routing (Comment.isHtml) | extractor returns HTML; plain Text showed raw <br>/<a> tags
2026-10-31 | README links the versioned APK asset directly, bumped each release | asset name carries the version, so releases/latest/download/<name> cannot work
2026-10-31 | Wall message per AccessChallengeReason in ErrorMessages.kt (player + lists); Sign in only for bot check/age/login, Retry only for rate limit/unknown | one generic wall text gave a useless Sign in button for region/paid/rate-limit walls
2026-10-31 | Detail Download button neutral, primary only when downloaded | filled blue circle was too loud next to outline icons
2026-10-31 | Comment links inert + own tap hit-test (glyph box) | Compose link tap area is the bounding box, swallowed plain-text taps beside a wrapped link
2026-10-31 | walls retry visionos then mweb, except geo/paid | YouTube walls one client while another plays; user asked for TubePipe's fallback
2026-10-31 | MediaSession wraps SessionPlayer; Next/Prev from the shade = in-app rules | ExoPlayer's 2-item window made Next missing/desynced; autoplay and trail were invisible to the session
2026-10-31 | autoplay toggle moved to a switch in the player bottom bar, next to Repeat | approved mock A: the Refresh icon in the top corner did not read as on/off
2026-10-31 | History multi-select Remove = undo snackbar, no confirm dialog; Clear history keeps its dialog | removal is cheap to reverse (rows kept in memory, re-upserted), Clear cannot be undone
2026-10-31 | shade skips start playback + force notification redraw | hidden app never recomposed; Media3 ignores commands-only changes
2026-10-31 | speed control widened to 0.1-3x in 0.05 steps (sheet F: nudge, snapping slider, presets) | the seven fixed rows could not reach slow/fast study speeds; major marks snap so common values stay one drag
2026-11-05 | dedupe caption tracks per language+auto in NewPipeResolver | duplicate formats crashed the caption picker
2026-11-05 | settings hub keeps subtitles only on Account and About; clear-recent-searches is an icon | user: no explanatory subtitles
2026-11-05 | V4 Grid & sheets redesign, underline Home tabs, square segmented + switches, Schibsted Grotesk + Spline Sans Mono | user picked from full-page mocks; no pills
2026-11-05 | de-slop pass: 64 dp icon bar, plain settings icons, grey section headers, single selection cue, no grid-card overflow, no detail icon tiles, no 'Downloaded' label | user: remove AI slop; built + unit tests, device check pending
2026-11-05 | v0.2.38: de-slop build installed, checked on device (Home both orientations, Settings hub, Playback sheet) | closes the pending device check
2026-11-05 | Monochrome accent, white light pages, 56 dp labelled bar, round pre-V4 player chrome | user found lime + grey blocks generic; picked from v5 mocks
2026-11-05 | Home layout: cards / compact / grid; app-bar icon cycles for the session, default in Settings > Content (cards) | user request, copied from omeron's layout toggle
2026-11-05 | Theme F: fixed icon colours (nav, Detail actions), Settings hub colour tiles, sheets take their row colour | user picked mocks v6 F, F1, F5
2026-11-05 | Detail channel row: avatar, name, @handle · subscribers, bell toggles subscription; extractor patch 0003 adds StreamInfo.uploaderHandle | user picked mock v6 B; StreamInfo had no handle
2026-11-05 | Home refresh moved into the app bar (For you only); "New from channels" row removed | user request
2026-11-05 | Downloaded videos play in-app: PlaybackSession.resolveItem uses a COMPLETED download's file first (FyiApp seam), online captions added in the background, Quality sheet offers "Stream instead", missing file + offline = error line | user picked option 2
2026-11-05 | Downloads row tap opens Detail; ⋮ menu has "Open with another app" (chooser) and Remove. Landscape Home skips the Cards layout | user request
2026-11-05 | Library: icon-only switcher + H8 heading (name + grey count); History grouped Today/Yesterday/Earlier this week/Earlier this month/Older with per-group checkboxes; Likes/Channels share History's selection | user picked mocks v7 A1, H8
2026-11-05 | Play all / play selected on Downloads, History, Likes; Downloads multi-select, clear-completed button removed | user request
2026-11-05 | "Untitled" playlist items: rememberVideoActions keyed on the whole ref (Detail passed a stale bare ref); opening a video fills blank playlist titles for it | root cause: VideoActions remembered by pageUrl
2026-11-05 | release signs only when keystore.properties exists; justfile check = tests + lintRelease + assembleRelease | CI builds without the signing key; one local command matches CI
2026-11-05 | ABI splits: arm64-v8a, armeabi-v7a, x86_64 APKs | 32-bit ARM phones could not install the arm64-only APK; x86 32-bit left out
2026-11-05 | launcher icon = mock option 4 "Offset ink" (black play, red offset shadow, white bg) + monochrome layer | matches monochrome UI with one accent; themed icons on Android 13+
2026-11-05 | brightness gesture override cleared when fullscreen ends; starts from system level | media-player convention: brightness belongs to the fullscreen session
2026-11-05 | signing key in GitHub secrets; tag push publishes release | user approved; one command releases all three APKs
2026-11-06 | Extractor patch 0004: embedded player for refused kids videos (SABR backoff skip tried, rejected: server timer) | kids videos took 8-12 s via mweb/SABR
2026-11-06 | Extractor comes from the shared fork repo pipe-extractor-patched as a submodule, patch files dropped | one source of truth for both apps
2026-11-06 | Live streams expose only the HLS manifest (extractor patch) | a live stream's chunk URLs were picked as a progressive pair and stalled at 0:00
2026-11-07 | updater picks the APK matching Build.SUPPORTED_ABIS[0], no fallback | first-.apk pick could offer another ABI's build
2026-11-08 | Shorts slot order is round-robin across channels, random within a round | random per-clip keys alone put 3-4 clips of one channel at the top
2026-11-08 | Shorts ordered by each clip's own date (3-day slots), round-robin across channels per slot | per-channel slots put 3 clips of one channel at the top; needs one detail call per shown clip
2026-11-08 | Shorts grid pinned to top while the feed loads | keyed grid anchored the first-landed tile; newest clips sat off-screen above (device-confirmed, no date lookups failed)
2026-11-08 | Samsung A13 install closed | works with non-arm64 APK via ABI-matched updater
2026-11-12 | ignore embedded caption font sizes | TTML cue size overrode the Shorts/video caption-size setting
2026-11-12 | caption sizes 8/10/14/16 pt; Shorts captions at top | fraction-of-height made Shorts captions huge; bottom of a Short holds title and buttons
2026-11-12 | sleep timer pauses playback, moon in top corner + Shorts rail | YouTube-style list chosen from mock A; End of video dropped (autoplay off already stops)
2026-11-12 | custom sleep timer = hour and minute wheels | chosen from hh:mm mocks (option 3); Compose has no wheel, so a snapping LazyColumn
2026-11-12 | caption/audio pickers ordered: original, written, auto; Latin then other scripts, by English name | platform order (English-name sort, native labels) read as random; sleep timer moved to bottom row
2026-11-12 | extractor pin 55375817 -> ed08d9ca (no caption download during extraction) | app was one patch behind the fork and tubepipe; every video load with captions spent one timedtext request
2026-11-12 | For you tab hidden until a channel is subscribed, Local default; For you switch in Home topics; Shorts no-subs text "No channel with shorts is subscribed yet." | user request: a fresh install opened on an empty feed
2026-11-14 | resume = start at 0 + 5 s dot/time marker on the seek bar, tap seeks | user request; replaces the silent automatic jump
2026-11-14 | sleep timer "When this video ends" added (reverses the 2026-11-12 drop) | user request; autoplay-off does not cover a queue or autoplay on
2026-11-14 | speed: outlined bar button, restructured sheet, floating card in fullscreen | user: filled pill too white, presets stacked left, full-width sheet too much in fullscreen
2026-11-14 | suggestion debounce 300 -> 100 ms | user-reported lag; the wait was the fixed floor
2026-11-14 | suggestions fetched from www.google.com by the app, not via the extractor | device: suggestqueries host resolved 350 ms away under AdGuard DNS; same list from www.google.com at 40 ms
2026-11-14 | For you feed saved to a JSON file and shown at start, one swap after refresh | user: start felt slow; start itself was 0.3 s, the wait was the network feed
2026-11-19 | resume: fresh open = 0:00 + white Resume pill and hint dot; return (Back, trail, restore, headset) = start at saved position | user: dot too small to tap, back-return and long pause must resume directly; chose pill mock B
2026-11-19 | saved position not overwritten while its offer shows | a missed offer lost the old position after 5 s of play
2026-11-19 | seek bars exclude the system back gesture | user: drag from the far edge went Back
2026-11-19 | trace logs rebuffer time and unrequested pauses | user-reported 'more pausing' could not be confirmed or denied from the trace
2026-11-20 | links in descriptions and comments are blue (`fyiExtras.link`) | user: links could not be told from text; the accent is the ink colour
2026-11-20 | Shorts feed saved to a file with its upload dates, shown at start, one swap after refresh | user: Shorts still slow; cost was 1 tab + 4 date lookups per channel on every start, nothing kept
2026-11-20 | comment rows per mock A: avatar, thumb + count, red heart, blue replies line | user chose A of three mocks; avatars draw over an initial so text never waits
2026-11-20 | chapter list timestamps use the link colour | user: chapter list looked plain next to blue timestamp links in other videos
2026-11-20 | comment photo and name open the commenter's channel | user request
2026-11-20 | channel page profile header (picture, name, subscribers, description, two buttons), no banner | user chose mock B and asked to drop the banner
2026-11-20 | Library order Channels, Likes, Playlists, History; channel rows show profile pictures from a memory-only map | user request; pictures are not persisted (image URLs stay in memory)
2026-11-20 | channel page top bar = page colour | user: grey band behind the back arrow looked like a banner
2026-11-20 | channel header reduced to one bar row (picture, name, subscribers, heart, Play all) | user: centred header took too much space; chose mock A2 with the heart icon instead of a Subscribe text button
2026-11-20 | ⌄ minimise pops to the nearest static page, remembers the Detail chain; mini player restores it; Back skips Detail/Shorts player while minimised | user: minimise sometimes landed on or replayed the previous video
2026-11-20 | transport retries: loading 1/2/4 s, playback three re-resolves at 0/2/5 s; SocketException = transport | user: "No connection" shown often with Wi-Fi up, expected several reconnect attempts first
2026-11-20 | debug variant signed with the release key | user wants readable logs on the connected phone; release build exposes none over adb
2026-11-20 | player bottom row 36 dp above the seek line, 20 dp glyphs, chapter title above the row | user: player felt crowded vs YouTube; measured both players at the same 1080x608 px, the difference was the chrome
2026-11-20 | resume pill centred over its dot, clamped at the edges, just above the control row | user: pill sat at the left, far from the dot
2026-11-23 | search text split from the submitted query (TextFieldState), Back walks earlier searches | user: no suggestions after a search, cursor handle stuck, Back went straight Home
2026-11-23 | buffer 50 s / 32 MB, media3 retries on transport errors, exact resume after an error restart | trace: 3 network errors each followed by a 4-5 s rewind; fail-fast stopped loading while the buffer drained
2026-11-23 | Shorts park the minimised video and give it back paused | user: could not start a Short with a video in the mini player; YouTube keeps it paused
2026-11-23 | Auto quality adapts through media3 (ladder in the DASH manifest), badge stays "Auto", sheet says "Auto (720p)" | user: drop quality only on Auto, no flapping, badge with the height is too wide
2026-11-30 | Shorts take a missing channel from the playback resolve, not from a detail() call | the resolve already has it, so it costs no request; search and Similar lockups carry no channel
2026-11-30 | Playlist search results get an icon + "Playlist" thumbnail badge | user: playlists were hard to tell from videos
2026-11-30 | Extractor v5.6.0 merged into `patched`, not rebased | tubepipe pins ed08d9ca; a merge pushes without force and keeps that commit on the branch
2026-12-06 | Download audio substitution stays on the chosen language track | a codec swap across all tracks saved a dub
2026-12-06 | Downloaded / Online switch in the Quality sheet + source glyph in the quality badge | user picked mock C over a corner button or sheet-only
2026-12-06 | Similar defaults to full-width cards, Compact in Settings | user request (friend's screenshot of YouTube's big thumbnails)
2026-12-06 | Queue bar gets Previous/Next/Shuffle; clearing the queue asks first | user: bar could only open or kill the list, and one tap lost a playlist
2026-12-10 | Local decoder fetches the TV player variant | bundled EJS solver fails on main base.js (addOnDisposeCallback); yt-dlp switched to tv on 2026.11.23
2026-12-10 | PO-token attestation uses the WebView's own UA + desktop home (PipePipeClient f67df3e58) | SABR refused tokens ~60 s in; kids videos stopped at 1 min
2026-12-10 | Extractor: upstream v5.6.2+3 merged; pot= on embedded-player URLs | yt-dlp #18051: web_embedded needs a video-id PO token; embedded currently answers SABR-only, so dormant
2026-12-11 | Detail also follows Next/Previous buttons (counter renamed videoMoves) | page stayed on the old video when the queue bar or player skipped
2026-12-11 | Player settings behind a ⋮ menu in portrait; landscape fullscreen shows every button | bottom row was crowded; user picked mocks B + C
2026-12-11 | Finished downloads always copied to the picked folder, partial files deleted with their row | 14 of 17 downloads were never copied; Remove from list orphaned a .part
2026-12-11 | Stream downloads retry stalls from the part file; offline waits instead of failing | CDN stalls failed rows on healthy Wi-Fi
2026-12-11 | Player settings open floating cards beside their button; long language lists behind All languages | sheets covered the video while choosing; user picked mock B
2026-12-11 | Player cards restyled: fixed tile grids, solid ink selection, header row, pointer at the button | cards looked bland and their buttons were uneven; user picked mock A
2026-12-11 | CI runs Gradle with --stacktrace and keeps the problems report | an intermittent packageRelease failure left no cause in the log
2026-12-17 | visionos responses in the PO-token experiment (fexp 52227522) retry on mweb SABR | their URLs 403 past the first minute, which caused 0:59 reconnects and dead resumes
2026-12-17 | Fullscreen screen lock: only brightness and volume drags react | user asked for a YouTube-like lock, button bottom-left
2026-12-17 | github/fdroid product flavors, versionCode x10 + ABI, relicense GPL-3.0-or-later | F-Droid inclusion: no self-updater there, unique code per APK, APK already GPL
2026-12-20 | transport failure before first frame re-resolves fresh | cached URLs that never played can point at a host unreachable from this network
2026-12-20 | caption choice carries to the next item, per videos / Shorts | user asked; replaces "every new item starts Off"
2026-12-20 | fullscreen exit locks portrait until upright | unspecified kept landscape when held sideways with auto-rotate on
2026-12-26 | startQueue keeps the old source while the app is hidden | an empty timeline ends the foreground service, and without it Android 15+ refuses audio focus: autoplay stayed paused
2026-12-27 | ContentUnavailable asks mweb once before it is final | visionos + embed + reel all refuse some kids videos that mweb plays
2026-12-27 | Home tab on Home leaves the whole search chain; Back unchanged | user asked for a straight way home
2026-12-29 | A watch page on a queued video plays inside the queue; shuffle starts from the playing video | the queue was cut to one video or counted as finished, and autoplay took over
2026-12-30 | Download picker selects first, a Download button starts it | user: a tap that starts a download at once is not right
2026-12-30 | Player ⋮ menu = quick tiles; queue bar and mini player stay separate | user's picks from the redesign mocks
2026-12-30 | Share this app = static QR drawable + link to releases/latest | asked for by a user; a fixed URL needs no QR library
2027-01-01 | AppShell owns fullscreen, not each watch page | Next, Previous and autoplay open a new page, which started out of fullscreen
2027-01-01 | Downloads row tap queues the finished list; extends the 2026-10-28 playlist rule | user expects the next download, not a Similar video
2027-01-01 | Online captions join a download only when picked | merging them reloads the source: an audible pause in every downloaded video
