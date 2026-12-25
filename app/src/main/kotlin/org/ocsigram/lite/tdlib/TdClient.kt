package org.ocsigram.lite.tdlib

import android.content.Context
import android.os.Build
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import org.drinkless.tdlib.Client
import org.drinkless.tdlib.TdApi
import org.ocsigram.lite.BuildConfig
import org.ocsigram.lite.common.AppError
import org.ocsigram.lite.common.AppLogger
import org.ocsigram.lite.common.Outcome
import java.util.Locale
import kotlin.coroutines.resume

class TdClient(context: Context) {
    private val applicationContext = context.applicationContext
    private val lifecycleScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val mutableAuthState = MutableStateFlow<AuthState>(AuthState.WaitParameters)
    private val mutableConnectionState =
        MutableStateFlow<ConnectionState>(ConnectionState.WaitingForNetwork)
    private val mutableUpdates =
        MutableSharedFlow<TdApi.Update>(replay = 512, extraBufferCapacity = 2048)

    val authState: StateFlow<AuthState> = mutableAuthState.asStateFlow()
    val connectionState: StateFlow<ConnectionState> =
        mutableConnectionState.asStateFlow()
    val updates: SharedFlow<TdApi.Update> = mutableUpdates.asSharedFlow()

    private data class TdSession(
        val scope: CoroutineScope,
        val updateChannel: Channel<TdApi.Update>,
        val clientDeferred: CompletableDeferred<Client>,
        @Volatile var client: Client?,
        @Volatile var parametersSent: Boolean,
    )

    @Volatile
    private var session: TdSession? = null
    @Volatile
    private var explicitClose = false
    private val closedAt = mutableListOf<Long>()

    private val apiId: Int = BuildConfig.TDLIB_API_ID
    private val apiHash: String = BuildConfig.TDLIB_API_HASH

    init {
        lifecycleScope.launch {
            try {
                System.loadLibrary("tdjni")
            } catch (throwable: Throwable) {
                val error = AppError.Unknown(cause = throwable)
                AppLogger.e("TdClient", "TDLib native library loading failed", throwable)
                mutableAuthState.value = AuthState.Failed(error)
                return@launch
            }

            try {
                Client.execute(
                    TdApi.SetLogVerbosityLevel(
                        if (BuildConfig.DEBUG) 3 else 1,
                    ),
                )
            } catch (throwable: Throwable) {
                AppLogger.e("TdClient", "Failed to set TDLib log verbosity", throwable)
            }

            if (apiId == 0) {
                val error = AppError.Unknown(message = "api_id TDLib не задан")
                AppLogger.e("TdClient", "TDLib api_id is zero")
                mutableAuthState.value = AuthState.Failed(error)
                return@launch
            }

            startSession()
        }
    }

    suspend fun <R : TdApi.Object> send(
        function: TdApi.Function<R>,
    ): Outcome<R> = suspendCancellableCoroutine { continuation ->
        val activeSession = session
        if (activeSession == null) {
            continuation.resume(
                Outcome.Failure(AppError.Unknown(message = "TDLib клиент закрыт")),
            )
            return@suspendCancellableCoroutine
        }

        continuation.invokeOnCancellation {
            if (continuation.isActive) {
                continuation.resume(
                    Outcome.Failure(AppError.Unknown(message = "TDLib запрос отменён")),
                )
            }
        }

        activeSession.scope.launch {
            val activeClient = try {
                activeSession.clientDeferred.await()
            } catch (throwable: Throwable) {
                if (throwable is CancellationException) throw throwable
                if (continuation.isActive) {
                    continuation.resume(
                        Outcome.Failure(AppError.Unknown(cause = throwable)),
                    )
                }
                return@launch
            }

            try {
                activeClient.send(
                    function,
                    { result ->
                        if (!continuation.isActive) return@send
                        val outcome = if (result is TdApi.Error) {
                            Outcome.Failure(
                                ErrorMapper.fromTdError(result.code, result.message),
                            )
                        } else {
                            try {
                                @Suppress("UNCHECKED_CAST")
                                Outcome.Success(result as R)
                            } catch (throwable: Throwable) {
                                Outcome.Failure(AppError.Unknown(cause = throwable))
                            }
                        }
                        continuation.resume(outcome)
                    },
                    { throwable ->
                        if (!continuation.isActive) return@send
                        continuation.resume(
                            Outcome.Failure(AppError.Unknown(cause = throwable)),
                        )
                    },
                )
            } catch (throwable: Throwable) {
                if (!continuation.isActive) return@launch
                continuation.resume(
                    Outcome.Failure(AppError.Unknown(cause = throwable)),
                )
            }
        }
    }

    fun close() {
        explicitClose = true
        val activeSession = session ?: return
        activeSession.client?.send(TdApi.Close(), null, null)
        endSession(activeSession)
    }

