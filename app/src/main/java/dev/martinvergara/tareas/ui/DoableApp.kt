package dev.martinvergara.tareas.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FabPosition
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeFloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.CompositionLocalProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.martinvergara.tareas.R
import dev.martinvergara.tareas.core.IndexedTask
import dev.martinvergara.tareas.core.TaskViews
import dev.martinvergara.tareas.settings.Hand
import dev.martinvergara.tareas.settings.LocalAppSettings
import dev.martinvergara.tareas.settings.SettingsRepository
import dev.martinvergara.tareas.settings.StartTab
import dev.martinvergara.tareas.ui.browse.BrowseRoute
import dev.martinvergara.tareas.ui.browse.BrowseScreen
import dev.martinvergara.tareas.ui.components.rememberTick
import dev.martinvergara.tareas.ui.focus.FocusScreen
import dev.martinvergara.tareas.ui.home.QuickAddSheet
import dev.martinvergara.tareas.ui.home.TodayScreen
import dev.martinvergara.tareas.ui.home.UpcomingScreen
import dev.martinvergara.tareas.ui.settings.SettingsScreen
import dev.martinvergara.tareas.ui.tasks.DetailActions
import dev.martinvergara.tareas.ui.tasks.LocalTaskHandlers
import dev.martinvergara.tareas.ui.tasks.MoreSheet
import dev.martinvergara.tareas.ui.tasks.PostponeSheet
import dev.martinvergara.tareas.ui.tasks.TaskDetailSheet
import dev.martinvergara.tareas.ui.tasks.TaskHandlers
import dev.martinvergara.tareas.vault.Undo
import dev.martinvergara.tareas.vault.Vault
import dev.martinvergara.tareas.vault.VaultEvent
import kotlinx.coroutines.launch

enum class Tab(val label: Int, val icon: ImageVector, val selectedIcon: ImageVector) {
    Today(R.string.tab_today, Icons.Outlined.Today, Icons.Filled.Today),
    Upcoming(R.string.tab_upcoming, Icons.Outlined.CalendarMonth, Icons.Filled.CalendarMonth),
    Browse(R.string.tab_browse, Icons.Outlined.Explore, Icons.Filled.Explore),
    Settings(R.string.tab_settings, Icons.Outlined.Settings, Icons.Filled.Settings),
}

private const val DURATION = 320

/** Identifies a task across rescans: the sheets keep pointing at it after the file changes. */
private data class TaskRef(val path: String, val raw: String, val line: Int)

private fun IndexedTask.ref() = TaskRef(notePath, raw, line)

