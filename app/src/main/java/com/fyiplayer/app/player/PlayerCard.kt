package com.fyiplayer.app.player

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.fyiplayer.app.R
import com.fyiplayer.app.ui.theme.NumeralStyle
import com.fyiplayer.app.ui.theme.Radius
import com.fyiplayer.app.ui.theme.Sizes
import com.fyiplayer.app.ui.theme.Spacing

/** Where a player card opens: under the portrait video, above the fullscreen control row, or
 *  left of the Shorts action rail. */
enum class CardPlacement { BELOW_VIDEO, ABOVE_CONTROLS, BESIDE_RAIL }

/** Most track tiles a Captions or Dub card shows; the rest are one tap away in the full list. */
internal const val CARD_TRACK_LIMIT = 5

/** The tracks a card shows as tiles: the first [limit], with [selected] swapped in for the last
 *  one when it sits further down the list, so the card always shows what is playing. */
internal fun <T> cardTracks(tracks: List<T>, selected: T?, limit: Int): List<T> {
    val first = tracks.take(limit)
    if (selected == null || selected in first) return first
    return first.dropLast(1) + selected
}

/**
 * A small floating card for one player setting, opened next to the button that asked for it, so
 * the video stays in view while the change applies. A tap outside or Back closes it.
 * BELOW_VIDEO is a Popup: the portrait player is only as tall as the video, and the card has to
 * sit over the page below it. The other two draw inside the caller's full-screen Box.
 */
@Composable
fun PlayerCard(placement: CardPlacement, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    if (placement == CardPlacement.BELOW_VIDEO) {
        Popup(popupPositionProvider = BelowAnchor, onDismissRequest = onDismiss, properties = PopupProperties(focusable = true)) {
            CardSurface(Modifier.fillMaxWidth().padding(Spacing.s8), content)
        }
        return
    }
    BackHandler(onBack = onDismiss)
    val closeLabel = stringResource(R.string.action_close)
    Box(
        Modifier
            .fillMaxSize()
            .clickable(interactionSource = null, indication = null, onClickLabel = closeLabel, onClick = onDismiss),
    ) {
        val position = if (placement == CardPlacement.ABOVE_CONTROLS) {
            // Bottom gap = the control row plus the seek bar under the card.
            Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = Sizes.touchTarget + Spacing.s40 + Spacing.s8)
                .width(Sizes.playerCardWidth)
        } else {
            // Left of the rail (its 48 dp buttons and 16 dp margin), level with the rail's bottom.
            Modifier
                .align(Alignment.BottomEnd)
                .padding(start = Spacing.s16, end = Spacing.s16 + Sizes.touchTarget + Spacing.s8, bottom = Spacing.s64 + Spacing.s40)
                .widthIn(max = Sizes.speedCardWidth)
        }
        CardSurface(position, content)
    }
}

/**
 * The full list behind a card's "All languages". Fullscreen: a panel on the right, the video
 * still playing on the left. Elsewhere a tall bottom sheet, which also moves above the keyboard
 * when the search field has focus.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerPanel(placement: CardPlacement, title: String, onDismiss: () -> Unit, content: LazyListScope.() -> Unit) {
    if (placement != CardPlacement.ABOVE_CONTROLS) {
        ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            SheetTitleRow(title, onClose = onDismiss)
            LazyColumn(Modifier.padding(bottom = Spacing.s16), content = content)
        }
        return
    }
    BackHandler(onBack = onDismiss)
    val closeLabel = stringResource(R.string.action_close)
    Box(
        Modifier
            .fillMaxSize()
            .clickable(interactionSource = null, indication = null, onClickLabel = closeLabel, onClick = onDismiss),
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight().width(Sizes.speedCardWidth),
        ) {
            Column {
                SheetTitleRow(title, onClose = onDismiss)
                LazyColumn(content = content)
            }
        }
    }
}

/** Card heading: [title] on the left, an optional [value] (what is set now) on the right. */
@Composable
fun CardTitle(title: String, value: String? = null) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        if (value != null) {
            Text(value, style = MaterialTheme.typography.labelLarge.merge(NumeralStyle), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** The card's way into the full list: "All languages" and how many there are. */
@Composable
fun AllLanguagesButton(count: Int, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(Radius.s),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth().padding(top = Spacing.s8),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = Spacing.s16, vertical = 10.dp)) {
            Text(stringResource(R.string.player_languages_all), style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            Text(stringResource(R.string.player_languages_all_count, count), style = MaterialTheme.typography.labelLarge.merge(NumeralStyle))
        }
    }
}

/** Search box at the top of a full language list; [onQueryChange] filters the rows below it. */
@Composable
fun LanguageSearchField(query: String, onQueryChange: (String) -> Unit) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = { Text(stringResource(R.string.player_languages_search)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.pageMargin, vertical = Spacing.s8),
    )
}

/** A small grey heading over one group of rows in a full list. */
@Composable
fun ListGroupLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = Spacing.pageMargin, top = Spacing.s16, bottom = 4.dp),
    )
}

@Composable
private fun CardSurface(modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        shape = RoundedCornerShape(Radius.m),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier,
    ) {
        // Scrolls only when the space left (a landscape screen above the control row) is shorter than the card.
        Column(Modifier.verticalScroll(rememberScrollState()).padding(Spacing.s16), content = content)
    }
}

/** The popup's top edge on the anchor's bottom edge, centred under it. */
private object BelowAnchor : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset = IntOffset(anchorBounds.left + (anchorBounds.width - popupContentSize.width) / 2, anchorBounds.bottom)
}
