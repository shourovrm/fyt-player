package com.fyiplayer.app.player

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.Modifier
import com.fyiplayer.app.ui.theme.Sizes

/** Where a downloaded video plays from: its file, or streamed like any other video (which brings
 *  every quality and audio language back). */
enum class PlaybackSource { DOWNLOAD, ONLINE }

// Material "download_done" and "cloud" (24-unit viewport); material-icons-core has neither.
private const val DOWNLOAD_DONE_PATH_DATA = "M5 18h14v2H5v-2zm4.6-2.7L5 10.7l2-1.9 2.6 2.6L17 4l2 2-9.4 9.3z"
private const val CLOUD_PATH_DATA =
    "M19.35 10.04C18.67 6.59 15.64 4 12 4 9.11 4 6.6 5.64 5.35 8.04 2.34 8.36 0 10.91 0 14c0 3.31 " +
        "2.69 6 6 6h13c2.76 0 5-2.24 5-5 0-2.64-2.05-4.78-4.65-4.96z"

/** Tray with a tick for the file, a cloud for streaming. */
@Composable
fun PlaybackSourceGlyph(source: PlaybackSource, tint: Color, size: Dp = Sizes.iconSmall, modifier: Modifier = Modifier) {
    val pathData = when (source) {
        PlaybackSource.DOWNLOAD -> DOWNLOAD_DONE_PATH_DATA
        PlaybackSource.ONLINE -> CLOUD_PATH_DATA
    }
    PathGlyph(pathData, tint, size, modifier)
}
