package dev.martinvergara.tareas.quickadd

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import dev.martinvergara.tareas.R
import dev.martinvergara.tareas.settings.AppSettings
import dev.martinvergara.tareas.settings.LocalAppSettings
import dev.martinvergara.tareas.settings.SettingsRepository
import dev.martinvergara.tareas.ui.home.QuickAddSheet
import dev.martinvergara.tareas.ui.theme.DoableTheme
import dev.martinvergara.tareas.vault.Vault
import kotlinx.coroutines.launch

/**
 * Quick add over any app: from the Quick Settings tile, the widget, the launcher shortcut and
 * "Share" (shared text becomes the task).
 */
class QuickAddActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Vault.init(this)
        val repository = SettingsRepository(this)
        val shared = if (intent?.action == Intent.ACTION_SEND) {
            listOfNotNull(intent.getStringExtra(Intent.EXTRA_SUBJECT), intent.getStringExtra(Intent.EXTRA_TEXT))
                .joinToString(" ").replace(Regex("""\s+"""), " ").trim()
        } else {
            ""
        }
        setContent {
            val loaded: AppSettings? by repository.settings.collectAsStateWithLifecycle(initialValue = null)
            val settings = loaded ?: return@setContent
            CompositionLocalProvider(LocalAppSettings provides settings) {
                DoableTheme(settings) {
                    QuickAddSheet(
                        initial = shared,
                        onDismiss = { finish() },
                        keepOpen = false,
                        onSave = { result ->
                            if (settings.vaultUri == null) {
                                Toast.makeText(this, R.string.connect_vault_first, Toast.LENGTH_LONG).show()
                                finish()
                            } else {
                                lifecycleScope.launch {
                                    val ok = Vault.create(result.task, result.note)
                                    Toast.makeText(this@QuickAddActivity, if (ok) R.string.task_added else R.string.write_failed, Toast.LENGTH_SHORT).show()
                                    finish()
                                }
                            }
                        },
                    )
                }
            }
        }
    }
}
