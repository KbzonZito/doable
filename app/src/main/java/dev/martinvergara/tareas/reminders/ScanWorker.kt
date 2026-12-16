package dev.martinvergara.tareas.reminders

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dev.martinvergara.tareas.vault.Vault
import java.util.concurrent.TimeUnit

/**
 * Rereads the vault every 15 minutes, so tasks that arrive from Obsidian Sync get their
 * reminders even if Doable is not opened.
 */
class ScanWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        Vault.ensureLoaded(applicationContext)
        Vault.scan()
        return Result.success()
    }

    companion object {
        fun schedule(context: Context) {
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                "vault-scan",
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<ScanWorker>(15, TimeUnit.MINUTES).build(),
            )
        }
    }
}
