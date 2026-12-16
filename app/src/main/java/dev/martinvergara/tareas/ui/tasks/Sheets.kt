package dev.martinvergara.tareas.ui.tasks

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.NextWeek
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material.icons.outlined.Weekend
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.martinvergara.tareas.R
import dev.martinvergara.tareas.core.TaskViews
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.temporal.TemporalAdjusters

/** Postpone: tomorrow, this weekend, next week, pick a date, or no date. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PostponeSheet(onDismiss: () -> Unit, onPick: (LocalDate?) -> Unit) {
    var picking by remember { mutableStateOf(false) }
    val today = LocalDate.now()
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(bottom = 24.dp)) {
            Text(stringResource(R.string.postpone), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
            Option(Icons.Outlined.Today, stringResource(R.string.today)) { onPick(today) }
            Option(Icons.Outlined.WbSunny, stringResource(R.string.tomorrow)) { onPick(today.plusDays(1)) }
            val weekend = if (today.dayOfWeek == DayOfWeek.SATURDAY) today.plusDays(7) else today.with(TemporalAdjusters.next(DayOfWeek.SATURDAY))
            Option(Icons.Outlined.Weekend, stringResource(R.string.this_weekend)) { onPick(weekend) }
            Option(Icons.Outlined.NextWeek, stringResource(R.string.next_week)) { onPick(today.with(TemporalAdjusters.next(DayOfWeek.MONDAY))) }
            Option(Icons.Outlined.CalendarMonth, stringResource(R.string.pick_date)) { picking = true }
            Option(Icons.Outlined.EventBusy, stringResource(R.string.no_date)) { onPick(null) }
        }
    }
    if (picking) DatePickDialog(initial = today, onDismiss = { picking = false }, onPick = { picking = false; onPick(it) })
}

@Composable
private fun Option(icon: ImageVector, label: String, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(label) },
        leadingContent = { Icon(icon, contentDescription = null) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clickable(onClick = onClick).padding(horizontal = 8.dp),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DatePickDialog(initial: LocalDate?, onDismiss: () -> Unit, onPick: (LocalDate) -> Unit) {
    val state = rememberDatePickerState(
        initialSelectedDateMillis = (initial ?: LocalDate.now()).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                state.selectedDateMillis?.let { onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) } ?: onDismiss()
            }) { Text(stringResource(android.R.string.ok)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) } },
    ) { DatePicker(state) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimePickDialog(initial: LocalTime, onDismiss: () -> Unit, onPick: (LocalTime) -> Unit) {
    val state = rememberTimePickerState(initial.hour, initial.minute, android.text.format.DateFormat.is24HourFormat(LocalContext.current))
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = { onPick(LocalTime.of(state.hour, state.minute)) }) { Text(stringResource(android.R.string.ok)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) } },
        text = { TimePicker(state) },
    )
}

/** Choose a note of the vault (searchable), or type the name of a new one. */
@Composable
fun NotePickerDialog(notes: List<String>, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val filtered = remember(query, notes) {
        val q = TaskViews.normalize(query)
        notes.filter { q.isBlank() || q in TaskViews.normalize(it) }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.move_to_note)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(stringResource(R.string.search_or_new_note)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    if (query.isNotBlank() && filtered.none { it.removeSuffix(".md").equals(query.trim(), ignoreCase = true) }) {
                        item {
                            ListItem(
                                headlineContent = { Text(stringResource(R.string.new_note_named, query.trim())) },
                                leadingContent = { Icon(Icons.Outlined.Description, null) },
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                modifier = Modifier.clickable { onPick(query.trim()) },
                            )
                        }
                    }
                    items(filtered) { path ->
                        ListItem(
                            headlineContent = { Text(path.substringAfterLast('/').removeSuffix(".md")) },
                            supportingContent = { Text(path.substringBeforeLast('/', ""), style = MaterialTheme.typography.bodySmall) },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier.clickable { onPick(path) },
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) } },
    )
}
