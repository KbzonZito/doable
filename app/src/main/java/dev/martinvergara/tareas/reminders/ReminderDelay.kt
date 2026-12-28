package dev.martinvergara.tareas.reminders

import android.content.Context
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/**
 * How late the last reminder arrived. Some phones hold back alarms to save battery; when that
 * happens Settings says so and offers the way to fix it.
 */
object ReminderDelay {
    private const val PREFS = "reminder_delay"
    /** Below this it is not noticeable. */
    const val LATE_MINUTES = 2

    fun record(context: Context, wanted: LocalDateTime?) {
        if (wanted == null) return
        val seconds = ChronoUnit.SECONDS.between(wanted, LocalDateTime.now()).coerceAtLeast(0)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putLong("seconds", seconds).apply()
    }

    fun lastMinutes(context: Context): Int = (context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong("seconds", 0) / 60).toInt()
}
