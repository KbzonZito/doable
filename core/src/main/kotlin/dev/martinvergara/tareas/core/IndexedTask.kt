package dev.martinvergara.tareas.core

import dev.martinvergara.obsidian.Task
import dev.martinvergara.obsidian.TaskFormat

/**
 * Una tarea encontrada en la bóveda. [raw] es la línea tal como estaba al leerla: se usa para
 * comprobar, antes de escribir, que nadie la cambió (ver LineEditor).
 */
data class IndexedTask(
    val notePath: String,
    val line: Int,
    val raw: String,
    val task: Task,
    /** Línea de la tarea madre, si esta es una subtarea. */
    val parentLine: Int? = null,
) {
    /** Clave estable mientras la línea no cambie de contenido. */
    val key: String get() = "$notePath\u0000$line\u0000${raw.hashCode()}"

    /** Nombre de la nota sin carpeta ni extensión. */
    val noteName: String get() = notePath.substringAfterLast('/').removeSuffix(".md")
}

object NoteParser {
    private val LIST_ITEM = Regex("""^[ \t>]*(?:[-*+]|\d{1,9}[.)]) """)
    private val FENCE = Regex("""^[ \t>]*(```|~~~)""")

    /** Todas las tareas de una nota, con la relación madre → subtarea según la sangría. */
    fun parse(notePath: String, text: String): List<IndexedTask> {
        val lines = text.split("\r\n", "\r", "\n")
        val result = mutableListOf<IndexedTask>()
        // Tareas abiertas en el bloque de lista actual: (sangría, línea)
        val stack = ArrayDeque<Pair<Int, Int>>()
        var inFence = false
        var inFrontmatter = lines.firstOrNull() == "---"
        lines.forEachIndexed { index, line ->
            if (inFrontmatter) {
                if (index > 0 && (line == "---" || line == "...")) inFrontmatter = false
                return@forEachIndexed
            }
            if (FENCE.containsMatchIn(line)) {
                inFence = !inFence
                stack.clear()
                return@forEachIndexed
            }
            if (inFence) return@forEachIndexed
            if (!LIST_ITEM.containsMatchIn(line)) {
                // Una línea que no es de lista (y no está vacía) corta el bloque
                if (line.isNotBlank() && !line.startsWith(" ") && !line.startsWith("\t")) stack.clear()
                return@forEachIndexed
            }
            val task = TaskFormat.parse(line)
            val indent = indentOf(line)
            while (stack.isNotEmpty() && stack.last().first >= indent) stack.removeLast()
            if (task != null) {
                result += IndexedTask(notePath, index, line, task, stack.lastOrNull()?.second)
                stack.addLast(indent to index)
            }
        }
        return result
    }

    private fun indentOf(line: String): Int =
        line.takeWhile { it == ' ' || it == '\t' || it == '>' }.filter { it != '>' }.sumOf { if (it == '\t') 4L else 1L }.toInt()
}

/** Qué notas se leen. Las rutas son relativas a la bóveda, con `/`. */
data class VaultFilter(
    val excludedFolders: Set<String> = DEFAULT_EXCLUDED,
    val ignoredNotes: Set<String> = emptySet(),
) {
    fun includes(path: String): Boolean {
        if (!path.endsWith(".md", ignoreCase = true)) return false
        if (path in ignoredNotes) return false
        if (isConflictCopy(path)) return false
        val parts = path.split('/')
        if (parts.dropLast(1).any { it.startsWith(".") }) return false
        return excludedFolders.none { folder ->
            val clean = folder.trim('/')
            clean.isNotEmpty() && (path == clean || path.startsWith("$clean/"))
        }
    }

    companion object {
        val DEFAULT_EXCLUDED = setOf("30_Resourses", "40_Archive", "Excalidraw", "Extras")

        /** Copias que crea Obsidian Sync al chocar dos versiones: sus tareas saldrían duplicadas. */
        fun isConflictCopy(path: String): Boolean {
            val name = path.substringAfterLast('/')
            return name.contains("(conflicted copy", ignoreCase = true) || name.contains("(Conflicted copy", ignoreCase = true) ||
                Regex("""\(conflict(ed)? [^)]*\)\.md$""", RegexOption.IGNORE_CASE).containsMatchIn(name)
        }
    }
}
