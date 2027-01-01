# Downloads: queue, stream downloader, export

## Current state
- 2027-01-01 (emulator-verified with three local files, autoplay on): tapping a finished download, or Play in its menu, queues the whole finished list from that row, like a playlist. It used to queue that one video, so autoplay went to a Similar video.
- 2026-12-30 (device-verified A059 debug, light: select, switch, Cancel, 144p + .srt end to end): the picker only selects on a tap; Download starts everything selected and closes the card, Cancel starts nothing. Video and audio replace each other, .srt goes with either or alone. The buttons sit below the scrolling part. Replaces "stays open after a pick" below.
- 2026-12-11 v0.4.4 (device-verified A059 debug unless noted; user picked mocks E, F, G):
  - Cause of "can't find downloads": files live in Android/data (hidden); only downloads finished after the folder was picked were copied (3 of 17). `copyMissingToFolder` now copies every finished file + every .srt missing from the folder (same name and size = done; other size = cut short, replaced) at app start, on folder change and after each download. Copy failures are logged and shown, never swallowed. Device: 14 files copied, sizes match.
  - Unfinished downloads can only be cancelled with their partial file (`CancelDownloadSheet` -> `cancelAndDelete`); "Remove from list" left an orphan .part nothing could resume (one found and deleted).
  - Downloads screen: Downloading / Needs attention / Finished sections, progress bar, "Saved to <folder>" strip, Audio and In folder / Copying / Not copied tags, video length on the thumbnail (the old "23:39" was download time). DB v10: `durationSeconds`, `qualityLabel`, `audioOnly`.
  - Picker = floating card (`DownloadPickerCard`): Video tiles, Audio only, Subtitles (.srt); stays open after a pick. One of video or audio per video (rows keyed by page URL).
  - Persistence: a stalled or dropped stream retries from the part file (2/5/10/20/30 s, reset on progress; device: a 30 s socket timeout used to fail the row). Offline -> `WAITING_NETWORK`, requeued by a network callback; the service stays up with a "Waiting for network" notification meanwhile (NOT device-tested: Wi-Fi was not switched off). App start resumes RUNNING/QUEUED rows; the Android 15 timeout parks the row as QUEUED. Notification shows speed and time left.
  - Audio-only selector is `bestaudio`, not the stream id: NewPipe mints a fresh audio id per resolve, so audio downloads could never resume or retry.

- 2026-12-06 (unit-tested; NOT re-downloaded on device): `muxCompatibleAudio` swaps a codec-incompatible audio only for one of the SAME `audioTrackId` (or the original track when the selector id is unknown), else returns null and the download fails loudly. It picked the best bitrate across every language and saved a dub ("AI Agents for Beginners" came out non-English). Existing files keep their audio: re-download them.
- 2026-12-06 (device-verified A059 debug): Downloads top bar has Shuffle all next to Play all; the selection bar has Play, Shuffle, Add to playlist (+, existing `SavePlaylistSheet`) and Delete. A playlist of downloads plays the files (the session prefers a download for any page URL). Adding to a playlist not run end to end (no test data written).

2026-10-29 (0.2.31 fix, built-unverified on device): a YouTube resolve with no downloadable video or audio track (made-for-kids, SABR only) falls back to the bundled yt-dlp engine (`resolveWithEngine`, `shouldFallBackToEngine`). Options carry an `engine:` formatId prefix so runDownload takes the engine route; playback untouched. Device-verified on the engine alone: 144p-1080p for XqZsoesa55w, 1080p download+merge ~43 s after a ~17-24 s lookup.

2026-10-07 DEVICE-VERIFIED (v0.2.24): quality sheet shows sizes at once (no HEAD); 1080p
started, cancelled at 12% with "Remove from list" (parts kept), row did not come back; same
video then downloaded at 720p -> "Downloaded 28.6 MB" against a published 28.5 MB, i.e. no
1080p bytes carried over. File itself not ffprobed (app-private storage on a release build).
Not verified: cancel during the resolve seconds, mid-file link renewal, CJK title.

2026-10-06 PipePipe-port (tests green, device-UNverified): `download/UrlRecovery.kt` -- a
mid-file 403/410 on a YouTube stream download triggers ONE invalidate + re-resolve per run,
continues the same format id from the bytes on disk; only after the current URLs have served
bytes (a 403 on a fresh first request is not retried). Format gone / size changed / fresh URL
refused = honest failure, part kept.

