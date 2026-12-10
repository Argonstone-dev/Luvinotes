package com.rustvideoplayer

import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.WindowInsets
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.WindowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.setSystemBarsBehavior
import androidx.lifecycle.lifecycleScope
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.rustvideoplayer.ui.home.HomeScreen
import com.rustvideoplayer.ui.player.PlayerScreen
import com.rustvideoplayer.ui.settings.SettingsScreen
import com.rustvideoplayer.ui.theme.Theme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()
    private lateinit var insetsController: WindowInsetsControllerCompat

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.setStatusBarColor(android.graphics.Color.TRANSPARENT)
        window.setNavigationBarColor(android.graphics.Color.TRANSPARENT)
        window.setSystemBarsBehavior(WindowManager.LayoutParams.SYSTEM_BARS_BEHAVIOR_TRANSPARENT)
        
        insetsController = WindowInsetsControllerCompat(window, window.decorView)
        insetsController.isAppearanceLightStatusBars = MaterialTheme.colorScheme.isLight
        insetsController.isAppearanceLightNavigationBars = MaterialTheme.colorScheme.isLight

        setContent {
            Theme {
                Surface(
                    modifier = androidx.compose.ui.Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.Type.systemBars()),
                    color = MaterialTheme.colorScheme.background
                ) {
                    val navController = rememberNavController()
                    val currentDestination by remember(navController) {
                        mutableStateOf(navController.currentDestination?.route)
                    }
                    
                    // Update system bar colors based on destination
                    androidx.compose.runtime.LaunchedEffect(currentDestination) {
                        val isPlayer = currentDestination?.startsWith("player") == true
                        insetsController.isAppearanceLightStatusBars = !isPlayer && MaterialTheme.colorScheme.isLight
                        insetsController.isAppearanceLightNavigationBars = !isPlayer && MaterialTheme.colorScheme.isLight
                    }

                    NavHost(navController, startDestination = "home") {
                        composable("home") {
                            HomeScreen(onVideoClick = { video ->
                                navController.navigate("player/$video")
                            })
                        }
                        composable(
                            route = "player/{videoUri}",
                            arguments = listOf(androidx.navigation.navArgument("videoUri") { type = androidx.navigation.NavType.StringType })
                        ) { backStackEntry ->
                            val videoUri = backStackEntry.getString()!!
                            PlayerScreen(videoUri = Uri.parse(videoUri))
                        }
                        composable("settings") {
                            SettingsScreen()
                        }
                    }
                }
            }
        }

        handleIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent) {
        val action = intent.action
        val data = intent.data
        if (Intent.ACTION_VIEW == action && data != null) {
            // Navigate to player with the URI
            val navController = findNavController()
            navController.navigate("player/${data.toString()}")
        }
    }

    private fun findNavController(): androidx.navigation.NavController {
        // Simplified - in real app use rememberNavController() from composition
        return androidx.navigation.NavController(this)
    }

    override fun onBackPressed() {
        // Handle PiP mode
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && isInPictureInPictureMode) {
            moveTaskToBack(true)
        } else {
            super.onBackPressed()
        }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: android.content.res.Configuration?) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        viewModel.onPiPModeChanged(isInPictureInPictureMode)
    }
}

class MainViewModel : androidx.lifecycle.ViewModel() {
    fun onPiPModeChanged(isInPiP: Boolean) {
        // Handle PiP state changes
    }
}