# DECISIONS

Index only. Knowledge lives in `docs/decisions/`; read the topic files your task touches.

## Topics
- `docs/decisions/playback.md` — player, session, queue, fullscreen and insets, captions, background service
- `docs/decisions/shorts.md` — pager, shelf, feed, grid
- `docs/decisions/extraction.md` — extractor fork + patches, resolver chain, googlevideo, yt-dlp sources, sign-in
- `docs/decisions/downloads.md` — download queue, stream downloader, export
- `docs/decisions/ui.md` — home, search, detail tabs, library, playlists, settings, backup
- `docs/decisions/build.md` — Gradle, R8, release, project shape, compile quirks, verification backlog
- `docs/decisions/LOG.md` — append-only log; grep only

## Next
- 2027-01-01 v0.4.10 (emulator-verified, not yet on a phone): fullscreen survives a video change, no pause at the start of a download (playback.md), Downloads rows queue the list (downloads.md). 32-bit phones on v0.2.45 or older cannot self-update (old updater takes the arm64 APK): install armeabi-v7a by hand once.
- 2026-12-30 v0.4.9 (debug on A059): list no longer cut short by autoplay, player ⋮ tiles + CC icon (playback.md), Download button in the picker (downloads.md), Share this app (ui.md). Open: UI audit's smaller bugs (channel search rows, "No similar videos." while loading, Settings row tap, Home Shorts row margin); deleting a download leaves its folder copy.
- 2026-12-27 v0.4.8 (debug on A059, device-verified): kids videos refused by visionos, embed and reel go mweb (extraction.md); Home tab leaves all searches at once (ui.md). Upstream extractor v5.7.1 not merged yet: conflict + new exception tree (extraction.md).
- 2026-12-17: github + fdroid flavors, per-ABI versionCodes (x10 + ABI), fastlane metadata, GPL-3.0-or-later; F-Droid submission not yet filed (build.md).
- 2026-12-17 (debug on A059, device-verified): visionos URLs in YouTube's PO-token experiment (fexp 52227522) go mweb SABR, fixing 0:59 reconnects and dead resumes (extraction.md); fullscreen screen lock (playback.md).
- 2026-12-11 v0.4.4 (debug on A059, device-verified unless noted): new player bar (⋮ menu, full fullscreen row, Quality card), downloads rework (folder copy of every finished file, sections, picker card with audio + subtitles, stall retries, network wait NOT device-tested). See playback.md, downloads.md.
- 2026-12-10 v0.4.3: kids videos play past 1 min again (decoder TV variant, WebView-UA PO tokens, extractor v5.6.2).
  Emulator-verified only; check on A059. Embedded player now SABR-only, so its fetch is wasted work. See extraction.md.
- 2026-12-06 v0.4.2 (debug build on A059, device-verified unless noted): download audio keeps its language (unit-tested only, re-download to check), Downloaded / Online switch, queue bar Prev/Next/Shuffle + close confirm, big Similar cards, Downloads shuffle + add to playlist. See downloads.md, playback.md, ui.md.
- 2026-11-30 v0.4.1 (device-verified A059, which is back on the DEBUG build): extractor v5.6.0 (extraction.md), channel on Shorts
  from search (shorts.md), playlist badge, Shorts-only channel pages load (ui.md). Open: Shorts opened from Similar not run; tubepipe pin.
- Next release: "what's new" page after an update (ui.md Open items). Asked 2026-11-23, deliberately not in v0.4.0.
- 2026-11-23 v0.4.0 (A059 runs the RELEASE build, so no run-as trace: read Settings > Playback log): search box rework + Back
  through earlier searches (ui.md); 50 s buffer, media3 transport retries, exact resume after an error (playback.md). Also: Shorts park the minimised video; Auto quality is adaptive
  (step down and up device-verified through a throttling proxy). Open: FGS crash, rebuffer classification.
- 2026-11-20 v0.3.9: player bottom row 36 dp above the seek line with 20 dp glyphs; resume pill = small "Resume" in the
  dot's colour, centred over the dot (device-verified A059 portrait, light). Fullscreen and dark theme not looked at. See playback.md.
