package dev.martinvergara.tareas.core

import dev.martinvergara.obsidian.Recurrence
import dev.martinvergara.obsidian.StatusType
import java.time.LocalDate

/**
 * Hábitos: tareas que se repiten y llevan `#hábito` o `#habit`. Cada vez que se completan, Tasks
 * deja la línea completada como historial; la racha se calcula con esas fechas ✅.
 */
object Habits {
    val TAGS = setOf("hábito", "habito", "habit")

    data class Habit(val current: IndexedTask, val history: List<LocalDate>, val streak: Int, val doneToday: Boolean)

    fun isHabit(t: IndexedTask) = t.task.recurrence != null && t.task.tags.any { it.lowercase() in TAGS }

    fun habits(all: List<IndexedTask>, today: LocalDate): List<Habit> {
        val byKey = all.filter(::isHabit).groupBy { it.notePath to it.task.title.lowercase() }
        return byKey.values.mapNotNull { group ->
            val current = group.filter { it.task.isOpen }.minByOrNull { it.line } ?: return@mapNotNull null
            val history = group.filter { it.task.statusType == StatusType.Done }.mapNotNull { it.task.done }.distinct().sortedDescending()
            val rule = current.task.recurrence?.let { Recurrence.parse(it) }
            Habit(current, history, streak(history, today, rule), history.firstOrNull() == today)
        }.sortedBy { it.current.task.title.lowercase() }
    }

    /**
     * Racha: cuántas veces seguidas se completó sin saltarse ninguna repetición. Con una regla
     * diaria, un día sin completar (antes de hoy) corta la racha.
     */
    fun streak(history: List<LocalDate>, today: LocalDate, rule: Recurrence?): Int {
        if (history.isEmpty()) return 0
        val sorted = history.sortedDescending()
        val maxGap: Long = when (rule?.frequency) {
            Recurrence.Frequency.Daily -> rule.interval.toLong()
            Recurrence.Frequency.Weekly -> if (rule.weekdays.isNotEmpty()) 7L else 7L * rule.interval
            Recurrence.Frequency.Monthly -> 31L * rule.interval
            Recurrence.Frequency.Yearly -> 366L * rule.interval
            null -> 1L
        }.let { if (rule?.weekdays?.isNotEmpty() == true && rule.weekdays.size > 1) 7L / rule.weekdays.size + 2 else it }
        if (java.time.temporal.ChronoUnit.DAYS.between(sorted.first(), today) > maxGap) return 0
        var count = 1
        for (i in 1 until sorted.size) {
            if (java.time.temporal.ChronoUnit.DAYS.between(sorted[i], sorted[i - 1]) > maxGap) break
            count++
        }
        return count
    }
}