2026-10-06 review wave (425 tests green, device-UNverified): part files are keyed by format
(`<base>.<role>.<formatTag>.part`, `partFileName`); other-format and legacy-named parts are
deleted before a fetch (`stalePartFileNames`) -- cancelling 1080p then downloading 720p used to
resume one stream into the other and mark the corrupt mux COMPLETED. Completion is size-checked
when the total is known (`completionCheck`; short = failed, part kept for resume; oversize =
deleted). `windowStep` replaces the old EOF test: a body shorter than its Content-Length is an
error, not EOF. `ActiveRun` exists from the moment a row becomes active, so pause/cancel during
the resolve seconds work, and every row write goes through the `rowWrites` mutex with a
`removed` flag -- a cancelled row can no longer be re-created by a late progress/COMPLETED
upsert. processNext catches everything (FAILED row, class name to DiagLog) and always resets in
`finally`. File names are capped by UTF-8 bytes (`truncateToUtf8Bytes`, 208-byte title).

2026-09-24 (v0.2.21) DEVICE-VERIFIED (Nothing A059): Long-press sheet scrolls (landscape clipped
Download). Stream downloads HEAD for the total when a format has no clen (row sat at 0% until
done) + ProgressMeter speed/ETA; device-verified 80% -> 95% -> done with MB/s + ETA.

2026-08-30 (v0.2.20) DEVICE-VERIFIED (Nothing Phone): Downloads: quality sheet sizes via HEAD
Content-Length on open (one dialog = one video, I/O allowed), live speed/ETA + final
size/duration (startedAt/finishedAt), "Download complete/failed" one-shot notification +
stopForeground when drained, "Also save subtitles" checkbox writes a same-basename sidecar
(findProducedFile skips .srt/.ttml/.vtt or the row points at the sidecar), thumbnailUrl column
(DB v7).

2026-08-10 (v0.2.3): YouTube downloads offer progressive-only options and StreamDownloader refuses
manifests (was saving .m3u8 as the video).

2026-08-07 wave: Optional **download folder** (`settings/DownloadSettings.kt`,
`Prefs.downloadTreeUri`): SAF tree picker via `OpenDocumentTree`, persisted read+write grant.
Production download path is untouched -- `DownloadQueue.processNext`'s `EngineOutcome.Done` branch
best-effort COPIES the finished app-private file into the tree (`download/DownloadExport.kt`,
`DocumentsContract.createDocument` + stream copy) after the row is already COMPLETED; copy failure
is swallowed, private file stays the source of truth. `FyiApp` mirrors the pref into a `@Volatile`
field (same pattern as `maxHeightWifi`) and hands `DownloadQueue.get` a `treeUri: () -> String?`
lambda.

- YouTube downloads now stream via the extractor chain + OkHttp + MediaMuxer
  (`download/StreamDownloader.kt`); yt-dlp keeps every non-YouTube source. Age-gated download
  verified end-to-end on device (h264+aac mp4, ffprobe-clean).

## Gotchas

- An audio stream's `formatId` changes on every resolve. Never store it as a download selector; use `BEST_AUDIO_SELECTOR`.

- A YouTube row whose formatId starts with `engine:` downloads through yt-dlp; its selector is the text after the prefix. Do not strip the prefix anywhere except before the engine `-f`.
- Since v0.2.24 the resolver fills `MediaFormat.filesizeBytes` for YouTube adaptive formats
  (itag contentLength), so the quality sheet and StreamDownloader skip their HEAD for those.
- `processNext` picks from the `rows` StateFlow snapshot, which trails Room. A row that is no
  longer QUEUED in the DB makes `runRow` wait (<=2 s) for the snapshot instead of returning at
  once, or the service loop spins on the stale row.
- A YouTube "1080p" download option can map to the HLS master (manifest wins FormatSelector);
  StreamDownloader saving it produces a .m3u8 file as the "video". Downloads must select from
  progressive formats only (engine path keeps manifests — yt-dlp fetches segments itself).
- Downloads need `--newline`, or the engine rewrites one progress line with `\r` and the callback
  never sees a complete line: progress sits at 0% forever.
- The engine writes a bare `NA` (invalid JSON) for eta/speed on the first progress tick. The
  parser rewrites `: NA` to `: null` before decoding.
- Downloads go through `DownloadQueue.enqueue`, never a hand-built repository row: the queue is
  what pairs video-only with audio-only and what starts the service. The single highest-`height`
  format is usually video-only, so picking it directly yields a silent, audio-less file.
- Finished downloads open via `FileProvider` (`${applicationId}.files`, `res/xml/file_paths.xml`).
  `ACTION_VIEW` on a `file://` Uri throws `FileUriExposedException` at this targetSdk.
