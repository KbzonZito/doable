package dev.martinvergara.tareas.core

import dev.martinvergara.obsidian.Priority
import dev.martinvergara.obsidian.Recurrence
import dev.martinvergara.obsidian.Task
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.Month
import java.time.temporal.TemporalAdjusters

/**
 * Captura rápida en lenguaje natural, en español e inglés:
 * "pagar luz mañana 9am !alta #casa", "regar cada 3 días después de completarla",
 * "standup every weekday at 9:30 >Trabajo".
 *
 * Reconoce fechas, horas, prioridad, repetición, etiquetas y la nota de destino (`@Nota` o
 * `>Nota`, y `@[[Nota con espacios]]`). Cada trozo reconocido se devuelve como [Token] para resaltarlo
 * mientras se escribe; [ignored] permite descartar uno que se reconoció por error.
 */
object QuickAddParser {

    enum class Kind { Date, Time, Priority, Recurrence, Tag, Note }

    data class Token(val start: Int, val end: Int, val kind: Kind) {
        val range: IntRange get() = start until end
    }

    data class Result(
        val description: String,
        val due: LocalDate?,
        val time: LocalTime?,
        val priority: Priority,
        val recurrence: String?,
        val note: String?,
        val tags: List<String>,
        val tokens: List<Token>,
    ) {
        /** La tarea lista para escribir. La hora se guarda como recordatorio ⏰ el mismo día. */
        fun toTask(today: LocalDate, setCreated: Boolean = false): Task {
            val day = due ?: if (time != null) today else null
            return Task(
                description = description,
                priority = priority,
                due = day,
                reminder = if (time != null && day != null) LocalDateTime.of(day, time) else null,
                recurrence = recurrence,
                created = if (setCreated) today else null,
            )
        }
    }

    // Letras con o sin tilde, para no depender de cómo escribas
    private fun fold(pattern: String) = pattern
        .replace("a", "[aá]").replace("e", "[eé]").replace("i", "[ií]").replace("o", "[oó]").replace("u", "[uúü]")
        .replace("n", "[nñ]")

    private const val B = """(?<![\p{L}\p{N}])"""
    private const val E = """(?![\p{L}\p{N}])"""

    private fun rx(pattern: String) = Regex(pattern, setOf(RegexOption.IGNORE_CASE))

    private val WEEKDAYS: List<Pair<String, DayOfWeek>> = listOf(
        "lunes" to DayOfWeek.MONDAY, "martes" to DayOfWeek.TUESDAY, fold("miercoles") to DayOfWeek.WEDNESDAY,
        "jueves" to DayOfWeek.THURSDAY, "viernes" to DayOfWeek.FRIDAY, fold("sabado") to DayOfWeek.SATURDAY,
        "domingo" to DayOfWeek.SUNDAY,
        "monday" to DayOfWeek.MONDAY, "tuesday" to DayOfWeek.TUESDAY, "wednesday" to DayOfWeek.WEDNESDAY,
        "thursday" to DayOfWeek.THURSDAY, "friday" to DayOfWeek.FRIDAY, "saturday" to DayOfWeek.SATURDAY,
        "sunday" to DayOfWeek.SUNDAY,
        "mon" to DayOfWeek.MONDAY, "tues?" to DayOfWeek.TUESDAY, "wed" to DayOfWeek.WEDNESDAY,
        "thu(?:rs?)?" to DayOfWeek.THURSDAY, "fri" to DayOfWeek.FRIDAY, "sat" to DayOfWeek.SATURDAY, "sun" to DayOfWeek.SUNDAY,
    )
    private val WEEKDAY = WEEKDAYS.joinToString("|") { it.first }

