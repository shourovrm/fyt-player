package com.fyiplayer.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * Material Icons (filled, Apache-2.0) that material-icons-core lacks, as ImageVectors so they sit
 * in the same `ImageVector` lists as the core icons. `Icon` tints them, so the black fill is a placeholder.
 */
object ExtraIcons {
    val Download: ImageVector by lazy { icon("Download", "M5,20h14v-2H5v2zM19,9h-4V3H9v6H5l7,7 7,-7z") }
    val History: ImageVector by lazy {
        icon(
            "History",
            "M13,3c-4.97,0 -9,4.03 -9,9L1,12l3.89,3.89 0.07,0.14L9,12L6,12c0,-3.87 3.13,-7 7,-7s7,3.13 7,7 " +
                "-3.13,7 -7,7c-1.93,0 -3.68,-0.79 -4.94,-2.06l-1.42,1.42C8.27,19.99 10.51,21 13,21c4.97,0 9,-4.03 " +
                "9,-9s-4.03,-9 -9,-9zM12,8v5l4.28,2.54 0.72,-1.21 -3.5,-2.08L13.5,8L12,8z",
        )
    }

    val Save: ImageVector by lazy {
        icon(
            "Save",
            "M17,3H5c-1.11,0 -2,0.9 -2,2v14c0,1.1 0.89,2 2,2h14c1.1,0 2,-0.9 2,-2V7l-4,-4zM12,19c-1.66,0 -3,-1.34 " +
                "-3,-3s1.34,-3 3,-3 3,1.34 3,3 -1.34,3 -3,3zM15,9H5V5h10v4z",
        )
    }

    // Library tab: "video_library", solid while selected and outlined otherwise.
    val Library: ImageVector by lazy {
        icon(
            "Library",
            "M4,6H2v14c0,1.1 0.9,2 2,2h14v-2H4V6zM20,2H8c-1.1,0 -2,0.9 -2,2v12c0,1.1 0.9,2 2,2h12c1.1,0 2,-0.9 2,-2V4" +
                "c0,-1.1 -0.9,-2 -2,-2zM12,14.5v-9l6,4.5 -6,4.5z",
        )
    }
    val LibraryOutlined: ImageVector by lazy {
        icon(
            "LibraryOutlined",
            "M4,6H2v14c0,1.1 0.9,2 2,2h14v-2H4V6zM20,2H8c-1.1,0 -2,0.9 -2,2v12c0,1.1 0.9,2 2,2h12c1.1,0 2,-0.9 2,-2V4" +
                "c0,-1.1 -0.9,-2 -2,-2zM20,16H8V4h12v12zM12,5.5v9l6,-4.5 -6,-4.5z",
        )
    }

    // Home layout toggle: each glyph draws the layout it switches to.
    val LayoutCard: ImageVector by lazy {
        icon("LayoutCard", "M4,4h16c1.1,0 2,0.9 2,2v7c0,1.1 -0.9,2 -2,2H4c-1.1,0 -2,-0.9 -2,-2V6c0,-1.1 0.9,-2 2,-2z M2,18h20v2H2z")
    }
    val LayoutCompact: ImageVector by lazy {
        icon(
            "LayoutCompact",
            "M2,4h6v6H2z M11,4h11v2H11z M11,7h11v2H11z M11,10h11v2H11z " +
                "M2,14h6v6H2z M11,14h11v2H11z M11,17h11v2H11z M11,20h11v2H11z",
        )
    }
    val LayoutGrid: ImageVector by lazy {
        icon(
            "LayoutGrid",
            "M4,2h5c1.1,0 2,0.9 2,2v5c0,1.1 -0.9,2 -2,2H4c-1.1,0 -2,-0.9 -2,-2V4c0,-1.1 0.9,-2 2,-2z " +
                "M15,2h5c1.1,0 2,0.9 2,2v5c0,1.1 -0.9,2 -2,2h-5c-1.1,0 -2,-0.9 -2,-2V4c0,-1.1 0.9,-2 2,-2z " +
                "M4,13h5c1.1,0 2,0.9 2,2v5c0,1.1 -0.9,2 -2,2H4c-1.1,0 -2,-0.9 -2,-2v-5c0,-1.1 0.9,-2 2,-2z " +
                "M15,13h5c1.1,0 2,0.9 2,2v5c0,1.1 -0.9,2 -2,2h-5c-1.1,0 -2,-0.9 -2,-2v-5c0,-1.1 0.9,-2 2,-2z",
        )
    }

    private fun icon(name: String, pathData: String): ImageVector =
        ImageVector.Builder(name, defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
            .addPath(pathData = addPathNodes(pathData), fill = SolidColor(Color.Black))
            .build()
}
