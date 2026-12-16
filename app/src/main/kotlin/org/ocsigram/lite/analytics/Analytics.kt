package org.ocsigram.lite.analytics

import android.content.Context
import android.os.Bundle
import com.google.firebase.FirebaseApp
import com.google.firebase.analytics.FirebaseAnalytics
import org.ocsigram.lite.common.AppLogger

object AnalyticsEvents {
    /**
     * Разрешено: имя экрана, шаг входа, тип ошибки, числовой код TDLib и версия приложения.
     * Запрещено: номер телефона, коды, пароли, тексты сообщений, названия чатов,
     * имена и юзернеймы, Telegram-идентификаторы, chat id и полный текст ошибок.
     */
    const val SCREEN_VIEW = "screen_view"
    const val LOGIN_STEP = "login_step"
    const val LOGIN_ERROR = "login_error"
    const val ERROR_SHOWN = "error_shown"
    const val CHAT_OPENED = "chat_opened"

    const val SCREEN_NAME = "screen_name"
    const val STEP = "step"
    const val ERROR_TYPE = "error_type"
    const val ERROR_CODE = "error_code"
}

class Analytics(context: Context) {
    private val applicationContext = context.applicationContext
    private val firebaseAnalytics: FirebaseAnalytics? = initialize()

    private fun initialize(): FirebaseAnalytics? {
        return try {
            if (FirebaseApp.getApps(applicationContext).isNotEmpty()) {
                AppLogger.d("Analytics", "Firebase Analytics initialized")
                FirebaseAnalytics.getInstance(applicationContext)
            } else {
                AppLogger.d(
                    "Analytics",
                    "Firebase Analytics disabled: google-services.json unavailable",
                )
                null
            }
        } catch (throwable: Throwable) {
            AppLogger.e("Analytics", "Failed to initialize Firebase Analytics", throwable)
            null
        }
    }

    fun logEvent(name: String, params: Map<String, Any> = emptyMap()) {
        val analytics = firebaseAnalytics ?: return
        try {
            val bundle = Bundle()
            params.forEach { (key, value) ->
                when (value) {
                    is String -> bundle.putString(key, value)
                    is Int -> bundle.putInt(key, value)
                    is Long -> bundle.putLong(key, value)
                    is Double -> bundle.putDouble(key, value)
                    is Boolean -> bundle.putBoolean(key, value)
                }
            }
            analytics.logEvent(name, bundle)
        } catch (throwable: Throwable) {
            AppLogger.e("Analytics", "Failed to log event", throwable)
        }
    }

    fun logScreen(name: String) {
        logEvent(
            AnalyticsEvents.SCREEN_VIEW,
            mapOf(AnalyticsEvents.SCREEN_NAME to name),
        )
    }

    fun setEnabled(enabled: Boolean) {
        val analytics = firebaseAnalytics ?: return
        try {
            analytics.setAnalyticsCollectionEnabled(enabled)
        } catch (throwable: Throwable) {
            AppLogger.e("Analytics", "Failed to update collection setting", throwable)
        }
    }
}