    private val MONTHS: List<Pair<String, Month>> = listOf(
        "enero|ene|january|jan" to Month.JANUARY, "febrero|feb|february" to Month.FEBRUARY,
        "marzo|mar|march" to Month.MARCH, "abril|abr|april|apr" to Month.APRIL, "mayo|may" to Month.MAY,
        "junio|jun|june" to Month.JUNE, "julio|jul|july" to Month.JULY, "agosto|ago|august|aug" to Month.AUGUST,
        "septiembre|setiembre|sept?|set|september" to Month.SEPTEMBER, "octubre|oct|october" to Month.OCTOBER,
        "noviembre|nov|november" to Month.NOVEMBER, "diciembre|dic|december|dec" to Month.DECEMBER,
    )
    private val MONTH = MONTHS.joinToString("|") { it.first }

    private fun weekdayOf(text: String): DayOfWeek? {
        val word = text.lowercase()
        return WEEKDAYS.firstOrNull { rx("^(?:${it.first})$").matches(word) }?.second
    }

    private fun monthOf(text: String): Month? {
        val word = text.lowercase().trimEnd('.')
        return MONTHS.firstOrNull { rx("^(?:${it.first})$").matches(word) }?.second
    }

    private fun weekdaySet(text: String): Set<DayOfWeek>? {
        val parts = text.split(rx("""\s*(?:,|\by\b|\band\b|\be\b)\s*""")).map { it.trim() }.filter { it.isNotEmpty() }
        return parts.map { weekdayOf(it) ?: return null }.toSet().ifEmpty { null }
    }

    // ---- Repetición ----

    private val UNIT_DAY = fold("dias?|days?")
    private val UNIT_WEEK = "semanas?|weeks?"
    private val UNIT_MONTH = "mes(?:es)?|months?"
    private val UNIT_YEAR = fold("anos?|years?")
    private val EVERY = fold("cada|todos los|todas las|every")
    private val WHEN_DONE = fold(
        """(?:\s*,?\s*(?:despues de (?:completarla|completarlo|hacerla|hacerlo|terminarla|terminarlo)|al (?:completarla|completarlo|terminarla|terminarlo)|cuando (?:la|lo) (?:complete|termine|haga)|when done|after (?:completion|done|completing)))""",
    )

    private val RECURRENCE_PATTERNS: List<Pair<Regex, (MatchResult) -> Recurrence?>> = listOf(
        // cada día hábil / every weekday
        rx("$B(?:$EVERY) (?:${fold("dia habil|dias habiles|dia laborable|dias laborables|dia de semana|dias de semana")}|weekdays?)$E($WHEN_DONE)?") to
            { m -> Recurrence(Recurrence.Frequency.Weekly, weekdays = Recurrence.WORKDAYS, whenDone = m.groupValues[1].isNotBlank()) },
        rx("$B${fold("entre semana")}$E($WHEN_DONE)?") to
            { m -> Recurrence(Recurrence.Frequency.Weekly, weekdays = Recurrence.WORKDAYS, whenDone = m.groupValues[1].isNotBlank()) },
        // cada lunes y jueves / every mon, fri
        rx("$B(?:$EVERY) ((?:$WEEKDAY)(?:\\s*(?:,|y|and|e)\\s*(?:$WEEKDAY))*)$E($WHEN_DONE)?") to
            { m -> weekdaySet(m.groupValues[1])?.let { Recurrence(Recurrence.Frequency.Weekly, weekdays = it, whenDone = m.groupValues[2].isNotBlank()) } },
        // cada mes el 15 / every month on the 15th
        rx("$B(?:$EVERY) (?:$UNIT_MONTH) (?:el (?:dia )?|on the )(\\d{1,2}|${fold("ultimo")}|last)(?:st|nd|rd|th)?$E($WHEN_DONE)?") to
            { m ->
                val day = m.groupValues[1].lowercase().let { if (it.startsWith("u") || it.startsWith("ú") || it == "last") -1 else it.toInt() }
                if (day == -1 || day in 1..31) Recurrence(Recurrence.Frequency.Monthly, monthDay = day, whenDone = m.groupValues[2].isNotBlank()) else null
            },
        // cada 3 días / every 2 weeks / cada día
        rx("$B(?:$EVERY) (?:(\\d{1,3}|other) )?($UNIT_DAY|$UNIT_WEEK|$UNIT_MONTH|$UNIT_YEAR)$E($WHEN_DONE)?") to
            { m ->
                val interval = when (val n = m.groupValues[1].lowercase()) { "" -> 1; "other" -> 2; else -> n.toInt() }
                frequencyOf(m.groupValues[2])?.takeIf { interval > 0 }?.let { Recurrence(it, interval, whenDone = m.groupValues[3].isNotBlank()) }
            },
        // diario, semanal, mensual, anual / daily, weekly, monthly, yearly
        rx("$B(${fold("diario|diariamente|semanal|semanalmente|mensual|mensualmente|anual|anualmente")}|daily|weekly|monthly|yearly|annually)$E($WHEN_DONE)?") to
            { m ->
                val word = m.groupValues[1].lowercase()
                val freq = when {
                    word.startsWith("diari") || word == "daily" -> Recurrence.Frequency.Daily
                    word.startsWith("seman") || word == "weekly" -> Recurrence.Frequency.Weekly
                    word.startsWith("mensual") || word == "monthly" -> Recurrence.Frequency.Monthly
                    else -> Recurrence.Frequency.Yearly
                }
                Recurrence(freq, whenDone = m.groupValues[2].isNotBlank())
            },
    )

