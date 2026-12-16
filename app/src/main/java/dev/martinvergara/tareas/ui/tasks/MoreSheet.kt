package dev.martinvergara.tareas.ui.tasks

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.martinvergara.obsidian.Priority
import dev.martinvergara.obsidian.StatusType
import dev.martinvergara.obsidian.Task
import dev.martinvergara.tareas.R
import dev.martinvergara.tareas.core.IndexedTask
import dev.martinvergara.tareas.core.TaskViews
import dev.martinvergara.tareas.ui.priorityColor
import dev.martinvergara.tareas.ui.priorityLabel
import java.time.LocalDate

/**
 * Long press: the quick changes used by the board and the matrix (status, priority, urgent,
 * important), plus postpone, ignore the note and delete.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MoreSheet(
    item: IndexedTask,
    urgentDays: Int,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onPostpone: () -> Unit,
    onUpdate: (Task) -> Unit,
    onStatus: (Char) -> Unit,
    onDelete: () -> Unit,
    onIgnoreNote: () -> Unit,
) {
    val task = item.task
    val today = LocalDate.now()
    val urgent = TaskViews.isUrgent(item, today, urgentDays)
    val important = TaskViews.isImportant(item)
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                task.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
            )
            FlowRow(Modifier.padding(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(' ' to R.string.status_todo, '/' to R.string.status_doing, 'x' to R.string.status_done).forEach { (status, label) ->
                    val selected = when (status) {
                        '/' -> task.statusType == StatusType.InProgress
                        'x' -> task.statusType == StatusType.Done
                        else -> task.statusType == StatusType.Todo
                    }
                    FilterChip(selected = selected, onClick = { if (!selected) onStatus(status) }, label = { Text(stringResource(label)) })
                }
            }
            FlowRow(Modifier.padding(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Priority.entries.sortedBy { it.rank }.forEach { p ->
                    FilterChip(
                        selected = task.priority == p,
                        onClick = { onUpdate(task.copy(priority = p)) },
                        label = { Text(priorityLabel(p)) },
                        leadingIcon = if (p == Priority.None) null else ({ Icon(Icons.Outlined.Flag, null, Modifier.size(18.dp), tint = priorityColor(p)) }),
                    )
                }
            }
            Row(
                Icons.Outlined.Star,
                stringResource(if (important) R.string.make_not_important else R.string.make_important),
            ) { onUpdate(task.copy(priority = if (important) Priority.None else Priority.High)) }
            Row(
                Icons.Outlined.Bolt,
                stringResource(if (urgent) R.string.make_not_urgent else R.string.make_urgent),
            ) {
                onUpdate(
                    if (urgent) {
                        task.copy(due = today.plusDays(urgentDays + 1L), scheduled = null)
                    } else {
                        task.copy(due = today)
                    },
                )
            }
            Row(Icons.Outlined.HourglassTop, stringResource(if (task.statusType == StatusType.InProgress) R.string.status_todo else R.string.status_doing)) {
                onStatus(if (task.statusType == StatusType.InProgress) ' ' else '/')
            }
            Row(Icons.Outlined.Schedule, stringResource(R.string.postpone), onPostpone)
            Row(Icons.Outlined.Edit, stringResource(R.string.edit), onOpen)
            Row(Icons.Outlined.VisibilityOff, stringResource(R.string.ignore_note, item.noteName), onIgnoreNote)
            Row(Icons.Outlined.Delete, stringResource(R.string.delete), onDelete)
        }
    }
}

@Composable
private fun Row(icon: ImageVector, label: String, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(label) },
        leadingContent = { Icon(icon, null) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clickable(onClick = onClick).padding(horizontal = 8.dp),
    )
}
