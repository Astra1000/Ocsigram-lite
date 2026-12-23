@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package org.ocsigram.lite.ui.auth

import androidx.compose.ui.text.style.TextAlign
import org.ocsigram.lite.ui.design.OcsiHeader
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.ocsigram.lite.R
import org.ocsigram.lite.common.AppError
import org.ocsigram.lite.ui.design.OcsiBackground
import org.ocsigram.lite.ui.design.OcsiButton
import org.ocsigram.lite.ui.design.OcsiCard
import org.ocsigram.lite.ui.design.OcsiTextField
import org.ocsigram.lite.ui.design.foundation.OcsiGramTheme
import org.ocsigram.lite.ui.design.foundation.OcsiSpace
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.toShape
import org.ocsigram.lite.ui.design.OcsiIcons
import org.ocsigram.lite.tdlib.CodeDelivery

@Composable
fun WelcomeScreen(onContinue: () -> Unit) {
    OcsiBackground(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.align(Alignment.Center).safeDrawingPadding().widthIn(max = 480.dp)
                .verticalScroll(rememberScrollState()).padding(OcsiSpace.extraLarge),
            verticalArrangement = Arrangement.spacedBy(OcsiSpace.large),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            OcsiHeader(
                OcsiIcons.Welcome,
                MaterialShapes.Cookie9Sided.toShape(),
                androidx.compose.ui.res.stringResource(R.string.welcome_title),
            )
            Text(
                androidx.compose.ui.res.stringResource(R.string.welcome_paragraph_1),
                color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Text(
                androidx.compose.ui.res.stringResource(R.string.welcome_paragraph_2),
                color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Text(
                androidx.compose.ui.res.stringResource(R.string.welcome_paragraph_3),
                color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            OcsiButton(
                text = androidx.compose.ui.res.stringResource(R.string.welcome_continue),
                onClick = onContinue,
            )
        }
    }
}

@Composable
fun PhoneScreen(
    state: AuthUiState,
    onPhoneChange: (String) -> Unit = {},
    onSubmit: (String) -> Unit,
    onBack: () -> Unit,
    phone: String,
) {
    var rawPhone by remember(phone) { mutableStateOf(phone) }
    var remainingFlood by remember(state.floodWaitEndsAt) {
        mutableStateOf(remainingSeconds(state.floodWaitEndsAt))
    }
    LaunchedEffect(state.floodWaitEndsAt) {
        while (remainingFlood > 0) {
            delay(1000)
            remainingFlood = remainingSeconds(state.floodWaitEndsAt)
        }
    }
    val valid = isPhoneValid(rawPhone)
    val blocked = remainingFlood > 0
    val errorText = when (state.fieldError) {
        AuthFieldError.PHONE -> androidx.compose.ui.res.stringResource(R.string.invalid_phone)
        else -> null
    }
    AuthCard {
        OcsiHeader(
            OcsiIcons.Phone,
            MaterialShapes.Cookie6Sided.toShape(),
            androidx.compose.ui.res.stringResource(R.string.login_title),
            androidx.compose.ui.res.stringResource(R.string.login_phone_subtitle),
        )
        Spacer(Modifier.height(OcsiSpace.large))
        OcsiTextField(
            value = rawPhone,
            label = androidx.compose.ui.res.stringResource(R.string.phone_label),
            isError = errorText != null,
            supportingText = errorText ?: androidx.compose.ui.res.stringResource(R.string.phone_hint),
            onValueChange = { rawPhone = it.take(24); onPhoneChange(rawPhone) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
        )
        Spacer(Modifier.height(OcsiSpace.large))
        OcsiButton(
            text = if (blocked) {
                androidx.compose.ui.res.stringResource(R.string.retry_wait, remainingFlood)
            } else {
                androidx.compose.ui.res.stringResource(R.string.action_next)
            },
            enabled = valid && !blocked,
            loading = state.isBusy,
            onClick = { onSubmit(rawPhone) },
        )
        if (state.editingPhone) {
            TextButton(onClick = onBack) {
                Text(androidx.compose.ui.res.stringResource(R.string.back))
            }
        }
    }
}

@Composable
fun CodeScreen(
    state: AuthUiState,
    delivery: CodeDelivery,
    deliveryText: String,
    length: Int?,
    canResend: Boolean,
    resendWait: Int,
    onSubmit: (String) -> Unit,
    onResend: () -> Unit,
    onEditPhone: () -> Unit,
) {
    var code by remember { mutableStateOf("") }
    var resendRemaining by remember(resendWait) { mutableStateOf(resendWait) }
    LaunchedEffect(resendRemaining) {
        if (resendRemaining > 0) {
            delay(1000)
            resendRemaining -= 1
        }
    }
    val errorText = when (state.fieldError) {
        AuthFieldError.CODE -> androidx.compose.ui.res.stringResource(R.string.invalid_code)
        AuthFieldError.CODE_EXPIRED -> androidx.compose.ui.res.stringResource(R.string.code_expired)
        else -> null
    }
    LaunchedEffect(code, length) {
        val limitReached = length != null && code.length == length
        if (limitReached) onSubmit(code)
    }
    AuthCard {
        val codeIcon = when (delivery) {
            CodeDelivery.TELEGRAM_APP -> OcsiIcons.TelegramCode
            CodeDelivery.SMS -> OcsiIcons.SmsCode
            CodeDelivery.CALL -> OcsiIcons.CallCode
            CodeDelivery.OTHER -> OcsiIcons.OtherCode
        }
        OcsiHeader(
            codeIcon,
            MaterialShapes.Cookie12Sided.toShape(),
            androidx.compose.ui.res.stringResource(R.string.code_title),
            deliveryText,
        )
        Spacer(Modifier.height(OcsiSpace.large))
        OcsiTextField(
            value = code,
            label = androidx.compose.ui.res.stringResource(R.string.code_label),
            isError = errorText != null,
            supportingText = errorText,
            onValueChange = { input ->
                code = input.filter(Char::isDigit).let { if (length != null) it.take(length) else it }
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
        Spacer(Modifier.height(OcsiSpace.large))
        if (canResend) {
            TextButton(enabled = resendRemaining <= 0 && !state.isBusy, onClick = onResend) {
                Text(
                    if (resendRemaining > 0) {
                        androidx.compose.ui.res.stringResource(R.string.resend_code_wait, resendRemaining)
                    } else {
                        androidx.compose.ui.res.stringResource(R.string.resend_code)
                    },
                )
            }
        }
        TextButton(onClick = onEditPhone) {
            Text(androidx.compose.ui.res.stringResource(R.string.change_phone))
        }
        OcsiButton(
            text = androidx.compose.ui.res.stringResource(R.string.action_next),
            enabled = code.length >= 4,
            loading = state.isBusy,
            onClick = { onSubmit(code) },
        )
    }
}

@Composable
fun PasswordScreen(
    state: AuthUiState,
    hint: String?,
    onSubmit: (String) -> Unit,
    onEditPhone: () -> Unit,
) {
    var password by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    val errorText = if (state.fieldError == AuthFieldError.PASSWORD) {
        androidx.compose.ui.res.stringResource(R.string.invalid_password)
    } else null
    AuthCard {
        OcsiHeader(
            OcsiIcons.Password,
            MaterialShapes.Clover4Leaf.toShape(),
            androidx.compose.ui.res.stringResource(R.string.password_title),
            androidx.compose.ui.res.stringResource(R.string.password_subtitle),
        )
        Spacer(Modifier.height(OcsiSpace.large))
        OcsiTextField(
            value = password,
            label = androidx.compose.ui.res.stringResource(R.string.password_label),
            isError = errorText != null,
            supportingText = errorText ?: hint?.let {
                androidx.compose.ui.res.stringResource(R.string.password_hint, it)
            },
            onValueChange = { password = it },
            visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                TextButton(onClick = { visible = !visible }) {
                    Text(
                        androidx.compose.ui.res.stringResource(
                            if (visible) R.string.hide_password_short else R.string.show_password_short,
                        ),
                    )
                }
            },
        )
        Spacer(Modifier.height(OcsiSpace.large))
        TextButton(onClick = onEditPhone) {
            Text(androidx.compose.ui.res.stringResource(R.string.change_phone))
        }
        OcsiButton(
            text = androidx.compose.ui.res.stringResource(R.string.action_next),
            enabled = password.isNotEmpty(),
            loading = state.isBusy,
            onClick = { onSubmit(password); password = "" },
        )
    }
}

@Composable
private fun AuthCard(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    OcsiBackground(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.align(Alignment.Center).safeDrawingPadding().imePadding()
                .widthIn(max = 480.dp).verticalScroll(rememberScrollState()).padding(OcsiSpace.extraLarge),
        ) {
            OcsiCard(modifier = Modifier.fillMaxWidth(), content = content)
        }
    }
}

private fun remainingSeconds(endAt: Long): Int {
    if (endAt <= 0) return 0
    return ((endAt - android.os.SystemClock.elapsedRealtime()).coerceAtLeast(0) / 1000L).toInt()
}

@Preview(name = "Светлая", uiMode = android.content.res.Configuration.UI_MODE_NIGHT_NO)
@Preview(name = "Тёмная", uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun PhonePreview() {
    OcsiGramTheme(dynamicColor = false) {
        PhoneScreen(AuthUiState(), onSubmit = {}, onBack = {}, phone = "")
    }
}
