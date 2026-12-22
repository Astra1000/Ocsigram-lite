package org.ocsigram.lite.common

sealed interface AppError {
    data object Unauthorized : AppError
    data class FloodWait(val seconds: Int) : AppError
    data object TooManyRequests : AppError
    data object InvalidPhoneNumber : AppError
    data object InvalidCode : AppError
    data object InvalidPassword : AppError
    data object InvalidEmail : AppError
    data object InvalidName : AppError
    data object CodeExpired : AppError
    data object Offline : AppError
    data class Server(val code: Int) : AppError
    data class Unknown(
        val cause: Throwable? = null,
        val code: Int? = null,
        val message: String? = null,
    ) : AppError
}
