package dev.martinvergara.tareas.core

import dev.martinvergara.obsidian.Priority
import dev.martinvergara.obsidian.StatusType
import java.text.Normalizer
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Reglas de cada vista. Todas reciben la lista completa del índice y la fecha de hoy. */
object TaskViews {

    /** Orden por defecto: fecha, después prioridad, después texto. */
    val order: Comparator<IndexedTask> = compareBy<IndexedTask>(
        { it.task.referenceDate ?: LocalDate.MAX },
        { it.task.reminder },
        { it.task.priority.rank },
        { it.task.title.lowercase() },
    )

    /** Visible hoy: no tiene fecha de inicio futura. */
    fun isAvailable(t: IndexedTask, today: LocalDate) = t.task.start?.isAfter(today) != true

    data class Today(val overdue: List<IndexedTask>, val today: List<IndexedTask>, val doneToday: List<IndexedTask>)

    fun today(all: List<IndexedTask>, today: LocalDate): Today {
        val open = all.filter { it.task.isOpen && isAvailable(it, today) }
        val overdue = open.filter { t -> t.task.due?.isBefore(today) == true }
        val forToday = open.filter { t ->
            t !in overdue && (
                t.task.due == today ||
                    t.task.scheduled?.let { !it.isAfter(today) } == true ||
                    t.task.reminder?.toLocalDate()?.let { !it.isAfter(today) } == true ||
                    (t.task.due == null && t.task.scheduled == null && t.task.start == today)
                )
        }
        val done = all.filter { it.task.statusType == StatusType.Done && it.task.done == today }
        return Today(overdue.sortedWith(order), forToday.sortedWith(order), done.sortedBy { it.task.title.lowercase() })
    }

    /** Próximos [days] días después de hoy, agrupados por día, y lo que viene más tarde. */
    fun upcoming(all: List<IndexedTask>, today: LocalDate, days: Int = 14): Pair<Map<LocalDate, List<IndexedTask>>, List<IndexedTask>> {
        val open = all.filter { it.task.isOpen }
        val dated = open.mapNotNull { t -> dateOf(t)?.takeIf { it.isAfter(today) }?.let { it to t } }
        val limit = today.plusDays(days.toLong())
        val soon = dated.filter { !it.first.isAfter(limit) }.groupBy({ it.first }, { it.second })
            .mapValues { it.value.sortedWith(order) }.toSortedMap()
        val later = dated.filter { it.first.isAfter(limit) }.map { it.second }.sortedWith(order)
        return soon to later
    }

    fun dateOf(t: IndexedTask): LocalDate? = t.task.due ?: t.task.scheduled ?: t.task.reminder?.toLocalDate() ?: t.task.start

    fun someday(all: List<IndexedTask>): List<IndexedTask> =
        all.filter { it.task.isOpen && dateOf(it) == null }.sortedWith(compareBy({ it.task.priority.rank }, { it.notePath }, { it.line }))

    fun onDay(all: List<IndexedTask>, day: LocalDate): List<IndexedTask> = all.filter { dateOf(it) == day }.sortedWith(order)

    fun completed(all: List<IndexedTask>): List<IndexedTask> =
        all.filter { !it.task.isOpen }.sortedByDescending { it.task.done ?: it.task.cancelled ?: LocalDate.MIN }

    enum class Quadrant { DoFirst, Schedule, Delegate, Eliminate }

    fun isUrgent(t: IndexedTask, today: LocalDate, urgentDays: Int): Boolean =
        dateOf(t)?.let { ChronoUnit.DAYS.between(today, it) <= urgentDays } == true

    fun isImportant(t: IndexedTask) = t.task.priority == Priority.High || t.task.priority == Priority.Highest

    fun quadrant(t: IndexedTask, today: LocalDate, urgentDays: Int): Quadrant {
        val urgent = isUrgent(t, today, urgentDays)
        val important = isImportant(t)
        return when {
            urgent && important -> Quadrant.DoFirst
            important -> Quadrant.Schedule
            urgent -> Quadrant.Delegate
            else -> Quadrant.Eliminate
        }
    }

    fun matrix(all: List<IndexedTask>, today: LocalDate, urgentDays: Int): Map<Quadrant, List<IndexedTask>> {
        val grouped = all.filter { it.task.isOpen && isAvailable(it, today) }.sortedWith(order).groupBy { quadrant(it, today, urgentDays) }
        return Quadrant.entries.associateWith { grouped[it].orEmpty() }
    }

    enum class BoardGrouping { Status, Priority, Tag, Note }

    /** Columnas del tablero: nombre de la columna → tareas. Las columnas vacías de estado y prioridad se muestran igual. */
    fun board(all: List<IndexedTask>, grouping: BoardGrouping, today: LocalDate): List<Pair<String, List<IndexedTask>>> {
        val visible = all.filter { isAvailable(it, today) && (it.task.isOpen || it.task.done == today) }
        return when (grouping) {
            BoardGrouping.Status -> listOf(
                "todo" to visible.filter { it.task.statusType == StatusType.Todo },
                "doing" to visible.filter { it.task.statusType == StatusType.InProgress },
                "done" to visible.filter { it.task.statusType == StatusType.Done },
            )
            BoardGrouping.Priority -> Priority.entries.sortedBy { it.rank }.map { p ->
                p.name to visible.filter { it.task.isOpen && it.task.priority == p }
            }
            BoardGrouping.Tag -> {
                val open = visible.filter { it.task.isOpen }
                val tags = open.flatMap { it.task.tags }.distinct().sortedBy { it.lowercase() }
                tags.map { tag -> tag to open.filter { tag in it.task.tags } } + ("" to open.filter { it.task.tags.isEmpty() })
            }
            BoardGrouping.Note -> visible.filter { it.task.isOpen }.groupBy { it.notePath }.toSortedMap().map { (k, v) -> k to v }
        }.map { (name, list) -> name to list.sortedWith(order) }
    }

    fun byNote(all: List<IndexedTask>): Map<String, List<IndexedTask>> =
        all.filter { it.task.isOpen }.groupBy { it.notePath }.toSortedMap(String.CASE_INSENSITIVE_ORDER)
            .mapValues { (_, v) -> v.sortedBy { it.line } }

    fun tagCounts(all: List<IndexedTask>): List<Pair<String, Int>> =
        all.filter { it.task.isOpen }.flatMap { it.task.tags }.groupingBy { it }.eachCount().toList()
            .sortedWith(compareByDescending<Pair<String, Int>> { it.second }.thenBy { it.first.lowercase() })

    fun withTag(all: List<IndexedTask>, tag: String): List<IndexedTask> =
        all.filter { it.task.isOpen && it.task.tags.any { t -> t == tag || t.startsWith("$tag/") } }.sortedWith(order)

    fun subtasks(all: List<IndexedTask>, parent: IndexedTask): List<IndexedTask> =
        all.filter { it.notePath == parent.notePath && it.parentLine == parent.line }.sortedBy { it.line }

    /** Busca sin distinguir mayúsculas ni tildes en el texto, las etiquetas y el nombre de la nota. */
    fun search(all: List<IndexedTask>, query: String): List<IndexedTask> {
        val words = normalize(query).split(' ').filter { it.isNotBlank() }
        if (words.isEmpty()) return emptyList()
        return all.filter { t ->
            val haystack = normalize(t.task.description + " " + t.notePath)
            words.all { it in haystack }
        }.sortedWith(compareBy<IndexedTask> { !it.task.isOpen }.then(order))
    }

    fun normalize(text: String): String =
        Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD).replace(Regex("""\p{M}+"""), "")
}