    private fun frequencyOf(unit: String): Recurrence.Frequency? {
        val u = TaskViews.normalize(unit)
        return when {
            u.startsWith("dia") || u.startsWith("day") -> Recurrence.Frequency.Daily
            u.startsWith("semana") || u.startsWith("week") -> Recurrence.Frequency.Weekly
            u.startsWith("mes") || u.startsWith("month") -> Recurrence.Frequency.Monthly
            u.startsWith("ano") || u.startsWith("year") -> Recurrence.Frequency.Yearly
            else -> null
        }
    }

    // ---- Fechas ----

    private val DATE_PATTERNS: List<Pair<Regex, (MatchResult, LocalDate) -> LocalDate?>> = listOf(
        rx("""$B(\d{4})-(\d{2})-(\d{2})$E""") to { m, _ ->
            runCatching { LocalDate.of(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt()) }.getOrNull()
        },
        rx("$B(?:${fold("pasado manana")}|day after tomorrow)$E") to { _, today -> today.plusDays(2) },
        rx("$B(?:${fold("manana")}|tomorrow|tmr|tmrw)$E") to { _, today -> today.plusDays(1) },
        rx("$B(?:hoy|today|tod|tonight|${fold("esta noche|esta tarde")}|this (?:evening|afternoon))$E") to { _, today -> today },
        rx("$B(?:${fold("ayer")}|yesterday)$E") to { _, today -> today.minusDays(1) },
        rx("$B(?:(?:${fold("la proxima semana|proxima semana|la semana que viene|semana que viene")})|next week)$E") to
            { _, today -> today.with(TemporalAdjusters.next(DayOfWeek.MONDAY)) },
        rx("$B(?:(?:este |el )?fin de semana|(?:this |the )?weekend)$E") to
            { _, today -> if (today.dayOfWeek == DayOfWeek.SATURDAY || today.dayOfWeek == DayOfWeek.SUNDAY) today else today.with(TemporalAdjusters.next(DayOfWeek.SATURDAY)) },
        rx("$B(?:(?:el |la )?${fold("proximo|proxima")} mes|next month)$E") to { _, today -> today.plusMonths(1).withDayOfMonth(1) },
        // en 3 días / in 2 weeks
        rx("$B(?:en|in) (\\d{1,3}) ($UNIT_DAY|$UNIT_WEEK|$UNIT_MONTH|$UNIT_YEAR)$E") to { m, today ->
            val n = m.groupValues[1].toLong()
            when (frequencyOf(m.groupValues[2])) {
                Recurrence.Frequency.Daily -> today.plusDays(n)
                Recurrence.Frequency.Weekly -> today.plusWeeks(n)
                Recurrence.Frequency.Monthly -> today.plusMonths(n)
                Recurrence.Frequency.Yearly -> today.plusYears(n)
                null -> null
            }
        },
        // 15 de diciembre / 15 dic / dec 15 / December 15th
        rx("$B(\\d{1,2})(?:st|nd|rd|th)?(?: de)? ($MONTH)\\.?(?:(?: de| del)? (\\d{4}))?$E") to { m, today ->
            monthOf(m.groupValues[2])?.let { date(m.groupValues[1].toInt(), it, m.groupValues[3], today) }
        },
        rx("$B($MONTH)\\.? (\\d{1,2})(?:st|nd|rd|th)?(?:,? (\\d{4}))?$E") to { m, today ->
            monthOf(m.groupValues[1])?.let { date(m.groupValues[2].toInt(), it, m.groupValues[3], today) }
        },
        // 15/12 o 15/12/2027 (día/mes, como en Chile y España)
        rx("""$B(\d{1,2})/(\d{1,2})(?:/(\d{2,4}))?$E""") to { m, today ->
            val month = m.groupValues[2].toInt()
            if (month !in 1..12) null else {
                val year = m.groupValues[3].let { if (it.length == 2) "20$it" else it }
                date(m.groupValues[1].toInt(), Month.of(month), year, today)
            }
        },
        // el viernes / próximo lunes / next friday / on monday
        rx("$B(?:(?:el|este|esta|${fold("proximo|proxima")}|next|this|on) )?($WEEKDAY)$E") to { m, today ->
            weekdayOf(m.groupValues[1])?.let { today.with(TemporalAdjusters.next(it)) }
        },
    )

