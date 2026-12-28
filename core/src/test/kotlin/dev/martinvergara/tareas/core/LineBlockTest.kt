package dev.martinvergara.tareas.core

import dev.martinvergara.obsidian.LineEditor
import dev.martinvergara.obsidian.TaskActions
import dev.martinvergara.obsidian.TaskFormat
import java.time.LocalDate
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LineBlockTest {
    private val today = LocalDate.parse("2026-12-28")

    /** Completa como lo hace la app y devuelve el archivo nuevo y las líneas escritas. */
    private fun complete(bytes: ByteArray, line: Int): Pair<ByteArray, List<String>> {
        val raw = LineEditor.lines(bytes)[line]
        val written = TaskActions.complete(TaskFormat.parse(raw)!!, today).map { it.toLine() }
        val result = LineEditor.replace(bytes, line, raw, written) as dev.martinvergara.obsidian.EditResult.Changed
        return result.bytes to written
    }

    @Test
    fun undoLeavesTheFileIdentical() {
        for (eol in listOf("\n", "\r\n")) {
            for (end in listOf("", eol)) {
                val file = (listOf("# Casa", "- [ ] Uno", "- [ ] Regar 🔁 every 3 days 📅 2026-12-28").joinToString(eol) + end).toByteArray()
                for (line in 1..2) {
                    val (after, written) = complete(file, line)
                    assertEquals(line, written.size) // la que se repite escribe dos líneas
                    assertArrayEquals(file, LineBlock.restore(after, line, written, listOf(LineEditor.lines(file)[line])))
                }
            }
        }
    }

    @Test
    fun followsTheBlockWhenItMoved() {
        val (after, written) = complete("- [ ] Uno\n".toByteArray(), 0)
        val moved = "nueva\n".toByteArray() + after
        assertEquals("nueva\n- [ ] Uno\n", String(LineBlock.restore(moved, 0, written, listOf("- [ ] Uno"))!!))
    }

    @Test
    fun touchesNothingWhenTheLineChanged() {
        assertNull(LineBlock.restore("- [x] Otra\n".toByteArray(), 0, listOf("- [x] Uno"), listOf("- [ ] Uno")))
        val twice = "a\n- [x] Uno\n- [x] Uno\n".toByteArray()
        assertNull(LineBlock.restore(twice, 0, listOf("- [x] Uno"), listOf("- [ ] Uno")))
    }
}
