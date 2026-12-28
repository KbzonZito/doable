package dev.martinvergara.tareas.ui

import android.content.res.Resources
import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.martinvergara.obsidian.Priority
import dev.martinvergara.tareas.R
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.time.temporal.WeekFields
import java.util.Locale

@Composable
@ReadOnlyComposable
fun currentLocale(): Locale = LocalConfiguration.current.locales[0]

/** Height the add button takes at the bottom: lists and fields leave it free. */
val AddButtonSpace = 120.dp

/**
 * First day of the week for the app's language. The language alone ("es") has no country, so
 * the phone's region decides: Monday in Chile or Spain, Sunday in the US or Mexico.
 */
fun firstDayOfWeek(locale: Locale, region: String = Resources.getSystem().configuration.locales[0].country): DayOfWeek {
    val full = if (locale.country.isEmpty() && region.isNotEmpty()) Locale.Builder().setLocale(locale).setRegion(region).build() else locale
    return WeekFields.of(full).firstDayOfWeek
}

/** "Today", "Tomorrow", "Fri", "16 Dec", "16 Dec 2027". */
@Composable
fun dateLabel(date: LocalDate, today: LocalDate = LocalDate.now()): String {
    return dateLabel(LocalResources.current, date, today)
}

/** The same outside of composition, for messages. */
fun dateLabel(resources: Resources, date: LocalDate, today: LocalDate = LocalDate.now()): String {
    val locale = resources.configuration.locales[0]
    val days = ChronoUnit.DAYS.between(today, date)
    return when {
        days == 0L -> resources.getString(R.string.today)
        days == 1L -> resources.getString(R.string.tomorrow)
        days == -1L -> resources.getString(R.string.yesterday)
        days in 2..6 -> date.dayOfWeek.getDisplayName(TextStyle.FULL, locale).replaceFirstChar { it.titlecase(locale) }
        date.year == today.year -> DateTimeFormatter.ofPattern("d MMM", locale).format(date)
        else -> DateTimeFormatter.ofPattern("d MMM yyyy", locale).format(date)
    }
}

/** Full date for headers: "Wednesday 16 December". */
@Composable
fun longDateLabel(date: LocalDate): String {
    val locale = currentLocale()
    return DateTimeFormatter.ofPattern("EEEE d MMMM", locale).format(date).replaceFirstChar { it.titlecase(locale) }
}

@Composable
fun timeLabel(time: LocalTime): String {
    val is24 = DateFormat.is24HourFormat(LocalContext.current)
    return DateTimeFormatter.ofPattern(if (is24) "HH:mm" else "h:mm a", currentLocale()).format(time)
}

fun priorityColor(priority: Priority): Color = when (priority) {
    Priority.Highest -> Color(0xFFD32F2F)
    Priority.High -> Color(0xFFF57C00)
    Priority.Medium -> Color(0xFFF9A825)
    Priority.None -> Color.Unspecified
    Priority.Low -> Color(0xFF1E88E5)
    Priority.Lowest -> Color(0xFF78909C)
}

@Composable
fun priorityLabel(priority: Priority): String = stringResource(
    when (priority) {
        Priority.Highest -> R.string.priority_highest
        Priority.High -> R.string.priority_high
        Priority.Medium -> R.string.priority_medium
        Priority.None -> R.string.priority_none
        Priority.Low -> R.string.priority_low
        Priority.Lowest -> R.string.priority_lowest
    },
)

/**
 * The repeat rule in the app's language. The file always keeps the English text that the
 * Tasks plugin understands; this is only how it is shown.
 */
@Composable
fun recurrenceLabel(rule: String): String {
    if (currentLocale().language != "es") return rule.replaceFirstChar { it.uppercase() }
    return translateRuleToSpanish(rule)
}

fun translateRuleToSpanish(rule: String): String {
    var text = " " + rule.trim().lowercase() + " "
    val words = listOf(
        " when done " to " al completarla ",
        " every weekday " to " cada día hábil ",
        " every other " to " cada 2 ",
        " every " to " cada ",
        " days " to " días ", " day " to " día ",
        " weeks " to " semanas ", " week " to " semana ",
        " months " to " meses ", " month " to " mes ",
        " years " to " años ", " year " to " año ",
        " on the last " to " el último ",
        " on the " to " el ",
        " on " to " el ",
        " and " to " y ",
        "monday" to "lunes", "tuesday" to "martes", "wednesday" to "miércoles", "thursday" to "jueves",
        "friday" to "viernes", "saturday" to "sábado", "sunday" to "domingo",
        "january" to "enero", "february" to "febrero", "march" to "marzo", "april" to "abril", "may" to "mayo",
        "june" to "junio", "july" to "julio", "august" to "agosto", "september" to "septiembre",
        "october" to "octubre", "november" to "noviembre", "december" to "diciembre",
    )
    for ((en, es) in words) text = text.replace(en, es)
    // "cada 2 día" → "cada 2 días" only when the number was there in English already ("every 2 days")
    text = text.replace(Regex("""(\d+)(st|nd|rd|th)\b"""), "$1")
    text = text.replace(Regex("""el (\d+) (lunes|martes|miércoles|jueves|viernes|sábado|domingo)""")) { "el ${it.groupValues[1]}.º ${it.groupValues[2]}" }
    return text.trim().replaceFirstChar { it.uppercase() }
}
