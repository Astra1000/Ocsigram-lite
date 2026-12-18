package org.ocsigram.lite.tdlib

import org.ocsigram.lite.common.AppError

sealed interface AuthState {
    data object WaitParameters : AuthState
    data object WaitPhone : AuthState
    data object WaitCode : AuthState
    data object WaitPassword : AuthState
    data object WaitRegistration : AuthState
    data object Ready : AuthState
    data object LoggingOut : AuthState
    data object Closed : AuthState
    data class Failed(val error: AppError) : AuthState
}
