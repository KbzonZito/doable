package dev.martinvergara.tareas.ui.settings

import android.content.Context
import android.content.Intent
import android.os.PowerManager
import android.net.Uri
import android.provider.Settings
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import dev.martinvergara.tareas.BuildConfig
import dev.martinvergara.tareas.R
import dev.martinvergara.tareas.reminders.Notifications
import dev.martinvergara.tareas.reminders.ReminderDelay
import dev.martinvergara.tareas.reminders.ReminderScheduler
import dev.martinvergara.tareas.reminders.snoozeLabel
import dev.martinvergara.tareas.settings.Accent
import dev.martinvergara.tareas.settings.AppSettings
import dev.martinvergara.tareas.settings.Density
import dev.martinvergara.tareas.settings.Hand
import dev.martinvergara.tareas.settings.LocalAppSettings
import dev.martinvergara.tareas.settings.SettingsRepository
import dev.martinvergara.tareas.settings.StartTab
import dev.martinvergara.tareas.settings.ThemeMode
import dev.martinvergara.tareas.ui.components.rememberTick
import dev.martinvergara.tareas.ui.home.TabScreen
import dev.martinvergara.tareas.ui.tasks.TimePickDialog
import dev.martinvergara.tareas.ui.theme.supportsDynamicColor
import dev.martinvergara.tareas.ui.timeLabel
import dev.martinvergara.tareas.vault.Vault
import java.text.DateFormat
import java.time.LocalTime
import java.util.Date
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(onPickVault: () -> Unit) {
    val settings = LocalAppSettings.current
    val context = LocalContext.current
    val repository = remember { SettingsRepository(context) }
    val scope = rememberCoroutineScope()
    val tick = rememberTick()
    val vault by Vault.state.collectAsStateWithLifecycle()
    val update: ((AppSettings) -> AppSettings) -> Unit = { tick(); scope.launch { repository.update(it) } }
    // Changing what is read needs a rescan
    val updateAndScan: ((AppSettings) -> AppSettings) -> Unit = { t -> tick(); scope.launch { repository.update(t); Vault.scan() } }
    var editingInbox by remember { mutableStateOf(false) }
    var addingFolder by remember { mutableStateOf(false) }
    var pickingSummary by remember { mutableStateOf(false) }

    // Permissions can change in system settings while the app is in the background
    var exactAlarms by remember { mutableStateOf(ReminderScheduler.canScheduleExact(context)) }
    var notifications by remember { mutableStateOf(Notifications.canPost(context)) }
    var lateMinutes by remember { mutableStateOf(ReminderDelay.lastMinutes(context)) }
    var batteryLimited by remember { mutableStateOf(isBatteryLimited(context)) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            exactAlarms = ReminderScheduler.canScheduleExact(context)
            notifications = Notifications.canPost(context)
            lateMinutes = ReminderDelay.lastMinutes(context)
            batteryLimited = isBatteryLimited(context)
        }
    }

    TabScreen(stringResource(R.string.tab_settings)) {
        // Content sits at the bottom when it fits, so the controls stay near the thumb
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState(), reverseScrolling = true)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.Bottom),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(8.dp))

            Section(stringResource(R.string.settings_vault)) {
                if (vault.connected) {
                    Text(vault.vaultName ?: "", style = MaterialTheme.typography.titleMedium)
                    val last = if (vault.lastScan > 0) DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(vault.lastScan)) else "—"
                    Text(
                        stringResource(R.string.vault_summary, vault.tasks.count { it.task.isOpen }, vault.notes.size, last),
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (vault.lastScan > 0) {
                        Text(
                            stringResource(R.string.vault_scan_time, vault.scanMillis / 1000f),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    vault.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(onClick = { scope.launch { Vault.scan() } }, enabled = !vault.scanning) { Text(stringResource(R.string.rescan)) }
                        OutlinedButton(onClick = onPickVault) { Text(stringResource(R.string.change_vault)) }
                    }
                } else {
                    Text(stringResource(R.string.connect_body), style = MaterialTheme.typography.bodyMedium)
                    FilledTonalButton(onClick = onPickVault) { Text(stringResource(R.string.connect_vault)) }
                }
                if (vault.conflictCopies.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Warning, null, tint = MaterialTheme.colorScheme.error)
                        Text(
                            stringResource(R.string.conflict_copies, vault.conflictCopies.joinToString("\n")),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                }
                ClickRow(stringResource(R.string.inbox_note), settings.inboxPath) { editingInbox = true }
                Label(stringResource(R.string.excluded_folders))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    settings.excludedFolders.sorted().forEach { folder ->
                        InputChip(
                            selected = false,
                            onClick = { updateAndScan { it.copy(excludedFolders = it.excludedFolders - folder) } },
                            label = { Text(folder) },
                            trailingIcon = { Icon(Icons.Outlined.Close, stringResource(R.string.remove), Modifier.size(16.dp)) },
                        )
                    }
                    TextButton(onClick = { addingFolder = true }) { Text(stringResource(R.string.add_folder)) }
                }
                if (settings.ignoredNotes.isNotEmpty()) {
                    Label(stringResource(R.string.ignored_notes))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        settings.ignoredNotes.sorted().forEach { note ->
                            InputChip(
                                selected = false,
                                onClick = { updateAndScan { it.copy(ignoredNotes = it.ignoredNotes - note) } },
                                label = { Text(note.substringAfterLast('/').removeSuffix(".md")) },
                                trailingIcon = { Icon(Icons.Outlined.Close, stringResource(R.string.remove), Modifier.size(16.dp)) },
                            )
                        }
                    }
                }
            }

            Section(stringResource(R.string.settings_tasks)) {
                SwitchRow(stringResource(R.string.set_done_date), stringResource(R.string.set_done_date_summary), settings.setDoneDate) { on -> update { it.copy(setDoneDate = on) } }
                SwitchRow(stringResource(R.string.set_created_date), stringResource(R.string.set_created_date_summary), settings.setCreatedDate) { on -> update { it.copy(setCreatedDate = on) } }
                Label(stringResource(R.string.urgent_days))
                Choice(listOf(0, 1, 2, 3, 7), settings.urgentDays, { stringResource(R.string.days_short, it) }) { d -> update { it.copy(urgentDays = d) } }
            }

            Section(stringResource(R.string.settings_reminders)) {
                if (!notifications) {
                    PermissionRow(stringResource(R.string.notifications_off)) {
                        context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
                    }
                }
                if (!exactAlarms) {
                    PermissionRow(stringResource(R.string.exact_alarms_off)) {
                        context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}")))
                    }
                }
                if (exactAlarms && batteryLimited && lateMinutes >= ReminderDelay.LATE_MINUTES) {
                    PermissionRow(pluralStringResource(R.plurals.reminder_late, lateMinutes, lateMinutes)) {
                        context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                    }
                }
                Label(stringResource(R.string.snooze_for))
                Choice(listOf(15, 30, 60, 120), settings.snoozeMinutes, { snoozeLabel(context, it) }) { m -> update { it.copy(snoozeMinutes = m) } }
                SwitchRow(stringResource(R.string.daily_summary), stringResource(R.string.daily_summary_summary), settings.dailySummary) { on ->
                    update { it.copy(dailySummary = on) }
                }
                AnimatedVisibility(settings.dailySummary, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                    ClickRow(stringResource(R.string.daily_summary_time), timeLabel(LocalTime.of(settings.dailySummaryTime / 60, settings.dailySummaryTime % 60))) {
                        pickingSummary = true
                    }
                }
                Text(stringResource(R.string.widget_tip), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Section(stringResource(R.string.settings_appearance)) {
                Label(stringResource(R.string.settings_theme))
                Choice(ThemeMode.entries, settings.themeMode, {
                    stringResource(
                        when (it) {
                            ThemeMode.System -> R.string.theme_system
                            ThemeMode.Light -> R.string.theme_light
                            ThemeMode.Dark -> R.string.theme_dark
                        },
                    )
                }) { mode -> update { it.copy(themeMode = mode) } }
                if (supportsDynamicColor) {
                    SwitchRow(stringResource(R.string.settings_dynamic_color), stringResource(R.string.settings_dynamic_color_summary), settings.dynamicColor) { on ->
                        update { it.copy(dynamicColor = on) }
                    }
                }
                AnimatedVisibility(!settings.dynamicColor || !supportsDynamicColor, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                    Column {
                        Label(stringResource(R.string.settings_accent))
                        AccentPicker(settings.accent) { accent -> update { it.copy(accent = accent) } }
                    }
                }
                Label(stringResource(R.string.settings_density))
                Choice(Density.entries, settings.density, {
                    stringResource(if (it == Density.Comfortable) R.string.density_comfortable else R.string.density_compact)
                }) { d -> update { it.copy(density = d) } }
                Label(stringResource(R.string.start_tab))
                Choice(StartTab.entries, settings.startTab, {
                    stringResource(
                        when (it) {
                            StartTab.Today -> R.string.tab_today
                            StartTab.Upcoming -> R.string.tab_upcoming
                            StartTab.Browse -> R.string.tab_browse
                        },
                    )
                }) { t -> update { it.copy(startTab = t) } }
            }

            Section(stringResource(R.string.settings_language)) { LanguageChoice(tick) }

            Section(stringResource(R.string.settings_hand)) {
                Text(stringResource(R.string.settings_hand_summary), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Choice(Hand.entries, settings.hand, { stringResource(if (it == Hand.Right) R.string.hand_right else R.string.hand_left) }) { hand ->
                    update { it.copy(hand = hand) }
                }
                SwitchRow(stringResource(R.string.settings_haptics), stringResource(R.string.settings_haptics_summary), settings.haptics) { on ->
                    scope.launch { repository.update { it.copy(haptics = on) } }
                }
            }

            Section(stringResource(R.string.settings_about)) {
                Text(stringResource(R.string.settings_version, BuildConfig.VERSION_NAME))
                Text(stringResource(R.string.settings_source), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    if (editingInbox) {
        TextDialog(stringResource(R.string.inbox_note), settings.inboxPath, onDismiss = { editingInbox = false }) { value ->
            editingInbox = false
            val clean = value.trim().trim('/').let { if (it.endsWith(".md")) it else "$it.md" }
            if (clean != ".md") update { it.copy(inboxPath = clean) }
        }
    }
    if (addingFolder) {
        val folders = remember(vault.notes) {
            vault.notes.mapNotNull { it.substringBeforeLast('/', "").takeIf { f -> f.isNotEmpty() } }
                .flatMap { f -> f.split('/').runningReduce { a, b -> "$a/$b" } }.distinct().sorted()
        }
        FolderDialog(folders - settings.excludedFolders, onDismiss = { addingFolder = false }) { folder ->
            addingFolder = false
            updateAndScan { it.copy(excludedFolders = it.excludedFolders + folder) }
        }
    }
    if (pickingSummary) {
        TimePickDialog(LocalTime.of(settings.dailySummaryTime / 60, settings.dailySummaryTime % 60), onDismiss = { pickingSummary = false }) { time ->
            pickingSummary = false
            update { it.copy(dailySummaryTime = time.hour * 60 + time.minute) }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth(),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            content()
        }
    }
}

@Composable
private fun Label(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(bottom = 4.dp))
}

@Composable
private fun <T> Choice(options: List<T>, selected: T, label: @Composable (T) -> String, onSelect: (T) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        options.forEachIndexed { index, option ->
            SegmentedButton(
                selected = option == selected,
                onClick = { if (option != selected) onSelect(option) },
                shape = SegmentedButtonDefaults.itemShape(index, options.size),
            ) { Text(label(option), maxLines = 1) }
        }
    }
}

@Composable
private fun SwitchRow(title: String, summary: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(role = Role.Switch) { onChange(!checked) }.padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun ClickRow(title: String, value: String, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(vertical = 6.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun PermissionRow(text: String, onFix: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.Warning, null, tint = MaterialTheme.colorScheme.error)
        Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f).padding(horizontal = 8.dp))
        TextButton(onClick = onFix) { Text(stringResource(R.string.fix)) }
    }
}

