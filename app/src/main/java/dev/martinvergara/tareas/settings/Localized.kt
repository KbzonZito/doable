package dev.martinvergara.tareas.settings

import android.content.Context
import android.content.res.Configuration
import android.os.LocaleList
import androidx.core.app.LocaleManagerCompat

/**
 * This context in the language picked in Settings. Screens already get it from AppCompat;
 * receivers, the widget and notifications run without a screen and need to ask for it.
 */
fun Context.localized(): Context {
    val picked = LocaleManagerCompat.getApplicationLocales(this)
    if (picked.isEmpty) return this
    val config = Configuration(resources.configuration)
    config.setLocales(LocaleList.forLanguageTags(picked.toLanguageTags()))
    return createConfigurationContext(config)
}
