# Extraction: extractor fork, resolver chain, googlevideo, yt-dlp sources, sign-in

## Current state

2026-12-27 (debug build device-verified A059, Wi-Fi): Grizzy & the Lemmings (ou8qMEKviwg) said "This video is unavailable".
visionos refuses made-for-kids videos, this owner disables embedding, and the Android-reel 360p that used to catch
these failed too, so resolve ended in ContentUnavailable, a hard stop. `fetchAfterRefusal` (WallRetry.kt) now asks mweb
once before that, for resolve AND detail: mweb ok in 0.7 s, first frame 7.5 s after opening. A really deleted video costs one
extra request. Upstream PipePipe v5.7.1 (+2, 8c063579) has no fix for this and was NOT merged: conflict in
YoutubeStreamExtractor, and its new exception tree (AccessRestrictedException; unknown playability status is now a plain
ExtractionException) needs `mapNewPipeError` reworked first, or this refusal would map to Unsupported and skip the retry.

2026-12-17 (debug build device-verified A059, Wi-Fi): "reconnects at 0:59" and "long-paused video never plays again" are
one cause. Some visionos player responses carry fexp id `52227522` on every media URL; googlevideo then 403s every
range past about the first minute (no PO token on visionos), so a resume at 10:56 403s at once. fexp `52227521` or
none plays to the end (host test: id predicted the outcome 10/10, about 1 in 4 responses gated). `PoTokenGate`
spots it and `withSabrIfVisionosFallsShort` takes the existing mweb SABR retry (PO token). Device: gated video went
SABR, played past 1:24 and a seek to 55:26.

