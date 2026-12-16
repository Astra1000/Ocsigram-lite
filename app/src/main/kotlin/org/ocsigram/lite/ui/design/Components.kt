package org.ocsigram.lite.ui.design

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import org.ocsigram.lite.ui.design.foundation.OcsiGramTheme
import org.ocsigram.lite.ui.design.foundation.OcsiSize
import org.ocsigram.lite.ui.design.foundation.OcsiSpace

@Composable
fun OcsiPrimaryButton(
    text: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Button(
        modifier = Modifier
            .fillMaxWidth()
            .size(height = OcsiSize.buttonHeight, width = OcsiSize.buttonHeight),
        enabled = enabled,
        onClick = onClick,
    ) {
        Text(text)
    }
}

@Composable
fun OcsiSecondaryButton(
    text: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    FilledTonalButton(
        modifier = Modifier
            .fillMaxWidth()
            .size(height = OcsiSize.buttonHeight, width = OcsiSize.buttonHeight),
        enabled = enabled,
        onClick = onClick,
    ) {
        Text(text)
    }
}

@Composable
fun OcsiTextField(
    value: String,
    label: String,
    enabled: Boolean = true,
    isError: Boolean = false,
    onValueChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        enabled = enabled,
        isError = isError,
        modifier = Modifier
            .fillMaxWidth()
            .size(height = OcsiSize.textFieldHeight, width = OcsiSize.textFieldHeight),
        singleLine = true,
    )
}

@Composable
fun OcsiCard(content: @Composable () -> Unit) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(OcsiSpace.large)) {
            content()
        }
    }
}

@Composable
fun OcsiAvatar(
    text: String,
    size: androidx.compose.ui.unit.Dp = OcsiSize.avatar,
) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.size(size),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = text.take(2).uppercase(),
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

@Composable
fun OcsiErrorBanner(
    message: String,
    onCopy: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(OcsiSpace.large),
            horizontalArrangement = Arrangement.spacedBy(OcsiSpace.small),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(message, modifier = Modifier.weight(1f))
            FilledTonalButton(onClick = onCopy) {
                Text("Копировать")
            }
        }
    }
}

@Composable
fun OcsiConnectionBanner(message: String) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = message,
            modifier = Modifier.padding(
                horizontal = OcsiSpace.large,
                vertical = OcsiSpace.small,
            ),
        )
    }
}

@Preview(name = "Светлая тема", showBackground = true)
@Composable
private fun ComponentsPreviewLight() {
    OcsiGramTheme(darkTheme = false) {
        OcsiFoundationPreview()
    }
}

@Preview(name = "Тёмная тема", showBackground = true)
@Composable
private fun ComponentsPreviewDark() {
    OcsiGramTheme(darkTheme = true) {
        OcsiFoundationPreview()
    }
}
