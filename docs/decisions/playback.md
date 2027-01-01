# Playback: player, session, queue, fullscreen and insets, captions, background service

- 2026-12-20 (just check; NOT device-verified, needs a physical rotation): leaving a LANDSCAPE fullscreen locks portrait until the phone is held upright (`restoreOrientationAfterFullscreen`, OrientationEventListener), then unspecified. Releasing straight to unspecified with auto-rotate on and the phone sideways kept the page landscape, where the 16:9 header fills the screen and looks like fullscreen (user report: exit "rotates and goes back to landscape"). Theory only: auto-rotate was OFF when checked that day.
- 2026-12-20 (unit + just check; NOT device-verified): captions follow the user's choice to the next item, remembered separately for videos and Shorts (`captionChoiceForVideos` / `captionChoiceForShorts`, memory only, so a fresh start is Off). Same language if the item has it, else its first track (original language). Off turns it off for that kind. Downloaded items whose captions arrive later (`addOnlineCaptions`) do not pick it up.
## Current state
- 2027-01-01 (emulator-verified; seen in the A059 trace as a second `source=progressive`): a downloaded file no longer stops for a moment 1-2 s in. Online captions were merged into the source as soon as they arrived, which reloads it. They are now only listed, and `selectCaption` reloads when the user picks one. `addOnlineCaptions` must run after the state update: a cached lookup answers at once and the update would drop its tracks.
- 2027-01-01 (emulator-verified: auto-advance, queue Next / Previous, autoplay, single-video Next / Previous, Back): fullscreen carries over to the next video. Each video opens its own Detail page, and the page held `fullscreen`, so every change ended it. AppShell now holds it and calls `setFullscreen`; a page doing that on dispose would undo it for the page replacing it. The screen lock still ends with the video.
- 2026-12-30 (emulator light, dark, font scale 1.3; corner buttons and CC also on A059; user picked "Quick tiles" from .mockups/redesign): the portrait ⋮ menu is three tiles (Loop, Autoplay, Sleep timer, state in words, ink = on), a row of speeds (1x-2x, More opens `SpeedCard`), Quality, Chapters. Loop and speed act in place; Loop on dims Autoplay. The old M3 `Switch` was invisible when off (`outline` on white). Close, minimise and ⋮ share `CornerButton` (dark disc). `CaptionsGlyph` = Material CC paths (the single C read as ©). Fullscreen Autoplay = its name + a small square switch. Queue bar + mini player: user kept the current two bars over the merged mocks. Fullscreen row not looked at with captions.
- 2026-12-29 (emulator-verified 2026-12-30 with local files, autoplay on: row tap, end of item, Back, Shuffle switched on at item 2 of 3 plays all three before autoplay; row tap and end of item also on A059): two ways a list lost its remaining videos and autoplay took over. (1) A watch page opened on a video of the running queue (row tap, Back to an earlier queue item, reopen after an error) replaced the queue with that one video; `PlaybackSession.playForPage` now moves within the queue. A video outside the queue still starts its own. (2) Shuffle put the playing video at a random place in the order, so the entries before it never played; `QueueMath.shuffleOrderFrom` puts it first.
- 2026-12-26 autoplay / shade Next / trail skips on a single video while the app is hidden: `startQueue` no longer stops and empties the player then (it still does while visible, for the shutter). Emptying it made media3 drop the foreground service at once; Android refused the restart, and Android 15+ denies audio focus to a hidden app without one = next video loaded but paused. Device-verified A059 (Android 17, debug): before, service lost at the autoplay moment + `startForegroundService() not allowed`; after, foreground kept through Home, shade Next and screen off. The paused state itself did not show on A059 (it granted focus anyway).
- 2026-12-20 (unit + just check; NOT device-verified): a transport failure before the item's first frame re-resolves FRESH (resolver invalidated); after a first frame it still reuses the cached formats. Trace that day, mobile data: dash sourceSet, no frame for 36 s, SocketTimeoutException, the cached retry stalled again, the user's reopen (fresh resolve) played in 2.5 s. Trace carries no video id, so it is not proven that this was the video the user reported.
- 2026-12-17 (device-verified A059 debug, landscape fullscreen): screen lock. `ScreenLockButton` bottom-left above the seek bar and chapter title, fullscreen only, shown with the controls. Locked: controls, resume pill and sponsor skip hidden; seek drag and double-tap seek ignored; brightness/volume drags still work; a tap or Back shows only the lock (Back does not leave fullscreen). Leaving fullscreen unlocks. Portrait has no brightness/volume gestures, so no lock there.
- 2026-12-11 (device-verified A059 debug, dark theme; user picked style A "Ink grid" from .mockups/sheets/player-cards-style.html): every player card has one look. `CardHeader` (tinted icon tile, title, current value), choices in `TileGrid` fixed columns (sizes 4, languages 2 / 3 in fullscreen, quality 3, speed 5), `ChoiceTile` selected = solid primary with onPrimary text, others surface + hairline (download picker shares it). Caption size = "Aa" tiles drawn at each size (name is the spoken label). "English (auto)" splits to name + note line (`splitTrackLabel`). Card has 6 dp shadow and a pointer at the button that opened it (`PlayerControls.onAnchor`, ⋮ for menu-opened cards; none in Shorts). Light theme not looked at on device.
- 2026-12-11 (device-verified A059 debug, light; user picked mock B): Captions, Dub, Quality and Speed open a floating card next to their button, not a bottom sheet (`PlayerCard`, `CardPlacement`): under the video in portrait (a Popup, since the player is only video-tall), above the control row in fullscreen (480 dp, scrolls if short), left of the rail in Shorts. Captions/Dub cards show at most 5 tracks (`cardTracks`, playing one swapped in) + "All languages (N)", which opens `PlayerPanel`: right side panel in fullscreen, tall sheet elsewhere; search, groups "Original" / "Auto-generated". Caption size comes first and is tiles (a 4-segment bar cut off "Extra large"). Speed presets 0.25-3x in two rows of five, 1x ends row one. Tile labels full-strength (grey read as "off"). Sleep timer and Chapters are still sheets. Dark theme not looked at.
- 2026-12-11 v0.4.4 (device-verified A059 debug, light, portrait + landscape fullscreen): loop button outlined while on. Watch page follows Next / Previous too (`PlayerState.videoMoves`, was `autoAdvances`). Player bar (user picked mocks A+B, C, D1): portrait = time, Captions, Dub, Fullscreen; ⋮ top-right opens `PlayerMenuSheet` (Chapters, Quality, Speed, Sleep timer, Loop + Autoplay switches). Landscape fullscreen = every button on the row (`FullControlButtons`), no ⋮; a portrait fullscreen keeps the compact row + ⋮. Fullscreen Quality = `QualityCard` (tiles, above the seek bar, like `SpeedCard`). Buttons in `PlayerControlRow.kt`; `ControlBar` takes them as a slot. Dark theme not looked at.
- 2026-12-06 (device-verified A059 debug, light): queue bar = position, title, Previous, Next (dim when nothing to skip to), Shuffle, Close; the decorative ^ went (tapping the bar still opens the list). Shuffle (bar and list) is filled while on and shows "Shuffle on/off" on tap (`ShuffleButton`); every queue icon names itself on long-press (`LabelledIconButton`, M3 `TooltipBox`). Both Clear actions ask first (`ConfirmDialog` in QueueBar, "Close the playlist", body counts the videos that go; copy rule forbids the "?").
- 2026-12-06 (device-verified A059 debug): a downloaded video can play from the file or online. `PlayerState.source` (`PlaybackSource` DOWNLOAD/ONLINE, null = no download) replaced `playingDownload`; the quality badge shows a tray-tick or cloud glyph; the Quality sheet has a Downloaded / Online segmented switch (user picked mock C), `PlaybackSession.switchSource` keeps the position. Online brings back every height and the audio-language button. Online holds until the next `play()` (Back to the video plays the file again). Shorts pass the same sheet; Shorts badge has no glyph.
- 2026-11-23 Auto quality is adaptive (device-verified A059 release only for: starts at the ceiling, badge "Auto", sheet row "Auto (1080p)", plays and buffers 50 s; capped at 30 KB/s it went 1080p -> 144p once the buffer fell under 25 s and never stopped playing, and was back on 1080p about 30 s after the cap was lifted; a Short opens on Auto with its own ladder). `FormatSelector.select(adaptive = true)` puts the lower same-codec renditions (same container/headers, with byte ranges, one per height; VP9 profile kept apart) into `Paired.stepDownVideos`; `buildDashManifest` writes them as more Representations; media3's `AdaptiveTrackSelection` switches at segment boundaries. Up needs 20 s buffered (`QUALITY_INCREASE_MIN_BUFFER_MS`), down only under 25 s buffered (default). `DefaultBandwidthMeter` starts at 100 Mbit/s so a video opens on its tallest rendition as before. Viewport constraint cleared (Settings ceiling decides). Every stream starts on Auto (`qualityIsAuto`); a pinned height rebuilds with one rendition; `selectedHeight` follows the playing rendition (`onVideoSizeChanged` + `player.videoFormat.id`). Trace: `source=dash renditions=N`, `quality height=.. was=.. estimateKbps=..`, `rebuffer .. estimateKbps=..`.
- 2026-11-23 (device-verified A059 release, from the Shorts tab grid and from a search shelf): a Short opened while a video is minimised no longer closes at once. `MinimizedTrail.parkForShorts` -> `PlaybackSession.park` sets the queue aside (refs, index, title, position; shuffle order is lost); Shorts closing calls `PlaybackSession.closeShorts` (was `clear`), which reloads the parked queue PAUSED at its position (`startAt(pausedAtMs=)`), so the mini player is back. Any non-Short queue drops the parked one. `MinimizedTrail.active` is false while parked. Not run: a Short opened from a full Detail page (not parked by design: Detail restarts its video), parked queue with several items.
- 2026-11-23 (device-verified A059 release, 26 min video on Wi-Fi): buffer 50 s ahead (was 12-20 s) capped at 32 MB (`MAX_BUFFER_BYTES`); transport load errors keep media3's default retries (the fail-fast stopped all loading at the first dropped socket, the buffer drained, then the app re-prepared); an error restart of the same item resumes at the exact position (the segment snap replayed 4.0-4.9 s in the trace = the reported "jumps back"; a saved-position resume still snaps). Test: Wi-Fi + data off 15 s mid-play -> no stop, no jump, buffer back to 50 s. Trace: `rebuffer .. afterSeek=`, `playerError cause=` is now the root cause class. Cost: a dead host now takes longer to reach "No connection" (media3 retries before the app's own 0/2/5 s).
- 2026-11-20 bottom row closer to the seek line (device-verified A059 portrait, paused): row 40 dp tall, pushed 24 dp into the slider box's touch-only top area (icons centred 36 dp above the line, was 44 dp, ~60 dp with a chapter title), glyphs 20 dp (`Sizes.controlGlyph`), chapter title moved ABOVE the row. The buttons overlap the slider's touch box by 8 dp; `zIndex(1f)` on the row makes them win there. Verified by adb taps: a button's lower edge toggles it without seeking, a tap just above the line under a button seeks without toggling, a drag on the line scrubs. YouTube's own row is centred 27 dp above its line with two icons; going closer than 36 dp leaves under 16 dp of seek zone under our seven. Fullscreen row unchanged except the glyph size; not looked at on device.
- 2026-11-19 resume (device-verified A059 portrait unless marked): a FRESH open (`PlaybackSession.play`) starts at 0:00 and offers the saved position for 5 s after the first frame as a `ResumeButton` pill (PlayerScreen, fixed height: it must not move when the controls auto-hide at 3 s; since 2026-11-20 a 24 dp pill in the dot's colour (`warning` fill, `onWarning` text; user chose mock A, light theme seen on device, dark theme not) reading only "Resume" (spoken "Resume from 5:48"), 56 dp above the player's bottom edge so it fits between the 64 dp pause button and the control row, centred over the dot and clamped 16 dp inside the side edges, `resumeDotCenterX` + `resumePillLeft`; device-verified A059 portrait: left clamp, centred at 5:48 of 11:18, tap resumes; right clamp unit-tested only; at the left it covers the chapter title for its 5 s) plus a non-tappable amber `ResumeDot` on the seek bar. A RETURN (`PlaybackSession.playContinuing`) starts directly at the saved position through `segmentStartFor`, no offer: Detail re-entry after Back (`startedOnce` rememberSaveable in DetailScreen), watch-trail Previous/Next, headset resumption (`resumeLastPlayed`). While the offer shows, `persistPosition` skips that video (`offerHeldFor`), so playing from 0:00 cannot overwrite the position on offer; once it lapses unaccepted, saving resumes and replaces it. An offer whose first frame arrives after 5 s of playback (video started in the background) is dropped. NOT device-verified: restore after process death (`am kill` cannot kill the paused foreground service), fullscreen, the late-first-frame drop, headset resumption.
- 2026-11-19 seek bars declare `systemGestureExclusion()` (player 40 dp box, Shorts slider): a drag from the screen edge seeks instead of going Back. Device-verified on the player bar with a control swipe elsewhere still going Back; Shorts bar not run.
- 2026-11-19 trace lines `rebuffer ms=.. bufferedAheadMs=..` (buffering after the first ready: a seek or a stall) and `paused by player reason=..` (a pause nobody pressed). Measured on A059 Wi-Fi: every seek costs 0.9-2.3 s of buffering, VPN on or off; no stall without a seek in ~80 s.
- 2026-11-14 (device-verified A059 for the last item with autoplay on: stayed ended, nothing started; queue with a prefetched next item and Shorts NOT run): sleep timer option "When this video ends" = `SleepTimer.pauseAtEndOfVideo()` sets ExoPlayer `pauseAtEndOfMediaItems`; PlaybackSession cancels it on `PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM` or on STATE_ENDED (and then starts no next item / autoplay). Moon shows a plain dot while armed. It stays armed across a manual skip.
- Sleep timer (2026-11-12): `SleepTimer` object (own main-thread scope) pauses the player after Off/15/30/45/60 min or Custom (hours 0-12 + minutes step 5 on `NumberWheel`s, shows the pause clock time); moon in the player bottom row left of Speed and in the Shorts rail, badge = minutes left; not saved. Device-verified: 1-min custom timer paused a Short.
- Track order (2026-11-12, `TrackOrder.kt`): captions = Off, original language (written before auto), written, auto; audio = original, rest. Each group Latin-script labels then other scripts, A-Z by English language name. Original = audio track flagged original, else the single auto caption track, else none (no title guessing). Device-verified on a 16-dub video.
2026-10-31 (b): the media session wraps `SessionPlayer` (ForwardingPlayer over ExoPlayer), not ExoPlayer.
Notification/lockscreen/headset Next+Previous = `QueueMath.canSkipNext/Previous` (queue: next/prev index;
single video: watch-trail entry or autoplay on) and run `skipNextFromSession/skipPreviousFromSession`
(queue -> skipNext/skipPrevious; single -> AppShell's trail lambdas via `setTrailSkips`, else the autoplay
lookup). Buttons refresh on queue change, trail change and the autoplay pref. Device-UNverified; test per
the 2026-10-31 LOG line.
2026-10-31: single-video Next = the forward trail first, then the first non-Short Similar video, the
latter only while autoplay is on (`WatchTrail.nextTarget`, 2 unit tests). Autoplay off and no trail = Next
is HIDDEN, not disabled. Prev unchanged (only when the entry below is a Detail page). Queue Next/Prev
unchanged. The autoplay pref (`autoplay_next`, same one as Settings) has a toggle in the player's top-right
corner (`PlayerTopActions`, Refresh glyph, lit while on). NOT device-verified: check the glyph reads as
autoplay and that Next appears and disappears as the toggle flips.
2026-10-28 (c): the slider preview label pill is as wide as its text, centred on the thumbnail card and
clamped inside the player (`seekPreviewLabelLeftPx`, 5 unit tests); the title is cut only if wider than the
player minus margins. The card keeps its 160 dp width. Still not device-verified (adb cannot start a slider
drag that shows the card): a hand drag confirmed the chapter name shows, the first version cut it at the
card width, which this replaces.

