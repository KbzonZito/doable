package dev.martinvergara.tareas.ui.tasks

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import dev.martinvergara.obsidian.Priority
import dev.martinvergara.obsidian.Recurrence
import dev.martinvergara.obsidian.StatusType
import dev.martinvergara.obsidian.Task
import dev.martinvergara.tareas.R
import dev.martinvergara.tareas.core.IndexedTask
import dev.martinvergara.tareas.core.QuickAddParser
import dev.martinvergara.tareas.ui.dateLabel
import dev.martinvergara.tareas.ui.priorityColor
import dev.martinvergara.tareas.ui.priorityLabel
import dev.martinvergara.tareas.ui.recurrenceLabel
import dev.martinvergara.tareas.ui.timeLabel
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** What the detail sheet asks DoableApp to do. */
class DetailActions(
    val save: (IndexedTask, Task) -> Unit,
    val move: (IndexedTask, String) -> Unit,
    val delete: (IndexedTask) -> Unit,
    val addSubtask: (IndexedTask, Task) -> Unit,
    val openInObsidian: (IndexedTask) -> Unit,
    val focus: (IndexedTask) -> Unit,
)

private enum class DateField { Due, Scheduled, Start, Reminder }

/**
 * Every field of a task, in a bottom sheet so it stays within thumb reach. Changes are
 * written when you tap Save (one line of the note).
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TaskDetailSheet(
    item: IndexedTask,
    subtasks: List<IndexedTask>,
    notes: List<String>,
    actions: DetailActions,
    onToggleSubtask: (IndexedTask) -> Unit,
    onOpenSubtask: (IndexedTask) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var task by remember(item.key) { mutableStateOf(item.task) }
    var recurrenceText by remember(item.key) { mutableStateOf(item.task.recurrence.orEmpty()) }
    var picking by remember { mutableStateOf<DateField?>(null) }
    var pickingTimeFor by remember { mutableStateOf<LocalDate?>(null) }
    var movingNote by remember { mutableStateOf(false) }
    var newSubtask by remember(item.key) { mutableStateOf("") }
    val rule = recurrenceText.trim().takeIf { it.isNotEmpty() }?.let { Recurrence.parse(it) }
    val ruleInvalid = recurrenceText.isNotBlank() && rule == null

    fun edited() = task.copy(recurrence = rule?.let { recurrenceText.trim() })

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet) {
        Column(
            Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = task.description,
                onValueChange = { task = task.copy(description = it.replace("\n", " ")) },
                label = { Text(stringResource(R.string.field_title)) },
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            )

            // Status
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    ' ' to R.string.status_todo, '/' to R.string.status_doing,
                    'x' to R.string.status_done, '-' to R.string.status_cancelled,
                ).forEach { (status, label) ->
                    val selected = when (status) {
                        'x' -> task.statusType == StatusType.Done
                        '-' -> task.statusType == StatusType.Cancelled
                        '/' -> task.statusType == StatusType.InProgress
                        else -> task.statusType == StatusType.Todo
                    }
                    FilterChip(
                        selected = selected,
                        onClick = {
                            task = when (status) {
                                'x' -> task.copy(status = 'x', done = task.done ?: LocalDate.now(), cancelled = null)
                                '-' -> task.copy(status = '-', cancelled = task.cancelled ?: LocalDate.now(), done = null)
                                else -> task.copy(status = status, done = null, cancelled = null)
                            }
                        },
                        label = { Text(stringResource(label)) },
                    )
                }
            }

            // Priority
            Text(stringResource(R.string.field_priority), style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Priority.entries.sortedBy { it.rank }.forEach { p ->
                    FilterChip(
                        selected = task.priority == p,
                        onClick = { task = task.copy(priority = p) },
                        label = { Text(priorityLabel(p)) },
                        leadingIcon = if (p == Priority.None) null else ({
                            Icon(Icons.Outlined.Flag, null, tint = priorityColor(p), modifier = Modifier.size(18.dp))
                        }),
                    )
                }
            }

            // Dates
            Column {
                DateRow(Icons.Outlined.Event, stringResource(R.string.field_due), task.due?.let { dateLabel(it) }, { picking = DateField.Due }) { task = task.copy(due = null) }
                DateRow(Icons.Outlined.HourglassTop, stringResource(R.string.field_scheduled), task.scheduled?.let { dateLabel(it) }, { picking = DateField.Scheduled }) { task = task.copy(scheduled = null) }
                DateRow(Icons.Outlined.PlayArrow, stringResource(R.string.field_start), task.start?.let { dateLabel(it) }, { picking = DateField.Start }) { task = task.copy(start = null) }
                DateRow(
                    Icons.Outlined.Alarm, stringResource(R.string.field_reminder),
                    task.reminder?.let { "${dateLabel(it.toLocalDate())} ${timeLabel(it.toLocalTime())}" },
                    { picking = DateField.Reminder },
                ) { task = task.copy(reminder = null) }
            }

            RecurrenceField(
                text = recurrenceText,
                onChange = { recurrenceText = it },
                invalid = ruleInvalid,
                parsed = rule,
            )

            // Note
            ListItem(
                headlineContent = { Text(item.noteName) },
                supportingContent = { Text(item.notePath, style = MaterialTheme.typography.bodySmall) },
                leadingContent = { Icon(Icons.Outlined.Description, null) },
                trailingContent = {
                    TextButton(onClick = { movingNote = true }) {
                        Icon(Icons.Outlined.DriveFileMove, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.move))
                    }
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            )

            // Subtasks
            if (item.task.isOpen || subtasks.isNotEmpty()) {
                Text(stringResource(R.string.subtasks), style = MaterialTheme.typography.labelLarge)
                subtasks.forEach { sub ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { onOpenSubtask(sub) }) {
                        CheckCircle(checked = !sub.task.isOpen, priority = sub.task.priority, onClick = { onToggleSubtask(sub) })
                        Text(sub.task.title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    }
                }
                OutlinedTextField(
                    value = newSubtask,
                    onValueChange = { newSubtask = it },
                    placeholder = { Text(stringResource(R.string.add_subtask)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done, capitalization = KeyboardCapitalization.Sentences),
                    keyboardActions = KeyboardActions(onDone = {
                        if (newSubtask.isNotBlank()) {
                            val parsed = QuickAddParser.parse(newSubtask, LocalDateTime.now())
                            actions.addSubtask(item, parsed.toTask(LocalDate.now()))
                            newSubtask = ""
                        }
                    }),
                )
            }

            // Actions, at the bottom where the thumb is
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { actions.openInObsidian(item) }) {
                    Icon(Icons.Outlined.OpenInNew, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(stringResource(R.string.open_in_obsidian))
                }
                if (item.task.isOpen) {
                    OutlinedButton(onClick = { actions.focus(item) }) {
                        Icon(Icons.Outlined.PlayArrow, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(stringResource(R.string.focus))
                    }
                }
                OutlinedButton(onClick = { actions.delete(item) }) {
                    Icon(Icons.Outlined.Delete, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(stringResource(R.string.delete))
                }
            }
            Row(Modifier.fillMaxWidth().padding(bottom = 24.dp), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = { actions.save(item, edited()) },
                    enabled = !ruleInvalid && task.description.isNotBlank(),
                ) { Text(stringResource(R.string.save)) }
            }
        }
    }

    picking?.let { field ->
        val initial = when (field) {
            DateField.Due -> task.due
            DateField.Scheduled -> task.scheduled
            DateField.Start -> task.start
            DateField.Reminder -> task.reminder?.toLocalDate() ?: task.due
        }
        DatePickDialog(initial, onDismiss = { picking = null }) { day ->
            picking = null
            task = when (field) {
                DateField.Due -> task.copy(due = day, reminder = task.reminder?.let { if (it.toLocalDate() == task.due) day.atTime(it.toLocalTime()) else it })
                DateField.Scheduled -> task.copy(scheduled = day)
                DateField.Start -> task.copy(start = day)
                DateField.Reminder -> { pickingTimeFor = day; task }
            }
        }
    }
    pickingTimeFor?.let { day ->
        TimePickDialog(task.reminder?.toLocalTime() ?: LocalTime.of(9, 0), onDismiss = { pickingTimeFor = null }) { time ->
            pickingTimeFor = null
            task = task.copy(reminder = day.atTime(time))
        }
    }
    if (movingNote) {
        NotePickerDialog(notes, onDismiss = { movingNote = false }) { path ->
            movingNote = false
            actions.move(item, path)
        }
    }
}

@Composable
private fun DateRow(icon: ImageVector, label: String, value: String?, onClick: () -> Unit, onClear: () -> Unit) {
    ListItem(
        headlineContent = { Text(label) },
        supportingContent = { Text(value ?: stringResource(R.string.none), color = if (value == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary) },
        leadingContent = { Icon(icon, null) },
        trailingContent = if (value != null) ({ IconButton(onClick = onClear) { Icon(Icons.Outlined.Close, stringResource(R.string.clear)) } }) else null,
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clickable(onClick = onClick),
    )
}

@Composable
private fun RecurrenceField(text: String, onChange: (String) -> Unit, invalid: Boolean, parsed: Recurrence?) {
    var menu by remember { mutableStateOf(false) }
    val whenDone = parsed?.whenDone == true
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = text,
                onValueChange = onChange,
                label = { Text(stringResource(R.string.field_repeat)) },
                placeholder = { Text("every week on Monday") },
                leadingIcon = { Icon(Icons.Outlined.Repeat, null) },
                isError = invalid,
                singleLine = true,
                supportingText = {
                    when {
                        invalid -> Text(stringResource(R.string.repeat_invalid))
                        parsed != null -> Text(recurrenceLabel(parsed.toText()))
                        else -> Text(stringResource(R.string.repeat_hint))
                    }
                },
                modifier = Modifier.weight(1f).clickable { menu = true },
            )
            Box {
                TextButton(onClick = { menu = true }) { Text(stringResource(R.string.presets)) }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    listOf("every day", "every weekday", "every week", "every 2 weeks", "every month", "every year").forEach { preset ->
                        DropdownMenuItem(text = { Text(recurrenceLabel(preset)) }, onClick = { onChange(preset); menu = false })
                    }
                    DropdownMenuItem(text = { Text(stringResource(R.string.no_repeat)) }, onClick = { onChange(""); menu = false })
                }
            }
        }
        if (parsed != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.repeat_when_done), modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                Switch(
                    checked = whenDone,
                    onCheckedChange = { on -> onChange(parsed.copy(whenDone = on).toText()) },
                )
            }
        }
    }
}

@Composable
private fun Box(content: @Composable () -> Unit) = androidx.compose.foundation.layout.Box { content() }
