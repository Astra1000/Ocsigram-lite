package org.ocsigram.lite

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import org.ocsigram.lite.ui.design.foundation.OcsiGramTheme
import org.ocsigram.lite.ui.OcsiRoot
import org.ocsigram.lite.settings.ThemeMode
import android.os.SystemClock

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        val container = (application as OcsiApp).container
        val themeLoaded = AtomicBoolean(false)
        val startElapsed = SystemClock.elapsedRealtime()
        lifecycleScope.launch {
            container.appSettings.themeMode.first()
            themeLoaded.set(true)
        }
        splash.setKeepOnScreenCondition {
            !themeLoaded.get() &&
                SystemClock.elapsedRealtime() - startElapsed < 1_000L
        }
        enableEdgeToEdge()
        setContent {
            val themeMode by container.appSettings.themeMode.collectAsStateWithLifecycle(
                initialValue = ThemeMode.SYSTEM,
            )
            val darkTheme = when (themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            OcsiGramTheme(darkTheme = darkTheme) {
                OcsiRoot(container)
            }
        }
    }
}