    private fun date(day: Int, month: Month, year: String, today: LocalDate): LocalDate? {
        val y = year.toIntOrNull()
        val candidate = runCatching { LocalDate.of(y ?: today.year, month, day) }.getOrNull() ?: return null
        // Sin año, una fecha que ya pasó es del año siguiente
        return if (y == null && candidate.isBefore(today)) candidate.plusYears(1) else candidate
    }

    // ---- Horas ----

    private val TIME_PATTERNS: List<Pair<Regex, (MatchResult) -> LocalTime?>> = listOf(
        rx("""$B(?:a las? |at |@ ?)?(\d{1,2})(?::(\d{2}))? ?(am|pm|a\.m\.|p\.m\.)(?![\p{L}\p{N}])""") to { m ->
            val h = m.groupValues[1].toInt()
            val min = m.groupValues[2].ifEmpty { "0" }.toInt()
            val pm = m.groupValues[3].lowercase().startsWith("p")
            if (h !in 1..12 || min !in 0..59) null else LocalTime.of((h % 12) + if (pm) 12 else 0, min)
        },
        rx("""(?:$B(?:a las? |at )|@ ?)(\d{1,2})(?::(\d{2}))?(?: ?h(?:rs)?)?$E""") to { m -> time(m.groupValues[1], m.groupValues[2]) },
        rx("""$B(\d{1,2}):(\d{2})(?: ?h(?:rs)?)?$E""") to { m -> time(m.groupValues[1], m.groupValues[2]) },
        rx("""$B(\d{1,2}) ?h(?:rs)?$E""") to { m -> time(m.groupValues[1], "") },
        rx("$B(?:(?:en|por) la ${fold("manana")}|(?:this |in the )?morning)$E") to { LocalTime.of(9, 0) },
        rx("$B(?:(?:en|por) la tarde|esta tarde|(?:this |in the )?afternoon)$E") to { LocalTime.of(15, 0) },
        rx("$B(?:(?:en|por) la noche|esta noche|tonight|(?:this |in the )?evening)$E") to { LocalTime.of(20, 0) },
        rx("$B(?:${fold("mediodia")}|noon|midday)$E") to { LocalTime.of(12, 0) },
    )

    private fun time(hour: String, minute: String): LocalTime? {
        val h = hour.toInt()
        val m = minute.ifEmpty { "0" }.toInt()
        return if (h in 0..23 && m in 0..59) LocalTime.of(h, m) else null
    }

    // ---- Prioridad, etiquetas, nota ----

