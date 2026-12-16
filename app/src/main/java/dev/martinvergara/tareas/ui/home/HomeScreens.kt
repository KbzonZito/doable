package dev.martinvergara.tareas.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.martinvergara.tareas.R
import dev.martinvergara.tareas.core.TaskViews
import dev.martinvergara.tareas.ui.longDateLabel
import dev.martinvergara.tareas.ui.tasks.TaskLazyColumn
import dev.martinvergara.tareas.ui.tasks.rememberTaskIndex
import dev.martinvergara.tareas.ui.tasks.section
import dev.martinvergara.tareas.vault.Vault
import java.time.LocalDate
import kotlinx.coroutines.launch

/** Tab layout: only the title at the top; content leans toward the bottom, within thumb reach. */
@Composable
fun TabScreen(title: String, onBack: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.padding(top = 16.dp, bottom = 4.dp, start = if (onBack == null) 20.dp else 8.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back)) }
            }
            Text(title, style = MaterialTheme.typography.headlineLarge, maxLines = 1)
        }
        content()
    }
}

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    body: String,
    action: (@Composable () -> Unit)? = null,
) {
    Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), contentAlignment = Alignment.BottomCenter) {
        Column(
            Modifier
                .widthIn(max = 420.dp)
                .padding(start = 24.dp, end = 24.dp, bottom = 112.dp, top = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(24.dp).size(40.dp),
                )
            }
            Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
            Text(
                body,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (action != null) {
                Spacer(Modifier.height(4.dp))
                action()
            }
        }
    }
}

@Composable
fun ConnectVault(onConnectVault: () -> Unit) {
    EmptyState(
        icon = Icons.Outlined.FolderOpen,
        title = stringResource(R.string.connect_title),
        body = stringResource(R.string.connect_body),
        action = { FilledTonalButton(onClick = onConnectVault) { Text(stringResource(R.string.connect_vault)) } },
    )
}

/** Pull down to read the vault again. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Refreshable(content: @Composable () -> Unit) {
    val state by Vault.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    PullToRefreshBox(isRefreshing = state.scanning, onRefresh = { scope.launch { Vault.scan() } }, modifier = Modifier.fillMaxSize()) {
        content()
    }
}

@Composable
fun TodayScreen(onConnectVault: () -> Unit) {
    val state by Vault.state.collectAsStateWithLifecycle()
    TabScreen(stringResource(R.string.tab_today)) {
        when {
            !state.loaded -> Unit
            !state.connected -> ConnectVault(onConnectVault)
            else -> {
                val today = LocalDate.now()
                val view = TaskViews.today(state.tasks, today)
                val index = rememberTaskIndex(state.tasks)
                val overdueTitle = stringResource(R.string.overdue)
                val todayTitle = longDateLabel(today)
                val doneTitle = stringResource(R.string.done_today)
                val errorColor = MaterialTheme.colorScheme.error
                Refreshable {
                    if (view.overdue.isEmpty() && view.today.isEmpty() && view.doneToday.isEmpty()) {
                        EmptyState(
                            Icons.Outlined.CheckCircle,
                            stringResource(R.string.today_clear_title),
                            stringResource(R.string.today_clear_body),
                        )
                    } else {
                        TaskLazyColumn {
                            section(overdueTitle, view.overdue, index, color = errorColor, keyPrefix = "overdue")
                            section(todayTitle, view.today, index, showDate = false, keyPrefix = "today")
                            section(doneTitle, view.doneToday, index, keyPrefix = "done")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun UpcomingScreen(onConnectVault: () -> Unit) {
    val state by Vault.state.collectAsStateWithLifecycle()
    TabScreen(stringResource(R.string.tab_upcoming)) {
        when {
            !state.loaded -> Unit
            !state.connected -> ConnectVault(onConnectVault)
            else -> {
                val (soon, later) = TaskViews.upcoming(state.tasks, LocalDate.now())
                val index = rememberTaskIndex(state.tasks)
                val titles = soon.keys.associateWith { longDateLabel(it) }
                val laterTitle = stringResource(R.string.later)
                Refreshable {
                    if (soon.isEmpty() && later.isEmpty()) {
                        EmptyState(Icons.Outlined.EventNote, stringResource(R.string.upcoming_empty_title), stringResource(R.string.upcoming_empty_body))
                    } else {
                        TaskLazyColumn {
                            soon.forEach { (day, tasks) -> section(titles.getValue(day), tasks, index, showDate = false, keyPrefix = day.toString()) }
                            section(laterTitle, later, index, keyPrefix = "later")
                        }
                    }
                }
            }
        }
    }
}