2026-10-28 (b): while the slider is dragged, the preview card label reads "2:00 One small file" (position, then
the chapter at the scrub position, title ellipsised, card stays 160 dp) when the video has chapters, and keeps
"2:00 / 8:00" otherwise (`seekPreviewLabel` in ChapterMarkers.kt, 6 unit tests). The horizontal-swipe seek HUD
and the Shorts scrub label are unchanged. NOT device-verified: adb touch injection never showed the card
(swipe, draganddrop and held motionevent all failed to trigger it), so check by hand.

2026-10-28 (built, 546 unit tests green; device pass in LOG): control bar is icon-only. Bottom row = time
label + Captions / Speed ("1x" glyph) / Quality ("HD" glyph) / Loop / Fullscreen at 40 dp; the kebab menu is
gone. Top-end corner (`PlayerTopActions`, controls visible, page and fullscreen) = Chapters (when the video
has chapters) and Dub (when >1 audio track). Chapters: `DetailScreen` calls `PlaybackSession.setChapters(
pageUrl, chapters)`; the player filters by current pageUrl (`chaptersForPage`), draws 2 dp notches on the
seek bar (`ChapterMarkers`) and the current chapter title above it; the sheet seeks on tap. Dub: `MediaFormat`
carries audioTrackId/language/label/isOriginalAudio; NewPipe tier0 no longer drops alternate audio
(`originalAudioOnly` removed), default pick stays the original track; `selectAudioTrack` rebuilds the source
like `selectQuality` and keeps position. yt-dlp and WebView tiers expose no dubs. Fullscreen portrait videos
drop the 10 dp row gutter so the icon row fits 360 dp.


