package com.fyiplayer.app.ui.theme

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// Every dp in the app comes from here, except the Material nested units 0/1/2/4/6/10 that the
// gate test allows inline (borders, hairlines, badge insets). Values are Material 3 (androidx
// material3 1.4.0): see docs/design-system.md. Add a token here rather than a literal elsewhere.

/** The 8 dp spacing scale (Material `space100` = 8 dp). */
object Spacing {
    val s8: Dp = 8.dp
    val s16: Dp = 16.dp
    val s24: Dp = 24.dp
    val s32: Dp = 32.dp
    val s40: Dp = 40.dp
    val s48: Dp = 48.dp
    val s56: Dp = 56.dp
    val s64: Dp = 64.dp

    /** Page margin under 600 dp width. */
    val pageMargin: Dp = s16
}

/** Component sizes. Named by role so a call site reads as intent, not as a number. */
object Sizes {
    val touchTarget: Dp = 48.dp
    /** Outline of the quality badge. Thinner than the 2 dp inline allowance, so it needs a token. */
    val badgeBorder: Dp = 1.5.dp
    val icon: Dp = 24.dp
    /** Glyphs in the player's bottom row: smaller than [icon] so seven controls leave the picture visible. */
    val controlGlyph: Dp = 20.dp
    /** Coloured square behind a 24 dp icon in the Settings hub and sheet titles. */
    val iconTile: Dp = 36.dp
    val iconSmall: Dp = 16.dp
    val iconLarge: Dp = 32.dp
    val transportGlyph: Dp = 40.dp
    val button: Dp = 40.dp
    val textField: Dp = 56.dp
    val searchBar: Dp = 56.dp
    val chip: Dp = 32.dp
    val listOneLine: Dp = 56.dp
    val listTwoLine: Dp = 72.dp
    val listThreeLine: Dp = 88.dp
    /** Bottom bar and landscape rail item: 24 dp icon over an 11 sp label, 56 dp keeps each item above the 48 dp target. */
    val navBar: Dp = 56.dp
    val miniPlayer: Dp = 72.dp
    val fab: Dp = 56.dp
    val transportButton: Dp = 64.dp
    val progressTrack: Dp = 4.dp
    val progressThin: Dp = 2.dp
    /** Earlier-position dot on the seek bar: between the idle (10 dp) and expanded (16 dp) thumb. */
    val resumeDot: Dp = 12.dp
    // Autoplay switch in the fullscreen player bar: SquareSwitch at a smaller size.
    val switchTrackWidth: Dp = 36.dp
    val switchTrackHeight: Dp = 20.dp
    val switchKnob: Dp = 12.dp
    // Settings switch: square track, see SquareSwitch.
    val squareSwitchWidth: Dp = 48.dp
    val squareSwitchHeight: Dp = 28.dp
    val squareSwitchKnob: Dp = 20.dp

    // 16:9 thumbnails snapped to the 4 dp grid.
    val thumbWidth: Dp = 120.dp
    val thumbHeight: Dp = 68.dp
    val miniThumbWidth: Dp = 96.dp
    val miniThumbHeight: Dp = 54.dp
    // Queue-sheet row thumb: half the list thumb would be 60x34, off the 4 dp grid.
    val queueThumbWidth: Dp = 64.dp
    val queueThumbHeight: Dp = 36.dp
    val shortsCardWidth: Dp = 160.dp
    val shortsCardHeight: Dp = 284.dp
    val channelAvatar: Dp = 56.dp
    val channelAvatarLarge: Dp = 88.dp
    val commentAvatar: Dp = 32.dp
    val seekPreviewWidth: Dp = 160.dp
    val seekPreviewHeight: Dp = 90.dp
    val sheetMaxWidth: Dp = 320.dp
    /** Fullscreen speed card: six 48 dp preset tiles, their gaps and the card padding. */
    val speedCardWidth: Dp = 360.dp

    /** Fullscreen player cards: wide enough for the four caption sizes on one row, so the card
     *  stays short enough to fit above the control row in landscape. */
    val playerCardWidth: Dp = 480.dp
    val dialogMinWidth: Dp = 280.dp
    val playerPortraitHeight: Dp = 220.dp

    // About page. The glyph is drawn on the adaptive icon's 108 dp canvas so its safe zone fits the tile.
    val aboutLogo: Dp = 72.dp
    val aboutLogoGlyph: Dp = 108.dp
    val actionButton: Dp = 56.dp
    /** Share this app: big enough for another phone's camera at arm's length. */
    val qrCode: Dp = 224.dp
}

/** Material shape scale. */
object Radius {
    val xs: Dp = 4.dp
    val s: Dp = 8.dp
    val m: Dp = 12.dp
    val l: Dp = 16.dp
    val xl: Dp = 28.dp
}
