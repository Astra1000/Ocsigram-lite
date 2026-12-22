package org.ocsigram.lite.ui.design

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import org.ocsigram.lite.ui.design.foundation.OcsiGramTheme
import org.ocsigram.lite.ui.design.foundation.OcsiSpace
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

@Composable
fun OcsiFoundationPreview() {
    val (text, setText) = remember { mutableStateOf("Сообщение") }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(OcsiSpace.extraLarge),
        verticalArrangement = Arrangement.spacedBy(OcsiSpace.medium),
    ) {
        OcsiAvatar(text = "OG")
        OcsiCard {
            OcsiTextField(
                value = text,
                label = "Поле ввода",
                onValueChange = setText,
            )
        }
        OcsiButton(text = "Основная кнопка", onClick = {})
        OcsiButton(text = "В загрузке", loading = true, onClick = {})
        OcsiTextField(
            value = "",
            label = "Ошибка",
            isError = true,
            onValueChange = {},
        )
        OcsiErrorBanner(message = "Произошла ошибка", onCopy = {})
        OcsiConnectionBanner(message = "Нет сети")
    }
}

@Preview(name = "Галерея светлая", showSystemUi = true)
@Composable
private fun OcsiFoundationGalleryLight() {
    OcsiGramTheme(darkTheme = false, dynamicColor = false) {
        OcsiFoundationPreview()
    }
}

@Preview(name = "Галерея тёмная", showSystemUi = true)
@Composable
private fun OcsiFoundationGalleryDark() {
    OcsiGramTheme(darkTheme = true, dynamicColor = false) {
        OcsiFoundationPreview()
    }
}
