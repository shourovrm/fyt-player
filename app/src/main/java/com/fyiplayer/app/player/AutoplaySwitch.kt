package com.fyiplayer.app.player

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.fyiplayer.app.R
import com.fyiplayer.app.ui.theme.ControlShape
import com.fyiplayer.app.ui.theme.Sizes
import com.fyiplayer.app.ui.theme.Spacing
import com.fyiplayer.app.ui.theme.fyiExtras

/** Autoplay in the fullscreen player's bottom row: its name and a small square switch, the same
 *  shape as the switches in Settings but in the over-video colours. */
@Composable
internal fun AutoplaySwitch(checked: Boolean, onToggle: () -> Unit) {
    val extras = MaterialTheme.fyiExtras
    Row(
        modifier = Modifier
            .toggleable(value = checked, role = Role.Switch, onValueChange = { onToggle() })
            .heightIn(min = Sizes.touchTarget)
            .padding(horizontal = Spacing.s8),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.s8),
    ) {
        Text(stringResource(R.string.player_autoplay), color = extras.onVideo, style = MaterialTheme.typography.labelMedium)
        Box(
            modifier = Modifier
                .size(Sizes.switchTrackWidth, Sizes.switchTrackHeight)
                .then(
                    if (checked) Modifier.background(extras.onVideo, ControlShape)
                    else Modifier.border(BorderStroke(2.dp, extras.onVideo), ControlShape),
                )
                .padding(4.dp),
            contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
        ) {
            Box(Modifier.size(Sizes.switchKnob).background(if (checked) extras.onVideoInk else extras.onVideo, ControlShape))
        }
    }
}
