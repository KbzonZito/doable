package dev.martinvergara.tareas.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import dev.martinvergara.tareas.MainActivity
import dev.martinvergara.tareas.R
import dev.martinvergara.tareas.core.IndexedTask
import dev.martinvergara.tareas.core.TaskViews
import dev.martinvergara.tareas.quickadd.QuickAddActivity
import dev.martinvergara.tareas.settings.localized
import dev.martinvergara.tareas.vault.Vault
import java.time.LocalDate

/** Home screen widget: today's tasks with a check to complete them, and a + to add one. */
class TodayWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        Vault.ensureLoaded(context)
        val today = TaskViews.today(Vault.state.value.tasks, LocalDate.now())
        val tasks = today.overdue + today.today
        val overdue = today.overdue.map { it.key }.toSet()
        val title = context.localized().getString(R.string.tab_today)
        val empty = context.localized().getString(R.string.widget_empty)
        provideContent {
            GlanceTheme {
                Content(title, empty, tasks, overdue)
            }
        }
    }

    @Composable
    private fun Content(title: String, empty: String, tasks: List<IndexedTask>, overdue: Set<String>) {
        Column(
            GlanceModifier.fillMaxSize().background(GlanceTheme.colors.widgetBackground).cornerRadius(24.dp).padding(12.dp),
        ) {
            Row(GlanceModifier.fillMaxWidth().padding(start = 4.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title,
                    style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 18.sp, fontWeight = FontWeight.Medium),
                    modifier = GlanceModifier.defaultWeight().clickable(actionStartActivity<MainActivity>()),
                )
                Box(
                    GlanceModifier.size(40.dp).background(GlanceTheme.colors.primaryContainer).cornerRadius(20.dp)
                        .clickable(actionStartActivity<QuickAddActivity>()),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(ImageProvider(R.drawable.ic_add), contentDescription = null, modifier = GlanceModifier.size(22.dp))
                }
            }
            if (tasks.isEmpty()) {
                Box(GlanceModifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(empty, style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 14.sp))
                }
            } else {
                LazyColumn {
                    items(tasks, itemId = { it.key.hashCode().toLong() }) { task ->
                        Row(
                            GlanceModifier.fillMaxWidth().padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Image(
                                ImageProvider(R.drawable.ic_check_circle_outline),
                                contentDescription = null,
                                modifier = GlanceModifier.size(26.dp).clickable(
                                    actionRunCallback<CompleteAction>(
                                        actionParametersOf(PATH to task.notePath, RAW to task.raw, LINE to task.line),
                                    ),
                                ),
                            )
                            Spacer(GlanceModifier.width(8.dp))
                            Text(
                                task.task.title,
                                maxLines = 2,
                                style = TextStyle(
                                    color = if (task.key in overdue) GlanceTheme.colors.error else GlanceTheme.colors.onSurface,
                                    fontSize = 14.sp,
                                ),
                                modifier = GlanceModifier.defaultWeight().clickable(actionStartActivity<MainActivity>()),
                            )
                        }
                    }
                }
            }
        }
    }

    companion object {
        val PATH = ActionParameters.Key<String>("path")
        val RAW = ActionParameters.Key<String>("raw")
        val LINE = ActionParameters.Key<Int>("line")

        suspend fun refresh(context: Context) {
            if (GlanceAppWidgetManager(context).getGlanceIds(TodayWidget::class.java).isNotEmpty()) {
                TodayWidget().updateAll(context)
            }
        }
    }
}

class CompleteAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        Vault.ensureLoaded(context)
        val task = Vault.find(parameters[TodayWidget.PATH] ?: return, parameters[TodayWidget.RAW] ?: return, parameters[TodayWidget.LINE] ?: -1)
            ?: return
        Vault.complete(task)
    }
}

class TodayWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TodayWidget()
}