2026-10-07 (v0.2.25, tests green, NOT YET RUN ON A DEVICE -- phone was in use by another
session): resume starts at the START of the video segment containing the saved position
(`PlaybackSession.segmentStartFor` -> `MediaItemFactory.segmentStartMs` ->
`DashUtil.loadChunkIndex` on the video representation -> `segmentStartAtOrBefore`). Targets
cause (3) of the measured slow start: no keyframe->position download/decode before the first
frame. Applies to every startAt with a resume position (saved position, error re-resolve,
retry). Falls back to the exact position when: not a DASH pair, index unreadable, lookup over
2.5 s, or the rewind would exceed 15 s. Logs `resume snap used=.. rewindMs=.. lookupMs=..`.
The lookup reads the same init+index range the player asks for next; that second read should
come from the disk cache (VERIFY on device: no second `range=0-N` request for the video itag).

2026-10-07 DEVICE RUN of v0.2.24 (Nothing A059, WiFi + VPN, install -r over user data):
- DASH path live: every YouTube pair logs `source=dash`, plays, all `range=` chunks answer 200.
  visionos responses DO carry initRange/indexRange. Request shape as designed: init+index per
  stream (`range=0-578` audio, `range=0-1204` video), then bounded segments on a REUSED
  connection (ttfb ~133 ms vs ~790 ms on a new one that night).
