package com.fyiplayer.app.settings

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.fyiplayer.app.R
import com.fyiplayer.app.ui.showToast
import com.fyiplayer.app.ui.theme.ControlShape
import com.fyiplayer.app.ui.theme.Radius
import com.fyiplayer.app.ui.theme.Sizes
import com.fyiplayer.app.ui.theme.Spacing

// The page the README sends every install to. qr_latest_release.xml encodes this same URL.
private const val LATEST_RELEASE_URL = "https://github.com/shourovrm/fyt-player/releases/latest"

/** A code for someone standing next to you, and the link for everyone else. */
@Composable
internal fun ShareAppSettings() {
    val context = LocalContext.current
    val appName = stringResource(R.string.app_name)
    val linkCopied = stringResource(R.string.share_app_link_copied)
    Column(
        Modifier.fillMaxWidth().padding(horizontal = Spacing.pageMargin, vertical = Spacing.s16),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.s16),
    ) {
        Image(
            painterResource(R.drawable.qr_latest_release),
            contentDescription = stringResource(R.string.share_app_code),
            modifier = Modifier.size(Sizes.qrCode).clip(RoundedCornerShape(Radius.m)),
        )
        Text(
            stringResource(R.string.share_app_scan),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s8)) {
            OutlinedButton(
                onClick = {
                    copyToClipboard(context, appName, LATEST_RELEASE_URL)
                    showToast(context, linkCopied)
                },
                shape = ControlShape,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                modifier = Modifier.weight(1f),
            ) { Text(stringResource(R.string.share_app_copy_link)) }
            // Ink, not the sheet's row colour: the tile above already carries that colour.
            Button(
                onClick = { shareLink(context) },
                shape = ControlShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.onSurface,
                    contentColor = MaterialTheme.colorScheme.surface,
                ),
                modifier = Modifier.weight(1f),
            ) { Text(stringResource(R.string.share_app_share_link)) }
        }
    }
}

private fun shareLink(context: Context) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, LATEST_RELEASE_URL)
    }
    context.startActivity(Intent.createChooser(send, context.getString(R.string.settings_share_app)))
}
