package dev.martinvergara.tareas.ui

import java.time.DayOfWeek
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class FormatTest {
    @Test
    fun weekStartsWhereThePhoneIs() {
        assertEquals(DayOfWeek.MONDAY, firstDayOfWeek(Locale.forLanguageTag("es"), "CL"))
        assertEquals(DayOfWeek.MONDAY, firstDayOfWeek(Locale.forLanguageTag("en"), "GB"))
        assertEquals(DayOfWeek.SUNDAY, firstDayOfWeek(Locale.forLanguageTag("en"), "US"))
        // A region chosen with the language wins
        assertEquals(DayOfWeek.MONDAY, firstDayOfWeek(Locale.forLanguageTag("es-ES"), "US"))
    }

    @Test
    fun repeatRulesInSpanish() {
        assertEquals("Cada día", translateRuleToSpanish("every day"))
        assertEquals("Cada 3 días al completarla", translateRuleToSpanish("every 3 days when done"))
        assertEquals("Cada semana el lunes", translateRuleToSpanish("every week on Monday"))
        assertEquals("Cada mes el 15", translateRuleToSpanish("every month on the 15th"))
    }
}
