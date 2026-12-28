package dev.martinvergara.tareas

import android.content.Intent
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import dev.martinvergara.tareas.reminders.Notifications
import dev.martinvergara.tareas.settings.AppSettings
import dev.martinvergara.tareas.settings.LocalAppSettings
import dev.martinvergara.tareas.settings.SettingsRepository
import dev.martinvergara.tareas.ui.DoableApp
import dev.martinvergara.tareas.ui.theme.DoableTheme
import dev.martinvergara.tareas.ui.theme.isDark
import dev.martinvergara.tareas.vault.Vault
import kotlinx.coroutines.launch

// AppCompatActivity: lets the in-app language picker work on every Android version
class MainActivity : AppCompatActivity() {
    private var openQuickAdd by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        val repository = SettingsRepository(applicationContext)
        handle(intent)
        // Changing the language recreates the activity: the channel names follow it
        Notifications.createChannels(this)

        setContent {
            val loaded: AppSettings? by repository.settings.collectAsStateWithLifecycle(initialValue = null)
            val vault by Vault.state.collectAsStateWithLifecycle()
            // Keep the splash until settings and the cached index load, so nothing flashes
            splash.setKeepOnScreenCondition { loaded == null || !vault.loaded }
            val settings = loaded ?: return@setContent
            val dark = settings.isDark()

            DisposableEffect(dark) {
                val style = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT) { dark }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose {}
            }

            CompositionLocalProvider(LocalAppSettings provides settings) {
                DoableTheme(settings) {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        DoableApp(openQuickAdd = openQuickAdd, onQuickAddConsumed = { openQuickAdd = false })
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(intent: Intent?) {
        if (intent?.action == ACTION_QUICK_ADD) openQuickAdd = true
    }

    override fun onResume() {
        super.onResume()
        // Changes may have arrived from Obsidian while the app was in the background
        lifecycleScope.launch { Vault.scan() }
    }

    companion object {
        const val ACTION_QUICK_ADD = "dev.martinvergara.tareas.QUICK_ADD"
    }
}
