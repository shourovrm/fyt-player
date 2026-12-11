package com.fyiplayer.app.player

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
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
 * [anchorX] is that button's centre in window pixels (NaN: none known); a pointer on the card's
 * edge marks it. BELOW_VIDEO is a Popup: the portrait player is only as tall as the video, and
 * the card has to sit over the page below it. The other two draw inside the caller's full-screen Box.
 */
@Composable
fun PlayerCard(placement: CardPlacement, anchorX: Float, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val density = LocalDensity.current
    val anchor = with(density) { anchorX.toDp() }
    if (placement == CardPlacement.BELOW_VIDEO) {
        Popup(popupPositionProvider = BelowAnchor, onDismissRequest = onDismiss, properties = PopupProperties(focusable = true)) {
            // The popup spans the window, so the card's left edge sits at this padding.
            Box(Modifier.fillMaxWidth().padding(Spacing.s8)) {
                CardSurface(Modifier.fillMaxWidth(), content)
                CardPointer(anchor - Spacing.s8, -PointerHalf, Modifier.align(Alignment.TopStart))
            }
        }
        return
    }
    BackHandler(onBack = onDismiss)
    val closeLabel = stringResource(R.string.action_close)
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .clickable(interactionSource = null, indication = null, onClickLabel = closeLabel, onClick = onDismiss),
    ) {
        if (placement == CardPlacement.BESIDE_RAIL) {
            // Left of the rail (its 48 dp buttons and 16 dp margin), level with the rail's bottom.
            CardSurface(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(start = Spacing.s16, end = Spacing.s16 + Sizes.touchTarget + Spacing.s8, bottom = Spacing.s64 + Spacing.s40)
                    .widthIn(max = Sizes.speedCardWidth),
                content,
            )
            return@BoxWithConstraints
        }
        // Centred over its button, kept a page margin inside the screen; centred when no button is known.
        val width = Sizes.playerCardWidth.coerceAtMost(maxWidth - Spacing.s16 * 2)
        val centred = (maxWidth - width) / 2
        val left = if (anchorX.isNaN()) centred else (anchor - width / 2).coerceIn(Spacing.s16, maxWidth - width - Spacing.s16)
        // Bottom gap = the control row plus the seek bar under the card.
        Box(
            Modifier
                .align(Alignment.BottomStart)
                .padding(bottom = Sizes.touchTarget + Spacing.s40)
                .offset(x = left)
                .width(width),
        ) {
            CardSurface(Modifier.fillMaxWidth(), content)
            if (!anchorX.isNaN()) CardPointer(anchor - left, PointerHalf, Modifier.align(Alignment.BottomStart))
        }
    }
}

private val PointerHalf = Spacing.s16 / 2

/** A small diamond in the card's colour, centred [x] from the card's left and moved [y] so half
 *  of it sticks out past the card's top (negative) or bottom (positive) edge. */
@Composable
private fun CardPointer(x: Dp, y: Dp, modifier: Modifier) {
    if (x.value.isNaN()) return
    Box(
        modifier
            .offset(x = x - PointerHalf, y = y)
            .size(Spacing.s16)
            .rotate(45f)
            .background(MaterialTheme.colorScheme.surface),
    )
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

/**
 * Every card's heading: [icon] on a tile tinted with [accent], [title], and on the right [value],
 * what is set now. The same row on every card, so they read as one family.
 */
@Composable
fun CardHeader(title: String, value: String?, accent: Color, icon: @Composable () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(
            Modifier.size(Spacing.s32).clip(RoundedCornerShape(Radius.s)).background(accent.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) { icon() }
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        if (value != null) {
            Text(value, style = MaterialTheme.typography.labelMedium.merge(NumeralStyle), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** A group's name inside a card ("Size", "Presets"), more space above than below. */
@Composable
fun CardSectionLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 10.dp, bottom = 6.dp),
    )
}

/** The card's way into the full list: a row under a hairline, "All languages", the count, a chevron. */
@Composable
fun AllLanguagesRow(count: Int, onClick: () -> Unit) {
    HorizontalDivider(Modifier.padding(top = 10.dp), color = MaterialTheme.colorScheme.outline)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().height(Sizes.touchTarget).clickable(role = Role.Button, onClick = onClick),
    ) {
        Text(stringResource(R.string.player_languages_all), style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
        Text(
            stringResource(R.string.player_languages_all_count, count),
            style = MaterialTheme.typography.labelLarge.merge(NumeralStyle),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, modifier = Modifier.size(Sizes.iconSmall))
    }
}

/** A track label split for a tile: the language name, and the note the resolver puts in brackets
 *  after it ("English (auto)", "English (original)"), which goes on the tile's smaller second line. */
data class TrackLabel(val name: String, val note: String?)

internal fun splitTrackLabel(label: String): TrackLabel {
    val match = Regex("""^(.+) \(([^()]+)\)$""").find(label) ?: return TrackLabel(label, null)
    return TrackLabel(match.groupValues[1], match.groupValues[2])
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
        shadowElevation = 6.dp,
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
