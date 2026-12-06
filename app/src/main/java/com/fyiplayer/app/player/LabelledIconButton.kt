package com.fyiplayer.app.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.TooltipState
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.fyiplayer.app.R
import com.fyiplayer.app.ui.theme.ControlShape
import com.fyiplayer.app.ui.theme.Sizes
import kotlinx.coroutines.launch

/** An icon-only button whose [label] pops up on long-press, since the glyph alone does not say
 *  what it does. [label] is also its accessible name. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LabelledIconButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tooltipState: TooltipState = rememberTooltipState(),
    content: @Composable () -> Unit,
) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(),
        tooltip = { PlainTooltip { Text(label) } },
        state = tooltipState,
    ) {
        IconButton(
            onClick = onClick,
            enabled = enabled,
            modifier = modifier.size(Sizes.touchTarget).semantics { contentDescription = label },
        ) { content() }
    }
}

/** Queue shuffle toggle. A tap also shows the new state ("Shuffle on" / "Shuffle off"), and the
 *  button is filled while shuffle is on: the crossed-arrows glyph looks the same either way. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShuffleButton(shuffled: Boolean) {
    val tooltipState = rememberTooltipState()
    val scope = rememberCoroutineScope()
    val label = stringResource(if (shuffled) R.string.player_queue_shuffle_on else R.string.player_queue_shuffle_off)
    val filled = if (shuffled) Modifier.background(MaterialTheme.colorScheme.secondaryContainer, ControlShape) else Modifier
    LabelledIconButton(
        label = label,
        onClick = {
            PlaybackSession.toggleShuffle()
            scope.launch { tooltipState.show() }
        },
        modifier = filled,
        tooltipState = tooltipState,
    ) {
        ShuffleGlyph(tint = MaterialTheme.colorScheme.primary)
    }
}
