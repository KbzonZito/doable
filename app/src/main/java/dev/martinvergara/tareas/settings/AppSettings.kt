package dev.martinvergara.tareas.settings

import android.content.Context
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class ThemeMode { System, Light, Dark }

/** Hand that holds the phone. The add button goes on that side, under the thumb. */
enum class Hand { Right, Left }

enum class Density { Comfortable, Compact }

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
)

val LocalAppSettings = staticCompositionLocalOf { AppSettings() }

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class SettingsRepository(private val context: Context) {
    private object Keys {
        val theme = stringPreferencesKey("theme")
        val dynamicColor = booleanPreferencesKey("dynamic_color")
        val accent = stringPreferencesKey("accent")
        val density = stringPreferencesKey("density")
        val hand = stringPreferencesKey("hand")
        val haptics = booleanPreferencesKey("haptics")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { it.toSettings() }

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        context.dataStore.edit { p ->
            val next = transform(p.toSettings())
            p[Keys.theme] = next.themeMode.name
            p[Keys.dynamicColor] = next.dynamicColor
            p[Keys.accent] = next.accent.name
            p[Keys.density] = next.density.name
            p[Keys.hand] = next.hand.name
            p[Keys.haptics] = next.haptics
        }
    }

    private fun Preferences.toSettings(): AppSettings {
        val defaults = AppSettings()
        return AppSettings(
            themeMode = this[Keys.theme].toEnum(defaults.themeMode),
            dynamicColor = this[Keys.dynamicColor] ?: defaults.dynamicColor,
            accent = this[Keys.accent].toEnum(defaults.accent),
            density = this[Keys.density].toEnum(defaults.density),
            hand = this[Keys.hand].toEnum(defaults.hand),
            haptics = this[Keys.haptics] ?: defaults.haptics,
        )
    }
}

/** Unknown or missing names (for example, an option removed in a newer version) fall back to the default. */
internal inline fun <reified E : Enum<E>> String?.toEnum(default: E): E =
    this?.let { name -> enumValues<E>().firstOrNull { it.name == name } } ?: default
