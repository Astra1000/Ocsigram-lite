@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package org.ocsigram.lite.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.delay
import org.ocsigram.lite.AppContainer
import org.ocsigram.lite.R
import org.ocsigram.lite.common.AppError
import org.ocsigram.lite.ui.auth.AuthUiState
import org.ocsigram.lite.ui.auth.AuthViewModel
import org.ocsigram.lite.ui.auth.CodeScreen
import org.ocsigram.lite.ui.auth.EmailCodeScreen
import org.ocsigram.lite.ui.auth.EmailScreen
import org.ocsigram.lite.ui.auth.PasswordScreen
import org.ocsigram.lite.ui.auth.PhoneScreen
import org.ocsigram.lite.ui.auth.RegistrationScreen
import org.ocsigram.lite.ui.auth.WelcomeScreen
import org.ocsigram.lite.ui.design.OcsiBackground
import org.ocsigram.lite.ui.design.OcsiConnectionBanner
import org.ocsigram.lite.ui.design.OcsiErrorBanner
import org.ocsigram.lite.ui.design.OcsiLoadingIndicator
import org.ocsigram.lite.ui.design.OcsiCard
import org.ocsigram.lite.ui.design.OcsiHeader
import org.ocsigram.lite.ui.design.OcsiIcons
import org.ocsigram.lite.ui.design.OcsiThemeToggleButton
import org.ocsigram.lite.ui.design.foundation.OcsiSpace
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.toShape
import org.ocsigram.lite.settings.ThemeMode
import kotlinx.coroutines.launch
import org.ocsigram.lite.ui.home.HomePlaceholderScreen
import org.ocsigram.lite.tdlib.AuthState
import org.ocsigram.lite.tdlib.ConnectionState
import org.ocsigram.lite.tdlib.CodeDelivery

@Composable
fun OcsiRoot(container: AppContainer) {
    val viewModel: AuthViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                AuthViewModel(container.authRepository, container.appSettings, container.analytics)
            }
        },
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(stateScreenKey(state)) {
        val name = when (stateScreenKey(state)) {
            "welcome" -> "welcome"
            "phone" -> "login_phone"
            "code" -> "login_code"
            "password" -> "login_password"
            "registration" -> "login_registration"
            "email" -> "login_email"
            "email_code" -> "login_email_code"
            "unsupported" -> "login_info"
            "failed" -> "login_info"
            "home" -> "home"
            else -> null
        }
        if (name != null) container.analytics.logScreen(name)
    }
    OcsiRootContent(state, viewModel, container)
}

@Composable
private fun OcsiRootContent(state: AuthUiState, viewModel: AuthViewModel, container: AppContainer) {
    var phone by remember { mutableStateOf("") }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val themeMode by container.appSettings.themeMode.collectAsStateWithLifecycle(initialValue = ThemeMode.SYSTEM)
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    BackHandler(
        enabled = stateScreenKey(state) in setOf("code", "password", "registration", "email", "email_code"),
    ) {
        when (state.authState) {
            is AuthState.WaitCode,
            is AuthState.WaitPassword,
            is AuthState.WaitRegistration,
            AuthState.WaitEmailAddress,
            is AuthState.WaitEmailCode -> viewModel.editPhone()
            else -> Unit
        }
    }

    OcsiBackground(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize()) {
            val banner = connectionBanner(state.connectionState)
            if (banner != null) {
                OcsiConnectionBanner(
                    message = banner,
                    modifier = Modifier.align(Alignment.TopCenter).safeDrawingPadding()
                        .padding(
                            start = 64.dp,
                            end = 64.dp,
                            top = OcsiSpace.extraLarge,
                        )
                        .widthIn(max = 352.dp),
                )
            }
            OcsiThemeToggleButton(
                isDark = isDark,
                onClick = {
                    scope.launch {
                        container.appSettings.setThemeMode(
                            if (isDark) ThemeMode.LIGHT else ThemeMode.DARK,
                        )
                    }
                },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .safeDrawingPadding()
                    .padding(OcsiSpace.large),
            )

            if (!state.isReady) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    OcsiLoadingIndicator()
                }
            } else {
                AnimatedContent(
                    targetState = state,
                    contentKey = { stateScreenKey(it) },
                    label = "authScreen",
                ) { shown ->
                    val key = stateScreenKey(shown)
                    when (key) {
                        "welcome" -> WelcomeScreen(onContinue = viewModel::continueWelcome)
                        "loading" -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            OcsiLoadingIndicator()
                        }
                        "phone" -> PhoneScreen(
                            state = shown,
                            phone = phone,
                            onPhoneChange = { phone = it },
                            onSubmit = viewModel::submitPhone,
                            onBack = viewModel::editPhone,
                        )
                        "code" -> {
                            val waitCode = shown.authState as AuthState.WaitCode
                            val deliveryText = when (waitCode.delivery) {
                                CodeDelivery.TELEGRAM_APP -> stringResource(R.string.code_telegram)
                                CodeDelivery.SMS -> stringResource(R.string.code_sms, waitCode.phoneNumber)
                                CodeDelivery.CALL -> stringResource(R.string.code_call, waitCode.phoneNumber)
                                CodeDelivery.OTHER -> stringResource(R.string.code_other)
                            }
                            CodeScreen(
                                state = shown,
                                delivery = waitCode.delivery,
                                deliveryText = deliveryText,
                                length = waitCode.length,
                                canResend = waitCode.canResend,
                                resendWait = resendSeconds(waitCode.timeoutSeconds),
                                onSubmit = viewModel::submitCode,
                                onResend = viewModel::resendCode,
                                onEditPhone = viewModel::editPhone,
                            )
                        }
                        "password" -> {
                            val waitPassword = shown.authState as AuthState.WaitPassword
                            PasswordScreen(
                                state = shown,
                                hint = waitPassword.hint,
                                onSubmit = viewModel::submitPassword,
                                onEditPhone = viewModel::editPhone,
                            )
                        }
                        "registration" -> {
                            val registration = shown.authState as AuthState.WaitRegistration
                            RegistrationScreen(
                                state = shown,
                                termsText = registration.termsText,
                                minUserAge = registration.minUserAge,
                                onRegister = viewModel::registerUser,
                                onEditPhone = viewModel::editPhone,
                            )
                        }
                        "email" -> EmailScreen(
                            state = shown,
                            onSubmit = viewModel::submitEmail,
                            onEditPhone = viewModel::editPhone,
                        )
                        "email_code" -> {
                            val emailCode = shown.authState as AuthState.WaitEmailCode
                            EmailCodeScreen(
                                state = shown,
                                emailPattern = emailCode.emailPattern,
                                length = emailCode.length,
                                onSubmit = viewModel::submitEmailCode,
                                onResend = viewModel::resendEmailCode,
                                onEditPhone = viewModel::editPhone,
                            )
                        }
                        "unsupported" -> UnsupportedContent(viewModel)
                        "failed" -> FailedContent(shown, context)
                        "home" -> HomePlaceholderScreen(
                            isLoggingOut = shown.isLoggingOut,
                            logoutFailed = shown.transientError != null,
                            onLogOut = viewModel::logOut,
                        )
                    }
                }
            }

            val transient = state.transientError
            if (transient != null) {
                val message = transientMessage(transient, context)
                OcsiErrorBanner(
                    message = message,
                    onCopy = {
                        val clipboard =
                            context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(
                            ClipData.newPlainText("OcsiGram error", copyText(transient)),
                        )
                    },
                    modifier = Modifier.align(Alignment.BottomCenter).padding(OcsiSpace.extraLarge),
                )
                LaunchedEffect(transient) {
                    delay(8_000)
                    viewModel.clearTransientError()
                }
            }
        }
    }
}

