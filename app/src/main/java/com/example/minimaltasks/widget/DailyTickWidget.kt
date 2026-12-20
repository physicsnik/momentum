package com.example.minimaltasks.widget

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
import com.example.minimaltasks.data.TaskRepository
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
                com.example.minimaltasks.model.TaskType.DAILY -> true
                com.example.minimaltasks.model.TaskType.WEEKDAYS -> isWeekday
                com.example.minimaltasks.model.TaskType.WEEKENDS -> isWeekend
                com.example.minimaltasks.model.TaskType.WEEKLY -> true
                com.example.minimaltasks.model.TaskType.GENERAL -> false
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
    private fun WidgetContent(doneToday: Int, totalToday: Int, tasks: List<com.example.minimaltasks.model.Task>) {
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
                    text = "DailyTick",
                    style = TextStyle(
                        color = ColorProvider(day = Color(0xFF38BDF8), night = Color(0xFF38BDF8)),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
                Spacer(GlanceModifier.defaultWeight())
                Text(
                    text = "$doneToday / $totalToday done",
                    style = TextStyle(
                        color = ColorProvider(day = Color(0xFF94A3B8), night = Color(0xFF94A3B8)),
                        fontSize = 12.sp
                    )
                )
            }

            Spacer(GlanceModifier.height(8.dp))

            val uncompleted = tasks.filter { !it.isCompleted && !it.isSkippedToday }.take(4)
            if (uncompleted.isEmpty()) {
                Text(
                    text = "All tasks completed! 🎉",
                    style = TextStyle(
                        color = ColorProvider(day = Color(0xFFCBD5E1), night = Color(0xFFCBD5E1)),
                        fontSize = 13.sp
                    )
                )
            } else {
                uncompleted.forEach { task ->
                    Row(
                        modifier = GlanceModifier.padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "○ ",
                            style = TextStyle(
                                color = ColorProvider(day = Color(0xFF6366F1), night = Color(0xFF6366F1)),
                                fontSize = 14.sp
                            )
                        )
                        Text(
                            text = task.title,
                            style = TextStyle(
                                color = ColorProvider(day = Color(0xFFF8FAFC), night = Color(0xFFF8FAFC)),
                                fontSize = 13.sp
                            ),
                            maxLines = 1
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
