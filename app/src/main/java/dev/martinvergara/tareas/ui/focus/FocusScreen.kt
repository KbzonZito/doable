package dev.martinvergara.tareas.ui.focus

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.app.NotificationCompat
import dev.martinvergara.tareas.R
import dev.martinvergara.tareas.core.IndexedTask
import dev.martinvergara.tareas.reminders.Notifications
import dev.martinvergara.tareas.settings.localized
import dev.martinvergara.tareas.ui.components.rememberTick
import kotlinx.coroutines.delay

private const val FOCUS_ID = 2
private const val FOCUS_CODE = 3

/**
 * Pomodoro on one task: 25 minutes of focus and 5 of rest (both adjustable). While it runs, a
 * notification counts down; when it ends you get an alert even if the app was closed.
 */
@Composable
fun FocusScreen(task: IndexedTask, onComplete: () -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val tick = rememberTick()
    var focusMinutes by rememberSaveable { mutableIntStateOf(25) }
    var resting by rememberSaveable { mutableStateOf(false) }
    val total = (if (resting) 5 else focusMinutes) * 60_000L
    var endsAt by rememberSaveable { mutableLongStateOf(0L) }
    var remaining by rememberSaveable { mutableLongStateOf(total) }
    val running = endsAt > 0

    LaunchedEffect(endsAt) {
        while (endsAt > 0) {
            remaining = (endsAt - System.currentTimeMillis()).coerceAtLeast(0)
            if (remaining == 0L) {
                endsAt = 0
                tick()
                resting = !resting
                remaining = (if (resting) 5 else focusMinutes) * 60_000L
                break
            }
            delay(250)
        }
    }

    fun start() {
        endsAt = System.currentTimeMillis() + remaining
        FocusAlarm.start(context, task.task.title, endsAt, resting)
    }

    fun pause() {
        endsAt = 0
        FocusAlarm.cancel(context)
    }

    Dialog(onDismissRequest = { pause(); onDismiss() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Column(
                Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                Row(Modifier.align(Alignment.Start)) {
                    IconButton(onClick = { pause(); onDismiss() }) { Icon(Icons.Outlined.Close, stringResource(R.string.close)) }
                }
                Text(
                    stringResource(if (resting) R.string.focus_rest else R.string.focus_working),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(task.task.title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    val progress by animateFloatAsState(1f - remaining.toFloat() / total, tween(300), label = "focus")
                    val track = MaterialTheme.colorScheme.surfaceContainerHighest
                    val color = if (resting) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
                    Canvas(Modifier.size(260.dp)) {
                        val stroke = 18.dp.toPx()
                        val inset = stroke / 2
                        val arcSize = Size(size.width - stroke, size.height - stroke)
                        drawArc(track, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
                        drawArc(color, -90f, 360f * progress, false, Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
                    }
                    val seconds = (remaining + 999) / 1000
                    Text("%d:%02d".format(seconds / 60, seconds % 60), style = MaterialTheme.typography.displayLarge)
                }
                if (!running && !resting) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(15, 25, 45, 60).forEach { m ->
                            FilterChip(
                                selected = focusMinutes == m,
                                onClick = { focusMinutes = m; remaining = m * 60_000L },
                                label = { Text(stringResource(R.string.minutes_short, m)) },
                            )
                        }
                    }
                }
                // Controls at the bottom, under the thumb
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { pause(); remaining = total }) { Icon(Icons.Outlined.Replay, stringResource(R.string.restart)) }
                    LargeFloatingActionButton(onClick = { tick(); if (running) pause() else start() }) {
                        Icon(if (running) Icons.Outlined.Pause else Icons.Outlined.PlayArrow, stringResource(if (running) R.string.pause else R.string.start))
                    }
                    FilledTonalButton(onClick = { pause(); onComplete() }) { Text(stringResource(R.string.action_done)) }
                }
            }
        }
    }
}

/** Countdown notification while the timer runs, and the alert when it ends. */
object FocusAlarm {
    fun start(context: Context, title: String, endsAt: Long, resting: Boolean) {
        Notifications.post(
            context, FOCUS_ID,
            NotificationCompat.Builder(context, Notifications.FOCUS)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(title)
                .setContentText(context.getString(if (resting) R.string.focus_rest else R.string.focus_working))
                .setWhen(endsAt)
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
                .setOngoing(true)
                .setSilent(true)
                .setContentIntent(Notifications.openApp(context, FOCUS_ID)),
        )
        val alarms = context.getSystemService(AlarmManager::class.java)
        val intent = endIntent(context, title, resting)
        if (alarms.canScheduleExactAlarms()) {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endsAt, intent)
        } else {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endsAt, intent)
        }
    }

    fun cancel(context: Context) {
        Notifications.cancel(context, FOCUS_ID)
        context.getSystemService(AlarmManager::class.java).cancel(endIntent(context, "", false))
    }

    private fun endIntent(context: Context, title: String, resting: Boolean): PendingIntent = PendingIntent.getBroadcast(
        context, FOCUS_CODE,
        Intent(context, FocusEndReceiver::class.java).putExtra("title", title).putExtra("resting", resting),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}

class FocusEndReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val resting = intent.getBooleanExtra("resting", false)
        Notifications.post(
            context, FOCUS_ID,
            NotificationCompat.Builder(context, Notifications.REMINDERS)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(context.localized().getString(if (resting) R.string.focus_rest_over else R.string.focus_over))
                .setContentText(intent.getStringExtra("title"))
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(Notifications.openApp(context, FOCUS_ID)),
        )
    }
}
