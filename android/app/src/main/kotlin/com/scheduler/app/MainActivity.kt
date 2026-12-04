package com.scheduler.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scheduler.app.notify.NotifyIntents
import com.scheduler.app.ui.AppRoot
import com.scheduler.app.ui.theme.SchedulerTheme
import com.scheduler.app.ui.theme.paletteFor
import com.scheduler.domain.model.Settings

class MainActivity : ComponentActivity() {

    /** Incremented each time a notification asks to open the Tonight flow. */
    private var openTonightSignal by mutableIntStateOf(0)

    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { /* nothing to do if denied */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handle(intent)
        addOnNewIntentListener { handle(it) }
        askForNotificationPermission()

        val container = (application as SchedulerApp).container
        setContent {
            val settings by container.settings.settings.collectAsStateWithLifecycle(initialValue = Settings())
            val palette = paletteFor(settings.themeId)

            // Dark icons on a light theme, light icons on a dark one.
            DisposableEffect(palette.isLight) {
                val style = if (palette.isLight) {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                } else {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose { }
            }

            SchedulerTheme(palette) { AppRoot(openTonightSignal) }
        }
    }

    private fun handle(intent: Intent?) {
        if (intent?.getBooleanExtra(NotifyIntents.EXTRA_OPEN_TONIGHT, false) == true) {
            openTonightSignal += 1
            intent.removeExtra(NotifyIntents.EXTRA_OPEN_TONIGHT)
        }
    }

    private fun askForNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
