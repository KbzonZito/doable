package dev.martinvergara.tareas.core

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CoreTest {
    private val today = LocalDate.parse("2026-12-15")

    private val note = """
        ---
        tags: [x]
        - [ ] No es tarea (frontmatter)
        ---
        # Proyecto
        - [ ] Madre 📅 2026-12-15
            - [ ] Hija
                - [x] Nieta ✅ 2026-12-15
            - [ ] Hija 2
        - [ ] Otra 📅 2026-12-10
        ```
        - [ ] En código
        ```
        Texto
        - [ ] Sin fecha ⏫
        - [ ] Futura 🛫 2026-12-20 📅 2026-12-22
    """.trimIndent()

    private val tasks = NoteParser.parse("10_Projects/Proyecto.md", note)

    @Test
    fun parsesTasksAndSubtasks() {
        assertEquals(listOf("Madre", "Hija", "Nieta", "Hija 2", "Otra", "Sin fecha", "Futura"), tasks.map { it.task.title })
        val madre = tasks[0]
        assertNull(madre.parentLine)
        assertEquals(madre.line, tasks[1].parentLine)
        assertEquals(tasks[1].line, tasks[2].parentLine)
        assertEquals(madre.line, tasks[3].parentLine)
        assertNull(tasks[4].parentLine)
        assertEquals(listOf("Hija", "Hija 2"), TaskViews.subtasks(tasks, madre).map { it.task.title })
    }

    @Test
    fun todayView() {
        val view = TaskViews.today(tasks, today)
        assertEquals(listOf("Otra"), view.overdue.map { it.task.title })
        assertEquals(listOf("Madre"), view.today.map { it.task.title })
        assertEquals(listOf("Nieta"), view.doneToday.map { it.task.title })
    }

    @Test
    fun somedayAndUpcoming() {
        assertEquals(listOf("Sin fecha", "Hija", "Hija 2"), TaskViews.someday(tasks).map { it.task.title })
        val (soon, later) = TaskViews.upcoming(tasks, today)
        assertEquals(listOf(LocalDate.parse("2026-12-22")), soon.keys.toList())
        assertTrue(later.isEmpty())
    }

    @Test
    fun matrix() {
        val m = TaskViews.matrix(tasks, today, urgentDays = 2)
        assertEquals(listOf("Sin fecha"), m[TaskViews.Quadrant.Schedule]!!.map { it.task.title })
        assertEquals(listOf("Otra", "Madre"), m[TaskViews.Quadrant.Delegate]!!.map { it.task.title })
    }

    @Test
    fun searchIgnoresAccents() {
        val list = NoteParser.parse("a.md", "- [ ] Reunión con Andrés #trabajo")
        assertEquals(1, TaskViews.search(list, "reunion andres").size)
        assertEquals(1, TaskViews.search(list, "TRABAJO").size)
        assertEquals(0, TaskViews.search(list, "casa").size)
    }

    @Test
    fun filter() {
        val f = VaultFilter()
        assertTrue(f.includes("00_Inbox/Tareas.md"))
        assertFalse(f.includes("30_Resourses/31_Reading/Sagas.md"))
        assertFalse(f.includes(".obsidian/x.md"))
        assertFalse(f.includes("00_Inbox/Tareas (conflicted copy 2026-12-15).md"))
        assertFalse(f.includes("imagen.png"))
        assertFalse(VaultFilter(ignoredNotes = setOf("a.md")).includes("a.md"))
    }

    @Test
    fun habitStreak() {
        val list = NoteParser.parse(
            "h.md",
            """
            - [ ] Meditar #hábito 🔁 every day 📅 2026-12-16
            - [x] Meditar #hábito 🔁 every day 📅 2026-12-15 ✅ 2026-12-15
            - [x] Meditar #hábito 🔁 every day 📅 2026-12-14 ✅ 2026-12-14
            - [x] Meditar #hábito 🔁 every day 📅 2026-12-12 ✅ 2026-12-12
            """.trimIndent(),
        )
        val habit = Habits.habits(list, today).single()
        assertEquals(2, habit.streak)
        assertTrue(habit.doneToday)
    }
}