@Composable
private fun UnsupportedContent(viewModel: AuthViewModel) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        OcsiCard(modifier = Modifier.widthIn(max = 480.dp).padding(OcsiSpace.extraLarge)) {
            OcsiHeader(
                OcsiIcons.Info,
                MaterialShapes.Pentagon.toShape(),
                stringResource(R.string.unsupported_title),
                stringResource(R.string.unsupported_text),
            )
            Spacer(Modifier.height(OcsiSpace.large))
            TextButton(onClick = viewModel::editPhone) {
                Text(stringResource(R.string.change_phone))
            }
        }
    }
}

@Composable
private fun FailedContent(state: AuthUiState, context: Context) {
    val error = (state.authState as? AuthState.Failed)?.error
    val message = error?.let { transientMessage(it, context) } ?: stringResource(R.string.general_error)
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        OcsiCard(modifier = Modifier.widthIn(max = 480.dp).padding(OcsiSpace.extraLarge)) {
            OcsiHeader(
                OcsiIcons.Error,
                MaterialShapes.SoftBoom.toShape(),
                stringResource(R.string.failed_title),
                null,
            )
            Spacer(Modifier.height(OcsiSpace.large))
            OcsiErrorBanner(message = message, onCopy = {
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("OcsiGram error", copyText(error)))
            })
        }
    }
}

private fun stateScreenKey(state: AuthUiState): String = when {
    !state.isReady -> "loading"
    !state.welcomeShown &&
        (state.authState is AuthState.WaitParameters || state.authState is AuthState.WaitPhone) -> "welcome"
    state.authState is AuthState.WaitParameters ||
        state.authState is AuthState.LoggingOut ||
        state.authState is AuthState.Closed -> "loading"
    state.authState is AuthState.WaitPhone ||
        state.editingPhone -> "phone"
    state.authState is AuthState.WaitCode -> "code"
    state.authState is AuthState.WaitPassword -> "password"
    state.authState is AuthState.WaitRegistration -> "registration"
    state.authState is AuthState.WaitEmailAddress -> "email"
    state.authState is AuthState.WaitEmailCode -> "email_code"
    state.authState is AuthState.Unsupported -> "unsupported"
    state.authState is AuthState.Failed -> "failed"
    state.authState is AuthState.Ready -> "home"
    else -> "loading"
}

private fun connectionBanner(state: ConnectionState): String? = when (state) {
    ConnectionState.WaitingForNetwork -> "Нет сети"
    ConnectionState.Connecting,
    ConnectionState.ConnectingToProxy -> "Подключение…"
    ConnectionState.Updating -> "Обновление…"
    ConnectionState.Ready -> null
}

private fun transientMessage(error: AppError, context: Context): String = when (error) {
    is AppError.Offline -> context.getString(R.string.offline)
    is AppError.Server -> context.getString(R.string.server_error)
    is AppError.Unknown -> if (error.message == "logout_failed") {
        context.getString(R.string.logout_failed)
    } else {
        context.getString(R.string.general_error)
    }
    else -> context.getString(R.string.general_error)
}

private fun copyText(error: AppError?): String =
    "code=${(error as? AppError.Unknown)?.code ?: 0}; time=${System.currentTimeMillis()}"

private fun resendSeconds(timeout: Int): Int = timeout.coerceAtLeast(0)
