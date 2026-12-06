package com.fyiplayer.app.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fyiplayer.app.R
import com.fyiplayer.app.data.prefs.Prefs
import com.fyiplayer.app.ui.HomeLayout
import com.fyiplayer.app.ui.theme.ControlShape
import com.fyiplayer.app.ui.theme.Sizes
import com.fyiplayer.app.ui.theme.Spacing
import kotlinx.coroutines.launch

/** The layout Home opens in. The app-bar icon on Home only changes it until the app closes. */
@Composable
fun HomeLayoutSettings(prefs: Prefs) {
    val scope = rememberCoroutineScope()
    val selected by prefs.homeLayout.collectAsStateWithLifecycle(initialValue = HomeLayout.FULL_CARD)
    LayoutChoice(stringResource(R.string.settings_home_layout), HomeLayout.entries, selected) {
        scope.launch { prefs.setHomeLayout(it) }
    }
}

/** How the Similar tab under the player lists videos. No Grid: two columns of small cards would
 *  undo the point of the big thumbnails. */
@Composable
fun SimilarLayoutSettings(prefs: Prefs) {
    val scope = rememberCoroutineScope()
    val selected by prefs.similarLayout.collectAsStateWithLifecycle(initialValue = HomeLayout.FULL_CARD)
    LayoutChoice(stringResource(R.string.settings_similar_layout), listOf(HomeLayout.FULL_CARD, HomeLayout.COMPACT), selected) {
        scope.launch { prefs.setSimilarLayout(it) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LayoutChoice(title: String, layouts: List<HomeLayout>, selected: HomeLayout, onSelect: (HomeLayout) -> Unit) {
    SettingsSection(title) {
        SingleChoiceSegmentedButtonRow(
            Modifier.fillMaxWidth().padding(horizontal = Spacing.pageMargin, vertical = Spacing.s8),
        ) {
            layouts.forEachIndexed { index, layout ->
                SegmentedButton(
                    selected = layout == selected,
                    onClick = { onSelect(layout) },
                    shape = SegmentedButtonDefaults.itemShape(
                        index = index,
                        count = layouts.size,
                        baseShape = ControlShape,
                    ),
                    modifier = Modifier.height(Sizes.touchTarget),
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        activeContentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                    icon = {},
                    label = { Text(stringResource(homeLayoutLabel(layout))) },
                )
            }
        }
    }
}

private fun homeLayoutLabel(layout: HomeLayout): Int = when (layout) {
    HomeLayout.FULL_CARD -> R.string.settings_home_layout_card
    HomeLayout.COMPACT -> R.string.settings_home_layout_compact
    HomeLayout.GRID -> R.string.settings_home_layout_grid
}
