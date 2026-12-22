package org.ocsigram.lite.tdlib

import org.ocsigram.lite.common.AppError

sealed interface AuthState {
    data object WaitParameters : AuthState
    data object WaitPhone : AuthState
    data class WaitCode(
        val phoneNumber: String,
        val delivery: CodeDelivery,
        val length: Int?,
        val canResend: Boolean,
        val timeoutSeconds: Int,
    ) : AuthState
    data class WaitPassword(val hint: String?) : AuthState
    data class WaitRegistration(val termsText: String, val minUserAge: Int) : AuthState
    data object WaitEmailAddress : AuthState
    data class WaitEmailCode(val emailPattern: String, val length: Int) : AuthState
    data class Unsupported(val reason: UnsupportedReason) : AuthState
    data object Ready : AuthState
    data object LoggingOut : AuthState
    data object Closed : AuthState
    data class Failed(val error: AppError) : AuthState
}

enum class CodeDelivery { TELEGRAM_APP, SMS, CALL, OTHER }

enum class UnsupportedReason { OTHER_DEVICE_CONFIRMATION, PREMIUM_PURCHASE, OTHER }