@Composable
fun DoableApp(openQuickAdd: Boolean = false, onQuickAddConsumed: () -> Unit = {}) {
    val settings = LocalAppSettings.current
    val context = LocalContext.current
    val resources = LocalResources.current
    val repository = remember { SettingsRepository(context) }
    val state by Vault.state.collectAsStateWithLifecycle()
    val tick = rememberTick()
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    val startTab = when (settings.startTab) {
        StartTab.Today -> Tab.Today
        StartTab.Upcoming -> Tab.Upcoming
        StartTab.Browse -> Tab.Browse
    }
    var tab by rememberSaveable { mutableStateOf(startTab) }
    var browseRoute by rememberSaveable { mutableStateOf(BrowseRoute.MENU) }
    var addOpen by rememberSaveable { mutableStateOf(false) }
    var detail by remember { mutableStateOf<TaskRef?>(null) }
    var postponing by remember { mutableStateOf<TaskRef?>(null) }
    var more by remember { mutableStateOf<TaskRef?>(null) }
    var focusing by remember { mutableStateOf<TaskRef?>(null) }
    var conflict by remember { mutableStateOf<VaultEvent.Conflict?>(null) }

    LaunchedEffect(openQuickAdd) {
        if (openQuickAdd) {
            addOpen = true
            onQuickAddConsumed()
        }
    }

    fun current(ref: TaskRef?): IndexedTask? = ref?.let { Vault.find(it.path, it.raw, it.line) }

    // Messages from the vault: conflicts, deletions to undo, errors
    val deletedText = stringResource(R.string.task_deleted)
    val completedText = stringResource(R.string.task_completed)
    val undoFailedText = stringResource(R.string.undo_failed)
    val undoText = stringResource(R.string.undo)
    val failedText = stringResource(R.string.write_failed)
    fun offerUndo(message: String, undo: Undo) {
        // The newest change is the one worth undoing: it replaces the message on screen
        snackbar.currentSnackbarData?.dismiss()
        scope.launch {
            val result = snackbar.showSnackbar(message, undoText, duration = SnackbarDuration.Long)
            if (result == SnackbarResult.ActionPerformed) Vault.undo(undo)
        }
    }
    LaunchedEffect(Unit) {
        Vault.events.collect { event ->
            when (event) {
                is VaultEvent.Conflict -> conflict = event
                is VaultEvent.Deleted -> offerUndo(deletedText, event.undo)
                is VaultEvent.Completed -> offerUndo(completedText, event.undo)
                is VaultEvent.Postponed -> offerUndo(
                    event.day?.let { resources.getString(R.string.task_postponed, dateLabel(resources, it)) } ?: resources.getString(R.string.task_no_date),
                    event.undo,
                )
                is VaultEvent.UndoFailed -> scope.launch { snackbar.showSnackbar(undoFailedText) }
                is VaultEvent.Failed -> scope.launch { snackbar.showSnackbar("$failedText ${event.message}") }
            }
        }
    }

    // Picking the vault folder
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    val pickVault = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
        if (uri != null) {
            context.contentResolver.takePersistableUriPermission(
                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
            scope.launch {
                repository.update { it.copy(vaultUri = uri.toString(), onboarded = true) }
                Vault.reset()
                Vault.scan()
            }
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    val connectVault: () -> Unit = { pickVault.launch(null) }

    // Back: inside Browse goes up a level; elsewhere returns to the start tab before leaving
    BackHandler(enabled = tab == Tab.Browse && browseRoute != BrowseRoute.MENU) { browseRoute = BrowseRoute.parent(browseRoute) }
    BackHandler(enabled = tab != startTab && !(tab == Tab.Browse && browseRoute != BrowseRoute.MENU)) { tab = startTab }

    val handlers = remember {
        TaskHandlers(
            toggle = { t -> scope.launch { Vault.toggle(t) } },
            open = { t -> detail = t.ref() },
            postpone = { t -> postponing = t.ref() },
            more = { t -> tick(); more = t.ref() },
        )
    }

    CompositionLocalProvider(LocalTaskHandlers provides handlers) {
        Scaffold(
            bottomBar = {
                Column {
                    SyncBanner(state.pendingUpload, visible = state.connected && tab != Tab.Settings) {
                        Vault.obsidianIntent(settings)?.let { intent ->
                            runCatching { context.startActivity(intent) }
                            Vault.markOpenedObsidian()
                        }
                    }
                    NavigationBar {
                        Tab.entries.forEach { item ->
                            val selected = item == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    tick()
                                    if (selected && item == Tab.Browse) browseRoute = BrowseRoute.MENU
                                    tab = item
                                },
                                icon = { Icon(if (selected) item.selectedIcon else item.icon, contentDescription = null) },
                                label = { Text(stringResource(item.label)) },
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                AnimatedVisibility(
                    visible = tab != Tab.Settings && state.connected,
                    enter = scaleIn(spring(Spring.DampingRatioMediumBouncy)) + fadeIn(),
                    exit = scaleOut() + fadeOut(),
                ) {
                    LargeFloatingActionButton(onClick = { tick(); addOpen = true }) {
                        Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.add_task))
                    }
                }
            },
            // The add button sits under the thumb of the hand that holds the phone
            floatingActionButtonPosition = if (settings.hand == Hand.Right) FabPosition.End else FabPosition.Start,
            snackbarHost = { SnackbarHost(snackbar) },
        ) { padding ->
            AnimatedContent(
                targetState = tab,
                modifier = Modifier.fillMaxSize().padding(padding),
                // Slides in the direction of the tab you tapped, like turning a page
                transitionSpec = {
                    val direction = if (targetState.ordinal > initialState.ordinal) 1 else -1
                    (slideInHorizontally(tween(DURATION, easing = FastOutSlowInEasing)) { direction * it / 6 } +
                        fadeIn(tween(DURATION))) togetherWith
                        (slideOutHorizontally(tween(DURATION, easing = FastOutSlowInEasing)) { -direction * it / 6 } +
                            fadeOut(tween(DURATION / 2)))
                },
                label = "tab",
            ) { current ->
                when (current) {
                    Tab.Today -> TodayScreen(onConnectVault = connectVault)
                    Tab.Upcoming -> UpcomingScreen(onConnectVault = connectVault)
                    Tab.Browse -> BrowseScreen(browseRoute, onNavigate = { browseRoute = it }, onConnectVault = connectVault)
                    Tab.Settings -> SettingsScreen(onPickVault = connectVault)
                }
            }
        }

        if (addOpen) {
            QuickAddSheet(
                onDismiss = { addOpen = false },
                onSave = { entry -> scope.launch { Vault.create(entry.task, entry.note) } },
            )
        }

        val detailTask = current(detail)
        // The task disappeared (saved, moved, deleted or changed outside): close its sheet
        LaunchedEffect(detailTask, detail, state.scanning) { if (detail != null && detailTask == null && !state.scanning) detail = null }
        detailTask?.let { item ->
            TaskDetailSheet(
                item = item,
                subtasks = TaskViews.subtasks(state.tasks, item),
                notes = state.notes,
                actions = DetailActions(
                    save = { t, edited -> detail = null; scope.launch { Vault.update(t, edited) } },
                    move = { t, path -> detail = null; scope.launch { Vault.move(t, path) } },
                    delete = { t -> detail = null; scope.launch { Vault.delete(t) } },
                    addSubtask = { t, sub -> scope.launch { Vault.addSubtask(t, sub) } },
                    openInObsidian = { t -> Vault.obsidianIntent(settings, t.notePath)?.let { runCatching { context.startActivity(it) } } },
                    focus = { t -> detail = null; focusing = t.ref() },
                ),
                onToggleSubtask = { sub -> scope.launch { Vault.toggle(sub) } },
                onOpenSubtask = { sub -> detail = sub.ref() },
                onDismiss = { detail = null },
            )
        }

        current(postponing)?.let { item ->
            PostponeSheet(onDismiss = { postponing = null }) { day ->
                postponing = null
                scope.launch { Vault.postpone(item, day) }
            }
        }

        current(more)?.let { item ->
            MoreSheet(
                item = item,
                urgentDays = settings.urgentDays,
                onDismiss = { more = null },
                onOpen = { more = null; detail = item.ref() },
                onPostpone = { more = null; postponing = item.ref() },
                onUpdate = { updated -> more = null; scope.launch { Vault.update(item, updated) } },
                onStatus = { status -> more = null; scope.launch { Vault.setStatus(item, status) } },
                onDelete = { more = null; scope.launch { Vault.delete(item) } },
                onIgnoreNote = {
                    more = null
                    scope.launch {
                        repository.update { it.copy(ignoredNotes = it.ignoredNotes + item.notePath) }
                        Vault.scan()
                    }
                },
            )
        }

        current(focusing)?.let { item ->
            FocusScreen(
                task = item,
                onComplete = { focusing = null; scope.launch { Vault.complete(item, offerUndo = true) } },
                onDismiss = { focusing = null },
            )
        }

        conflict?.let { c ->
            AlertDialog(
                onDismissRequest = { conflict = null },
                title = { Text(stringResource(R.string.conflict_title)) },
                text = {
                    Text(stringResource(R.string.conflict_body, c.task.noteName) + "\n\n" + c.wanted.joinToString("\n"))
                },
                confirmButton = {
                    if (c.wanted.isNotEmpty()) {
                        TextButton(onClick = { conflict = null; scope.launch { Vault.keepMine(c) } }) { Text(stringResource(R.string.conflict_keep_mine)) }
                    }
                },
                dismissButton = { TextButton(onClick = { conflict = null }) { Text(stringResource(R.string.conflict_keep_theirs)) } },
            )
        }
    }
}

/** "3 changes not uploaded yet · Open Obsidian": Obsidian only syncs on Android while it is open. */
@Composable
private fun SyncBanner(count: Int, visible: Boolean, onOpenObsidian: () -> Unit) {
    AnimatedVisibility(visible = visible && count > 0, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
        Surface(color = MaterialTheme.colorScheme.secondaryContainer) {
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 2.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.CloudUpload, null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                Text(
                    pluralStringResource(R.plurals.pending_upload, count, count),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.weight(1f).padding(start = 12.dp),
                )
                TextButton(onClick = onOpenObsidian) { Text(stringResource(R.string.open_obsidian)) }
            }
        }
    }
}

