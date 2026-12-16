package org.ocsigram.lite.tdlib

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.ocsigram.lite.common.AppError
import org.ocsigram.lite.common.Outcome
import java.util.Properties
import kotlin.coroutines.resume

class TdClient(context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val updates = Channel<Any>(capacity = Channel.UNLIMITED)
    private val mutableAuthState = MutableStateFlow<AuthState>(AuthState.WaitParameters)
    private val mutableConnectionState =
        MutableStateFlow<ConnectionState>(ConnectionState.WaitingForNetwork)
    private var client: Any? = null

    val authState: StateFlow<AuthState> = mutableAuthState.asStateFlow()
    val connectionState: StateFlow<ConnectionState> =
        mutableConnectionState.asStateFlow()
    val apiId: Int
    val apiHash: String

    init {
        val properties = Properties()
        runCatching {
            context.assets.open("tdlib.properties").use(properties::load)
        }
        apiId = properties.getProperty("api_id", "0").toIntOrNull() ?: 0
        apiHash = properties.getProperty("api_hash", "").trim()

        scope.launch {
            runCatching { System.loadLibrary("tdjni") }
            createClient()
            for (update in updates) {
                handleUpdate(update)
            }
        }
    }

    suspend fun send(function: Any): Outcome<Any> =
        suspendCancellableCoroutine { continuation ->
            val activeClient = client
            if (activeClient == null) {
                continuation.resume(Outcome.Failure(AppError.Unknown()))
                return@suspendCancellableCoroutine
            }

            try {
                val clientClass = activeClient.javaClass
                val send = clientClass.methods.firstOrNull {
                    it.name == "send" &&
                        it.parameterTypes.size == 3 &&
                        it.parameterTypes[0].simpleName == "Function"
                } ?: clientClass.methods.firstOrNull {
                    it.name == "send" && it.parameterTypes.size == 3
                }

                if (send == null) {
                    continuation.resume(Outcome.Failure(AppError.Unknown()))
                    return@suspendCancellableCoroutine
                }

                val resultHandler = java.lang.reflect.Proxy.newProxyInstance(
                    activeClient.javaClass.classLoader,
                    arrayOf(send.parameterTypes[1]),
                ) { _, method, args ->
                    if (method.name == "onResult" && continuation.isActive) {
                        continuation.resume(Outcome.Success(args?.firstOrNull() ?: Unit))
                    }
                    Unit
                }
                val exceptionHandler = java.lang.reflect.Proxy.newProxyInstance(
                    activeClient.javaClass.classLoader,
                    arrayOf(send.parameterTypes[2]),
                ) { _, method, args ->
                    val error = args?.firstOrNull()
                    val code = readInt(error, "code")
                    val message = readString(error, "message")
                    if (method.name == "onException" && continuation.isActive) {
                        continuation.resume(
                            Outcome.Failure(ErrorMapper.fromTdError(code, message)),
                        )
                    }
                    Unit
                }
                send.invoke(activeClient, function, resultHandler, exceptionHandler)
            } catch (cause: Throwable) {
                if (continuation.isActive) {
                    continuation.resume(Outcome.Failure(AppError.Unknown(cause)))
                }
            }
        }

    fun close() {
        updates.close()
        scope.cancel()
    }

    private fun createClient() {
        runCatching {
            val clientClass = Class.forName("org.drinkless.tdlib.Client")
            val create = clientClass.methods.firstOrNull {
                it.name == "create" &&
                    it.parameterTypes.size == 3 &&
                    it.parameterTypes[0].isInterface
            } ?: return

            val updateHandler = java.lang.reflect.Proxy.newProxyInstance(
                clientClass.classLoader,
                arrayOf(create.parameterTypes[0]),
            ) { _, method, args ->
                if (method.name == "onResult") {
                    args?.firstOrNull()?.let(updates::trySend)
                }
                Unit
            }
            val exceptionHandler = java.lang.reflect.Proxy.newProxyInstance(
                clientClass.classLoader,
                arrayOf(create.parameterTypes[1]),
            ) { _, _, _ -> Unit }
            val closeHandler = java.lang.reflect.Proxy.newProxyInstance(
                clientClass.classLoader,
                arrayOf(create.parameterTypes[2]),
            ) { _, _, _ -> Unit }
            client = create.invoke(null, updateHandler, exceptionHandler, closeHandler)
        }
    }

    private fun handleUpdate(update: Any) {
        val name = update.javaClass.simpleName
        val authorizationState = readObject(update, "authorizationState")
        if (authorizationState != null) {
            mutableAuthState.value = mapAuthState(authorizationState.javaClass.simpleName)
            return
        }

        if (name == "UpdateConnectionState") {
            val state = readObject(update, "state")
            if (state != null) {
                mutableConnectionState.value = mapConnectionState(state.javaClass.simpleName)
            }
        }
    }

    private fun mapAuthState(name: String): AuthState = when (name) {
        "AuthorizationStateWaitTdlibParameters" -> AuthState.WaitParameters
        "AuthorizationStateWaitPhoneNumber" -> AuthState.WaitPhone
        "AuthorizationStateWaitCode" -> AuthState.WaitCode
        "AuthorizationStateWaitPassword" -> AuthState.WaitPassword
        "AuthorizationStateWaitRegistration" -> AuthState.WaitRegistration
        "AuthorizationStateReady" -> AuthState.Ready
        "AuthorizationStateLoggingOut" -> AuthState.LoggingOut
        "AuthorizationStateClosed" -> AuthState.Closed
        else -> mutableAuthState.value
    }

    private fun mapConnectionState(name: String): ConnectionState = when (name) {
        "ConnectionStateWaitingForNetwork" -> ConnectionState.WaitingForNetwork
        "ConnectionStateConnecting" -> ConnectionState.Connecting
        "ConnectionStateConnectingToProxy" -> ConnectionState.ConnectingToProxy
        "ConnectionStateUpdating" -> ConnectionState.Updating
        "ConnectionStateReady" -> ConnectionState.Ready
        else -> mutableConnectionState.value
    }

    private fun readObject(source: Any?, name: String): Any? {
        if (source == null) return null
        val field = source.javaClass.declaredFields.firstOrNull { it.name == name }
            ?: return null
        return runCatching {
            field.isAccessible = true
            field.get(source)
        }.getOrNull()
    }

    private fun readInt(source: Any?, name: String): Int =
        (readObject(source, name) as? Number)?.toInt() ?: 0

    private fun readString(source: Any?, name: String): String? =
        readObject(source, name) as? String
}
