package org.ocsigram.lite.ui.design

import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.ocsigram.lite.R
import org.ocsigram.lite.ui.design.foundation.OcsiSize
import org.ocsigram.lite.ui.design.foundation.OcsiSpace

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun OcsiLoadingIndicator(modifier: Modifier = Modifier) {
    CircularWavyProgressIndicator(modifier = modifier)
}

@Composable
fun OcsiButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val isLight = colors.surface.luminance() > 0.5f
    val buttonModifier = modifier.fillMaxWidth().heightIn(min = 56.dp)
    if (isLight) {
        FilledTonalButton(
            modifier = buttonModifier,
            enabled = enabled && !loading,
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = colors.secondaryContainer,
                contentColor = colors.onSecondaryContainer,
                disabledContainerColor = colors.surfaceContainerHigh,
                disabledContentColor = colors.onSurfaceVariant.copy(alpha = 0.62f),
            ),
            onClick = onClick,
        ) {
            if (loading) OcsiLoadingIndicator(modifier = Modifier.size(24.dp)) else Text(text)
        }
    } else {
        Button(
            modifier = buttonModifier,
            enabled = enabled && !loading,
            onClick = onClick,
        ) {
            if (loading) OcsiLoadingIndicator(modifier = Modifier.size(24.dp)) else Text(text)
        }
    }
}

@Composable
fun OcsiTextField(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isError: Boolean = false,
    onValueChange: (String) -> Unit,
    supportingText: String? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailingIcon: (@Composable () -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        enabled = enabled,
        isError = isError,
        supportingText = supportingText?.let { { Text(it) } },
        modifier = modifier.fillMaxWidth(),
        singleLine = true,
        shape = CircleShape,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = colors.primary,
            unfocusedBorderColor = colors.outline,
        ),
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        visualTransformation = visualTransformation,
        trailingIcon = trailingIcon,
    )
}

@Composable
fun OcsiDialog(
    title: String,
    text: String,
    confirmText: String,
    dismissText: String?,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    loading: Boolean = false,
) {
    AlertDialog(
        onDismissRequest = { if (!loading) onDismiss() },
        title = { Text(title) },
        text = {
            if (loading) {
                OcsiLoadingIndicator(modifier = Modifier.size(32.dp))
            } else {
                Text(text)
            }
        },
        confirmButton = {
            FilledTonalButton(
                enabled = !loading,
                onClick = onConfirm,
            ) {
                Text(confirmText)
            }
        },
        dismissButton = dismissText?.let {
            {
                FilledTonalButton(
                    enabled = !loading,
                    onClick = onDismiss,
                ) {
                    Text(it)
                }
            }
        },
    )
}

@Composable
fun OcsiCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val isLight = colors.surface.luminance() > 0.5f
    val shape = MaterialTheme.shapes.extraLarge
    val cardModifier = if (isLight) {
        modifier
            .fillMaxWidth()
            .shadow(10.dp, shape, ambientColor = colors.primary.copy(alpha = 0.25f), spotColor = colors.primary.copy(alpha = 0.25f))
            .border(1.dp, colors.outlineVariant, shape)
    } else {
        modifier.fillMaxWidth()
    }
    Card(
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = if (isLight) {
                colors.surfaceContainerLowest.copy(alpha = 0.94f)
            } else {
                colors.surfaceContainerLowest.copy(alpha = 0.82f)
            },
        ),
        elevation = if (isLight) CardDefaults.cardElevation(defaultElevation = 0.dp) else CardDefaults.cardElevation(),
        modifier = cardModifier,
    ) {
        Column(modifier = Modifier.padding(OcsiSpace.extraLarge)) {
            content()
        }
    }
}

@Composable
fun OcsiHeader(icon: ImageVector, shape: Shape, title: String, subtitle: String? = null) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(OcsiSpace.medium),
    ) {
        Surface(
            shape = shape,
            color = androidx.compose.ui.graphics.Color.Unspecified,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(88.dp),
        ) {
            Box(
                modifier = Modifier.size(88.dp).shadow(0.dp, shape).background(
                    Brush.linearGradient(
                        listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary),
                    ),
                    shape,
                ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(40.dp))
            }
        }

        Text(title, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
        if (subtitle != null) {
            Text(
                subtitle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
fun OcsiAvatar(
    text: String,
    modifier: Modifier = Modifier,
    size: Dp = OcsiSize.avatar,
) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = modifier.size(size),
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center,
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
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier,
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
                Text(stringResource(R.string.action_copy))
            }
        }
    }
}

@Composable
fun OcsiConnectionBanner(
    message: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        shape = MaterialTheme.shapes.small,
        modifier = modifier.fillMaxWidth(),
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

@Composable
fun OcsiThemeToggleButton(
    isDark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val rotation by animateFloatAsState(
        targetValue = if (isDark) 180f else 0f,
        animationSpec = tween(durationMillis = 200),
        label = "themeIconRotation",
    )
    IconButton(
        onClick = onClick,
        modifier = modifier.size(48.dp),
    ) {
        Surface(
            modifier = Modifier.size(40.dp).clip(CircleShape),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.75f),
            contentColor = MaterialTheme.colorScheme.onSurface,
        ) {
            Box(contentAlignment = Alignment.Center) {
                AnimatedContent(
                    targetState = isDark,
                    transitionSpec = {
                        fadeIn(tween(200)) togetherWith fadeOut(tween(200))
                    },
                    label = "themeIcon",
                ) { dark ->
                    Icon(
                        imageVector = if (dark) OcsiIcons.LightTheme else OcsiIcons.DarkTheme,
                        contentDescription = stringResource(
                            if (dark) R.string.theme_enable_light else R.string.theme_enable_dark,
                        ),
                        modifier = Modifier.size(22.dp).graphicsLayer { rotationZ = rotation },
                    )
                }
            }
        }
    }
}

@Composable
fun OcsiNavButtons(
    nextText: String,
    onBack: () -> Unit,
    onNext: () -> Unit,
    nextEnabled: Boolean = true,
    loading: Boolean = false,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        FilledTonalButton(
            onClick = onBack,
            enabled = !loading,
            shape = RoundedCornerShape(topStart = 28.dp, bottomStart = 28.dp, topEnd = 6.dp, bottomEnd = 6.dp),
            modifier = Modifier.weight(1f).heightIn(min = 56.dp),
        ) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.back))
        }
        FilledTonalButton(
            onClick = onNext,
            enabled = nextEnabled && !loading,
            shape = RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp, topEnd = 28.dp, bottomEnd = 28.dp),
            modifier = Modifier.weight(1f).heightIn(min = 56.dp),
        ) {
            if (loading) {
                OcsiLoadingIndicator(Modifier.size(24.dp))
            } else {
                Text(nextText)
                Spacer(Modifier.width(8.dp))
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null)
            }
        }
    }
}

@Composable
fun OcsiEyeButton(visible: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(
            imageVector = if (visible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
            contentDescription = stringResource(
                if (visible) R.string.hide_password_short else R.string.show_password_short,
            ),
        )
    }
}