    private val PRIORITY = rx("""(?<!\S)(!!!|!!|!(?:${fold("urgente|maxima|max")}|urgent|highest|0|alta|high|1|media|medium|med|2|baja|low|3|${fold("minima|min")}|lowest|4))$E""")
    private val TAG = Regex("""(?<!\S)#([^\s#!@$%^&*(),.?":{}|<>]+)""")
    private val NOTE = Regex("""(?<!\S)[>@](?:\[\[([^\]]+)]]|(\S+))""")

    private fun priorityOf(text: String): Priority {
        val word = TaskViews.normalize(text.removePrefix("!"))
        return when {
            text == "!!!" || word in setOf("urgente", "maxima", "max", "urgent", "highest", "0") -> Priority.Highest
            text == "!!" || word in setOf("alta", "high", "1") -> Priority.High
            word in setOf("media", "medium", "med", "2") -> Priority.Medium
            word in setOf("baja", "low", "3") -> Priority.Low
            else -> Priority.Lowest
        }
    }

    /**
     * @param now fecha y hora actuales (para "a las 9": hoy si todavía no pasó, si no mañana).
     * @param ignored rangos de tokens que el usuario descartó: ese texto queda en la descripción.
     */
    fun parse(input: String, now: LocalDateTime, ignored: Set<IntRange> = emptySet()): Result {
        val today = now.toLocalDate()
        val tokens = mutableListOf<Token>()
        fun free(range: IntRange) = tokens.none { it.start <= range.last && range.first < it.end } && range !in ignored

        fun <T> firstMatch(patterns: List<Pair<Regex, (MatchResult) -> T?>>, kind: Kind): T? {
            // La primera coincidencia en el texto, probando los patrones en orden de prioridad
            for ((regex, convert) in patterns) {
                for (m in regex.findAll(input)) {
                    if (!free(m.range)) continue
                    val value = convert(m) ?: continue
                    tokens += Token(m.range.first, m.range.last + 1, kind)
                    return value
                }
            }
            return null
        }

        val note = NOTE.findAll(input).firstOrNull { free(it.range) }?.let { m ->
            tokens += Token(m.range.first, m.range.last + 1, Kind.Note)
            (m.groupValues[1].ifEmpty { m.groupValues[2] }).trim()
        }
        val recurrence = firstMatch(RECURRENCE_PATTERNS, Kind.Recurrence)
        val priority = PRIORITY.findAll(input).firstOrNull { free(it.range) }?.let { m ->
            tokens += Token(m.range.first, m.range.last + 1, Kind.Priority)
            priorityOf(m.groupValues[1].lowercase())
        } ?: Priority.None
        val time = firstMatch(TIME_PATTERNS, Kind.Time)
        var due = firstMatch(DATE_PATTERNS.map { (r, f) -> r to { m: MatchResult -> f(m, today) } }, Kind.Date)
        val tags = TAG.findAll(input).filter { free(it.range) }.map { m ->
            tokens += Token(m.range.first, m.range.last + 1, Kind.Tag)
            m.groupValues[1]
        }.toList()

        // "a las 9" sin día: hoy si todavía no pasó, si no mañana
        if (due == null && time != null && recurrence == null) due = if (time.isAfter(now.toLocalTime())) today else today.plusDays(1)
        // Una repetición sin fecha empieza en su primera ocurrencia (hoy incluido)
        if (due == null && recurrence != null) due = recurrence.copy(whenDone = false).next(today.minusDays(1))

        // La descripción es el texto sin los tokens (las etiquetas se quedan, como en Obsidian),
        // siempre en una sola línea: un salto partiría la tarea en la nota
        val removable = tokens.filter { it.kind != Kind.Tag }.sortedByDescending { it.start }
        var description = input
        for (token in removable) description = description.removeRange(token.start, token.end)
        description = description.replace(Regex("""\s+"""), " ").trim().trim(',').trim()
            .replace(Regex("""\s+([,.;:])"""), "$1")

        return Result(
            description = description.replaceFirstChar { it.uppercase() },
            due = due,
            time = time,
            priority = priority,
            recurrence = recurrence?.toText(),
            note = note,
            tags = tags,
            tokens = tokens.sortedBy { it.start },
        )
    }
}
