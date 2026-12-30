package com.fyiplayer.app.player

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.fyiplayer.app.R
import com.fyiplayer.app.ui.theme.fyiExtras

/**
 * The top-end corner of the player: the ⋮ button that opens [PlayerMenuSheet]. Three dots, not a
 * list glyph, so it never reads as the Chapters button. Shown only where the bottom row carries
 * the compact set; a landscape fullscreen shows every button on the row instead.
 */
@Composable
internal fun PlayerTopActions(onOpenMenu: () -> Unit, onAnchor: (Float) -> Unit, modifier: Modifier = Modifier) {
    // Cards opened from the menu (Quality, Speed) point at this button.
    var centreX by remember { mutableFloatStateOf(Float.NaN) }
    CornerButton(
        icon = Icons.Filled.MoreVert,
        description = stringResource(R.string.player_menu_more),
        onClick = { onAnchor(centreX); onOpenMenu() },
        modifier = modifier
            .padding(4.dp)
            .onGloballyPositioned { centreX = it.boundsInWindow().center.x },
    )
}

/** A button in the player's top corners: close, minimise, ⋮. The dark disc keeps the glyph
 *  readable over a channel logo or a bright picture. */
@Composable
internal fun CornerButton(icon: ImageVector, description: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val extras = MaterialTheme.fyiExtras
    // No size here: IconButton draws a 40 dp disc inside its own 48 dp touch target.
    IconButton(
        onClick = onClick,
        colors = IconButtonDefaults.iconButtonColors(containerColor = extras.videoScrim),
        modifier = modifier,
    ) {
        Icon(icon, contentDescription = description, tint = extras.onVideo)
    }
}
