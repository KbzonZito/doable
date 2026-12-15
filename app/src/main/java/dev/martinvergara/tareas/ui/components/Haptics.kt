package dev.martinvergara.tareas.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import dev.martinvergara.tareas.settings.LocalAppSettings

/** Haptic tick that respects the "Vibration" setting. */
@Composable
fun rememberTick(): () -> Unit {
    val haptics = LocalHapticFeedback.current
    val enabled = LocalAppSettings.current.haptics
    return remember(haptics, enabled) {
        { if (enabled) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick) }
    }
}
