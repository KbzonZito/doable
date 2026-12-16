package dev.martinvergara.tareas

import android.app.Application
import dev.martinvergara.tareas.reminders.Notifications
import dev.martinvergara.tareas.reminders.ScanWorker
import dev.martinvergara.tareas.vault.Vault

class DoableApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        Notifications.createChannels(this)
        Vault.init(this)
        ScanWorker.schedule(this)
    }
}
