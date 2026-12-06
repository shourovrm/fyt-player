package com.fyiplayer.app.player

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.fyiplayer.app.ui.theme.ControlShape
import com.fyiplayer.app.ui.theme.NumeralStyle
import com.fyiplayer.app.ui.theme.Sizes
import com.fyiplayer.app.ui.theme.fyiExtras

/**
 * Quality text in an outlined badge. The outline is what makes it read as a button rather than
 * a caption. The badge sizes to its text, so a four-digit height is wider than 40dp and the
 * caller's touch target must grow with it instead of being a fixed square. A downloaded video
 * shows its [source] glyph before the text, so the file-or-stream state is visible without a tap.
 */
@Composable
fun QualityBadge(text: String, source: PlaybackSource? = null) {
    val extras = MaterialTheme.fyiExtras
    Row(
        modifier = Modifier
            .border(Sizes.badgeBorder, extras.onVideo, ControlShape)
            // Vertical inset keeps the outline clear of the label glyphs; both are gate-allowed insets.
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (source != null) PlaybackSourceGlyph(source, tint = extras.onVideo)
        Text(text, color = extras.onVideo, style = MaterialTheme.typography.labelMedium.merge(NumeralStyle), maxLines = 1)
    }
}
