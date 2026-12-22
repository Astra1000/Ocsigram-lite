package org.ocsigram.lite.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * Временный фон-заготовка под дальнейшую доработку владельцем.
 */
@Composable
fun OcsiBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val surface = MaterialTheme.colorScheme.surface
    val surfaceLowest = MaterialTheme.colorScheme.surfaceContainerLowest
    val glow = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
    val brush = Brush.radialGradient(
        colors = listOf(glow, Color.Transparent),
        center = Offset(0.5f, 0f),
        radius = 900f,
    )
    Box(
        modifier = modifier.background(
            Brush.verticalGradient(
                colorStops = arrayOf(
                    0f to surface,
                    1f to surfaceLowest,
                ),
            ),
        ),
    ) {
        Box(modifier = Modifier.matchParentSize().background(brush))
        content()
    }
}
