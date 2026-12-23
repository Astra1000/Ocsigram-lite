@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package org.ocsigram.lite.ui.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import org.ocsigram.lite.R
import org.ocsigram.lite.ui.design.OcsiBackground
import org.ocsigram.lite.ui.design.OcsiButton
import org.ocsigram.lite.ui.design.OcsiCard
import org.ocsigram.lite.ui.design.OcsiDialog
import org.ocsigram.lite.ui.design.OcsiTextField
import org.ocsigram.lite.ui.design.foundation.OcsiGramTheme
import org.ocsigram.lite.ui.design.foundation.OcsiSpace
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.toShape
import org.ocsigram.lite.ui.design.OcsiHeader
import org.ocsigram.lite.ui.design.OcsiIcons

@Composable
fun RegistrationScreen(
    state: AuthUiState,
    termsText: String,
    minUserAge: Int,
    onRegister: (String, String) -> Unit,
    onEditPhone: () -> Unit,
) {
    var firstName by remember { mutableStateOf("") }
    var lastName by remember { mutableStateOf("") }
    var ageAccepted by remember { mutableStateOf(false) }
    var termsOpen by remember { mutableStateOf(false) }
    val nameError = if (state.fieldError == AuthFieldError.NAME) {
        stringResource(R.string.invalid_name)
    } else null
    val canRegister = firstName.isNotBlank() &&
        (minUserAge <= 0 || ageAccepted) &&
        !state.isBusy

    OcsiBackground(Modifier.fillMaxSize().safeDrawingPadding()) {
        Column(
            modifier = Modifier.align(Alignment.Center).widthIn(max = 480.dp)
                .verticalScroll(rememberScrollState()).padding(OcsiSpace.extraLarge),
        ) {
            OcsiCard(modifier = Modifier.fillMaxWidth()) {
                OcsiHeader(
                    OcsiIcons.Registration,
                    MaterialShapes.Flower.toShape(),
                    stringResource(R.string.registration_title),
                    stringResource(R.string.registration_subtitle),
                )
                Spacer(Modifier.height(OcsiSpace.large))
                OcsiTextField(
                    value = firstName,
                    label = stringResource(R.string.first_name_label),
                    isError = nameError != null,
                    supportingText = nameError,
                    onValueChange = { firstName = it.take(64) },
                )
                Spacer(Modifier.height(OcsiSpace.medium))
                OcsiTextField(
                    value = lastName,
                    label = stringResource(R.string.last_name_label),
                    onValueChange = { lastName = it.take(64) },
                )
                Spacer(Modifier.height(OcsiSpace.large))
                Text(stringResource(R.string.terms_text))
                TextButton(onClick = { termsOpen = true }) {
                    Text(stringResource(R.string.terms_read))
                }
                if (minUserAge > 0) {
                    androidx.compose.foundation.layout.Row(
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = ageAccepted, onCheckedChange = { ageAccepted = it })
                        Text(stringResource(R.string.minimum_age, minUserAge))
                    }
                }
                Spacer(Modifier.height(OcsiSpace.large))
                TextButton(onClick = onEditPhone) {
                    Text(stringResource(R.string.change_phone))
                }
                OcsiButton(
                    text = stringResource(R.string.register_action),
                    enabled = canRegister,
                    loading = state.isBusy,
                    onClick = { onRegister(firstName, lastName) },
                )
            }
        }
    }
    if (termsOpen) {
        OcsiDialog(
            title = stringResource(R.string.terms_title),
            text = termsText,
            confirmText = stringResource(R.string.close),
            dismissText = null,
            onConfirm = { termsOpen = false },
            onDismiss = { termsOpen = false },
            loading = false,
        )
    }
}

