package org.ocsigram.lite

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.ocsigram.lite.analytics.Analytics
import org.ocsigram.lite.data.auth.AuthRepository
import org.ocsigram.lite.settings.AppSettings
import org.ocsigram.lite.tdlib.TdClient
import org.ocsigram.lite.data.chats.ChatRepository

class AppContainer(context: Context) {
    private val applicationContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val appSettings = AppSettings(applicationContext)
    val analytics = Analytics(applicationContext)
    val tdClient = TdClient(applicationContext)
    val authRepository = AuthRepository(tdClient)
    val chatRepository = ChatRepository(tdClient, applicationContext)

    init {
        scope.launch {
            appSettings.analyticsEnabled.collect { enabled ->
                analytics.setEnabled(enabled)
            }
        }
    }
}
