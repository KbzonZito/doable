package dev.martinvergara.tareas.core

import dev.martinvergara.obsidian.Priority
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QuickAddParserTest {
    // Martes 15 de diciembre de 2026, 10:00
    private val now = LocalDateTime.of(2026, 12, 15, 10, 0)
    private fun parse(text: String) = QuickAddParser.parse(text, now)
    @Test
    fun alwaysOneLine() = assertEquals("Comprar pan y leche", parse("comprar pan\ny leche\n").description)

    @Test
    fun noteWithAtSign() {
        val r = parse("comprar pan mañana @Casa")
        assertEquals("Casa", r.note)
        assertEquals("Comprar pan", r.description)
        assertEquals("Mi nota", parse("algo @[[Mi nota]]").note)
        assertEquals("Casa", parse("algo >Casa").note)
        assertEquals(null, parse("escribir a ana@correo.cl").note)
    }

    private fun d(text: String) = LocalDate.parse(text)

    @Test
    fun theExampleFromThePlan() {
        val r = parse("pagar luz mañana 9am !alta #casa")
        assertEquals("Pagar luz #casa", r.description)
        assertEquals(d("2026-12-16"), r.due)
        assertEquals(LocalTime.of(9, 0), r.time)
        assertEquals(Priority.High, r.priority)
        assertEquals(listOf("casa"), r.tags)
        assertEquals(
            "- [ ] Pagar luz #casa ⏰ 2026-12-16 09:00 ⏫ 📅 2026-12-16",
            r.toTask(now.toLocalDate()).toLine(),
        )
    }

    @Test
    fun relativeDays() {
        assertEquals(d("2026-12-15"), parse("algo hoy").due)
        assertEquals(d("2026-12-17"), parse("algo pasado mañana").due)
        assertEquals(d("2026-12-16"), parse("call mom tomorrow").due)
        assertEquals(d("2026-12-18"), parse("algo en 3 días").due)
        assertEquals(d("2026-12-29"), parse("algo in 2 weeks").due)
        assertEquals(d("2026-12-21"), parse("algo la próxima semana").due)
        assertEquals(d("2026-12-19"), parse("algo el fin de semana").due)
    }

    @Test
    fun weekdaysAndAccentsOptional() {
        assertEquals(d("2026-12-18"), parse("reunión el viernes").due)
        assertEquals(d("2026-12-16"), parse("reunion miercoles").due)
        assertEquals(d("2026-12-22"), parse("algo martes").due)
        assertEquals(d("2026-12-21"), parse("meeting next monday").due)
    }

    @Test
    fun calendarDates() {
        assertEquals(d("2026-12-24"), parse("algo 24 dic").due)
        assertEquals(d("2027-01-15"), parse("algo 15 de enero").due)
        assertEquals(d("2027-03-01"), parse("algo March 1st").due)
        assertEquals(d("2027-02-10"), parse("algo 10/2").due)
        assertEquals(d("2027-12-01"), parse("algo 2027-12-01").due)
        // Fecha pasada sin año: el año siguiente
        assertEquals(d("2027-12-01"), parse("algo 1 dic").due)
    }

    @Test
    fun times() {
        assertEquals(LocalTime.of(21, 30), parse("algo a las 21:30").time)
        assertEquals(LocalTime.of(9, 0), parse("algo a las 9").time)
        assertEquals(LocalTime.of(15, 0), parse("algo at 3pm").time)
        assertEquals(LocalTime.of(15, 0), parse("algo en la tarde").time)
        // Una hora que ya pasó hoy es mañana
        assertEquals(d("2026-12-16"), parse("algo a las 8").due)
        assertEquals(d("2026-12-15"), parse("algo a las 18").due)
    }

    @Test
    fun priorities() {
        assertEquals(Priority.Highest, parse("algo !urgente").priority)
        assertEquals(Priority.Highest, parse("algo !!!").priority)
        assertEquals(Priority.Medium, parse("algo !media").priority)
        assertEquals(Priority.Low, parse("algo !low").priority)
        assertEquals(Priority.Lowest, parse("algo !mínima").priority)
        assertEquals("¡Hola! algo", parse("¡Hola! algo").description)
    }

    @Test
    fun recurrence() {
        assertEquals("every week on Monday", parse("revisar correo cada lunes").recurrence)
        assertEquals(d("2026-12-21"), parse("revisar correo cada lunes").due)
        assertEquals("every 3 days when done", parse("regar cada 3 días después de completarla").recurrence)
        assertEquals("Regar", parse("regar cada 3 días después de completarla").description)
        assertEquals("every weekday", parse("standup every weekday at 9:30").recurrence)
        assertEquals("every week on Monday, Thursday", parse("gym todos los lunes y jueves").recurrence)
        assertEquals("every month on the 15th", parse("arriendo cada mes el 15").recurrence)
        assertEquals("every month", parse("algo mensual").recurrence)
        assertEquals("every day", parse("algo cada día").recurrence)
        assertEquals(d("2026-12-15"), parse("algo cada día").due)
        assertEquals("every 2 weeks", parse("algo every 2 weeks").recurrence)
    }

    @Test
    fun noteTarget() {
        assertEquals("Trabajo", parse("informe >Trabajo").note)
        assertEquals("Proyecto X", parse("informe >[[Proyecto X]] mañana").note)
        assertEquals("Informe", parse("informe >[[Proyecto X]] mañana").description)
    }

    @Test
    fun ignoredTokenStaysAsText() {
        val first = parse("comprar mañana")
        val token = first.tokens.single()
        val r = QuickAddParser.parse("comprar mañana", now, setOf(token.range))
        assertNull(r.due)
        assertEquals("Comprar mañana", r.description)
    }

    @Test
    fun plainTextIsUntouched() {
        val r = parse("leer el capítulo 3 del libro")
        assertEquals("Leer el capítulo 3 del libro", r.description)
        assertNull(r.due)
        assertNull(r.time)
    }
}
