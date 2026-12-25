package com.xx.minitasks.data

import android.content.Context
import com.xx.minitasks.model.AccentColor
import com.xx.minitasks.model.AppSettings
import com.xx.minitasks.model.EndConditionType
import com.xx.minitasks.model.HapticIntensity
import com.xx.minitasks.model.Task
import com.xx.minitasks.model.TaskType
import com.xx.minitasks.model.ThemeMode
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.WeekFields

class TaskRepository(context: Context) {
    private val prefs = context.getSharedPreferences("minimal_tasks_prefs", Context.MODE_PRIVATE)

    companion object {
        private const val KEY_TASKS = "tasks_json"
        private const val KEY_RESET_HOUR = "reset_hour"
        private const val KEY_SHOW_STREAKS = "show_streaks"
        private const val KEY_AUTO_ARCHIVE = "auto_archive"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_ACCENT_COLOR = "accent_color"
        private const val KEY_HAPTIC_INTENSITY = "haptic_intensity"
        private const val KEY_SHOW_ADS = "show_ads_v2"
        private const val KEY_FIRST_RUN = "is_first_run"
        private const val KEY_LAST_ACTIVE_DATE = "last_active_date"
    }

    fun loadSettings(): AppSettings {
        val themeStr = prefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.name) ?: ThemeMode.SYSTEM.name
        val accentStr = prefs.getString(KEY_ACCENT_COLOR, AccentColor.INDIGO.name) ?: AccentColor.INDIGO.name
        val hapticStr = prefs.getString(KEY_HAPTIC_INTENSITY, HapticIntensity.MEDIUM.name) ?: HapticIntensity.MEDIUM.name
        return AppSettings(
            resetHour = prefs.getInt(KEY_RESET_HOUR, 3),
            showStreaks = prefs.getBoolean(KEY_SHOW_STREAKS, true),
            autoArchive = prefs.getBoolean(KEY_AUTO_ARCHIVE, false),
            themeMode = try { ThemeMode.valueOf(themeStr) } catch (_: Exception) { ThemeMode.SYSTEM },
            accentColor = try { AccentColor.valueOf(accentStr) } catch (_: Exception) { AccentColor.INDIGO },
            hapticIntensity = try { HapticIntensity.valueOf(hapticStr) } catch (_: Exception) { HapticIntensity.MEDIUM },
            showAds = prefs.getBoolean(KEY_SHOW_ADS, true),
            isFirstRun = prefs.getBoolean(KEY_FIRST_RUN, true)
        )
    }

    fun saveSettings(settings: AppSettings) {
        prefs.edit()
            .putInt(KEY_RESET_HOUR, settings.resetHour)
            .putBoolean(KEY_SHOW_STREAKS, settings.showStreaks)
            .putBoolean(KEY_AUTO_ARCHIVE, settings.autoArchive)
            .putString(KEY_THEME_MODE, settings.themeMode.name)
            .putString(KEY_ACCENT_COLOR, settings.accentColor.name)
            .putString(KEY_HAPTIC_INTENSITY, settings.hapticIntensity.name)
            .putBoolean(KEY_SHOW_ADS, settings.showAds)
            .putBoolean(KEY_FIRST_RUN, settings.isFirstRun)
            .apply()
    }

    fun logicalToday(resetHour: Int): LocalDate {
        val now = LocalDateTime.now()
        return if (now.hour < resetHour) now.toLocalDate().minusDays(1) else now.toLocalDate()
    }

    fun currentCycleKey(type: TaskType, logicalDate: LocalDate): String {
        return when (type) {
            TaskType.WEEKLY -> {
                val week = logicalDate.get(WeekFields.ISO.weekOfWeekBasedYear())
                "${logicalDate.year}-W$week"
            }
            else -> logicalDate.toString()
        }
    }

    fun loadTasks(): List<Task> {
        val raw = prefs.getString(KEY_TASKS, null)
        if (raw == null) {
            val todayStr = LocalDate.now().toString()
            val initial = listOf(
                Task(title = "Welcome to DailyTick! Swipe right to complete 🌿", type = TaskType.GENERAL, dueDate = todayStr),
                Task(title = "Daily Habit: Try natural input 'Gym tomorrow'", type = TaskType.DAILY, startDate = todayStr, interval = 1)
            )
            saveTasks(initial)
            return initial
        }
        val array = JSONArray(raw)
        return buildList {
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val historyArray = obj.optJSONArray("history")
                val historyList = buildList {
                    if (historyArray != null) {
                        for (j in 0 until historyArray.length()) {
                            add(historyArray.getString(j))
                        }
                    }
                }
                add(
                    Task(
                        id = obj.getString("id"),
                        title = obj.getString("title"),
                        type = TaskType.valueOf(obj.optString("type", TaskType.GENERAL.name)),
                        isCompleted = obj.optBoolean("isCompleted", false),
                        isSkippedToday = obj.optBoolean("isSkippedToday", false),
                        streak = obj.optInt("streak", 0),
                        lastCompletedCycle = obj.optString("lastCompletedCycle", "").ifEmpty { null },
                        completedAtMillis = if (obj.has("completedAtMillis") && !obj.isNull("completedAtMillis")) {
                            obj.getLong("completedAtMillis")
                        } else null,
                        createdDayOfWeek = obj.optInt("createdDayOfWeek", 1),
                        dueDate = obj.optString("dueDate", "").ifEmpty { null },
                        startDate = obj.optString("startDate", "").ifEmpty { null },
                        interval = obj.optInt("interval", 1),
                        history = historyList,
                        completedDate = obj.optString("completedDate", "").ifEmpty { null },
                        endType = try { EndConditionType.valueOf(obj.optString("endType", EndConditionType.NEVER.name)) } catch (_: Exception) { EndConditionType.NEVER },
                        endDate = obj.optString("endDate", "").ifEmpty { null },
                        endAfterCount = if (obj.has("endAfterCount") && obj.getInt("endAfterCount") > 0) obj.getInt("endAfterCount") else null
                    )
                )
            }
        }
    }

    fun saveTasks(tasks: List<Task>) {
        val array = JSONArray()
        tasks.forEach { task ->
            val obj = JSONObject().apply {
                put("id", task.id)
                put("title", task.title)
                put("type", task.type.name)
                put("isCompleted", task.isCompleted)
                put("isSkippedToday", task.isSkippedToday)
                put("streak", task.streak)
                put("lastCompletedCycle", task.lastCompletedCycle ?: "")
                if (task.completedAtMillis != null) put("completedAtMillis", task.completedAtMillis)
                put("createdDayOfWeek", task.createdDayOfWeek)
                if (task.dueDate != null) put("dueDate", task.dueDate)
                if (task.startDate != null) put("startDate", task.startDate)
                put("interval", task.interval)
                val historyArray = JSONArray()
                task.history.forEach { historyArray.put(it) }
                put("history", historyArray)
                if (task.completedDate != null) put("completedDate", task.completedDate)
                put("endType", task.endType.name)
                if (task.endDate != null) put("endDate", task.endDate)
                if (task.endAfterCount != null) put("endAfterCount", task.endAfterCount)
            }
            array.put(obj)
        }
        prefs.edit().putString(KEY_TASKS, array.toString()).apply()
    }

    fun exportTasksJson(): String {
        return prefs.getString(KEY_TASKS, "[]") ?: "[]"
    }

    fun importTasksJson(rawJson: String): Boolean {
        return try {
            val array = JSONArray(rawJson)
            prefs.edit().putString(KEY_TASKS, array.toString()).apply()
            true
        } catch (_: Exception) {
            false
        }
    }

    fun refreshRecurringIfNeeded(tasks: List<Task>, settings: AppSettings): List<Task> {
        val today = logicalToday(settings.resetHour)
        val todayStr = today.toString()
        val lastActive = prefs.getString(KEY_LAST_ACTIVE_DATE, null)

        if (lastActive == todayStr) return tasks

        val updated = tasks.map { task ->
            if (!task.isRecurring) {
                return@map task
            }

            val currentCycle = currentCycleKey(task.type, today)
            val prevCycle = when (task.type) {
                TaskType.WEEKLY -> currentCycleKey(task.type, today.minusWeeks(1))
                TaskType.WEEKDAYS -> {
                    var d = today.minusDays(1)
                    while (d.dayOfWeek == DayOfWeek.SATURDAY || d.dayOfWeek == DayOfWeek.SUNDAY) {
                        d = d.minusDays(1)
                    }
                    currentCycleKey(task.type, d)
                }
                TaskType.WEEKENDS -> {
                    var d = today.minusDays(1)
                    while (d.dayOfWeek != DayOfWeek.SATURDAY && d.dayOfWeek != DayOfWeek.SUNDAY) {
                        d = d.minusDays(1)
                    }
                    currentCycleKey(task.type, d)
                }
                else -> currentCycleKey(task.type, today.minusDays(1))
            }

            if (task.lastCompletedCycle != currentCycle) {
                val keepStreak = task.lastCompletedCycle == prevCycle || task.isSkippedToday
                task.copy(
                    isCompleted = false,
                    isSkippedToday = false,
                    streak = if (keepStreak) task.streak else 0
                )
            } else {
                task
            }
        }

        prefs.edit().putString(KEY_LAST_ACTIVE_DATE, todayStr).apply()
        saveTasks(updated)
        return updated
    }
}
