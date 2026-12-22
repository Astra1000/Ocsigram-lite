package org.ocsigram.lite.tdlib

import org.ocsigram.lite.common.AppError

object ErrorMapper {
    fun fromTdError(code: Int, message: String?): AppError {
        val normalized = message?.trim().orEmpty().uppercase()
        return when {
            code == 401 -> AppError.Unauthorized
            code == 429 -> retryAfter(message) ?: AppError.TooManyRequests
            code == 420 || normalized.startsWith("FLOOD_WAIT_") ->
                AppError.FloodWait(floodWaitSeconds(normalized))
            normalized.contains("PHONE_NUMBER_INVALID") ||
                normalized.contains("PHONE_NUMBER_BANNED") ->
                AppError.InvalidPhoneNumber
            normalized.contains("CODE_INVALID") ||
                normalized.contains("AUTH_CODE_INVALID") ||
                normalized.contains("PHONE_CODE_INVALID") ->
                AppError.InvalidCode
            normalized.contains("PASSWORD_HASH_INVALID") ||
                normalized.contains("PASSWORD_INVALID") ->
                AppError.InvalidPassword
                normalized.contains("EMAIL_ADDRESS_INVALID") ||
                    normalized.contains("EMAIL_INVALID") ->
                    AppError.InvalidEmail
                normalized.contains("NAME_INVALID") ||
                    normalized.contains("FIRSTNAME_INVALID") ||
                    normalized.contains("LASTNAME_INVALID") ->
                    AppError.InvalidName
            normalized.contains("PHONE_CODE_EXPIRED") ||
                normalized.contains("AUTH_CODE_EXPIRED") ||
                normalized.contains("CODE_EXPIRED") ->
                AppError.CodeExpired
            code in 500..599 -> AppError.Server(code)
            else -> AppError.Unknown(code = code.takeIf { it != 0 }, message = message)
        }
    }

    private fun retryAfter(message: String?): AppError.FloodWait? {
        val seconds = message?.let {
            Regex("retry\\s+after\\s+(\\d+)", RegexOption.IGNORE_CASE)
                .find(it)
                ?.groupValues
                ?.getOrNull(1)
                ?.toIntOrNull()
        } ?: return null
        return AppError.FloodWait(seconds.coerceAtLeast(0))
    }

    private fun floodWaitSeconds(message: String): Int {
        return message.substringAfterLast('_', "0").toIntOrNull()?.coerceAtLeast(0) ?: 0
    }
}
