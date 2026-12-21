package com.xx.minitasks.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.xx.minitasks.data.TaskRepository
import com.xx.minitasks.model.Task
import com.xx.minitasks.model.TaskType
import java.time.DayOfWeek

class DailyTickWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repository = TaskRepository(context)
        val settings = repository.loadSettings()
        val today = repository.logicalToday(settings.resetHour)
        val tasks = repository.refreshRecurringIfNeeded(repository.loadTasks(), settings)

        val isWeekday = today.dayOfWeek != DayOfWeek.SATURDAY && today.dayOfWeek != DayOfWeek.SUNDAY
        val isWeekend = today.dayOfWeek == DayOfWeek.SATURDAY || today.dayOfWeek == DayOfWeek.SUNDAY

        val todayRecurring = tasks.filter { task ->
            if (task.startDate != null) {
                try {
                    val start = java.time.LocalDate.parse(task.startDate)
                    if (today.isBefore(start)) return@filter false
                } catch (_: Exception) {}
            }
            when (task.type) {
                TaskType.DAILY -> true
                TaskType.WEEKDAYS -> isWeekday
                TaskType.WEEKENDS -> isWeekend
                TaskType.WEEKLY -> true
                TaskType.GENERAL -> false
            }
        }
        val activeGeneral = tasks.filter { !it.isRecurring && !it.isCompleted }
        val doneToday = todayRecurring.count { it.isCompleted || it.isSkippedToday }
        val totalToday = todayRecurring.size + activeGeneral.size

        provideContent {
            WidgetContent(doneToday = doneToday, totalToday = totalToday, tasks = todayRecurring + activeGeneral)
        }
    }

    @Composable
    private fun WidgetContent(doneToday: Int, totalToday: Int, tasks: List<Task>) {
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(Color(0xFF0F172A))
                .padding(12.dp)
        ) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Momentum",
                    style = TextStyle(
                        color = ColorProvider(day = Color(0xFF38BDF8), night = Color(0xFF38BDF8)),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
                Spacer(GlanceModifier.defaultWeight())
                Text(
                    text = "$doneToday/$totalToday",
                    style = TextStyle(
                        color = ColorProvider(day = Color(0xFF94A3B8), night = Color(0xFF94A3B8)),
                        fontSize = 12.sp
                    )
                )
            }

            Spacer(GlanceModifier.height(8.dp))

            if (tasks.isEmpty()) {
                Text(
                    text = "No tasks for today ✨",
                    style = TextStyle(
                        color = ColorProvider(day = Color(0xFF94A3B8), night = Color(0xFF94A3B8)),
                        fontSize = 12.sp
                    )
                )
            } else {
                Column {
                    tasks.take(4).forEach { task ->
                        Text(
                            text = if (task.isCompleted) "✓ ${task.title}" else "• ${task.title}",
                            style = TextStyle(
                                color = ColorProvider(
                                    day = if (task.isCompleted) Color(0xFF64748B) else Color(0xFFF8FAFC),
                                    night = if (task.isCompleted) Color(0xFF64748B) else Color(0xFFF8FAFC)
                                ),
                                fontSize = 13.sp
                            ),
                            modifier = GlanceModifier.padding(vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

class DailyTickWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DailyTickWidget()
}
