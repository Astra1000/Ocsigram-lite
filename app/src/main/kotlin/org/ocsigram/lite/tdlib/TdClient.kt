package org.ocsigram.lite.tdlib

import android.content.Context
import android.os.Build
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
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
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val updateChannel = Channel<TdApi.Update>(capacity = Channel.UNLIMITED)
    private val mutableUpdates =
        MutableSharedFlow<TdApi.Update>(extraBufferCapacity = 256)
    private val mutableAuthState = MutableStateFlow<AuthState>(AuthState.WaitParameters)
    private val mutableConnectionState =
        MutableStateFlow<ConnectionState>(ConnectionState.WaitingForNetwork)

    @Volatile
    private var client: Client? = null
    private val clientDeferred = CompletableDeferred<Client>()

    @Volatile
    private var parametersSent = false

    val authState: StateFlow<AuthState> = mutableAuthState.asStateFlow()
    val connectionState: StateFlow<ConnectionState> =
        mutableConnectionState.asStateFlow()
    val updates: SharedFlow<TdApi.Update> = mutableUpdates.asSharedFlow()
    val apiId: Int = BuildConfig.TDLIB_API_ID
    val apiHash: String = BuildConfig.TDLIB_API_HASH

    init {
        scope.launch {
            try {
                System.loadLibrary("tdjni")
            } catch (throwable: Throwable) {
                val error = AppError.Unknown(cause = throwable)
                AppLogger.e("TdClient", "TDLib native library loading failed", throwable)
                mutableAuthState.value = AuthState.Failed(error)
                clientDeferred.completeExceptionally(throwable)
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
                val error = AppError.Unknown(
                    message = "api_id TDLib не задан",
                )
                AppLogger.e("TdClient", "TDLib api_id is zero")
                mutableAuthState.value = AuthState.Failed(error)
                clientDeferred.completeExceptionally(
                    IllegalStateException("api_id TDLib не задан"),
                )
                return@launch
            }

            try {
                val createdClient = Client.create(
                    { update ->
                        if (update is TdApi.Update) {
                            updateChannel.trySend(update)
                        }
                    },
                    { throwable ->
                        AppLogger.e(
                            "TdClient",
                            "TDLib update handler exception",
                            throwable,
                        )
                    },
                    { throwable ->
                        AppLogger.e(
                            "TdClient",
                            "TDLib request handler exception",
                            throwable,
                        )
                    },
                )
                client = createdClient
                clientDeferred.complete(createdClient)
            } catch (throwable: Throwable) {
                val error = AppError.Unknown(cause = throwable)
                AppLogger.e("TdClient", "Failed to create TDLib client", throwable)
                mutableAuthState.value = AuthState.Failed(error)
                clientDeferred.completeExceptionally(throwable)
            }
        }

        scope.launch {
            for (update in updateChannel) {
                handleUpdate(update)
                mutableUpdates.tryEmit(update)
            }
        }
    }

    suspend fun <R : TdApi.Object> send(
        function: TdApi.Function<R>,
    ): Outcome<R> = suspendCancellableCoroutine { continuation ->
        if (scope.coroutineContext[Job]?.isActive != true) {
            if (continuation.isActive) {
                continuation.resume(
                    Outcome.Failure(
                        AppError.Unknown(message = "TDLib клиент закрыт"),
                    ),
                )
            }
            return@suspendCancellableCoroutine
        }

        scope.launch {
            val activeClient = try {
                clientDeferred.await()
            } catch (throwable: Throwable) {
                if (continuation.isActive) {
                    continuation.resume(
                        Outcome.Failure(AppError.Unknown(cause = throwable)),
                    )
                }
                return@launch
            }

            if (scope.coroutineContext[Job]?.isActive != true) {
                if (continuation.isActive) {
                    continuation.resume(
                        Outcome.Failure(
                            AppError.Unknown(message = "TDLib клиент закрыт"),
                        ),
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
                        if (continuation.isActive) {
                            continuation.resume(
                                Outcome.Failure(AppError.Unknown(cause = throwable)),
                            )
                        }
                    },
                )
            } catch (throwable: Throwable) {
                if (continuation.isActive) {
                    continuation.resume(
                        Outcome.Failure(AppError.Unknown(cause = throwable)),
                    )
                }
            }
        }
    }

    fun close() {
        val activeClient = client
        if (activeClient == null) {
            updateChannel.close()
            scope.cancel()
            return
        }
        activeClient.send(TdApi.Close(), null, null)
    }

    private fun handleUpdate(update: TdApi.Update) {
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
                sendTdlibParameters()
            }
            if (authorizationState is TdApi.AuthorizationStateClosed) {
                updateChannel.close()
                scope.cancel()
            }
            return
        }

        if (update is TdApi.UpdateConnectionState) {
            val state = mapConnectionState(update.state)
            if (state == null) {
                AppLogger.d("TdClient", "Connection state update is unknown")
            } else {
                mutableConnectionState.value = state
                AppLogger.d("TdClient", "Connection state changed: ${connectionStateName(state)}")
            }
        }
    }

    private fun sendTdlibParameters() {
        scope.launch {
            if (parametersSent) return@launch

            val activeClient = try {
                clientDeferred.await()
            } catch (throwable: Throwable) {
                AppLogger.e(
                    "TdClient",
                    "TDLib client creation failed before parameters",
                    throwable,
                )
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

            synchronized(this@TdClient) {
                if (parametersSent) return@synchronized
                try {
                    activeClient.send(
                        parameters,
                        { result ->
                            if (result is TdApi.Error) {
                                val error = ErrorMapper.fromTdError(result.code, result.message)
                                AppLogger.e(
                                    "TdClient",
                                    "Failed to set TDLib parameters",
                                )
                                mutableAuthState.value = AuthState.Failed(error)
                            }
                        },
                        { throwable ->
                            val error = AppError.Unknown(cause = throwable)
                            AppLogger.e(
                                "TdClient",
                                "TDLib parameters request failed",
                                throwable,
                            )
                            mutableAuthState.value = AuthState.Failed(error)
                        },
                    )
                    parametersSent = true
                } catch (throwable: Throwable) {
                    val error = AppError.Unknown(cause = throwable)
                    AppLogger.e(
                        "TdClient",
                        "TDLib parameters send failed",
                        throwable,
                    )
                    mutableAuthState.value = AuthState.Failed(error)
                }
            }
        }
    }

    private fun mapAuthState(state: TdApi.AuthorizationState): AuthState? = when (state) {
        is TdApi.AuthorizationStateWaitTdlibParameters -> AuthState.WaitParameters
        is TdApi.AuthorizationStateWaitPhoneNumber -> AuthState.WaitPhone
        is TdApi.AuthorizationStateWaitCode -> AuthState.WaitCode
        is TdApi.AuthorizationStateWaitPassword -> AuthState.WaitPassword
        is TdApi.AuthorizationStateWaitRegistration -> AuthState.WaitRegistration
        is TdApi.AuthorizationStateReady -> AuthState.Ready
        is TdApi.AuthorizationStateLoggingOut -> AuthState.LoggingOut
        is TdApi.AuthorizationStateClosed -> AuthState.Closed
        else -> null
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
        AuthState.WaitCode -> "WaitCode"
        AuthState.WaitPassword -> "WaitPassword"
        AuthState.WaitRegistration -> "WaitRegistration"
        AuthState.Ready -> "Ready"
        AuthState.LoggingOut -> "LoggingOut"
        AuthState.Closed -> "Closed"
        is AuthState.Failed -> "Failed"
    }

    private fun connectionStateName(state: ConnectionState): String = when (state) {
        ConnectionState.WaitingForNetwork -> "WaitingForNetwork"
        ConnectionState.Connecting -> "Connecting"
        ConnectionState.ConnectingToProxy -> "ConnectingToProxy"
        ConnectionState.Updating -> "Updating"
        ConnectionState.Ready -> "Ready"
    }
}