2026-12-10 (v0.4.3, emulator-verified API 34 x86_64, Wi-Fi, signed out): kids videos stopped about 1 min in. Three
YouTube changes found. (1) The bundled EJS solver throws `a.addOnDisposeCallback is not a function` on the main
`base.js` (yt-dlp #18123); `WebViewJsDecoder` now fetches the TV variant `tv-player-ias.vflset/tv-player-ias.js`
(yt-dlp's default since 2026.11.23), solved offline in node with the same assets; cache files end `.tv.js`. (2) The
embedded player (patch 0004) now answers kids videos SABR-only: 38 adaptive formats, none with a URL. So the
embedded step yields nothing and every kids video goes visionos 360p -> mweb SABR (~4-8 s resolve). (3) SABR PO
tokens were refused about 60 s in (`StreamProtectionStatus` 3, "rejected after 3 attestation recovery retries"):
BotGuard checks the declared UA against the WebView engine. Ported PipePipeClient f67df3e58: the WebView's own UA
(minus `; wv`) for the runtime and every attestation request, YouTube home fetched with `app=desktop`. Peppa
TTx0EHaSMgc and Cocomelon 020g-0hhCAU then played past 1:45 with no invalidation; normal AYFcmnQrZCg still DASH.
Also: embedded-player URLs now carry `pot=` (video-id-bound PO token): yt-dlp #18051 marks web_embedded GVS PO
token required (A/B since 2026-11). Dormant while the embedded player stays SABR-only; NOT exercised on device.
Extractor = upstream v5.6.2 + 3 (f1d2503b) merged into `patched`; PipePipe's main-variant solver fix is
PipePipeClient 378fd8330 (new es5 assets), not taken: the TV variant needed one line.

2026-11-20 (v0.3.8): user reports frequent "No connection" on Shorts and the player with Wi-Fi up. Trace of v0.3.7
(read after the debug build went on): ALL were playback errors 2001/2002 (connect/read timeout, 8 s) on media
requests, Wi-Fi up since the day before, extraction answering in ~0.8 s throughout. Two episodes in 2 h 45 min:
15:56 one Short failed 4 times over ~70 s incl. manual retries on fresh URLs; 16:00 a video failed twice in 10 s,
manual retry 16 s later played. So the media host stalls for 10-70 s; why is unknown (cause class was R8-obfuscated).
Playback gave up after ONE immediate re-resolve; now three (playback.md). Loading also waits 1 / 2 / 4 s (four
attempts) though no loading failure was in the trace. Expect the 16:00 kind to recover unseen and the 15:56 kind to
still end in the error, ~25 s later. Next: the debug trace names the real exception class. `SocketException` ("Connection reset") counts as transport in both
classifiers; before it showed "Not supported yet." unretried. Next report: read the debug build's trace (build.md).
2026-11-30 (release build device-verified A059, mobile data: search, Shorts, playlist, channel page, playback, comments,
Similar list, 144p download; kids and live fallbacks and real walls NOT run): extractor = upstream v5.6.0 (e9818f8e) MERGED into
`patched` as `149816dd`. Merged, not rebased: tubepipe still pins `ed08d9ca`, and a force-push could orphan it. One
conflict, YoutubeSearchExtractor (both sides kept). Upstream main (8fa38a4f) is 6 commits past v5.6.0. App side:
`ReCaptchaException` now extends `AntiBotException`, so `wallReason` tests it first (a 429 read as a bot check);
an unknown uploader is now "" not null, so the source maps blank to null. Upstream 72d83fd4 "channel name is empty for shorts in search" only
returns the fixed text "YouTube Shorts" with no URL: keep `withResolvedChannel`, which replaces it. Codeberg main stops at v5.6.0.

2026-11-06: the extractor is now the submodule `third_party/PipePipeExtractor` = fork `shourovrm/pipe-extractor-patched`
branch `patched` (upstream 1a09d20e + our patch commits; tubepipe pins the same commit). 2026-11-12: pin moved to
`ed08d9ca` (no caption download during extraction: `getSubtitles` no longer fetches the first caption track on
every `StreamInfo.getInfo`; timedtext is rate-limited per IP). Kids-video patch: when
visionos refuses a video (made-for-kids), the extractor asks the embedded player (`WEB_EMBEDDED_PLAYER` +
`thirdParty.embedUrl` + the embed page's `encryptedHostFlags`, as yt-dlp's `web_embedded`) in the same pass and gets
1080p HTTPS formats, so `LowQualityOffer` no longer fires and playback uses the DASH path; the Android-reel 360p and
the mweb retry stay as last resorts, and still carry videos whose owner disabled embedding (the Grizzy & the
Lemmings compilations answer "playback on other websites disabled"; Booba and Masha allow it). Normal videos are
untouched (the fallback only runs after a refusal). Both embed
requests carry the extractor's consent cookie: a signed-in embed page has no host flags, and NewPipeDownloader would
otherwise inject the account session. Tried and rejected: skipping SABR's first-response 4800 ms backoff (it is a
server-side timer; an early resend just gets the remaining wait back). Later the same day: the embedded player is retried once when it answers 360p-only (c3e64b4f), and live streams
offer only their HLS manifest on every client (55375817): visionos served a Booba live stream with `isLive` and an
HLS manifest, but also eight live chunk URLs that FormatSelection took as a progressive pair, so the player showed one
frame and spun at 0:00; now `source=hls`, ready in 3-5 s (KaqhNKCBsE0, ih8IeNBam8o). Open: intermittent googlevideo 403s on embedded-player
URLs (phone: 2 of 7 cold starts clean, the rest mixed 403/200 on the same URL set within one play). Instrumented
2026-11-06: every n and signature resolved, no placeholder left, same sts; so not a decode fault. Seen after dozens
of replays of one video from one network in a day, which reads as server-side throttling; PlayerErrorPolicy
re-resolves and plays about 2 s later. Re-check under normal viewing before touching the media request pattern. Device 2026-11-06: Booba Kt-b9kbJyVs 4.6 s incl. that retry, AC-CHexlKnc 2.0 s, normal AYFcmnQrZCg 2.0 s.

2026-10-31: wall second chance (`WallRetry.kt`): any wall except GEO_BLOCK/PAID gets visionos again after 1s, then mweb + PO token (TubePipe's order), for resolve AND detail (shared lock, so one retry per page). PipePipe itself has no client fallback; same extractor v5.5.0 (`1a09d20e` = upstream main). NOT device-verified on a walled network.

2026-10-28: vendored extractor bumped to PipePipeExtractor v5.5.0 (1a09d20e; TubePipe's pin), two
patches re-ported (search patch shrank to the reelShelfRenderer branch: upstream now walks
gridShelfViewModel itself). App-side API change: `CommentsInfoItem.getCommentText()` returns a
`Description` (`.content`). Builds; NOT device-verified -- the v5.3.1 progressive-403 cause was never
found, so the first device run must check progressive playback, downloads and quality-sheet sizes.

2026-10-06 PipePipe-port (tests green, device-UNverified). FINDING: the v5.2.5 fork defaults
`StreamingService.fetchDislike = true`, so every video open had been sending its id to
returnyoutubedislikeapi.com. `NewPipeInit` now latches it OFF; Settings > Video page has the
opt-in ("asks returnyoutubedislike.com about each video you open"). Chapters:
`info.streamSegments` -> `VideoDetail.chapters` -> tappable list in the Description tab.
Search filters: `VideoSource.providesSearchFilters` + 3-arg `search` (default ignores the
filter); `source/newpipe/SearchFilterItems.kt` finds the fork's filter items BY NAME via
`searchQHFactory.availableContentFilter/availableSortFilter`; type + sort chips on results.

2026-10-06 wave 2 (tests green, device-UNverified): OkHttp does NOT strip a hand-set Cookie /
X-Origin on a cross-host redirect (only Authorization) -- `NewPipeDownloader` now tags requests
it injected the session into and a network interceptor strips Cookie/Authorization/X-Origin on
any non-youtube.com hop. `executeAsync` delivers exactly one terminal callback. The account
cookie is no longer passed to yt-dlp (`--add-header` applied to every request of an extraction
and the engine ignored it for auth anyway); `EngineResolver` takes no arguments.

2026-10-06 review wave (tests green, device-UNverified): `ExtractionError.AccessChallenge` carries
an `AccessChallengeReason` (AGE_RESTRICTION, LOGIN_REQUIRED, BOT_CHECK, RATE_LIMIT, GEO_BLOCK,
PAID, UNKNOWN). The signed-in TVHTML5 retry in NewPipeResolver runs ONLY for age/login -- it
used to fire on every wall, i.e. a cookie-bearing second request straight through a 429 or bot
check. yt-dlp `HTTP Error 429` / too many requests / rate limit and `HTTP Error 403` now map to
AccessChallenge (hard stop) instead of Unsupported, which fell through to the WebView tier and
re-hit the walled page. Statuses match the "http error NNN" shape only (bare digits hit video
ids). Resolver logs go through `DiagLog` (see playback.md).
**2026-10-28 EXTRACTOR NOW VENDORED:** the build compiles `third_party/PipePipeExtractor` (v5.2.5 +
our 2 patches, exported to `third_party/patches/`); no sibling checkout is needed. `~/repos/PipePipe`
(single upstream checkout, pulled to `3fd38c6`) is only where updates are fetched from; the
lowercase `~/repos/pipepipe` clone was deleted. Update recipe: `third_party/README.md`.
Always `./gradlew clean` after changing the extractor.

**EXTRACTOR PATCHES (must survive every extractor bump):** fork checkout `~/repos/PipePipe/PipePipeExtractor`
remotes: `upstream` = codeberg.org/NullPointerException/PipePipeExtractor (fetch only),
`origin` = github.com/shourovrm/PipePipeExtractor (ours, default branch `fyt-patches`; the
submodule clone was SHALLOW -- `git fetch --unshallow upstream` was needed before GitHub
accepted a push, and a 75 MB pack needs `-c http.postBuffer=1048576000`). Branch `fyt-patches`
= upstream tag + two commits: `f23f1133` search collects shorts
shelves (reelShelf/gridShelf/shortsLockupViewModel) + composite-build gradle tweaks, `409d738`
related items include a shorts shelf. Bump recipe: `git fetch upstream --tags && git rebase <newtag> fyt-patches && git push
origin fyt-patches --force-with-lease && git push origin --tags`, re-verify JSON keys against a
live watch page, clean build, playback smoke.
Live finding 2026-08-30: anonymous innertube `next` (WEB/MWEB/continuation) carries NO shorts
shelf -- only signed-in/personalised sessions get one -- so the related patch is dormant until
sign-in works; keep it anyway.

2026-08-22 wave (v0.2.5): share/open-with plays Facebook (landscape) and TikTok (shorts pager)
via yt-dlp tier1. Cookie header from yt-dlp's per-format `cookies` (TikTok CDN needs
tt_chain_token/ttwid); codec-unknown progressive mp4 now selectable as muxed (Facebook sd/hd);
tiktok hosts in the VIEW filter + `openSharedUrl` routes vertical-clip hosts to the shorts pager.
Landscape white/grey left strip FIXED (AppScaffold consumes the display-cutout inset). yt-dlp
in-app update works (bumped to 2026.08.19 on device).

2026-08-08 "No connection" ROOT CAUSE FIXED (device-verified: the exact 403 video now plays):
signed-in sessions swapped the fork's player client to `tv_downgraded` (TVHTML5), whose
ciphered-signature URLs googlevideo 403s for popular videos even after correct sig/n decode.
Player client is now ALWAYS `visionos` (unciphered URLs, play fine); `tv_downgraded` only as a
one-shot age-wall retry (`NewPipeInit.withSignedInPlayerClient`, used by NewPipeResolver on
AccessChallenge + session present). Supporting fixes, all landed: local sig/n decoder
(`source/newpipe/WebViewJsDecoder` + `SharedWebViewRuntime`, ported from PipePipeClient, EJS
solver assets under `assets/ejs/`) registered via `YoutubeApiDecoder.setLocalDecoder` — kills
the api.pipepipe.dev remote-decoder dependency (device DNS couldn't resolve it; undecoded sig =
guaranteed 403); googlevideo ranges now ride the `range=` QUERY PARAM (official-client shape)
instead of the Range header in both `ChunkedRangeDataSource` and `StreamDownloader` (range-param
windows answer HTTP 200, not 206 — downloader loop handles both, empty window = EOF); media UA
on `/videoplayback` is the platform default (`http.agent`), never a browser string (client/UA
mismatch is 403-bait), with Origin/Referer/Sec-Fetch added for WEB/TVHTML5-signed URLs only
(mirrors PipePipe's YoutubeHttpDataSource); ChainResolver: tier0 owns YouTube outright — NO
yt-dlp/WebView fallback for YouTube resolve failures (yt-dlp keeps non-YouTube + channel Courses
delegate); playback errors map honestly (`isNetworkCause`) — HTTP-status failures say "Can't
play this video right now", never "No connection". Extractor checkout merged to v5.2.5 (code
identical to 5.2.4 + version bump; local JDK-21 toolchain patch kept). Redaction-safe wire
diagnostics kept on purpose: `NewPipeResolver` logs media URL param NAMES only,
`MediaHttp` logs client/UA-prefix/range-flags/response-code only.

2026-09-24 (v0.2.21) DEVICE-VERIFIED (Nothing A059): Settings "Sign in again" + a Sign in / Sign in
again button on AccessChallenge in player and shorts (`settings/YoutubeSignIn.kt`; fresh=true
clears WebView cookies first, stored session kept until a new one lands). Extractor SHIPPED =
v5.2.5 + our 2 patches (local checkout on branch `backup-fyt-5.2.5`, GitHub `fyt-patches-5.2.5`).
v5.3.1 rebase lives on `fyt-patches` (local + GitHub) but is NOT shipped: see Open items.

2026-08-10 (v0.2.3) device-verified: ChunkedRangeDataSource probes totals for clen-less
QUERY-STYLE /videoplayback only (HLS segments are path-encoded, range= query on them = HTTP 400).

2026-08-09 wave (tests green, device-UNverified): Share-with/open-with: manifest SEND(text/plain)
+ VIEW filters (youtube/youtu.be/facebook/fb.watch/twitter/x hosts), `singleTask` +
`onNewIntent`; first https URL in the text → `nav.openDetail` via a `PendingSharedUrl`
compose-state seam (cold start waits for NavHost). YouTube rides tier0, FB/Twitter fall through to
yt-dlp tier1 — no per-host code.

2026-08-08 field-report wave (tests green, device-UNverified): IOException no longer blanket-maps
to Network ("No connection" spam fix — only real transport exceptions in an 8-deep cause chain
qualify).

2026-08-07 wave: content **language + country** settings (`Prefs.contentLanguage/contentCountry`,
`settings/ContentSettings.kt`) latch into `NewPipeInit` and reach the extractor as
`Localization`/`ContentCountry`; changes apply live (`setupLocalization`), no restart. Optional
first-party **YouTube sign-in** (`YoutubeLoginActivity` WebView on Google's real sign-in page →
`YoutubeAuth` app-private prefs → `NewPipeDownloader` attaches Cookie/Authorization SAPISIDHASH/
X-Origin to youtube.com hosts only), surfaced as `settings/AccountSettings.kt`. Channel **Courses**
tab delegates to yt-dlp (NewPipe has no such tab).

2026-08-06 wave: NewPipeExtractor v0.26.4 is BOTH tier-0 of the resolver chain AND the YouTube
VideoSource (`source/newpipe/NewPipeYoutubeSource`, id stays "youtube"): search, channel tabs,
playlists, detail, comments, seek thumbnails, shorts (providesShorts=true now). yt-dlp keeps
downloads, channel Courses tab and resolver fallback (searchChannel moved to the fork 2026-08-22).
Paging via PageToken (JSON-serialized NewPipe Page).

- **Age-gate wave LANDED (2026-08-07, device-verified):** extractor is now PipePipeExtractor,
  built from source via composite build (`includeBuild` + coordinate substitution in
  settings.gradle.kts; source is `third_party/PipePipeExtractor` since 2026-10-28, earlier a sibling
  checkout). Signed-in age-gated video plays via tier0 in <2 s.
- Zulu mystery SOLVED and fixed: the fork hardcodes `Localization("zu")` for all YouTube
  extraction (`YoutubeService.getLocalization` override) — deliberate, it blocks server-side
  title translation, so "original titles" is permanently on and can never be a toggle. Textual
  dates therefore arrive in Zulu; list/comment mappers now format `uploadDate` (DateWrapper,
  parsed via the fork's own zu timeago patterns) through `englishAge()` and fall back to raw
  text only when parsing failed. Device-verified (comments show "1 hour ago").
- 2026-08-08 wave (device-verified except where noted): resolver LRU cache (60 entries/60 min,
  `ChainResolver`, `StreamResolver.invalidate` seam), expired-URL fast-fail policy + resume
  staleness refresh (REMOVED 2026-09-27, see Tried / rejected),
  `SharedSurface` ownership registry (black-screen race fix — race never reproduced on demand,
  fix is registry-by-construction), googlevideo chunked ranged reads
  (`player/ChunkedRangeDataSource.kt`, 10 MB windows, mirrors StreamDownloader) for full-speed
  transfer instead of realtime pacing.

## Open items

- Extractor v5.3.1 (`fyt-patches`): direct/progressive googlevideo URLs 403 (downloads fail,
  quality-sheet HEAD sizes 403); HLS playback + shorts fine. Cause UNKNOWN. PO token is NOT it
  (checked 2026-10-06 against upstream c68e10e): `getYoutubePoTokenResolver` has one call site,
  YoutubeStreamExtractor.java:2467, inside the mweb/SABR path; the visionos path never reads
  it, in 5.2.5 or 5.4.0. Diagnose from a run on that branch (player-client + url-param-name
  log lines). Also needs `Comment.text` from `Description` (getCommentText type changed).
- Upgrade target is now v5.4.0: both patches pass `git apply --check` on it (subagent-run, not
  re-verified), Downloader + YoutubeJavaScriptDecoder interfaces unchanged, android_vr client
  removed upstream (2a9a92fb), SABR rewritten (c82d0030). mweb/SABR needs app-side PO-token
  generation; rejected under the no-bypass rule until that rule was dropped 2026-10-28. Now open:
  it is the only known route to >360p for made-for-kids videos (visionos gets itag 18 only).
- Chunked-source probe for clen-less PROGRESSIVE URLs is live but not yet exercised on device
  (playback rides HLS manifests now) — verify when a progressive-only video shows up.
- Made-for-kids videos >360p: IMPLEMENTED 2026-10-28, builds + 598 unit tests green, NOT device-
  verified (no APK installed by this session). Shape: `LowQualityOffer` (no HLS master and max
  height <= 360) -> `NewPipeResolver.withSabrIfLowQuality` retries once on mweb via
  `NewPipeInit.withPlayerClient("mweb")`, keeps visionos 360p on any failure -> SABR streams map
  to `Protocol.SABR` MediaFormats (url `sabr://<videoId>`, one per itag, audioCodec "mp4a" since
  the SABR source muxes audio) and `SabrSources` holds the live StreamInfo (memory, LRU 20) ->
  `MediaItemFactory.sabrSourceFor` builds `SabrDashMediaSource` (TubePipe's Media3 port of
  PipePipeClient, `player/sabr/`) on Dispatchers.IO (`createOnIo`; the constructor opens the
  session = network) -> PO token minted by `LocalDomPoTokenProvider` (BotGuard JS in
  `SharedWebViewRuntime`, `assets/sabr_po_token.js`) registered by `SabrRuntime` in FyiApp.
  `FormatSelector`: a SABR format strictly taller than the best progressive candidate wins;
  equal height keeps progressive. Downloads exclude SABR; a YouTube download with no non-SABR track falls back to the bundled yt-dlp (see downloads.md Current state).
  Device checklist: Peppa Pig TTx0EHaSMgc and Cocomelon 020g-0hhCAU play above 360p to the end;
  quality sheet lists 144-1080 and switching works; a normal video still starts on visionos HLS
  (no mweb retry in the trace); an old genuinely-360p upload retries mweb once and still plays;
  PO-token mint time (first play after cold start, DiagLog) is acceptable; signed-in session.
  Known gaps: no max-video-size cap on track selection, so a SABR spec may adapt above the chosen
  itag; a dub pick on a SABR video is ignored (SABR picks audio itself); a SABR prefetch dropped as
  stale never releases its session; `SabrSources` eviction after 20 videos makes a late play of an
  old queue item throw "stream info is gone" (re-resolve fixes it).

## Gotchas
- visionos URLs with fexp `52227522` (PO-token experiment) 403 after ~1 min; a fresh resolve can land in the same arm. Check fexp before blaming network or expiry.

- SABR PO tokens bind to the WebView engine: any hard-coded browser UA in the attestation path gets them refused
  about a minute into playback, with no error before that.

- Media3 1.9.4's `MediaPeriod` lacks `setUsesStreamPrerollFlags`/`setEndPositionUs` (1.10+); the
  two delegating overrides were dropped from `SabrDashMediaSource` -- re-add on a media3 bump.
- The mweb retry fires for EVERY 360p-only, HLS-less result, not just kids videos: a genuinely
  360p upload pays one extra extraction (plus a PO-token mint on first use) before playing.
- PO tokens bind to visitorData (session) or the video id (content) and identify the device:
  memory only, never DiagLog. `LocalDomPoTokenProvider` bootstraps from www.youtube.com through
  `NewPipe.getDownloader()`, so a signed-in session's cookie rides that GET (TubePipe's did not).

- The "no access-control bypass" rule was removed from CLAUDE.md/DESIGN.md on 2026-10-28. Lines in
  this file and LOG.md that cite it record why something was rejected at the time, not a live ban.

- `StreamInfoCache` has no clear-all: toggling the dislike setting only affects videos fetched
  afterwards (a cached one keeps its state up to 60 min).
- TikTok CDN 403s without session cookies; yt-dlp's per-format `cookies` is Set-Cookie shaped
  (name=val; Domain=..; Path=..) -- strip attributes to a `Cookie:` header (EngineResolver.cookieHeaderFrom).
- TikTok IP-rate-limits repeated extraction: same request that gave 206 flips to 403 after ~10 hits,
  and yt-dlp then wants curl_cffi impersonation (can't ship on Android; = bypass). Honest error only.
- Facebook `Cannot parse data` hits ~2/3 of public URLs intermittently (yt-dlp extractor, upstream);
  some fail on one network and play on another. Not fixable under the no-bypass rule.
- Facebook sd/hd progressive mp4 arrive with NO vcodec/acodec keys -- treated as muxed(unknown),
  else FormatSelector rejects them. `none` still means absent (video-only stays video-only).
- Signed-in `tv_downgraded` (TVHTML5) URLs are ciphered and googlevideo 403s them for popular
  videos even with a correct sig/n decode. Never make it the default client again — visionos
  always, TVHTML5 only for the age-wall retry.
- visionos progressive URLs carry NO `c=` param and often no `clen` — `ChunkedRangeDataSource`
  then passes through un-chunked (old pacing risk); watch for stutter reports on long videos.
- The fork's remote decoder (api.pipepipe.dev) silently yields unusable URLs when unreachable:
  a missed decode leaves SIGNATURE_PLACEHOLDER/raw `n` in the URL with NO exception. The local
  WebViewJsDecoder must stay registered before any resolve.
- googlevideo `range=` param windows answer HTTP 200 (not 206) and past-EOF gives an empty 200
  body, never 416.
- visionos playback rides HLS: FormatSelector prefers manifests, so googlevideo traffic is mostly
  SEGMENT fetches whose params are PATH-encoded (no query string — `c=null` in MediaHttp logs is
  normal). Appending a `range=` QUERY param to those answers HTTP 400; never range path-style
  URLs. Query-string presence is the progressive-vs-segment discriminator.
- A bare channel URL does not list videos — the engine returns the channel's TABS as playlist
  entries. Channels must be asked for `/videos` explicitly (`channelTabUrl`).
- Search paging refetches cumulatively: page N asks the engine for N×pageSize results and drops the
  earlier ones. The search protocol takes a count, not an offset. Real listings page properly with
  `--playlist-start`/`--playlist-end`.
- `Listing.key` is assumed to be a full channel/playlist URL, because that is what `detail()` puts
  there. Anything else constructing a `Listing` must honour that or `listing()` breaks.
- Engine self-update API, confirmed against the artifact's bytecode: `YoutubeDL.version(context)`,
  `YoutubeDL.updateYoutubeDL(context, channel)`, and `YoutubeDL.UpdateChannel._STABLE` /
  `._NIGHTLY` / `._MASTER` — the leading underscore is the real API, not a typo.
- ChainResolver hard stops (AccessChallenge/ContentUnavailable rethrows) were LOG-SILENT — cost a
  debugging session. They log tier + exception class now; keep it that way.
- Upstream NewPipeExtractor has no logged-in concept at all, so `YoutubeAuth`'s headers ride on
  whatever InnerTube client the extractor picked. PipePipe's fork additionally swaps the YouTube
  player client when signed in (`NewPipe.setYoutubePlayerClient`, fork-only API). If sign-in turns
  out not to lift age gates on device, that missing client swap is the first suspect.
- `NewPipe.init` must read the latched language/country from `NewPipeInit`, never take them as
  ensure() arguments: init is lazy (first extractor call), so a call site passing defaults would
  silently overwrite the user's setting long after prefs loaded.
- PipePipeExtractor (fork) API vs upstream 0.26: `ChannelTabs` lives in `linkhandler`,
  `ChannelTabInfo` in `channel`; `AntiBotException` replaces `SignInConfirmNotBotException`;
  thumbnails/avatars are plain `...Url` Strings again; `CommentsInfoItem.getCommentText()`
  returns String and has NO channel-owner flag.
- Fork search REQUIRES a registered content filter: `searchQHFactory.getFilterItem(0)` ("all").
  An empty filter list throws a bare `RuntimeException("we have a problem here")` — invisible
  in logcat because it maps to Unsupported; `NewPipeErrors.logged()` (class + frames, never
  messages) exists precisely for this.
- Channel-tab paging can pass `FilterItem(ITEM_IDENTIFIER_UNKNOWN, ChannelTabs.X)` — the tab
  factory matches by name only. Search cannot (registry check).
- Fork `Downloader` adds abstract `executeAsync`; `CancellableCall.setFinished()` must run on
  EVERY exit path or the extractor's await-latch hangs the resolve. `Response` ctor wants raw
  body bytes alongside the string (SABR reads protobuf bodies).
- Fork login = `ServiceList.YouTube.setTokens(cookie)` + player client `tv_downgraded`
  (anonymous: `visionos`), BOTH reapplied on login/logout (`NewPipeInit.applyAuthState`).
  Downloader-level header injection alone does NOT log the extractor in — `addLoggedInHeaders`
  reads only the service tokens.

## Tried / rejected

- Facebook search / page-video subscriptions — impossible, not deferred. yt-dlp has no Facebook
  search extractor and no page-listing extractor (single video/reel IDs only; feature request open
  since 2023); NewPipeExtractor and its forks have no Facebook service; Graph API page-video
  listing needs App Review plus a page-owner token; RSS-Bridge's bridge is chronically anti-bot
  broken. Facebook can only ever be "paste a direct video link". Anything more is scraping against
  active enforcement, which the no-bypass rule excludes.
- Swapping NewPipeExtractor for PipePipeExtractor (the PipePipe fork, also GPLv3) — rejected for
  this wave. Same root package and `NewPipe.init` shape, but it forked before upstream's 0.24
  restructure (`ChannelTabs` lives in `linkhandler`, `ChannelTabInfo` moved), so ~15 of our imports
  and their signatures would need porting and every flow retesting. Login needed only app-layer
  header injection, which upstream supports fine. Revisit only if the player-client swap turns out
  to be required for age-gated content.