- A/B on the same resumed videos, same session, disk cache bypassed (throwaway build):
  sourceSet->firstFrame dash 2.1 / 3.2 / 1.8 / 2.4 s vs progressive 5.0 / 3.2 / 2.8 / 2.7 s; one
  contended pair went the other way (6.6 vs 5.2 s). n is small and the link was noisy
  (~1 MB/s): DASH is not worse and looks ~1 s better; NOT a proven number.
- Verified: paused seek holds (1:34 -> 3:05, stays paused); quality switch while paused stays
  paused and keeps position; Loop icon toggles ("Loop this video" / "Stop looping"); "Skips on"
  switch on the channel line; Shorts fast up-up-down lands on the swiped-back clip (load
  index=2 then index=1, final = 1).
- NOT verified on device: queue remove-above-current, autoplay hijack, long-pause service
  restart + notification, error-policy branches, sponsor markers/skip button, chapters,
  captions over DASH, expiry re-resolve, headset resumption (still dormant).

2026-10-06 (v0.2.24, tests green, NOT YET RUN ON A DEVICE -- phone was disconnected): YouTube
video+audio pairs play as ONE `DashMediaSource` built from a local SegmentBase manifest
(`player/DashManifestBuilder.kt`, init/index byte ranges from the extractor's ItagItem via
`MediaFormat.segmentIndex`, `media3-exoplayer-dash` added). Every request is a bounded
`range=` window read to completion, so the HTTP/1.1 connection is reused -- the fix chosen for
the measured slow resumed start (see Open items). Same data stack as before (cache ->
ChunkedRangeDataSource -> OkHttp); a DataSpec(P, L) becomes `range=P-(P+L-1)`, no Range header.
Fallback to the old two-progressive merge with a logged reason (`source=progressive
reason=noSegmentIndex|headersDiffer|notGooglevideo|manifestRejected|manifestParseFailed`);
Single/HLS/non-YouTube unchanged. Playback log prints `source=dash` when it is used.

2026-10-06 PipePipe-port wave (465 tests green, device-UNverified except a play smoke):
`player/PlayerErrorPolicy.kt` -- pure `classifyPlayerError(facts, budget)` -> action, executed
by onPlayerError. BEHIND_LIVE_WINDOW = seekToDefaultPosition + prepare (max 3/item); decoder
init failure with a released surface (IllegalArgumentException mentioning "surface", PipePipe's
test) = prepare() in place, 10 s cooldown; other decoder errors = ONE fallback to the next
lower rendition via selectQuality; expired URL = one re-resolve; a 403 on the fresh
URL is shown, never retried. Transport failure (2026-11-20, v0.3.8) = three re-resolves, waiting 0 / 2 / 5 s
(`PLAYBACK_TRANSPORT_RETRY_DELAYS_MS`), own budget, re-armed with the rest after 30 s healthy play. NOT device-verified
against a real stall (see the v0.3.7 trace in extraction.md). SponsorBlock: 8 categories x Off / Skip automatically / Show skip
button (`core/SponsorPolicy.kt`, per-category DataStore keys, default sponsor=auto so old
installs behave the same), seekbar markers, "Skip <category>" overlay, per-channel whitelist
(DataStore string set; "Skips on" / "Skips off" switch at the right of Detail's channel line,
full sentence only in the content description -- user found the sentence-long button too long). Still the sha256 4-char prefix fetch. Session takes a
`sponsorPolicy` lambda (was `sponsorBlockEnabled`). Loop control = icon button
(`player/RepeatGlyph.kt`, red when on).

