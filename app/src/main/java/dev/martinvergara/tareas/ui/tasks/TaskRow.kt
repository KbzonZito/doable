package dev.martinvergara.tareas.ui.tasks

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.martinvergara.obsidian.Priority
import dev.martinvergara.obsidian.StatusType
import dev.martinvergara.tareas.R
import dev.martinvergara.tareas.core.IndexedTask
import dev.martinvergara.tareas.settings.Density
import dev.martinvergara.tareas.settings.LocalAppSettings
import dev.martinvergara.tareas.ui.components.rememberTick
import dev.martinvergara.tareas.ui.dateLabel
import dev.martinvergara.tareas.ui.priorityColor
import dev.martinvergara.tareas.ui.recurrenceLabel
import dev.martinvergara.tareas.ui.timeLabel
import java.time.LocalDate

/** What a row needs to know about the rest of the index. */
data class RowContext(val subtasks: Pair<Int, Int>? = null, val blocked: Boolean = false)

/**
 * One task: round check (ringed with the priority color), title and a line of details.
 * Swipe right completes, swipe left postpones; tap opens the details, long press offers more.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TaskRow(
    item: IndexedTask,
    onToggle: () -> Unit,
    onOpen: () -> Unit,
    onPostpone: () -> Unit,
    modifier: Modifier = Modifier,
    context: RowContext = RowContext(),
    showNote: Boolean = true,
    showDate: Boolean = true,
    onLongPress: (() -> Unit)? = null,
) {
    val tick = rememberTick()
    val compact = LocalAppSettings.current.density == Density.Compact
    val state = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            when (value) {
                SwipeToDismissBoxValue.StartToEnd -> { tick(); onToggle() }
                SwipeToDismissBoxValue.EndToStart -> onPostpone()
                SwipeToDismissBoxValue.Settled -> Unit
            }
            // Always snap back: the list updates itself when the file changes
            false
        },
        positionalThreshold = { it * 0.35f },
    )
    SwipeToDismissBox(
        state = state,
        modifier = modifier,
        enableDismissFromEndToStart = item.task.isOpen,
        backgroundContent = { SwipeBackground(state.dismissDirection, item.task.isOpen) },
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(if (compact) 12.dp else 20.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .combinedClickable(onClick = onOpen, onLongClick = onLongPress)
                .padding(horizontal = 12.dp, vertical = if (compact) 6.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CheckCircle(
                checked = !item.task.isOpen,
                cancelled = item.task.statusType == StatusType.Cancelled,
                inProgress = item.task.statusType == StatusType.InProgress,
                priority = item.task.priority,
                onClick = { tick(); onToggle() },
            )
            Column(Modifier.weight(1f).padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    item.task.title.ifBlank { item.task.description },
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = if (compact) 1 else 3,
                    overflow = TextOverflow.Ellipsis,
                    textDecoration = if (item.task.isOpen) null else TextDecoration.LineThrough,
                    color = if (item.task.isOpen) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Details(item, context, showNote, showDate)
            }
        }
    }
}

@Composable
private fun SwipeBackground(direction: SwipeToDismissBoxValue, open: Boolean) {
    val (color, icon, alignment) = when (direction) {
        SwipeToDismissBoxValue.StartToEnd -> Triple(MaterialTheme.colorScheme.primary, Icons.Outlined.Check, Alignment.CenterStart)
        SwipeToDismissBoxValue.EndToStart -> Triple(MaterialTheme.colorScheme.tertiary, Icons.Outlined.Schedule, Alignment.CenterEnd)
        SwipeToDismissBoxValue.Settled -> Triple(Color.Transparent, null, Alignment.Center)
    }
    Box(
        Modifier.fillMaxSize().clip(RoundedCornerShape(20.dp)).background(color).padding(horizontal = 24.dp),
        contentAlignment = alignment,
    ) {
        if (icon != null) {
            Icon(
                icon,
                contentDescription = stringResource(
                    if (direction == SwipeToDismissBoxValue.StartToEnd) (if (open) R.string.action_done else R.string.action_reopen) else R.string.postpone,
                ),
                tint = if (direction == SwipeToDismissBoxValue.StartToEnd) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onTertiary,
            )
        }
    }
}

@Composable
fun CheckCircle(
    checked: Boolean,
    priority: Priority,
    onClick: () -> Unit,
    cancelled: Boolean = false,
    inProgress: Boolean = false,
) {
    val ring = priorityColor(priority).takeIf { it != Color.Unspecified } ?: MaterialTheme.colorScheme.outline
    val fill by animateColorAsState(
        when {
            checked -> MaterialTheme.colorScheme.primary
            inProgress -> ring.copy(alpha = 0.25f)
            else -> Color.Transparent
        },
        label = "check",
    )
    val scale by animateFloatAsState(if (checked) 1f else 0.9f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow), label = "checkScale")
    val description = stringResource(if (checked) R.string.action_reopen else R.string.action_done)
    Box(
        Modifier
            .size(48.dp)
            .clip(CircleShape)
            .combinedClickableCompat(onClick, Role.Checkbox)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(24.dp).scale(scale).clip(CircleShape).background(fill)
                .border(2.dp, if (checked) MaterialTheme.colorScheme.primary else ring, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (checked) {
                Icon(
                    if (cancelled) Icons.Outlined.Lock else Icons.Outlined.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
private fun Modifier.combinedClickableCompat(onClick: () -> Unit, role: Role) = this.combinedClickable(role = role, onClick = onClick)

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun Details(item: IndexedTask, context: RowContext, showNote: Boolean, showDate: Boolean) {
    val task = item.task
    val today = LocalDate.now()
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val items = buildList<@Composable () -> Unit> {
        val date = task.due ?: task.scheduled
        if (showDate && date != null) {
            val overdue = task.isOpen && task.due != null && task.due!!.isBefore(today)
            add { Meta(Icons.Outlined.Event, dateLabel(date, today), if (overdue) MaterialTheme.colorScheme.error else muted) }
        }
        task.reminder?.let { r ->
            val label = if (showDate && r.toLocalDate() == (task.due ?: task.scheduled)) timeLabel(r.toLocalTime()) else "${dateLabel(r.toLocalDate(), today)} ${timeLabel(r.toLocalTime())}"
            add { Meta(Icons.Outlined.Alarm, label, muted) }
        }
        task.recurrence?.let { rule -> add { Meta(Icons.Outlined.Repeat, recurrenceLabel(rule), muted) } }
        context.subtasks?.let { (done, total) -> add { Meta(Icons.Outlined.AccountTree, "$done/$total", muted) } }
        if (context.blocked) add { Meta(Icons.Outlined.Lock, stringResource(R.string.blocked), muted) }
        if (showNote) add { Meta(Icons.Outlined.Description, item.noteName, muted) }
        task.tags.forEach { tag -> add { Text("#$tag", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary) } }
    }
    if (items.isEmpty()) return
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        items.forEach { it() }
    }
}

@Composable
private fun Meta(icon: ImageVector, text: String?, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(14.dp))
        if (text != null) {
            Text(text, style = MaterialTheme.typography.labelMedium, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