    private fun startSession() {
        val sessionScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val updateChannel = Channel<TdApi.Update>(capacity = Channel.UNLIMITED)
        val clientDeferred = CompletableDeferred<Client>()
        val newSession = TdSession(
            scope = sessionScope,
            updateChannel = updateChannel,
            clientDeferred = clientDeferred,
            client = null,
            parametersSent = false,
        )
        session = newSession

        sessionScope.launch {
            try {
                val createdClient = Client.create(
                    { update ->
                        if (update is TdApi.Update) updateChannel.trySend(update)
                    },
                    { throwable ->
                        AppLogger.e("TdClient", "TDLib update handler exception", throwable)
                    },
                    { throwable ->
                        AppLogger.e("TdClient", "TDLib request handler exception", throwable)
                    },
                )
                newSession.client = createdClient
                clientDeferred.complete(createdClient)
            } catch (throwable: Throwable) {
                val error = AppError.Unknown(cause = throwable)
                AppLogger.e("TdClient", "Failed to create TDLib client", throwable)
                mutableAuthState.value = AuthState.Failed(error)
                clientDeferred.completeExceptionally(throwable)
            }
        }

        sessionScope.launch {
            for (update in updateChannel) {
                handleUpdate(update, newSession)
                mutableUpdates.tryEmit(update)
            }
        }
    }

    private fun endSession(activeSession: TdSession) {
        if (session !== activeSession) return
        session = null
        if (!activeSession.clientDeferred.isCompleted) {
            activeSession.clientDeferred.completeExceptionally(
                IllegalStateException("TDLib client session closed"),
            )
        }
        activeSession.updateChannel.close()
        activeSession.scope.cancel()
    }

    private fun handleUpdate(update: TdApi.Update, activeSession: TdSession) {
        if (update is TdApi.UpdateAuthorizationState) {
            val authorizationState = update.authorizationState
            val state = mapAuthState(authorizationState)
            if (state == null) {
                AppLogger.d("TdClient", "Authorization state update is unknown")
            } else {
                mutableAuthState.value = state
                AppLogger.d("TdClient", "Authorization state changed: ${stateName(state)}")
            }

            if (authorizationState is TdApi.AuthorizationStateWaitTdlibParameters) {
                sendTdlibParameters(activeSession)
            }
            if (authorizationState is TdApi.AuthorizationStateClosed) {
                handleClosed(activeSession)
            }
            return
        }

        if (update is TdApi.UpdateConnectionState) {
            val state = mapConnectionState(update.state)
            if (state == null) {
                AppLogger.d("TdClient", "Connection state update is unknown")
            } else {
                mutableConnectionState.value = state
            }
        }
    }

    private fun handleClosed(activeSession: TdSession) {
        endSession(activeSession)
        if (explicitClose) return

        mutableAuthState.value = AuthState.LoggingOut
        val now = System.currentTimeMillis()
        closedAt.removeAll { it < now - 30_000 }
        closedAt.add(now)
        if (closedAt.size >= 3) {
            mutableAuthState.value = AuthState.Failed(
                AppError.Unknown(message = "TDLib неоднократно закрывался без возможности перезапуска"),
            )
            return
        }

        mutableAuthState.value = AuthState.WaitParameters
        startSession()
    }

    private fun sendTdlibParameters(activeSession: TdSession) {
        activeSession.scope.launch {
            if (activeSession.parametersSent) return@launch
            val activeClient = try {
                activeSession.clientDeferred.await()
            } catch (throwable: Throwable) {
                AppLogger.e("TdClient", "TDLib client creation failed before parameters", throwable)
                return@launch
            }

            val filesDirectory = applicationContext.filesDir.resolve("tdlib-files").apply {
                mkdirs()
            }.absolutePath
            val databaseDirectory = applicationContext.filesDir.resolve("tdlib").apply {
                mkdirs()
            }.absolutePath
            val parameters = TdApi.SetTdlibParameters(
                false,
                databaseDirectory,
                filesDirectory,
                ByteArray(0),
                true,
                true,
                true,
                false,
                apiId,
                apiHash,
                Locale.getDefault().toLanguageTag(),
                Build.MODEL,
                Build.VERSION.RELEASE,
                BuildConfig.VERSION_NAME,
            )

            synchronized(activeSession) {
                if (activeSession.parametersSent) return@synchronized
                try {
                    activeClient.send(
                        parameters,
                        { result ->
                            if (result is TdApi.Error) {
                                val error = ErrorMapper.fromTdError(result.code, result.message)
                                AppLogger.e("TdClient", "Failed to set TDLib parameters")
                                mutableAuthState.value = AuthState.Failed(error)
                            }
                        },
                        { throwable ->
                            val error = AppError.Unknown(cause = throwable)
                            AppLogger.e("TdClient", "TDLib parameters request failed", throwable)
                            mutableAuthState.value = AuthState.Failed(error)
                        },
                    )
                    activeSession.parametersSent = true
                } catch (throwable: Throwable) {
                    val error = AppError.Unknown(cause = throwable)
                    AppLogger.e("TdClient", "TDLib parameters send failed", throwable)
                    mutableAuthState.value = AuthState.Failed(error)
                }
            }
        }
    }

