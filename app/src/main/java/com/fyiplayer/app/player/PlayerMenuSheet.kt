package com.fyiplayer.app.player

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import com.fyiplayer.app.R
import com.fyiplayer.app.ui.theme.NumeralStyle
import com.fyiplayer.app.ui.theme.Spacing

/**
 * The portrait ⋮ menu: the settings that left the bottom row. A row that opens its own sheet
 * closes this one first; Loop and Autoplay are switches that flip in place, so their state is
 * always readable here.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlayerMenuSheet(controls: PlayerControls, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        if (controls.chapters.isNotEmpty()) {
            MenuRow(stringResource(R.string.player_chapters), value = null) { onDismiss(); controls.onOpenChapters() }
        }
        MenuRow(stringResource(R.string.player_menu_quality), controls.qualityText) { onDismiss(); controls.onOpenQuality() }
        MenuRow(stringResource(R.string.player_menu_speed), controls.speedLabel) { onDismiss(); controls.onOpenSpeed() }
        MenuRow(stringResource(R.string.player_sleep_timer), value = null) { onDismiss(); controls.onOpenSleepTimer() }
        SwitchRow(stringResource(R.string.player_loop), controls.looping, controls.onToggleLoop)
        SwitchRow(stringResource(R.string.player_menu_autoplay), controls.autoplayNext, controls.onToggleAutoplayNext)
    }
}

@Composable
private fun MenuRow(label: String, value: String?, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(label) },
        trailingContent = value?.let {
            { Text(it, style = MaterialTheme.typography.labelLarge.merge(NumeralStyle), color = MaterialTheme.colorScheme.onSurfaceVariant) }
        },
        modifier = Modifier.clickable(role = Role.Button, onClick = onClick),
    )
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onToggle: () -> Unit) {
    ListItem(
        headlineContent = { Text(label) },
        trailingContent = { Switch(checked = checked, onCheckedChange = null) },
        modifier = Modifier
            .toggleable(value = checked, role = Role.Switch, onValueChange = { onToggle() })
            .padding(end = Spacing.s8),
    )
}
