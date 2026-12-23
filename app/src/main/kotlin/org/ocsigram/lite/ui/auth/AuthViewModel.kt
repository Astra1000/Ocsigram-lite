package org.ocsigram.lite.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.ocsigram.lite.analytics.Analytics
import org.ocsigram.lite.analytics.AnalyticsEvents
import org.ocsigram.lite.common.AppError
import org.ocsigram.lite.common.Outcome
import org.ocsigram.lite.data.auth.AuthRepository
import org.ocsigram.lite.settings.AppSettings
import org.ocsigram.lite.tdlib.AuthState
import org.ocsigram.lite.tdlib.ConnectionState

enum class AuthFieldError {
    PHONE, CODE, CODE_EXPIRED, PASSWORD, EMAIL, NAME
}

data class AuthUiState(
    val isReady: Boolean = false,
    val welcomeShown: Boolean = false,
    val authState: AuthState = AuthState.WaitParameters,
    val connectionState: ConnectionState = ConnectionState.WaitingForNetwork,
    val isBusy: Boolean = false,
    val isLoggingOut: Boolean = false,
    val fieldError: AuthFieldError? = null,
    val transientError: AppError? = null,
    val floodWaitEndsAt: Long = 0,
    val editingPhone: Boolean = false,
)

class AuthViewModel(
    private val repository: AuthRepository,
    private val appSettings: AppSettings,
    private val analytics: Analytics,
) : ViewModel() {
    private val mutableState = MutableStateFlow(AuthUiState())
    val state: StateFlow<AuthUiState> = mutableState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(repository.authState, repository.connectionState) { auth, connection ->
                auth to connection
            }.collect { (auth, connection) ->
                mutableState.update {
                    it.copy(authState = auth, connectionState = connection)
                }
            }
        }
        viewModelScope.launch {
            appSettings.welcomeShown.collect { shown ->
                mutableState.update { it.copy(welcomeShown = shown, isReady = true) }
            }
        }
    }

    fun continueWelcome() {
        viewModelScope.launch {
            appSettings.setWelcomeShown(true)
            analytics.logEvent(
                AnalyticsEvents.LOGIN_STEP,
                mapOf(AnalyticsEvents.STEP to "welcome"),
            )
        }
    }

    fun submitPhone(phone: String) =
        runRequest(step = "phone") { repository.submitPhone(normalizePhone(phone)) }

    fun submitCode(code: String) =
        runRequest(step = "code") { repository.submitCode(code) }

    fun submitPassword(password: String) =
        runRequest(step = "password") { repository.submitPassword(password) }

    fun resendCode() =
        runRequest(step = "code") { repository.resendCode() }

    fun registerUser(firstName: String, lastName: String) =
        runRequest(step = "registration") {
            repository.registerUser(firstName, lastName)
        }

    fun submitEmail(email: String) =
        runRequest(step = "email") { repository.submitEmail(email) }

    fun submitEmailCode(code: String) =
        runRequest(step = "email_code") { repository.submitEmailCode(code) }

    fun resendEmailCode() =
        runRequest(step = "email_code") { repository.resendEmailCode() }

    fun logOut() {
        mutableState.update {
            it.copy(isLoggingOut = true, transientError = null)
        }
        viewModelScope.launch {
            when (val result = repository.logOut()) {
                is Outcome.Success -> {
                    mutableState.update {
                        AuthUiState(
                            isReady = it.isReady,
                            welcomeShown = it.welcomeShown,
                            authState = AuthState.LoggingOut,
                        )
                    }
                }
                is Outcome.Failure -> {
                    val displayError = if (
                        mutableState.value.connectionState ==
                        org.ocsigram.lite.tdlib.ConnectionState.WaitingForNetwork
                    ) AppError.Unknown(message = "logout_failed") else result.error
                    mutableState.update {
                        it.copy(isLoggingOut = false, transientError = displayError)
                    }
                }
            }
        }
    }

    fun editPhone() {
        mutableState.update {
            it.copy(
                editingPhone = true,
                fieldError = null,
                transientError = null,
            )
        }
    }

    fun goBack() {
        val current = mutableState.value
        if (current.editingPhone && current.authState !is AuthState.WaitPhone) {
            mutableState.update { it.copy(editingPhone = false, fieldError = null, transientError = null) }
        } else {
            viewModelScope.launch { appSettings.setWelcomeShown(false) }
        }
    }

    fun clearTransientError() {
        mutableState.update { it.copy(transientError = null) }
    }

    private fun runRequest(
        step: String,
        request: suspend () -> Outcome<Unit>,
    ) {
        mutableState.update {
            it.copy(
                isBusy = true,
                fieldError = null,
                transientError = null,
            )
        }
        viewModelScope.launch {
            when (val result = request()) {
                is Outcome.Success -> handleSuccess(step)
                is Outcome.Failure -> handleError(result.error)
            }
        }
    }

    private fun handleSuccess(step: String) {
        mutableState.update {
            it.copy(
                isBusy = false,
                editingPhone = false,
                fieldError = null,
                transientError = null,
            )
        }
        analytics.logEvent(
            AnalyticsEvents.LOGIN_STEP,
            mapOf(AnalyticsEvents.STEP to step),
        )
    }

    private fun handleError(error: AppError) {
        val fieldError = when (error) {
            AppError.InvalidPhoneNumber -> AuthFieldError.PHONE
            AppError.InvalidCode -> AuthFieldError.CODE
            AppError.CodeExpired -> AuthFieldError.CODE_EXPIRED
            AppError.InvalidPassword -> AuthFieldError.PASSWORD
            AppError.InvalidEmail -> AuthFieldError.EMAIL
            AppError.InvalidName -> AuthFieldError.NAME
            else -> null
        }
        val floodWaitEndsAt = if (error is AppError.FloodWait) {
            android.os.SystemClock.elapsedRealtime() + error.seconds * 1000L
        } else {
            0L
        }
        mutableState.update {
            it.copy(
                isBusy = false,
                fieldError = fieldError,
                transientError = if (fieldError == null) error else null,
                floodWaitEndsAt = floodWaitEndsAt,
            )
        }
        analytics.logEvent(
            AnalyticsEvents.LOGIN_ERROR,
            mapOf(
                AnalyticsEvents.ERROR_TYPE to errorType(error),
                AnalyticsEvents.ERROR_CODE to (if (error is AppError.Unknown) error.code ?: 0 else 0),
            ),
        )
    }

    private fun errorType(error: AppError): String = when (error) {
        AppError.InvalidPhoneNumber -> "invalid_phone"
        AppError.InvalidCode -> "invalid_code"
        AppError.CodeExpired -> "code_expired"
        AppError.InvalidPassword -> "invalid_password"
        AppError.InvalidEmail -> "invalid_email"
        AppError.InvalidName -> "invalid_name"
        AppError.Unauthorized -> "unauthorized"
        is AppError.FloodWait -> "flood_wait"
        AppError.TooManyRequests -> "too_many_requests"
        AppError.Offline -> "offline"
        is AppError.Server -> "server"
        is AppError.Unknown -> "unknown"
    }
}