2026-10-06 wave 2 (425 tests green, device-UNverified): skipNext/skipPrevious publish
index/current synchronously (`switchToItem`), like playAt. startAt reads the resume position
in parallel with the resolve and starts the source AT it (`setMediaSource(source, ms)`).
`loadedRef` = what the player really holds; position is persisted before every clear and no
longer on a rebuffer (`shouldPersistOnStop`). `startPlaybackService()` swallows a refused
start (background autoplay on Android 12+). Any resume (toggle, replay, retry) restarts
PlaybackService: DEVICE FINDING 2026-10-06 -- after 25 min paused the process was alive but the
service and media session were gone, so resume played with no notification / lockscreen /
headset control. ChunkedRangeDataSource reads through `WindowChain` (one empty reopen, then
IOException -- was unbounded recursion). Sponsor skip guard clears when position goes back
before the segment (Loop). videoWidth/Height reset on a new item.

2026-10-06 review wave (370 tests green, device-UNverified until noted): autoplay-next lookup is
a stored job (`autoplayJob`), cancelled by startAt/clear and re-checked against the ended item
before play() -- it used to replace whatever the user picked meanwhile. removeAt/move always
drop the prefetch slot and remap `window` (`QueueMath.indexAfterRemove/indexAfterMove`); the
old `i < index` path left stale queue indices, so the next item inherited the previous one's
formats/captions/sponsor segments and prefetch stopped for the rest of the queue.
`setWakeMode(WAKE_MODE_NETWORK)`. resolveItem maps any non-ExtractionError to Unsupported
(`failItem`), plus a scope-level CoroutineExceptionHandler backstop -- a resolver tier bug used
to crash the process. selectQuality keeps playWhenReady. seekTo publishes `progress` (paused
seek no longer snaps back). Retry budget (`retriedIndex`) re-arms after 30 s of continuous
playing. Playback trace: `DiagLog` (app-private file, 64 KB cap, Settings > Video engine >
Playback log) records load/resolve/ready/first-frame ms, toggle branch + paused ms, playerError
code/http/action, non-2xx videoplayback -- class names and codes only, never URLs.

2026-08-25 (v0.2.17) queue on the watch page, DEVICE-VERIFIED: AppScaffold docks `QueueBar` above the nav bar on
every non-fullscreen route incl. Detail (stays when nav auto-hides; nav-inset spacer under the
docked bars when nav is hidden); sheet rows have no pageUrl key (duplicate
enqueue crashed); row tap = playAt + openDetail, and playAt publishes `current` synchronously so
Detail's entry guard does not replace the queue. Music chip = charts VIDEOS + DAILY. Queue
never holds one pageUrl twice: enqueue returns false ("Already in queue" toast), play next moves
the existing entry to right after current (QueueMath.playNextTarget).

2026-08-25 (v0.2.15) player chrome redesign, DEVICE-VERIFIED (Nothing Phone): Detail has NO top
bar and no ⋮ (title lives once, under the video; the ⋮ sheet's only unique item, Play next, is
still on long-press of cards elsewhere). Idle portrait = 3dp red line + 10dp dot on the video's
bottom edge; touching the dot starts the drag AND brings the controls up (one Slider call site in
ControlBar for both states -- a second call site orphaned the in-flight drag, isScrubbing stuck).
Tapped = top-left ✕ (PlaybackSession.clear + pop the whole Detail chain back to the screen it was opened from) and ⌄ (`MinimizedTrail`: pops Detail + Shorts player entries to the nearest static page, playback keeps running in the mini player; mini-player tap pushes the popped chain back if it still plays its top; while minimised, Back skips Detail/Shorts player entries under a static page), centre
⏮ ⏸ ⏭ with prev/next shown independently only when they exist (PipePipe rule), bottom row
time · 720p · 1x · CC · fullscreen above the bar (portrait) / below it with 24dp side inset
(fullscreen), gradient instead of the black band. Preview-grid button + OverflowControls deleted
(JumpGridSheet/PreviewGridGlyph remain in PlayerOverlays, unused). Queue chip removed from the
action row. Seek preview card 160/200dp, largest storyboard tile, tiles >=45px. Shorts: dot
always visible, 5dp line while dragging, 50x90 tile card on drag. Mini player title was blank on
bare-URL opens: DetailScreen hands the enriched ref to PlaybackSession.updateCurrentMeta.

2026-08-25 seekbar/preview pass vs YouTube+PipePipe (device-verified): scrub card was squashed
to ~27dp by the 40dp slider Box (now `wrapContentHeight(unbounded)`), storyboard level now
largest-tile (160x90, was 80x45 = most-frames), card 160dp portrait / 200dp fullscreen with
titleMedium timestamp above it, thumb 12dp idle -> 20dp dragging, transport hidden while
scrubbing, tiles <60px = pill only. Shorts bar keeps its thin line + an always-visible 10dp dot.
Not done (proposed 5/6): bar on the video's bottom edge with a gradient instead of the black
band; fullscreen 24dp inset; YouTube-style fill-the-video preview.

