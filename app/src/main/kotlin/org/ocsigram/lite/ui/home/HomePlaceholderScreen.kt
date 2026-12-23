@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package org.ocsigram.lite.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import org.ocsigram.lite.R
import org.ocsigram.lite.ui.design.OcsiBackground
import org.ocsigram.lite.ui.design.OcsiButton
import org.ocsigram.lite.ui.design.OcsiCard
import org.ocsigram.lite.ui.design.OcsiDialog
import org.ocsigram.lite.ui.design.foundation.OcsiGramTheme
import org.ocsigram.lite.ui.design.foundation.OcsiSpace
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.toShape
import org.ocsigram.lite.ui.design.OcsiHeader
import org.ocsigram.lite.ui.design.OcsiIcons

@Composable
fun HomePlaceholderScreen(
    isLoggingOut: Boolean,
    logoutFailed: Boolean = false,
    onLogOut: () -> Unit,
) {
    var logoutOpen by remember { mutableStateOf(false) }
    LaunchedEffect(logoutFailed) {
        if (logoutFailed) logoutOpen = false
    }
    OcsiBackground(Modifier.fillMaxSize().safeDrawingPadding()) {
        Column(
            modifier = Modifier.align(Alignment.Center).widthIn(max = 480.dp).padding(OcsiSpace.extraLarge),
            verticalArrangement = Arrangement.spacedBy(OcsiSpace.large),
        ) {
            OcsiCard(modifier = Modifier) {
                OcsiHeader(
                    OcsiIcons.Success,
                    MaterialShapes.Sunny.toShape(),
                    stringResource(R.string.home_title),
                    stringResource(R.string.home_text),
                )
                Spacer(Modifier.height(OcsiSpace.extraLarge))
                OcsiButton(
                    text = stringResource(R.string.logout_action),
                    enabled = !isLoggingOut,
                    loading = isLoggingOut,
                    onClick = { logoutOpen = true },
                )
            }
        }
    }
    if (logoutOpen) {
        OcsiDialog(
            title = stringResource(R.string.logout_title),
            text = stringResource(R.string.logout_text),
            confirmText = stringResource(R.string.logout_confirm),
            dismissText = stringResource(R.string.logout_cancel),
            onConfirm = onLogOut,
            onDismiss = { logoutOpen = false },
            loading = isLoggingOut,
        )
    }
}

@Preview(name = "Светлая", uiMode = android.content.res.Configuration.UI_MODE_NIGHT_NO)
@Preview(name = "Тёмная", uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun HomePreview() {
    OcsiGramTheme(dynamicColor = false) {
        HomePlaceholderScreen(isLoggingOut = false, onLogOut = {})
    }
}
