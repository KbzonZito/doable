package dev.martinvergara.tareas.core

import dev.martinvergara.obsidian.EditResult
import dev.martinvergara.obsidian.LineEditor

/** Deshace una escritura: vuelve a poner las líneas originales donde la app dejó las suyas. */
object LineBlock {

    /**
     * Cambia el bloque [written] (las líneas que escribió la app en [line]) por [original].
     * Devuelve null si el bloque ya no está o aparece varias veces: entonces no se toca nada.
     */
    fun restore(bytes: ByteArray, line: Int, written: List<String>, original: List<String>): ByteArray? {
        if (written.isEmpty() || original.isEmpty()) return null
        val lines = LineEditor.lines(bytes)
        fun at(i: Int) = i >= 0 && i + written.size <= lines.size && lines.subList(i, i + written.size) == written
        val start = if (at(line)) line else lines.indices.filter { at(it) }.singleOrNull() ?: return null
        var current = bytes
        // De abajo hacia arriba, para que los números de línea sigan valiendo
        for (i in start + written.size - 1 downTo start + 1) {
            current = (LineEditor.replace(current, i, written[i - start], emptyList()) as? EditResult.Changed)?.bytes ?: return null
        }
        return (LineEditor.replace(current, start, written[0], original) as? EditResult.Changed)?.bytes
    }
}
