package dev.martinvergara.tareas.ui.browse

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material.icons.outlined.ViewKanban
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.martinvergara.obsidian.Priority
import dev.martinvergara.tareas.R
import dev.martinvergara.tareas.core.Habits
import dev.martinvergara.tareas.core.IndexedTask
import dev.martinvergara.tareas.core.TaskViews
import dev.martinvergara.tareas.settings.Density
import dev.martinvergara.tareas.settings.LocalAppSettings
import dev.martinvergara.tareas.ui.components.rememberTick
import dev.martinvergara.tareas.ui.AddButtonSpace
import dev.martinvergara.tareas.ui.currentLocale
import dev.martinvergara.tareas.ui.firstDayOfWeek
import dev.martinvergara.tareas.ui.home.ConnectVault
import dev.martinvergara.tareas.ui.home.EmptyState
import dev.martinvergara.tareas.ui.home.Refreshable
import dev.martinvergara.tareas.ui.home.TabScreen
import dev.martinvergara.tareas.ui.longDateLabel
import dev.martinvergara.tareas.ui.priorityLabel
import dev.martinvergara.tareas.ui.recurrenceLabel
import dev.martinvergara.tareas.ui.tasks.LocalTaskHandlers
import dev.martinvergara.tareas.ui.tasks.TaskLazyColumn
import dev.martinvergara.tareas.ui.tasks.TaskRow
import dev.martinvergara.tareas.ui.tasks.rememberTaskIndex
import dev.martinvergara.tareas.ui.tasks.section
import dev.martinvergara.tareas.vault.Vault
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import kotlinx.coroutines.launch

/** Destinations inside the Browse tab. Strings so they survive process death in rememberSaveable. */
object BrowseRoute {
    const val MENU = "menu"
    const val SEARCH = "search"
    const val SOMEDAY = "someday"
    const val CALENDAR = "calendar"
    const val BOARD = "board"
    const val MATRIX = "matrix"
    const val NOTES = "notes"
    const val NOTE = "note:"
    const val TAGS = "tags"
    const val TAG = "tag:"
    const val HABITS = "habits"
    const val COMPLETED = "completed"

    /** One level up. */
    fun parent(route: String) = when {
        route.startsWith(NOTE) -> NOTES
        route.startsWith(TAG) -> TAGS
        else -> MENU
    }
}

private data class Entry(val route: String, val icon: ImageVector, val title: Int, val summary: Int)

private val entries = listOf(
    Entry(BrowseRoute.SEARCH, Icons.Outlined.Search, R.string.browse_search, R.string.browse_search_summary),
    Entry(BrowseRoute.SOMEDAY, Icons.Outlined.Inbox, R.string.browse_someday, R.string.browse_someday_summary),
    Entry(BrowseRoute.CALENDAR, Icons.Outlined.CalendarMonth, R.string.browse_calendar, R.string.browse_calendar_summary),
    Entry(BrowseRoute.BOARD, Icons.Outlined.ViewKanban, R.string.browse_kanban, R.string.browse_kanban_summary),
    Entry(BrowseRoute.MATRIX, Icons.Outlined.GridView, R.string.browse_matrix, R.string.browse_matrix_summary),
    Entry(BrowseRoute.NOTES, Icons.Outlined.Description, R.string.browse_notes, R.string.browse_notes_summary),
    Entry(BrowseRoute.TAGS, Icons.Outlined.Tag, R.string.browse_tags, R.string.browse_tags_summary),
    Entry(BrowseRoute.HABITS, Icons.Outlined.LocalFireDepartment, R.string.browse_habits, R.string.browse_habits_summary),
    Entry(BrowseRoute.COMPLETED, Icons.Outlined.DoneAll, R.string.browse_completed, R.string.browse_completed_summary),
)

