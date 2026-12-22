package org.ocsigram.lite

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import org.ocsigram.lite.ui.design.foundation.OcsiGramTheme
import org.ocsigram.lite.ui.OcsiRoot

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        splash.setKeepOnScreenCondition { false }
        enableEdgeToEdge()
        setContent {
            OcsiGramTheme {
                OcsiRoot((application as OcsiApp).container)
            }
        }
    }
}
