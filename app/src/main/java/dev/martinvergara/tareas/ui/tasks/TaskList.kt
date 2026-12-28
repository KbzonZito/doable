package dev.martinvergara.tareas.ui.tasks

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import dev.martinvergara.tareas.core.IndexedTask
import dev.martinvergara.tareas.settings.Density
import dev.martinvergara.tareas.settings.LocalAppSettings
import dev.martinvergara.tareas.ui.AddButtonSpace

/** What any list can do with a task. Provided by DoableApp, which owns the sheets. */
class TaskHandlers(
    val toggle: (IndexedTask) -> Unit,
    val open: (IndexedTask) -> Unit,
    val postpone: (IndexedTask) -> Unit,
    val more: (IndexedTask) -> Unit,
)

val LocalTaskHandlers = staticCompositionLocalOf { TaskHandlers({}, {}, {}, {}) }

/** Precomputed relations, so each row can show "2/5 subtasks" and "blocked". */
class TaskIndex(all: List<IndexedTask>) {
    private val children = all.filter { it.parentLine != null }.groupBy { it.notePath to it.parentLine!! }
    private val openIds = all.filter { it.task.isOpen }.mapNotNull { it.task.id }.toSet()

    fun context(t: IndexedTask): RowContext {
        val kids = children[t.notePath to t.line]
        return RowContext(
            subtasks = kids?.let { list -> list.count { !it.task.isOpen } to list.size },
            blocked = t.task.isOpen && t.task.dependsOn.any { it in openIds },
        )
    }
}

@Composable
fun rememberTaskIndex(all: List<IndexedTask>) = remember(all) { TaskIndex(all) }

fun LazyListScope.section(
    title: String?,
    tasks: List<IndexedTask>,
    index: TaskIndex,
    showNote: Boolean = true,
    showDate: Boolean = true,
    color: Color = Color.Unspecified,
    keyPrefix: String = title ?: "",
) {
    if (tasks.isEmpty()) return
    if (title != null) {
        item(key = "h:$keyPrefix") {
            Row(Modifier.animateItem().padding(start = 8.dp, top = 16.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = if (color == Color.Unspecified) MaterialTheme.colorScheme.primary else color)
                Text("  ${tasks.size}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    items(tasks, key = { "$keyPrefix:${it.key}" }) { t ->
        val handlers = LocalTaskHandlers.current
        TaskRow(
            item = t,
            onToggle = { handlers.toggle(t) },
            onOpen = { handlers.open(t) },
            onPostpone = { handlers.postpone(t) },
            onLongPress = { handlers.more(t) },
            context = index.context(t),
            showNote = showNote,
            showDate = showDate,
            modifier = Modifier.animateItem(),
        )
    }
}

/** A list that leaves room for the add button at the bottom. */
@Composable
fun TaskLazyColumn(modifier: Modifier = Modifier, content: LazyListScope.() -> Unit) {
    val compact = LocalAppSettings.current.density == Density.Compact
    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = AddButtonSpace),
        verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 8.dp),
        content = content,
    )
}
