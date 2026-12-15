package dev.martinvergara.tareas.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.outlined.ViewKanban
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.martinvergara.tareas.R
import dev.martinvergara.tareas.settings.Density
import dev.martinvergara.tareas.settings.LocalAppSettings

/** Tab layout: only the title at the top; content leans toward the bottom, within thumb reach. */
@Composable
fun TabScreen(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 16.dp),
    ) {
        Text(
            title,
            style = MaterialTheme.typography.headlineLarge,
            modifier = Modifier.padding(top = 24.dp, bottom = 8.dp, start = 4.dp),
        )
        content()
    }
}

@Composable
private fun EmptyState(
    icon: ImageVector,
    title: String,
    body: String,
    action: (@Composable () -> Unit)? = null,
) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        Column(
            Modifier
                .widthIn(max = 420.dp)
                // Leaves room for the add button
                .padding(bottom = 112.dp),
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
fun TodayScreen(onConnectVault: () -> Unit) {
    TabScreen(stringResource(R.string.tab_today)) {
        EmptyState(
            icon = Icons.Outlined.TaskAlt,
            title = stringResource(R.string.today_empty_title),
            body = stringResource(R.string.today_empty_body),
            action = {
                FilledTonalButton(onClick = onConnectVault) { Text(stringResource(R.string.connect_vault)) }
            },
        )
    }
}

@Composable
fun UpcomingScreen() {
    TabScreen(stringResource(R.string.tab_upcoming)) {
        EmptyState(
            icon = Icons.Outlined.EventNote,
            title = stringResource(R.string.upcoming_empty_title),
            body = stringResource(R.string.upcoming_empty_body),
        )
    }
}

private data class BrowseEntry(val icon: ImageVector, val title: Int, val summary: Int)

private val browseEntries = listOf(
    BrowseEntry(Icons.Outlined.Inbox, R.string.browse_someday, R.string.browse_someday_summary),
    BrowseEntry(Icons.Outlined.CalendarMonth, R.string.browse_calendar, R.string.browse_calendar_summary),
    BrowseEntry(Icons.Outlined.ViewKanban, R.string.browse_kanban, R.string.browse_kanban_summary),
    BrowseEntry(Icons.Outlined.GridView, R.string.browse_matrix, R.string.browse_matrix_summary),
    BrowseEntry(Icons.Outlined.Description, R.string.browse_notes, R.string.browse_notes_summary),
    BrowseEntry(Icons.Outlined.Tag, R.string.browse_tags, R.string.browse_tags_summary),
)

@Composable
fun BrowseScreen(onOpen: () -> Unit) {
    val compact = LocalAppSettings.current.density == Density.Compact
    TabScreen(stringResource(R.string.tab_browse)) {
        Column(
            Modifier
                .weight(1f)
                .widthIn(max = 640.dp)
                .fillMaxWidth()
                .align(Alignment.CenterHorizontally)
                // Anchored to the bottom so the entries stay near the thumb
                .verticalScroll(rememberScrollState(), reverseScrolling = true)
                .padding(bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 8.dp, Alignment.Bottom),
        ) {
            browseEntries.forEach { entry ->
                Surface(
                    onClick = onOpen,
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
