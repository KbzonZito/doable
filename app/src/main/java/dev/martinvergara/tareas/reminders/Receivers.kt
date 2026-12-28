package dev.martinvergara.tareas.reminders

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import dev.martinvergara.tareas.R
import dev.martinvergara.tareas.core.IndexedTask
import dev.martinvergara.tareas.core.TaskViews
import dev.martinvergara.tareas.settings.SettingsRepository
import dev.martinvergara.tareas.settings.localized
import dev.martinvergara.tareas.vault.Vault
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

private val receiverScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

/** Runs [block] off the main thread while keeping the receiver alive. */
private fun BroadcastReceiver.work(block: suspend () -> Unit) {
    val pending = goAsync()
    receiverScope.launch {
        try {
            block()
        } finally {
            pending.finish()
        }
    }
}

private const val EXTRA_PATH = "path"
private const val EXTRA_RAW = "raw"
private const val EXTRA_LINE = "line"
private const val EXTRA_CODE = "code"

private fun Intent.putTask(task: IndexedTask, code: Int) = apply {
    putExtra(EXTRA_PATH, task.notePath)
    putExtra(EXTRA_RAW, task.raw)
    putExtra(EXTRA_LINE, task.line)
    putExtra(EXTRA_CODE, code)
}

private fun Intent.task(): IndexedTask? {
    val path = getStringExtra(EXTRA_PATH) ?: return null
    val raw = getStringExtra(EXTRA_RAW) ?: return null
    return Vault.find(path, raw, getIntExtra(EXTRA_LINE, -1))
}

/** Shows the reminder notification with ✔ Done and ⏰ Snooze. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = work {
        Vault.ensureLoaded(context)
        val task = intent.task() ?: return@work
        if (!task.task.isOpen) return@work
        val code = intent.getIntExtra(EXTRA_CODE, 0)
        ReminderDelay.record(context, task.task.reminder)
        val snooze = SettingsRepository(context).current().snoozeMinutes
        val texts = context.localized()
        val builder = NotificationCompat.Builder(context, Notifications.REMINDERS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(task.task.title)
            .setContentText(task.noteName)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(Notifications.openApp(context, code))
            .addAction(0, texts.getString(R.string.action_done), ActionReceiver.intent(context, ActionReceiver.DONE, task, code))
            .addAction(0, texts.getString(R.string.action_snooze, snoozeLabel(texts, snooze)), ActionReceiver.intent(context, ActionReceiver.SNOOZE, task, code))
            .addAction(0, texts.getString(R.string.action_tomorrow), ActionReceiver.intent(context, ActionReceiver.TOMORROW, task, code))
        Notifications.post(context, code, builder)
    }

    companion object {
        fun pendingIntent(context: Context, code: Int, task: IndexedTask?): PendingIntent {
            val intent = Intent(context, ReminderReceiver::class.java).setAction("reminder:$code")
            if (task != null) intent.putTask(task, code)
            return PendingIntent.getBroadcast(context, code, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        }
    }
}

fun snoozeLabel(context: Context, minutes: Int): String =
    if (minutes % 60 == 0) context.getString(R.string.hours_short, minutes / 60) else context.getString(R.string.minutes_short, minutes)

/** Buttons of the reminder notification. They write to the note from the background. */
class ActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = work {
        Vault.ensureLoaded(context)
        Notifications.cancel(context, intent.getIntExtra(EXTRA_CODE, 0))
        val task = intent.task() ?: run {
            // The note changed since the reminder was scheduled: read it again and retry once
            Vault.scan()
            intent.task()
        } ?: return@work
        when (intent.action) {
            DONE -> Vault.complete(task)
            SNOOZE -> Vault.snooze(task, SettingsRepository(context).current().snoozeMinutes)
            TOMORROW -> {
                val reminder = task.task.reminder
                val tomorrow = LocalDate.now().plusDays(1)
                Vault.update(task, task.task.copy(reminder = reminder?.let { tomorrow.atTime(it.toLocalTime()) } ?: tomorrow.atTime(9, 0)))
            }
        }
    }

    companion object {
        const val DONE = "dev.martinvergara.tareas.DONE"
        const val SNOOZE = "dev.martinvergara.tareas.SNOOZE"
        const val TOMORROW = "dev.martinvergara.tareas.TOMORROW"

        fun intent(context: Context, action: String, task: IndexedTask, code: Int): PendingIntent =
            PendingIntent.getBroadcast(
                context, (action + code).hashCode(),
                Intent(context, ActionReceiver::class.java).setAction(action).putTask(task, code),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
    }
}

/** Daily "Today: 5 tasks, 1 overdue" notification. */
class SummaryReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = work {
        Vault.ensureLoaded(context)
        Vault.scan()
        val settings = SettingsRepository(context).current()
        val today = TaskViews.today(Vault.state.value.tasks, LocalDate.now())
        val count = today.today.size + today.overdue.size
        if (count > 0) {
            val texts = context.localized()
            val text = buildString {
                append(texts.resources.getQuantityString(R.plurals.summary_tasks, count, count))
                if (today.overdue.isNotEmpty()) {
                    append(" · ").append(texts.resources.getQuantityString(R.plurals.summary_overdue, today.overdue.size, today.overdue.size))
                }
            }
            val lines = (today.overdue + today.today).take(6).joinToString("\n") { "• " + it.task.title }
            Notifications.post(
                context, SUMMARY_ID,
                NotificationCompat.Builder(context, Notifications.SUMMARY)
                    .setSmallIcon(R.drawable.ic_notification)
                    .setContentTitle(texts.getString(R.string.summary_title))
                    .setContentText(text)
                    .setStyle(NotificationCompat.BigTextStyle().bigText("$text\n$lines"))
                    .setContentIntent(Notifications.openApp(context, SUMMARY_ID))
                    .setAutoCancel(true),
            )
        }
        ReminderScheduler.scheduleSummary(context, settings)
    }

    companion object {
        const val SUMMARY_ID = 1
    }
}

/** After a reboot, a time change or an update, the alarms are gone: schedule them again. */
class RescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = work {
        Vault.ensureLoaded(context)
        ReminderScheduler.reschedule(context, Vault.state.value.tasks, SettingsRepository(context).current())
        ScanWorker.schedule(context)
    }
}