2026-08-23 (v0.2.9) PERF wave, device-measured tap-to-first-audio (same 3 videos, same network):
before 4.5s cold / 3.1-3.7s warm; after 2.6-3.2s cold / 1.9-2.9s warm; PipePipe 2.9 / 1.7-2.0.
What landed: (1) ONE StreamInfo fetch per video (`source/newpipe/StreamInfoCache.kt`, in-flight
dedup + 60min TTL, fetch runs on its own scope so a cancelled Detail effect can't fail the
playback resolve awaiting it; `ChainResolver.invalidate` -> `tier0.invalidate` clears it; age-wall
retry forces refresh). (2) `DefaultLoadControl` 12s/20s/2s/3s (PipePipe values). (3)
`ChunkedRangeDataSource` first window doubles as the probe (reads Content-Range), a `range=`
refusal falls through to passthrough like the old probe did. (4) position/duration split out of
`PlayerState` into `PlaybackSession.progress` -- only progress bars collect it, the 500ms tick no
longer recomposes MiniPlayer/QueueBar/PlayerScreen/ShortsPager. (5) `WebViewJsDecoder.prewarm()`
1s after first resume: WebView + player upload + compile off the play path (1.7s measured). (6)
64MB `SimpleCache` (`player/MediaCache.kt`) outside the chunked source; keys are `yt|id|itag|lmt`
or sha256(url) -- never a raw signed URL on disk. (7) BIGGEST single win: `FormatSelector` now
prefers a progressive video+audio pair over the HLS manifest (manifest = fallback for live/HLS-
only). HLS cost two playlist round trips before the first byte and bypassed range chunking.
Non-YouTube (FB/TikTok/X): verified one yt-dlp run per open already; 2/4/6 apply to them as-is.

2026-08-23 (v0.2.6): FullscreenChrome claim leak FIXED (device-verified: Detail fullscreen ->
back -> back to Home keeps nav bar + status-bar padding). Any Compose `onDispose` must decide
on the effect KEY, never re-read the state it is keyed on -- by dispose time it already holds
the new value.

2026-09-24 (v0.2.21) DEVICE-VERIFIED (Nothing A059): Replay = centre button turns into a Refresh
glyph at STATE_ENDED (`PlayerState.ended`), togglePlayPause seeks 0 + plays; controls come up at
the end. "Loop" text button in the bottom row (red when on) = RepeatMode.ONE, per video (play()
resets the player's repeatMode).

2026-08-30 (v0.2.20) DEVICE-VERIFIED: Queue sheet: Shuffle text button (no glyph in icons-core).

2026-08-24 (v0.2.13) DEVICE-VERIFIED (Nothing Phone, gesture nav): fullscreen entry+rotation = no
bars; Home->relaunch while fullscreen = bars stay hidden (ON_RESUME re-assert); exit = no
right-shift. Still unverified on a 3-button-nav OEM device (the original reporter's hardware):
- **Fullscreen nav/status bar reappearing** (3-button-nav OEMs): the single entry hide got undone
  by the OEM re-showing bars after the in-process rotation and after return-to-app. Fix: bounded
  fullscreen-scoped re-hides in PlayerScreen (orientation key + ON_RESUME), reusing
  `setSystemBarsVisible`. NOT bars-follow-chrome (still banned, see Tried/rejected) — PipePipe
  re-asserts the same way; safe because layout ignores bar visibility while fullscreen
  (`contentWindowInsets = WindowInsets(0)`), so re-hides can't churn insets. Exit path untouched.

2026-08-10 (v0.2.3) device-verified on the A059: shuffle order remapped through every queue
mutator; Detail re-entry takes playback (Similar-chain back mismatch fix); FullscreenChrome
claim-counted (shorts-from-Similar full-bleed fix).

2026-08-09 wave (tests green, device-UNverified): `PlaybackSession.play()` now does
`stop()+clearMediaItems()` first: new-queue start while something else played left the old item
running (audio + frame) on the shared surface ~1 s until the async resolve landed — the "shorts
shows previous video" flash. clearMediaItems is what actually closes PlayerView's shutter (stop
alone can skip the same-period check).

2026-08-08 field-report wave (tests green, device-UNverified): `PlaybackSession.retryCurrent()` +
Retry button on player error states (except AccessChallenge — honest wall keeps no retry) and
togglePlayPause routes to it on error/STATE_IDLE (stuck-after-background fix); player gestures got
edge dead zones (24dp sides / 32dp bottom for system back/home), 24px slop before mode lock, and
full-height-drag ≈ 150% range sensitivity (float accumulator); h:mm:ss time labels
(`formatPosition` seam, feeds mini player too); tap in fullscreen shows system bars with the
chrome (entering fullscreen seeds controlsVisible=false or paused video would pin bars on) --
REVERTED since, see Tried / rejected; PipePipe queue semantics — row taps everywhere open Detail [SUPERSEDED 2026-10-28: playlist row taps now queue the whole playlist from that position; other lists keep single-video taps]
(single-item play), whole-list play only via explicit Play All/Background; autoplay-next pref (off
default, title-search based, honest subtitle) via injected `autoplayNext` lambda + STATE_ENDED
latch.

2026-08-07 wave (device-verified): Queue **close = clear** (`PlaybackSession.clearQueue`, × on the
strip + "Clear" in the sheet) keeps the playing item and drops the rest. Both seekbars got real
touch targets (40dp bounds, unchanged 2.5/3dp art) and the shorts bar clears the nav-gesture zone.

2026-08-06 wave (device-verified): Queue append works after queue exhaustion and toasts feedback.
Background playback works: `PlaybackSession.play()` starts `PlaybackService` (media3
MediaSessionService), notification/lockscreen/Bluetooth controls, `Prefs.backgroundPlayback`
honored reactively (pause on ON_STOP when off). Captions: `Resolved.captions` →
`SingleSampleMediaSource` merged per track, off by default, CC button + `CaptionSheet` picker,
selection survives quality switch. Edge-to-edge chrome (scaffold background behind status bar).

- 2026-08-08 late wave (device-verified): fullscreen-exit right-shift FIXED — the OEM skips the
  window's inset re-dispatch after the in-process rotation; every app-side cache (Compose holder
  AND getRootWindowInsets) then serves landscape values to the portrait layout. Fix is a forced
  WindowManager relayout round-trip (`window.attributes = window.attributes`) on fullscreen exit
  + onConfigurationChanged, plus AppScaffold snapshotting root insets keyed on
  configuration/fullscreen with a double re-read tick. Playback-position resume LANDED
  (device-verified): `Prefs.savePlayPosition` (default on, third toggle in HistorySettings),
  FyiApp owns pref gating + near-end-clears (>=90% clears the row, <5s not saved),
  PlaybackSession saves every ~5s tick + on pause + at STATE_ENDED and resumes via
  `loadPosition` in startAt (shorts never resume). Resume bars in Library now light up.