@Composable
fun BrowseScreen(route: String, onNavigate: (String) -> Unit, onConnectVault: () -> Unit) {
    val state by Vault.state.collectAsStateWithLifecycle()
    AnimatedContent(
        targetState = route,
        transitionSpec = {
            val forward = initialState == BrowseRoute.MENU || (initialState == BrowseRoute.NOTES || initialState == BrowseRoute.TAGS) && targetState.contains(':')
            val dir = if (forward) 1 else -1
            (slideInHorizontally { dir * it / 5 } + fadeIn()) togetherWith (slideOutHorizontally { -dir * it / 5 } + fadeOut())
        },
        label = "browse",
    ) { current ->
        val back = { onNavigate(BrowseRoute.parent(current)) }
        when {
            current == BrowseRoute.MENU -> TabScreen(stringResource(R.string.tab_browse)) {
                if (state.loaded && !state.connected) ConnectVault(onConnectVault) else Menu(onNavigate)
            }
            current == BrowseRoute.SEARCH -> SearchScreen(back)
            current == BrowseRoute.SOMEDAY -> SimpleList(stringResource(R.string.browse_someday), back) { all ->
                TaskViews.someday(all).filter { it.parentLine == null }
            }
            current == BrowseRoute.CALENDAR -> CalendarScreen(back)
            current == BrowseRoute.BOARD -> BoardScreen(back)
            current == BrowseRoute.MATRIX -> MatrixScreen(back)
            current == BrowseRoute.NOTES -> NotesScreen(back) { onNavigate(BrowseRoute.NOTE + it) }
            current.startsWith(BrowseRoute.NOTE) -> {
                val path = current.removePrefix(BrowseRoute.NOTE)
                SimpleList(path.substringAfterLast('/').removeSuffix(".md"), back, showNote = false, indent = true) { all ->
                    all.filter { it.notePath == path }.sortedBy { it.line }
                }
            }
            current == BrowseRoute.TAGS -> TagsScreen(back) { onNavigate(BrowseRoute.TAG + it) }
            current.startsWith(BrowseRoute.TAG) -> {
                val tag = current.removePrefix(BrowseRoute.TAG)
                SimpleList("#$tag", back) { all -> TaskViews.withTag(all, tag) }
            }
            current == BrowseRoute.HABITS -> HabitsScreen(back)
            current == BrowseRoute.COMPLETED -> SimpleList(stringResource(R.string.browse_completed), back) { all -> TaskViews.completed(all).take(300) }
        }
    }
}

@Composable
private fun Menu(onNavigate: (String) -> Unit) {
    val compact = LocalAppSettings.current.density == Density.Compact
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier
                .widthIn(max = 640.dp)
                .fillMaxWidth()
                .fillMaxHeight()
                // Anchored to the bottom so the entries stay near the thumb
                .verticalScroll(rememberScrollState(), reverseScrolling = true)
                .padding(start = 12.dp, end = 12.dp, bottom = AddButtonSpace),
            verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 8.dp, Alignment.Bottom),
        ) {
            entries.forEach { entry ->
                Surface(
                    onClick = { onNavigate(entry.route) },
                    shape = RoundedCornerShape(if (compact) 16.dp else 24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    ListItem(
                        leadingContent = { Icon(entry.icon, contentDescription = null) },
                        headlineContent = { Text(stringResource(entry.title)) },
                        supportingContent = if (compact) null else ({ Text(stringResource(entry.summary)) }),
                        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    )
                }
            }
        }
    }
}

@Composable
private fun SimpleList(
    title: String,
    onBack: () -> Unit,
    showNote: Boolean = true,
    indent: Boolean = false,
    select: (List<IndexedTask>) -> List<IndexedTask>,
) {
    val state by Vault.state.collectAsStateWithLifecycle()
    val tasks = remember(state.tasks) { select(state.tasks) }
    val index = rememberTaskIndex(state.tasks)
    TabScreen(title, onBack) {
        Refreshable {
            if (tasks.isEmpty()) {
                EmptyState(Icons.Outlined.Inbox, stringResource(R.string.nothing_here), stringResource(R.string.nothing_here_body))
            } else if (indent) {
                // Note view: subtasks indented under their parent, like in the note
                val handlers = LocalTaskHandlers.current
                TaskLazyColumn {
                    items(tasks, key = { it.key }) { t ->
                        TaskRow(
                            item = t, onToggle = { handlers.toggle(t) }, onOpen = { handlers.open(t) },
                            onPostpone = { handlers.postpone(t) }, onLongPress = { handlers.more(t) },
                            context = index.context(t), showNote = false,
                            modifier = Modifier.animateItem().padding(start = (minOf(t.task.indent, 16) * 6).dp),
                        )
                    }
                }
            } else {
                TaskLazyColumn { section(null, tasks, index, showNote = showNote, keyPrefix = "list") }
            }
        }
    }
}

