package org.ocsigram.lite.data.auth

import kotlinx.coroutines.flow.StateFlow
import org.drinkless.tdlib.TdApi
import org.ocsigram.lite.common.Outcome
import org.ocsigram.lite.tdlib.AuthState
import org.ocsigram.lite.tdlib.ConnectionState
import org.ocsigram.lite.tdlib.TdClient

class AuthRepository(private val tdClient: TdClient) {
    val authState: StateFlow<AuthState> = tdClient.authState
    val connectionState: StateFlow<ConnectionState> = tdClient.connectionState

    suspend fun submitPhone(phoneNumber: String): Outcome<Unit> {
        val function = TdApi.SetAuthenticationPhoneNumber()
        function.phoneNumber = phoneNumber.trim()
        function.settings = null
        return tdClient.send(function).toUnit()
    }

    suspend fun submitCode(code: String): Outcome<Unit> =
        tdClient.send(TdApi.CheckAuthenticationCode(code)).toUnit()

    suspend fun submitPassword(password: String): Outcome<Unit> =
        tdClient.send(TdApi.CheckAuthenticationPassword(password)).toUnit()

    suspend fun resendCode(): Outcome<Unit> =
        tdClient.send(TdApi.ResendAuthenticationCode(null)).toUnit()

    suspend fun registerUser(firstName: String, lastName: String): Outcome<Unit> =
        tdClient.send(
            TdApi.RegisterUser(firstName.trim(), lastName.trim(), false),
        ).toUnit()

    suspend fun submitEmail(email: String): Outcome<Unit> {
        val function = TdApi.SetAuthenticationEmailAddress(email.trim())
        return tdClient.send(function).toUnit()
    }

    suspend fun submitEmailCode(code: String): Outcome<Unit> =
        tdClient.send(
            TdApi.CheckAuthenticationEmailCode(
                TdApi.EmailAddressAuthenticationCode(code),
            ),
        ).toUnit()

    suspend fun resendEmailCode(): Outcome<Unit> =
        tdClient.send(TdApi.ResendAuthenticationCode(null)).toUnit()

    suspend fun logOut(): Outcome<Unit> =
        tdClient.send(TdApi.LogOut()).toUnit()

    private fun <T : TdApi.Object> Outcome<T>.toUnit(): Outcome<Unit> =
        when (this) {
            is Outcome.Success -> Outcome.Success(Unit)
            is Outcome.Failure -> this
        }
}