## Open items
- 2026-11-23 adaptive Auto unchecked: `renditions=N` in the Playback log, AV1 10-bit vs 8-bit in one ladder, a step down inside a Short. Throttle rig for a rerun: `adb reverse` + `settings put global http_proxy` to a rate-capped CONNECT proxy on the desktop (the phone ignores `ingress_rate_limit_bytes_per_second`).
- 2026-11-23 the slow Short did not reproduce (same clip loaded fast at 1080p later): the slowness was the media host at that moment, not the clip.
- 2026-11-23 one Short (a "24/7 Live" clip, 1080p) arrived slower than real time (~120 KB/s, buffer +0.3 s per 2.5 s) and stalled every few seconds while the next Short loaded whole at once. No buffer size fixes that; the player holds one fixed rendition (no drop to a lower one on low throughput). Not investigated further.
- 2026-11-23 crash 2026-11-22 14:44 v0.3.9 `ForegroundServiceDidNotStartInTimeException` ~30 s after a load that never got ready; no app frames, trigger not found (we call plain startService).
- 2026-11-23 old trace: 218 of 223 rebuffers ended with >= 5 s buffered (median 0.5 s long), bursts every 1-2 s: probably seeks; the next trace's `afterSeek=` settles it.
- Device-verify: resume button in fullscreen and after process death; end-of-video timer with a queued (prefetched) next item and in Shorts; the 4 dp gap beside the outlined speed button.
- Honor 200, seen once by the user, not reproduced: in fullscreen the fullscreen button drew garbled and could not be tapped for a while. No code change made; needs a screenshot or a repro. Fullscreen controls use a fixed 24 dp side inset and no rounded-corner inset.
- Shade Next/Previous hidden on a single video with autoplay off once its page is not on top (the 2026-10-31 rule): user is checking whether that is what they see.

- Headset/lockscreen play after the service died: `onPlaybackResumption` + last-played prefs
  are wired (`Prefs.lastPlayed`, page URL + title only) but DORMANT -- the manifest has no
  `androidx.media3.session.MediaButtonReceiver`. Not added on purpose: it starts the service as
  a foreground service, and a 2-5 s resolve before promotion is exactly the
  ForegroundServiceDidNotStartInTimeException in Gotchas. Needs a device session to try.
- Everything in the two 2026-10-06 waves is device-unverified (phone was in use by another
  session). Verify: fresh install, search-play-download, queue remove-above-current, shorts fast
  swipes, pause quality switch, paused seek, long-pause resume + notification, cancel during
  resolve, 1080p-cancel-then-720p download.
- SLOW START, MEASURED 2026-10-06 on the A059 (WiFi + VPN, v0.2.23 + waves, instrumented
  throwaway build). Fresh video: resolve 1.4-2.6 s (one 4.6 s), then ~1.1 s to first frame.
  Video WITH a saved resume position: +1.5-3.5 s (worst seen 7-10 s tap-to-frame on a cold
  process). Not the age-wall retry: none ran in ~45 starts. Causes, each measured:
  (1) googlevideo rr hosts are HTTP/1.1-only over TCP (`curl --http2` -> 1.1, no ALPN; h3 works),
  so OkHttp cannot multiplex; (2) a resumed start first opens a 10 MB window at 0, reads
  1-36 KB (moov+sidx) and aborts it, which kills that connection -- the seek request then pays
  a second full connect (new conn ttfb ~430 ms vs ~135 ms reused; two in a row);
  (3) exact seek: after the seek request, 1.4-2.5 s to download keyframe->position at 1080p on a
  ~1.3 MB/s link. Media3 1.9.4 applies SeekParameters only in seekToInternal, NOT to the initial
  position, so a keyframe-snapped resume is not available by a setter.
  CHOSEN + BUILT in v0.2.24, device-UNVERIFIED: PipePipe-style DASH manifest from init/index
  ranges. Verify first on reconnect: Playback log says `source=dash`; plays, seeks, A/V in sync;
  resumed start sourceSet->firstFrame vs the numbers above; range= chunks answer 200; captions;
  quality switch; whether visionos responses really carry initRange/indexRange (else every
  video logs reason=noSegmentIndex and nothing changed). Cause (3), the exact-seek download, is
  addressed in v0.2.25 by segment-start resume (device-UNVERIFIED): compare `firstFrame` minus
  `sourceSet` on resumed starts against the v0.2.24 numbers (1.8-3.2 s), and add `lookupMs`. Not chosen: small head window; Cronet/HTTP3 (UDP often blocked on VPN, big dep).
  The user's "shows an error msg" was never reproduced -- read Settings > Playback log first.
- SponsorBlock: enabled-off pref, k-anonymity segment fetch (sha256 4-char prefix, never the
  full video id), auto-skip in the session ticker. Device playback verified but an actual
  sponsored-segment skip is still user-unverified.

