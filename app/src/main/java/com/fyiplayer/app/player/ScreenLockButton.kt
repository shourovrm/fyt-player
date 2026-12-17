package com.fyiplayer.app.player

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.fyiplayer.app.R
import com.fyiplayer.app.ui.theme.Sizes
import com.fyiplayer.app.ui.theme.fyiExtras

/** Fullscreen screen lock toggle. Locked draws a filled lock in an outline, the same "on" mark
 *  the loop and speed buttons use, since every glyph on the video is already white. */
@Composable
internal fun ScreenLockButton(locked: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val extras = MaterialTheme.fyiExtras
    val onMark = if (locked) Modifier.border(Sizes.badgeBorder, extras.onVideo, CircleShape) else Modifier
    IconButton(onClick = onToggle, modifier = modifier.size(Sizes.touchTarget).then(onMark)) {
        Icon(
            if (locked) Icons.Filled.Lock else Icons.Outlined.Lock,
            contentDescription = stringResource(if (locked) R.string.player_unlock_screen else R.string.player_lock_screen),
            tint = extras.onVideo,
        )
    }
}