@Composable
private fun SearchScreen(onBack: () -> Unit) {
    val state by Vault.state.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    val results = remember(query, state.tasks) { TaskViews.search(state.tasks, query) }
    val index = rememberTaskIndex(state.tasks)
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    TabScreen(stringResource(R.string.browse_search), onBack) {
        Box(Modifier.weight(1f)) {
            TaskLazyColumn { section(null, results, index, keyPrefix = "search") }
        }
        // The search field sits at the bottom, by the thumb (and above the keyboard)
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text(stringResource(R.string.search_hint)) },
            leadingIcon = { Icon(Icons.Outlined.Search, null) },
            singleLine = true,
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier.fillMaxWidth().imePadding().padding(start = 16.dp, end = 16.dp, bottom = AddButtonSpace).focusRequester(focus),
        )
    }
}

@Composable
private fun CalendarScreen(onBack: () -> Unit) {
    val state by Vault.state.collectAsStateWithLifecycle()
    var month by rememberSaveable { mutableStateOf(YearMonth.now().toString()) }
    var selected by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    val ym = YearMonth.parse(month)
    val day = LocalDate.parse(selected)
    val counts = remember(state.tasks) {
        state.tasks.filter { it.task.isOpen }.mapNotNull { TaskViews.dateOf(it) }.groupingBy { it }.eachCount()
    }
    val index = rememberTaskIndex(state.tasks)
    val tasks = remember(state.tasks, selected) { TaskViews.onDay(state.tasks, day) }
    val locale = currentLocale()
    val firstDay = remember(locale) { firstDayOfWeek(locale) }
    val dayTitle = longDateLabel(day)
    val emptyText = stringResource(R.string.no_tasks_on, dayTitle)
    TabScreen(stringResource(R.string.browse_calendar), onBack) {
        TaskLazyColumn {
            item(key = "grid") {
                Column(Modifier.fillMaxWidth().widthIn(max = 560.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.IconButton(onClick = { month = ym.minusMonths(1).toString() }) {
                            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, stringResource(R.string.previous))
                        }
                        Text(
                            DateTimeFormatter.ofPattern("LLLL yyyy", locale).format(ym).replaceFirstChar { it.titlecase(locale) },
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                        )
                        androidx.compose.material3.IconButton(onClick = { month = ym.plusMonths(1).toString() }) {
                            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, stringResource(R.string.next))
                        }
                    }
                    Row {
                        (0L until 7L).map { firstDay.plus(it) }.forEach { d ->
                            Text(
                                d.getDisplayName(TextStyle.NARROW, locale),
                                Modifier.weight(1f),
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    val first = ym.atDay(1)
                    val offset = (first.dayOfWeek.value - firstDay.value + 7) % 7
                    val cells = offset + ym.lengthOfMonth()
                    val today = LocalDate.now()
                    for (week in 0 until (cells + 6) / 7) {
                        Row {
                            for (col in 0 until 7) {
                                val n = week * 7 + col - offset + 1
                                Box(Modifier.weight(1f).aspectRatio(1f).padding(2.dp), contentAlignment = Alignment.Center) {
                                    if (n in 1..ym.lengthOfMonth()) {
                                        val date = ym.atDay(n)
                                        val isSelected = date == day
                                        Column(
                                            Modifier.fillMaxSize().clip(CircleShape)
                                                .background(if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent)
                                                .then(if (date == today && !isSelected) Modifier.border(1.dp, MaterialTheme.colorScheme.primary, CircleShape) else Modifier)
                                                .clickable { selected = date.toString() },
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center,
                                        ) {
                                            Text(
                                                "$n",
                                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                                style = MaterialTheme.typography.bodyMedium,
                                            )
                                            val count = counts[date] ?: 0
                                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                                repeat(minOf(count, 3)) {
                                                    Box(
                                                        Modifier.size(4.dp).clip(CircleShape)
                                                            .background(if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (tasks.isEmpty()) {
                item(key = "empty") {
                    Text(
                        emptyText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
            section(dayTitle, tasks, index, showDate = false, keyPrefix = "day")
        }
    }
}

@Composable
private fun BoardScreen(onBack: () -> Unit) {
    val state by Vault.state.collectAsStateWithLifecycle()
    val settings = LocalAppSettings.current
    val scope = rememberCoroutineScope()
    val grouping = settings.boardGrouping
    val columns = remember(state.tasks, grouping) { TaskViews.board(state.tasks, grouping, LocalDate.now()) }
    val index = rememberTaskIndex(state.tasks)
    val handlers = LocalTaskHandlers.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val repository = remember { dev.martinvergara.tareas.settings.SettingsRepository(context) }
    TabScreen(stringResource(R.string.browse_kanban), onBack) {
        Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TaskViews.BoardGrouping.entries.forEach { g ->
                FilterChip(
                    selected = g == grouping,
                    onClick = { scope.launch { repository.update { it.copy(boardGrouping = g) } } },
                    label = {
                        Text(
                            stringResource(
                                when (g) {
                                    TaskViews.BoardGrouping.Status -> R.string.group_status
                                    TaskViews.BoardGrouping.Priority -> R.string.group_priority
                                    TaskViews.BoardGrouping.Tag -> R.string.group_tag
                                    TaskViews.BoardGrouping.Note -> R.string.group_note
                                },
                            ),
                        )
                    },
                )
            }
        }
        Text(
            stringResource(R.string.board_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize().padding(bottom = AddButtonSpace),
        ) {
            items(columns, key = { it.first }) { (name, tasks) ->
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.width(300.dp).fillMaxHeight(),
                ) {
                    Column(Modifier.padding(8.dp)) {
                        Text(
                            columnTitle(grouping, name) + "  ${tasks.size}",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(8.dp),
                        )
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(tasks, key = { it.key }) { t ->
                                TaskRow(
                                    item = t, onToggle = { handlers.toggle(t) }, onOpen = { handlers.open(t) },
                                    onPostpone = { handlers.postpone(t) }, onLongPress = { handlers.more(t) },
                                    context = index.context(t), showNote = grouping != TaskViews.BoardGrouping.Note,
                                    modifier = Modifier.animateItem(),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun columnTitle(grouping: TaskViews.BoardGrouping, name: String): String = when (grouping) {
    TaskViews.BoardGrouping.Status -> stringResource(
        when (name) {
            "todo" -> R.string.status_todo
            "doing" -> R.string.status_doing
            else -> R.string.status_done
        },
    )
    TaskViews.BoardGrouping.Priority -> priorityLabel(Priority.valueOf(name))
    TaskViews.BoardGrouping.Tag -> if (name.isEmpty()) stringResource(R.string.no_tag) else "#$name"
    TaskViews.BoardGrouping.Note -> name.substringAfterLast('/').removeSuffix(".md")
}

@Composable
private fun MatrixScreen(onBack: () -> Unit) {
    val state by Vault.state.collectAsStateWithLifecycle()
    val settings = LocalAppSettings.current
    val matrix = remember(state.tasks, settings.urgentDays) { TaskViews.matrix(state.tasks, LocalDate.now(), settings.urgentDays) }
    val index = rememberTaskIndex(state.tasks)
    TabScreen(stringResource(R.string.browse_matrix), onBack) {
        Text(
            stringResource(R.string.matrix_hint, settings.urgentDays),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
        )
        TaskLazyColumn {
            val titles = mapOf(
                TaskViews.Quadrant.DoFirst to R.string.quadrant_do,
                TaskViews.Quadrant.Schedule to R.string.quadrant_schedule,
                TaskViews.Quadrant.Delegate to R.string.quadrant_delegate,
                TaskViews.Quadrant.Eliminate to R.string.quadrant_eliminate,
            )
            TaskViews.Quadrant.entries.forEach { q ->
                val tasks = matrix[q].orEmpty()
                item(key = "q:$q") {
                    QuadrantHeader(q, titles[q]!!, tasks.size, Modifier.animateItem())
                }
                section(null, tasks, index, keyPrefix = q.name)
            }
        }
    }
}

@Composable
private fun QuadrantHeader(q: TaskViews.Quadrant, title: Int, count: Int, modifier: Modifier) {
    val (color, sub) = when (q) {
        TaskViews.Quadrant.DoFirst -> MaterialTheme.colorScheme.error to R.string.quadrant_do_sub
        TaskViews.Quadrant.Schedule -> MaterialTheme.colorScheme.primary to R.string.quadrant_schedule_sub
        TaskViews.Quadrant.Delegate -> MaterialTheme.colorScheme.tertiary to R.string.quadrant_delegate_sub
        TaskViews.Quadrant.Eliminate -> MaterialTheme.colorScheme.outline to R.string.quadrant_eliminate_sub
    }
    Row(modifier.padding(start = 8.dp, top = 16.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(8.dp))
        Column {
            Text("${stringResource(title)}  $count", style = MaterialTheme.typography.titleSmall, color = color)
            Text(stringResource(sub), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun NotesScreen(onBack: () -> Unit, onOpen: (String) -> Unit) {
    val state by Vault.state.collectAsStateWithLifecycle()
    val notes = remember(state.tasks) { TaskViews.byNote(state.tasks) }
    TabScreen(stringResource(R.string.browse_notes), onBack) {
        if (notes.isEmpty()) {
            EmptyState(Icons.Outlined.Description, stringResource(R.string.nothing_here), stringResource(R.string.nothing_here_body))
        } else {
            CountList(notes.map { (path, list) -> Triple(path, path.substringAfterLast('/').removeSuffix(".md"), path.substringBeforeLast('/', "")) to list.size }, onOpen)
        }
    }
}

@Composable
private fun TagsScreen(onBack: () -> Unit, onOpen: (String) -> Unit) {
    val state by Vault.state.collectAsStateWithLifecycle()
    val tags = remember(state.tasks) { TaskViews.tagCounts(state.tasks) }
    TabScreen(stringResource(R.string.browse_tags), onBack) {
        if (tags.isEmpty()) {
            EmptyState(Icons.Outlined.Tag, stringResource(R.string.no_tags), stringResource(R.string.no_tags_body))
        } else {
            CountList(tags.map { (tag, n) -> Triple(tag, "#$tag", "") to n }, onOpen)
        }
    }
}

@Composable
private fun CountList(rows: List<Pair<Triple<String, String, String>, Int>>, onOpen: (String) -> Unit) {
    LazyColumn(contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = AddButtonSpace), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items(rows, key = { it.first.first }) { (info, count) ->
            Surface(onClick = { onOpen(info.first) }, shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                ListItem(
                    headlineContent = { Text(info.second) },
                    supportingContent = if (info.third.isEmpty()) null else ({ Text(info.third) }),
                    trailingContent = { Text("$count", style = MaterialTheme.typography.labelLarge) },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                )
            }
        }
    }
}

@Composable
private fun HabitsScreen(onBack: () -> Unit) {
    val state by Vault.state.collectAsStateWithLifecycle()
    val today = LocalDate.now()
    val habits = remember(state.tasks) { Habits.habits(state.tasks, today) }
    val handlers = LocalTaskHandlers.current
    val tick = rememberTick()
    TabScreen(stringResource(R.string.browse_habits), onBack) {
        if (habits.isEmpty()) {
            EmptyState(Icons.Outlined.LocalFireDepartment, stringResource(R.string.no_habits), stringResource(R.string.no_habits_body))
            return@TabScreen
        }
        LazyColumn(contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = AddButtonSpace), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(habits, key = { it.current.key }) { habit ->
                Surface(
                    onClick = { handlers.open(habit.current) },
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.animateItem(),
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(habit.current.task.title, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    habit.current.task.recurrence?.let { recurrenceLabel(it) }.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Icon(Icons.Outlined.LocalFireDepartment, null, tint = if (habit.streak > 0) Color(0xFFF57C00) else MaterialTheme.colorScheme.outline)
                            Text("${habit.streak}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            val locale = currentLocale()
                            for (i in 6 downTo 0) {
                                val d = today.minusDays(i.toLong())
                                val done = d in habit.history
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(d.dayOfWeek.getDisplayName(TextStyle.NARROW, locale), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Box(
                                        Modifier.size(22.dp).clip(CircleShape)
                                            .background(if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (done) Icon(Icons.Outlined.Check, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onPrimary)
                                    }
                                }
                            }
                            Spacer(Modifier.weight(1f))
                            androidx.compose.material3.FilledTonalButton(
                                onClick = { tick(); handlers.toggle(habit.current) },
                                enabled = habit.current.task.isOpen,
                            ) { Text(stringResource(R.string.action_done)) }
                        }
                    }
                }
            }
        }
    }
}