    private fun mapAuthState(state: TdApi.AuthorizationState): AuthState? = when (state) {
        is TdApi.AuthorizationStateWaitTdlibParameters -> AuthState.WaitParameters
        is TdApi.AuthorizationStateWaitPhoneNumber -> AuthState.WaitPhone
        is TdApi.AuthorizationStateWaitCode -> mapWaitCode(state)
        is TdApi.AuthorizationStateWaitPassword -> {
            val hint = state.passwordHint.trim().ifEmpty { null }
            AuthState.WaitPassword(hint)
        }
        is TdApi.AuthorizationStateWaitRegistration -> {
            val terms = state.termsOfService
            if (terms == null) {
                AuthState.WaitRegistration("", 0)
            } else {
                AuthState.WaitRegistration(
                    terms.text.text,
                    terms.minUserAge,
                )
            }
        }
        is TdApi.AuthorizationStateWaitEmailAddress -> AuthState.WaitEmailAddress
        is TdApi.AuthorizationStateWaitEmailCode -> AuthState.WaitEmailCode(
            state.codeInfo.emailAddressPattern,
            state.codeInfo.length,
        )
        is TdApi.AuthorizationStateWaitOtherDeviceConfirmation ->
            AuthState.Unsupported(UnsupportedReason.OTHER_DEVICE_CONFIRMATION)
        is TdApi.AuthorizationStateWaitPremiumPurchase ->
            AuthState.Unsupported(UnsupportedReason.PREMIUM_PURCHASE)
        is TdApi.AuthorizationStateReady -> AuthState.Ready
        is TdApi.AuthorizationStateLoggingOut -> AuthState.LoggingOut
        is TdApi.AuthorizationStateClosed -> AuthState.Closed
        else -> AuthState.Unsupported(UnsupportedReason.OTHER)
    }

    private fun mapWaitCode(state: TdApi.AuthorizationStateWaitCode): AuthState.WaitCode {
        val codeInfo = state.codeInfo
        val type = codeInfo.type
        val delivery = when (type) {
            is TdApi.AuthenticationCodeTypeTelegramMessage -> CodeDelivery.TELEGRAM_APP
            is TdApi.AuthenticationCodeTypeSms,
            is TdApi.AuthenticationCodeTypeSmsWord,
            is TdApi.AuthenticationCodeTypeSmsPhrase -> CodeDelivery.SMS
            is TdApi.AuthenticationCodeTypeCall,
            is TdApi.AuthenticationCodeTypeFlashCall,
            is TdApi.AuthenticationCodeTypeMissedCall -> CodeDelivery.CALL
            else -> CodeDelivery.OTHER
        }
        val length = when (type) {
            is TdApi.AuthenticationCodeTypeTelegramMessage -> type.length
            is TdApi.AuthenticationCodeTypeSms -> type.length
            is TdApi.AuthenticationCodeTypeCall -> type.length
            is TdApi.AuthenticationCodeTypeMissedCall -> type.length
            else -> null
        }.takeIf { it != null && it > 0 }
        val phoneNumber = codeInfo.phoneNumber
        return AuthState.WaitCode(
            phoneNumber,
            delivery,
            length,
            codeInfo.nextType != null,
            codeInfo.timeout,
        )
    }

    private fun mapConnectionState(
        state: TdApi.ConnectionState,
    ): ConnectionState? = when (state) {
        is TdApi.ConnectionStateWaitingForNetwork -> ConnectionState.WaitingForNetwork
        is TdApi.ConnectionStateConnecting -> ConnectionState.Connecting
        is TdApi.ConnectionStateConnectingToProxy -> ConnectionState.ConnectingToProxy
        is TdApi.ConnectionStateUpdating -> ConnectionState.Updating
        is TdApi.ConnectionStateReady -> ConnectionState.Ready
        else -> null
    }

    private fun stateName(state: AuthState): String = when (state) {
        AuthState.WaitParameters -> "WaitParameters"
        AuthState.WaitPhone -> "WaitPhone"
        is AuthState.WaitCode -> "WaitCode"
        is AuthState.WaitPassword -> "WaitPassword"
        is AuthState.WaitRegistration -> "WaitRegistration"
        AuthState.WaitEmailAddress -> "WaitEmailAddress"
        is AuthState.WaitEmailCode -> "WaitEmailCode"
        is AuthState.Unsupported -> "Unsupported"
        AuthState.Ready -> "Ready"
        AuthState.LoggingOut -> "LoggingOut"
        AuthState.Closed -> "Closed"
        is AuthState.Failed -> "Failed"
    }
}
