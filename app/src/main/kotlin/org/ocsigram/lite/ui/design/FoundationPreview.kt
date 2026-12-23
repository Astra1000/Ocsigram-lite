@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.toShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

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
        Row(
            horizontalArrangement = Arrangement.spacedBy(OcsiSpace.small),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OcsiThemeToggleButton(isDark = false, onClick = {})
            OcsiThemeToggleButton(isDark = true, onClick = {})
        }
        OcsiHeader(OcsiIcons.Welcome, MaterialShapes.Cookie9Sided.toShape(), "Приветствие")
        OcsiHeader(OcsiIcons.Phone, MaterialShapes.Cookie6Sided.toShape(), "Телефон")
        OcsiHeader(OcsiIcons.TelegramCode, MaterialShapes.Cookie12Sided.toShape(), "Код")
        OcsiHeader(OcsiIcons.Password, MaterialShapes.Clover4Leaf.toShape(), "Пароль")
        OcsiHeader(OcsiIcons.Registration, MaterialShapes.Flower.toShape(), "Регистрация")
        OcsiHeader(OcsiIcons.Email, MaterialShapes.SoftBurst.toShape(), "Почта")
        OcsiHeader(OcsiIcons.EmailCode, MaterialShapes.Cookie7Sided.toShape(), "Код из письма")
        OcsiHeader(OcsiIcons.Info, MaterialShapes.Pentagon.toShape(), "Информация")
        OcsiHeader(OcsiIcons.Error, MaterialShapes.SoftBoom.toShape(), "Ошибка")
        OcsiHeader(OcsiIcons.Success, MaterialShapes.Sunny.toShape(), "Готово")
    }
}

@Preview(name = "Галерея светлая", showSystemUi = true, uiMode = android.content.res.Configuration.UI_MODE_NIGHT_NO)
@Composable
private fun OcsiFoundationGalleryLight() {
    OcsiGramTheme(darkTheme = false, dynamicColor = false) {
        OcsiFoundationPreview()
    }
}

@Preview(name = "Галерея тёмная", showSystemUi = true, uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun OcsiFoundationGalleryDark() {
    OcsiGramTheme(darkTheme = true, dynamicColor = false) {
        OcsiFoundationPreview()
    }
}
