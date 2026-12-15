package dev.martinvergara.tareas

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
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import dev.martinvergara.tareas.settings.AppSettings
import dev.martinvergara.tareas.settings.LocalAppSettings
import dev.martinvergara.tareas.settings.SettingsRepository
import dev.martinvergara.tareas.ui.DoableApp
import dev.martinvergara.tareas.ui.theme.DoableTheme
import dev.martinvergara.tareas.ui.theme.isDark
import kotlinx.coroutines.launch

// AppCompatActivity: lets the in-app language picker work on every Android version
class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        val repository = SettingsRepository(applicationContext)

        setContent {
            val loaded: AppSettings? by repository.settings.collectAsStateWithLifecycle(initialValue = null)
            // Keep the splash until settings load, so the theme never flashes
            splash.setKeepOnScreenCondition { loaded == null }
            val settings = loaded ?: return@setContent
            val dark = settings.isDark()

            DisposableEffect(dark) {
                val style = SystemBarStyle.auto(
                    android.graphics.Color.TRANSPARENT,
                    android.graphics.Color.TRANSPARENT,
                ) { dark }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose {}
            }

            CompositionLocalProvider(LocalAppSettings provides settings) {
                DoableTheme(settings) {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        DoableApp(
                            onUpdateSettings = { transform ->
                                lifecycleScope.launch { repository.update(transform) }
                            },
                        )
                    }
                }
            }
        }
    }
}