@Composable
private fun TextDialog(title: String, initial: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var value by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { OutlinedTextField(value, { value = it }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
        confirmButton = { TextButton(onClick = { onSave(value) }) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) } },
    )
}

@Composable
private fun FolderDialog(folders: List<String>, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.add_folder)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (folders.isEmpty()) Text(stringResource(R.string.nothing_here))
                folders.forEach { folder ->
                    Text(folder, modifier = Modifier.fillMaxWidth().clickable { onPick(folder) }.padding(vertical = 12.dp))
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) } },
    )
}

@Composable
private fun AccentPicker(selected: Accent, onSelect: (Accent) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Accent.entries.forEach { accent ->
            val isSelected = accent == selected
            val scale by animateFloatAsState(if (isSelected) 1f else 0.82f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium), label = "accent")
            val ring by animateColorAsState(if (isSelected) MaterialTheme.colorScheme.onSurface else Color.Transparent, label = "ring")
            Box(
                Modifier.size(44.dp).scale(scale).border(2.dp, ring, CircleShape).padding(4.dp).clip(CircleShape)
                    .background(accent.seed).clickable(role = Role.RadioButton) { onSelect(accent) },
                contentAlignment = Alignment.Center,
            ) {
                androidx.compose.animation.AnimatedVisibility(isSelected, enter = fadeIn(), exit = fadeOut()) {
                    Icon(Icons.Outlined.Check, contentDescription = accent.name, tint = Color.White)
                }
            }
        }
    }
}

private fun isBatteryLimited(context: Context) =
    !context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)

private enum class Language(val tag: String) { System(""), English("en"), Spanish("es") }

@Composable
private fun LanguageChoice(tick: () -> Unit) {
    val current = AppCompatDelegate.getApplicationLocales().toLanguageTags().substringBefore('-')
    val selected = Language.entries.firstOrNull { it.tag == current && it != Language.System } ?: Language.System
    Choice(
        options = Language.entries,
        selected = selected,
        // Language names are shown in their own language
        label = {
            when (it) {
                Language.System -> stringResource(R.string.language_system)
                Language.English -> "English"
                Language.Spanish -> "Español"
            }
        },
        onSelect = {
            tick()
            AppCompatDelegate.setApplicationLocales(
                if (it == Language.System) LocaleListCompat.getEmptyLocaleList() else LocaleListCompat.forLanguageTags(it.tag),
            )
        },
    )
}

