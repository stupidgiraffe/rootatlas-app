package com.vythera.modex

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vythera.modex.ui.ModexAppUi
import com.vythera.modex.ui.state.ModexViewModel
import com.vythera.modex.ui.theme.ModexTheme

class MainActivity : ComponentActivity() {

    private val viewModel: ModexViewModel by viewModels()

    /**
     * Held as Activity state rather than read from `intent` inside composition,
     * so a notification tapped while the app is already open (which arrives
     * through [onNewIntent], not a fresh `intent`) still navigates.
     */
    private var deepLink by mutableStateOf<String?>(null)

    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { /* advisory */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        deepLink = intent?.data?.toString()

        // Hold the splash until settings have been read, so the app never paints
        // a light frame before flipping to the user's dark theme.
        var settingsReady = false
        splash.setKeepOnScreenCondition { !settingsReady }

        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            settingsReady = settings.loaded

            ModexTheme(
                skin = settings.skin,
                mode = settings.theme,
                dynamicColor = settings.dynamicColor,
                reduceMotion = settings.reduceMotion,
            ) {
                ModexAppUi(
                    viewModel = viewModel,
                    deepLink = deepLink,
                    onDeepLinkHandled = { deepLink = null },
                )
            }
        }

        maybeRequestNotifications()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        deepLink = intent.data?.toString()
    }

    /**
     * Asked for once, up front, because the whole point of the update checker is
     * a notification the user is not in the app to see. Denial is not fatal —
     * the Updates screen still works, it just never announces itself.
     */
    private fun maybeRequestNotifications() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
}
