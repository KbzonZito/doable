package dev.martinvergara.tareas.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import dev.martinvergara.tareas.core.IndexedTask
import dev.martinvergara.tareas.settings.AppSettings
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Schedules one alarm per open task with a future ⏰, and the optional daily summary. Doable
 * computes the reminders itself: Obsidian does not.
 */
object ReminderScheduler {
    private const val PREFS = "scheduled_alarms"
    private const val SUMMARY_CODE = 1
    /** Reminders further ahead are scheduled on a later rescan. */
    private const val HORIZON_DAYS = 60L

    fun canScheduleExact(context: Context): Boolean =
        context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

    private fun requestCode(task: IndexedTask): Int =
        ("${task.notePath}|${task.task.title}|${task.task.reminder}").hashCode().let { if (it == SUMMARY_CODE) 2 else it }

    fun reschedule(context: Context, tasks: List<IndexedTask>, settings: AppSettings) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val now = LocalDateTime.now()
        val wanted = tasks.filter { t ->
            val at = t.task.reminder
            t.task.isOpen && at != null && at.isAfter(now.minusMinutes(1)) && at.isBefore(now.plusDays(HORIZON_DAYS))
        }.associateBy { requestCode(it) }

        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val previous = prefs.getStringSet("codes", emptySet())!!.mapNotNull { it.toIntOrNull() }.toSet()
        for (code in previous - wanted.keys) {
            alarms.cancel(ReminderReceiver.pendingIntent(context, code, null))
        }
        val exact = alarms.canScheduleExactAlarms()
        for ((code, task) in wanted) {
            val at = task.task.reminder!!.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            val intent = ReminderReceiver.pendingIntent(context, code, task)
            if (exact) {
                alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent)
            } else {
                alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent)
            }
        }
        prefs.edit().putStringSet("codes", wanted.keys.map { it.toString() }.toSet()).apply()
        scheduleSummary(context, settings)
    }

    fun scheduleSummary(context: Context, settings: AppSettings) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val intent = PendingIntent.getBroadcast(
            context, SUMMARY_CODE, Intent(context, SummaryReceiver::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        alarms.cancel(intent)
        if (!settings.dailySummary) return
        val time = java.time.LocalTime.of(settings.dailySummaryTime / 60, settings.dailySummaryTime % 60)
        var next = LocalDate.now().atTime(time)
        if (!next.isAfter(LocalDateTime.now())) next = next.plusDays(1)
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), intent)
    }
}