## Gotchas
- YouTube TTML captions carry a size (Media3: 1/15 of view height) that overrides ours; the shared SubtitleView sets `setApplyEmbeddedFontSizes(false)`. Caption sizes are fixed pt (8/10/14/16), not a fraction of video height; Shorts lift captions to the top via `setBottomPaddingFraction(CAPTIONS_AT_TOP)`.
- Link-opened (bare) refs take the resolved title before the MediaItem is built (startAt), so notification + mini player have it. Device-verified 2026-10-31.
- Media3 notification redraws on playback/metadata events only, not on available-commands change: PlaybackService calls triggerNotificationUpdate() on onAvailableCommandsChanged.
- A hidden app does not recompose: session Previous/trail-Next must start playback themselves (AppShell), not rely on the Detail page's play effect. Device-verified 2026-10-31.
- ExoPlayer holds <=2 items, so its own hasNext/seekToNext is wrong for the session (jumps into the
  prefetch slot without moving `index`; reason SEEK so onMediaItemTransition ignores it). Never hand
  the raw ExoPlayer to MediaSession; Next/Previous belong to `SessionPlayer`. Command changes outside
  the player's events need `refreshSessionCommands()`, or the notification keeps stale buttons.

- Retry re-arm after 30 s healthy play means a host that serves ~30 s then 403s every fresh URL
  re-resolves once per >=30 s, unbounded. Accepted (PipePipe has no bound at all); cap it if a
  report shows that pattern in the Playback log.
- Landscape cutout is a 126px LEFT system inset on this OEM; any nested Scaffold/TopAppBar re-pads
  it into a grey strip unless AppScaffold consumes WindowInsets.displayCutout (device-verified).
- `AppScaffold` consumes system-bar insets for the whole app. A full-bleed surface opts out via
  `ui/AppScaffold.kt`'s `FullscreenChrome.active` seam (set by `DetailScreen`, same package) —
  used by the fullscreen player; a future full-bleed screen (shorts pager) reuses the same seam.
- Storyboard tile interval is derived as `duration / tileCount`, not published by the engine. Scrub
  previews may drift on very long videos until measured on a device.
- `Protocol.DASH` formats (yt-dlp tier) still throw in `MediaItemFactory`: the dash dependency
  exists now, but the DASH path is built only from PROGRESSIVE YouTube pairs.
- There is exactly ONE shared video surface. `AppScaffold` therefore hides the mini player and
  queue bar on the detail route — mounting both would have the mini bar steal the surface from the
  full player mid-playback.
- Only ONE screen may hold the shared video surface at a time. `AppScaffold.isFullPlayerRoute`
  gates the mini player and queue bar off those routes — add any new full-bleed route to it.
- Leaf media source factories (`ProgressiveMediaSource`, `HlsMediaSource`) IGNORE
  `MediaItem.subtitleConfigurations`; only `DefaultMediaSourceFactory` reads them. Sideloaded
  captions on the hand-built `MergingMediaSource` need one `SingleSampleMediaSource` per track
  merged into an outer `MergingMediaSource`.
- The POST_NOTIFICATIONS "media session exemption" does NOT hold in practice: this OEM keeps an
  unrequested app at importance=NONE and the media card never shows. MainActivity requests the
  permission once at launch. Verified on device both ways.
- A STARTED (never bound) MediaSessionService must call addSession() itself — onGetSession only
  fires on a controller bind, and without registration media3's notification manager never
  attaches: no notification, no foreground promotion (startForegroundCount stays 0).
- Start PlaybackService with startService, never startForegroundService: media3 promotes to
  foreground itself once a session is engaged; the manual FGS contract killed the whole app
  (ForegroundServiceDidNotStartInTimeException) whenever promotion hadn't happened yet.
- enqueue() must call prefetchNext() like every other queue mutator — without it, anything queued
  after the queue exhausted (player parked in STATE_ENDED) silently never played.
- A resolve failure for the current item must stop + clear the player: the previous queue item
  otherwise keeps playing under the error guardrail and auto-advances over it later.
- NewPipe lists each caption language once per format (VTT/TTML/SRT); resolver keeps one per language+auto, else CaptionSheet crashes on duplicate LazyColumn key.

## Tried / rejected

- Proactive re-resolve on resume after 50 min paused (`isStale`) — REMOVED 2026-09-27: made
  every long-paused resume pay a full extractor call though YouTube URLs live ~6h. PipePipe just
  plays and recovers on error; so do we (onPlayerError, retry re-armed per play press).
- Bars-follow-chrome in fullscreen (tap shows status bar with the controls) — REVERTED. Repeated
  insetsController hide/show inside a fullscreen session wedges this OEM's inset delivery: after
  exit the window keeps landscape insets and the portrait page renders shifted right. Three
  workarounds failed (requestApplyInsets, WM attribute round-trip, root-inset snapshot — the
  snapshot also latches because Android mutates Configuration in place, so remember keys never
  re-fire). Bars now change exactly twice per session (hide on entry, show on exit); the decor
  inset listener (SystemBarInsetsState) and the WM round-trip stay as hardening.
  PipePipe's recipe if this is ever re-attempted (researched from source): their activity
  RECREATES on rotation (no configChanges), player survives in a Service, fullscreen/system-UI
  state recomputed from scratch on reattach; bars-follow-controls via legacy systemUiVisibility;
  and they STILL hand-reset insets ("Apply window insets because Android will not do it when
  orientation changes from landscape to portrait" -- Player.toggleFullscreen +
  setFragmentListener zero the padding manually). The OS bug is real; their cure is View-world
  manual padding resets.
- Once-per-nav-entry autoplay latch on Detail (rememberSaveable `autoplayed`) — REMOVED
  2026-08-10: backing from C to B left C playing over B's page (user-reported mismatch). Detail
  re-entry now takes playback whenever the session plays a different pageUrl; same-video re-entry
  stays a no-op so reopening from the mini player never restarts.
- Boolean FullscreenChrome.active — replaced with claim counting 2026-08-10: nav-transition
  overlap (incoming pager composes before outgoing Detail disposes) let Detail's onDispose stomp
  the pager's `true`; nav bar stayed visible on shorts-from-Similar. Never a single global
  boolean for overlapping lifetimes.
