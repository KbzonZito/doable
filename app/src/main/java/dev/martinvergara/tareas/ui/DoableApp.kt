package dev.martinvergara.tareas.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material3.FabPosition
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeFloatingActionButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import dev.martinvergara.tareas.R
import dev.martinvergara.tareas.settings.AppSettings
import dev.martinvergara.tareas.settings.Hand
import dev.martinvergara.tareas.settings.LocalAppSettings
import dev.martinvergara.tareas.ui.components.rememberTick
import dev.martinvergara.tareas.ui.home.BrowseScreen
import dev.martinvergara.tareas.ui.home.QuickAddSheet
import dev.martinvergara.tareas.ui.home.TodayScreen
import dev.martinvergara.tareas.ui.home.UpcomingScreen
import dev.martinvergara.tareas.ui.settings.SettingsScreen
import kotlinx.coroutines.launch

enum class Tab(val label: Int, val icon: ImageVector, val selectedIcon: ImageVector) {
    Today(R.string.tab_today, Icons.Outlined.Today, Icons.Filled.Today),
    Upcoming(R.string.tab_upcoming, Icons.Outlined.CalendarMonth, Icons.Filled.CalendarMonth),
    Browse(R.string.tab_browse, Icons.Outlined.Explore, Icons.Filled.Explore),
    Settings(R.string.tab_settings, Icons.Outlined.Settings, Icons.Filled.Settings),
}

private const val DURATION = 320

@Composable
fun DoableApp(onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit) {
    val settings = LocalAppSettings.current
    val tick = rememberTick()
    var tab by rememberSaveable { mutableStateOf(Tab.Today) }
    var addOpen by rememberSaveable { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val comingSoon = stringResource(R.string.coming_soon)
    val showComingSoon: () -> Unit = {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(comingSoon)
        }
    }

    // Back from any tab returns to Today before leaving the app (and plays the predictive animation)
    BackHandler(enabled = tab != Tab.Today) { tab = Tab.Today }

    Scaffold(
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { item ->
                    val selected = item == tab
                    NavigationBarItem(
                        selected = selected,
                        onClick = { if (!selected) { tick(); tab = item } },
                        icon = { Icon(if (selected) item.selectedIcon else item.icon, contentDescription = null) },
                        label = { Text(stringResource(item.label)) },
                    )
                }
            }
        },
        floatingActionButton = {
            AnimatedVisibility(
                visible = tab != Tab.Settings,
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
                Tab.Today -> TodayScreen(onConnectVault = showComingSoon)
                Tab.Upcoming -> UpcomingScreen()
                Tab.Browse -> BrowseScreen(onOpen = showComingSoon)
                Tab.Settings -> SettingsScreen(onUpdate = onUpdateSettings)
            }
        }
    }

    if (addOpen) {
        QuickAddSheet(
            onDismiss = { addOpen = false },
            onSave = { addOpen = false; showComingSoon() },
        )
    }
}