- 2026-11-20 v0.3.8: more transport retries before "No connection" (loading 1/2/4 s, playback 0/2/5 s). v0.3.7 trace: media host stalls
  10-70 s on stable Wi-Fi, reason unknown; fix NOT verified against a real stall. Phone runs the debug build: on the next error read `playback_trace.txt` via run-as (build.md).- 2026-11-20 v0.3.7: ⌄ minimise lands on the last static page; mini player restores the Detail chain;
  Back skips videos while minimised (device-verified A059 except the Shorts-pager path). See playback.md.
- 2026-11-20 v0.3.6: comment avatars + commenter channel, link-coloured chapter times, one-row channel header with
  picture, Library opens on Channels with pictures (memory-only `ChannelAvatars`). Dark theme only verified. See ui.md.
- 2026-11-20 v0.3.5: resume pill + direct resume on return, seek-bar edge drag, rebuffer trace lines, blue links,
  saved Shorts feed (see shorts.md). Open: "more pausing" report
  not reproduced (starts median 1.6 s, 1 transport error in 23 h of trace); read `rebuffer` / `paused by player` lines in the next Playback report. See playback.md.
- 2026-11-14 v0.3.4 (device-verified A059 in part): resume marker instead of auto-resume, end-of-video sleep timer,
  speed card + outlined speed button, suggestions from www.google.com, saved For you feed at start. Open: Honor 200 fullscreen button. See playback.md, ui.md.
- 2026-11-05 v0.2.43: GitHub CI (`.github/workflows/ci.yml` = `just check`), one APK per ABI (arm64-v8a,
  armeabi-v7a, x86_64; release uploads all three), Android 8-10 insets-log crash fixed. Releases: push a vX.Y.Z tag (release.yml).
- 2026-11-05 released v0.2.42 (v0.2.36-42: monochrome + coloured-icon theme, home layouts, channel row, downloads play
  from file, library date groups + selection; see ui.md). Unverified: dark theme, landscape rail, font scale 1.3,
  missing-download-offline error.
- 2026-10-31 released v0.2.34 + v0.2.35 (speed 0.1-3x, sheet fits fullscreen; release APK sha256 = local = installed): wall retry visionos->mweb, per-cause wall copy,
  shade Next/Prev = app rules (device-verified), autoplay switch, History multi-select + undo
  (device-verified), neutral Download button, comment tap fix. Playback on extractor v5.5.0 now
  device-verified (A059, Wi-Fi + mobile data, no VPN).
- Other user's phone (Robi 4G, signed out) gets a wall we can't reproduce; next report: screenshot of
  the new per-cause message tells which wall.
- Open: kids-video 1080p download + pause/resume unverified;
  lintRelease 138 errors.
- History rewritten 2026-10-31 (noreply email, .playwright-mcp dropped); backup bundle at
  ~/fyt-player-pre-rewrite-2026-10-31.bundle. Older backlog: topic files' Open items.

## Gotchas (cross-cutting)
- UI spec = `docs/design-system.md`, copy = `docs/copy.md`; gate tests fail on raw dp/sp/colour
  and on string literals in composables. System JDK is corrupt: `JAVA_HOME=~/.gradle/jdks/temurin-21`.
- Switching the extractor checkout's branch does NOT invalidate Gradle's composite-build output:
  incremental builds kept the old jar (false green on v5.3.1). Always `./gradlew clean` after it.
- Release verification = `adb uninstall` then `adb install`; `install -r` over old data skips yt-dlp python unzip and hides R8 first-run crashes.
- Heavy testing from one IP triggers YouTube's "Sign in to confirm you're not a bot" wall. The app
  correctly classifies it as `AccessChallenge` and stops. It is not a bug, and it is not to be
  worked around with cookies. Wait it out.
- Gradle 8.13 wrapper and every dependency version match an already-populated local cache, so a
  cold build downloads nothing. Do not bump versions casually — disk is at 91%.
- Subagents must not run Gradle, and none of them can verify a build. Every wave so far compiled
  only because the main session built it; expect 1–3 small compile fixes per wave at integration.