@Composable
fun EmailScreen(
    state: AuthUiState,
    onSubmit: (String) -> Unit,
    onEditPhone: () -> Unit,
) {
    var email by remember { mutableStateOf("") }
    val valid = email.contains("@") && email.substringAfter("@", "").contains(".")
    val errorText = if (state.fieldError == AuthFieldError.EMAIL) {
        stringResource(R.string.invalid_email)
    } else null
    OcsiBackground(Modifier.fillMaxSize().safeDrawingPadding()) {
        Column(
            modifier = Modifier.align(Alignment.Center).widthIn(max = 480.dp)
                .verticalScroll(rememberScrollState()).padding(OcsiSpace.extraLarge),
        ) {
            OcsiCard(modifier = Modifier.fillMaxWidth()) {
                OcsiHeader(
                    OcsiIcons.Email,
                    MaterialShapes.SoftBurst.toShape(),
                    stringResource(R.string.email_title),
                    stringResource(R.string.email_subtitle),
                )
                Spacer(Modifier.height(OcsiSpace.large))
                OcsiTextField(
                    value = email,
                    label = stringResource(R.string.email_label),
                    isError = errorText != null,
                    supportingText = errorText,
                    onValueChange = { email = it },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                )
                Spacer(Modifier.height(OcsiSpace.large))
                TextButton(onClick = onEditPhone) {
                    Text(stringResource(R.string.change_phone))
                }
                OcsiButton(
                    text = stringResource(R.string.action_next),
                    enabled = valid,
                    loading = state.isBusy,
                    onClick = { onSubmit(email) },
                )
            }
        }
    }
}

@Composable
fun EmailCodeScreen(
    state: AuthUiState,
    emailPattern: String,
    length: Int,
    onSubmit: (String) -> Unit,
    onResend: () -> Unit,
    onEditPhone: () -> Unit,
) {
    var code by remember { mutableStateOf("") }
    val errorText = if (state.fieldError == AuthFieldError.CODE) {
        stringResource(R.string.invalid_code)
    } else null
    LaunchedEffect(code) {
        val limitReached = length > 0 && code.length == length
        if (limitReached) onSubmit(code)
    }
    OcsiBackground(Modifier.fillMaxSize().safeDrawingPadding()) {
        Column(
            modifier = Modifier.align(Alignment.Center).widthIn(max = 480.dp)
                .verticalScroll(rememberScrollState()).padding(OcsiSpace.extraLarge),
        ) {
            OcsiCard(modifier = Modifier.fillMaxWidth()) {
                OcsiHeader(
                    OcsiIcons.EmailCode,
                    MaterialShapes.Cookie7Sided.toShape(),
                    stringResource(R.string.email_code_title),
                    stringResource(R.string.email_code_subtitle, emailPattern),
                )
                Spacer(Modifier.height(OcsiSpace.large))
                OcsiTextField(
                    value = code,
                    label = stringResource(R.string.code_label),
                    isError = errorText != null,
                    supportingText = errorText,
                    onValueChange = { input ->
                        code = input.filter(Char::isDigit).let {
                            if (length > 0) it.take(length) else it
                        }
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                Spacer(Modifier.height(OcsiSpace.large))
                TextButton(enabled = !state.isBusy, onClick = onResend) {
                    Text(stringResource(R.string.resend_code))
                }
                TextButton(onClick = onEditPhone) {
                    Text(stringResource(R.string.change_phone))
                }
                OcsiButton(
                    text = stringResource(R.string.action_next),
                    enabled = code.isNotEmpty(),
                    loading = state.isBusy,
                    onClick = { onSubmit(code) },
                )
            }
        }
    }
}

@Preview(name = "Светлая", uiMode = android.content.res.Configuration.UI_MODE_NIGHT_NO)
@Preview(name = "Тёмная", uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun RegistrationPreview() {
    OcsiGramTheme(dynamicColor = false) {
        RegistrationScreen(AuthUiState(), "Telegram terms", 18, { _, _ -> }, {})
    }
}

@Preview(name = "Светлая", uiMode = android.content.res.Configuration.UI_MODE_NIGHT_NO)
@Preview(name = "Тёмная", uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun EmailPreview() {
    OcsiGramTheme(dynamicColor = false) {
        EmailScreen(AuthUiState(), {}, {})
    }
}

@Preview(name = "Светлая", uiMode = android.content.res.Configuration.UI_MODE_NIGHT_NO)
@Preview(name = "Тёмная", uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun EmailCodePreview() {
    OcsiGramTheme(dynamicColor = false) {
        EmailCodeScreen(AuthUiState(), "t***@example.com", 6, { _ -> }, {}, {})
    }
}
