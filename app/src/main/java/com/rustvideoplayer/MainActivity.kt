package com.rustvideoplayer

import android.app.PictureInPictureParams
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.rustvideoplayer.ui.home.HomeScreen
import com.rustvideoplayer.ui.player.PlayerScreen
import com.rustvideoplayer.ui.settings.SettingsScreen
import com.rustvideoplayer.ui.theme.AppTheme

internal sealed interface Screen {
    object Home : Screen
    object Settings : Screen
    class Player(val uri: Uri) : Screen
}

class MainActivity : ComponentActivity() {
    private var screen by mutableStateOf<Screen>(Screen.Home)
    private var inPip by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        handleIntent(intent)
        addOnNewIntentListener { handleIntent(it) }
        addOnPictureInPictureModeChangedListener { info ->
            inPip = info.isInPictureInPictureMode
        }

        setContent {
            val settings = (application as RustVideoPlayerApp).settings
            AppTheme(themeMode = settings.themeMode, dynamicColor = settings.dynamicColor) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    when (val current = screen) {
                        is Screen.Home -> HomeScreen(
                            onOpen = { screen = Screen.Player(it) },
                            onSettings = { screen = Screen.Settings }
                        )

                        is Screen.Settings -> {
                            BackHandler { screen = Screen.Home }
                            SettingsScreen(onBack = { screen = Screen.Home })
                        }

                        is Screen.Player -> PlayerScreen(
                            uri = current.uri,
                            inPip = inPip,
                            onBack = { screen = Screen.Home },
                            onEnterPip = { enterPip() }
                        )
                    }
                }
            }
        }
    }

    private fun handleIntent(intent: Intent?) {
        val data = intent?.data
        if (intent?.action == Intent.ACTION_VIEW && data != null) {
            screen = Screen.Player(data)
        }
    }

    private fun enterPip() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                enterPictureInPictureMode(
                    PictureInPictureParams.Builder()
                        .setAspectRatio(Rational(16, 9))
                        .build()
                )
            } catch (e: IllegalStateException) {
                // PiP tidak didukung di perangkat / dimatikan user
            }
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        val settings = (application as RustVideoPlayerApp).settings
        if (screen is Screen.Player && settings.pipEnabled) enterPip()
    }
}
