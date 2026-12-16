package dev.martinvergara.tareas.settings

import android.content.Context
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dev.martinvergara.tareas.core.TaskViews
import dev.martinvergara.tareas.core.VaultFilter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

enum class ThemeMode { System, Light, Dark }

/** Hand that holds the phone. The add button goes on that side, under the thumb. */
enum class Hand { Right, Left }

enum class Density { Comfortable, Compact }

enum class StartTab { Today, Upcoming, Browse }

/** Accent colors offered when wallpaper colors are off. */
enum class Accent(val seed: Color) {
    Leaf(Color(0xFF2E7D5B)),
    Ocean(Color(0xFF1565C0)),
    Sunset(Color(0xFFE65100)),
    Berry(Color(0xFFAD1457)),
    Violet(Color(0xFF6A4FB6)),
    Graphite(Color(0xFF546E7A)),
}

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.System,
    val dynamicColor: Boolean = true,
    val accent: Accent = Accent.Leaf,
    val density: Density = Density.Comfortable,
    val hand: Hand = Hand.Right,
    val haptics: Boolean = true,
    val startTab: StartTab = StartTab.Today,
    // Vault
    val vaultUri: String? = null,
    val inboxPath: String = DEFAULT_INBOX,
    val excludedFolders: Set<String> = VaultFilter.DEFAULT_EXCLUDED,
    val ignoredNotes: Set<String> = emptySet(),
    // Tasks
    val setDoneDate: Boolean = true,
    val setCreatedDate: Boolean = false,
    val urgentDays: Int = 2,
    val boardGrouping: TaskViews.BoardGrouping = TaskViews.BoardGrouping.Status,
    // Reminders
    val snoozeMinutes: Int = 60,
    val dailySummary: Boolean = false,
    /** Minutes after midnight. */
    val dailySummaryTime: Int = 8 * 60,
    val onboarded: Boolean = false,
) {
    val filter: VaultFilter get() = VaultFilter(excludedFolders, ignoredNotes)

    companion object {
        const val DEFAULT_INBOX = "00_Inbox/Tareas.md"
    }
}

val LocalAppSettings = staticCompositionLocalOf { AppSettings() }

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class SettingsRepository(context: Context) {
    private val store = context.applicationContext.dataStore

    private object Keys {
        val theme = stringPreferencesKey("theme")
        val dynamicColor = booleanPreferencesKey("dynamic_color")
        val accent = stringPreferencesKey("accent")
        val density = stringPreferencesKey("density")
        val hand = stringPreferencesKey("hand")
        val haptics = booleanPreferencesKey("haptics")
        val startTab = stringPreferencesKey("start_tab")
        val vaultUri = stringPreferencesKey("vault_uri")
        val inboxPath = stringPreferencesKey("inbox_path")
        val excluded = stringSetPreferencesKey("excluded_folders")
        val ignored = stringSetPreferencesKey("ignored_notes")
        val setDoneDate = booleanPreferencesKey("set_done_date")
        val setCreatedDate = booleanPreferencesKey("set_created_date")
        val urgentDays = intPreferencesKey("urgent_days")
        val boardGrouping = stringPreferencesKey("board_grouping")
        val snoozeMinutes = intPreferencesKey("snooze_minutes")
        val dailySummary = booleanPreferencesKey("daily_summary")
        val dailySummaryTime = intPreferencesKey("daily_summary_time")
        val onboarded = booleanPreferencesKey("onboarded")
    }

    val settings: Flow<AppSettings> = store.data.map { it.toSettings() }

    suspend fun current(): AppSettings = settings.first()

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        store.edit { p ->
            val next = transform(p.toSettings())
            p[Keys.theme] = next.themeMode.name
            p[Keys.dynamicColor] = next.dynamicColor
            p[Keys.accent] = next.accent.name
            p[Keys.density] = next.density.name
            p[Keys.hand] = next.hand.name
            p[Keys.haptics] = next.haptics
            p[Keys.startTab] = next.startTab.name
            if (next.vaultUri != null) p[Keys.vaultUri] = next.vaultUri else p.remove(Keys.vaultUri)
            p[Keys.inboxPath] = next.inboxPath
            p[Keys.excluded] = next.excludedFolders
            p[Keys.ignored] = next.ignoredNotes
            p[Keys.setDoneDate] = next.setDoneDate
            p[Keys.setCreatedDate] = next.setCreatedDate
            p[Keys.urgentDays] = next.urgentDays
            p[Keys.boardGrouping] = next.boardGrouping.name
            p[Keys.snoozeMinutes] = next.snoozeMinutes
            p[Keys.dailySummary] = next.dailySummary
            p[Keys.dailySummaryTime] = next.dailySummaryTime
            p[Keys.onboarded] = next.onboarded
        }
    }

    private fun Preferences.toSettings(): AppSettings {
        val d = AppSettings()
        return AppSettings(
            themeMode = this[Keys.theme].toEnum(d.themeMode),
            dynamicColor = this[Keys.dynamicColor] ?: d.dynamicColor,
            accent = this[Keys.accent].toEnum(d.accent),
            density = this[Keys.density].toEnum(d.density),
            hand = this[Keys.hand].toEnum(d.hand),
            haptics = this[Keys.haptics] ?: d.haptics,
            startTab = this[Keys.startTab].toEnum(d.startTab),
            vaultUri = this[Keys.vaultUri],
            inboxPath = this[Keys.inboxPath] ?: d.inboxPath,
            excludedFolders = this[Keys.excluded] ?: d.excludedFolders,
            ignoredNotes = this[Keys.ignored] ?: d.ignoredNotes,
            setDoneDate = this[Keys.setDoneDate] ?: d.setDoneDate,
            setCreatedDate = this[Keys.setCreatedDate] ?: d.setCreatedDate,
            urgentDays = this[Keys.urgentDays] ?: d.urgentDays,
            boardGrouping = this[Keys.boardGrouping].toEnum(d.boardGrouping),
            snoozeMinutes = this[Keys.snoozeMinutes] ?: d.snoozeMinutes,
            dailySummary = this[Keys.dailySummary] ?: d.dailySummary,
            dailySummaryTime = this[Keys.dailySummaryTime] ?: d.dailySummaryTime,
            onboarded = this[Keys.onboarded] ?: d.onboarded,
        )
    }
}

/** Unknown or missing names (for example, an option removed in a newer version) fall back to the default. */
internal inline fun <reified E : Enum<E>> String?.toEnum(default: E): E =
    this?.let { name -> enumValues<E>().firstOrNull { it.name == name } } ?: default
