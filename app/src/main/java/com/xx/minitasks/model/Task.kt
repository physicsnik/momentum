package com.xx.minitasks.model

import java.util.UUID

enum class TaskType(val label: String) {
    GENERAL("Once"),
    DAILY("Daily"),
    WEEKDAYS("Wkdays"),
    WEEKENDS("Wkends"),
    WEEKLY("Weekly");

    val isRecurring: Boolean get() = this != GENERAL
}

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
    OLED("OLED True Black")
}

enum class AccentColor(val label: String, val primaryHex: Long) {
    INDIGO("Indigo", 0xFF6366F1),
    TEAL("Teal", 0xFF14B8A6),
    ROSE("Rose", 0xFFF43F5E),
    MONOCHROME("Silver", 0xFF64748B)
}

enum class HapticIntensity(val label: String) {
    OFF("Off"),
    LIGHT("Light"),
    MEDIUM("Medium"),
    STRONG("Strong")
}

enum class EndConditionType(val label: String) {
    NEVER("Never"),
    ON_DATE("On date"),
    AFTER_COUNT("After count")
}

data class Task(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val type: TaskType = TaskType.GENERAL,
    val isCompleted: Boolean = false,
    val isSkippedToday: Boolean = false,
    val streak: Int = 0,
    val lastCompletedCycle: String? = null,
    val completedAtMillis: Long? = null,
    val createdDayOfWeek: Int = 1,
    val dueDate: String? = null,
    val startDate: String? = null,
    val interval: Int = 1,
    val history: List<String> = emptyList(),
    val completedDate: String? = null,
    val endType: EndConditionType = EndConditionType.NEVER,
    val endDate: String? = null,
    val endAfterCount: Int? = null
) {
    val isRecurring: Boolean get() = type.isRecurring
}

data class AppSettings(
    val resetHour: Int = 3,
    val showStreaks: Boolean = true,
    val autoArchive: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val accentColor: AccentColor = AccentColor.INDIGO,
    val hapticIntensity: HapticIntensity = HapticIntensity.MEDIUM,
    val showAds: Boolean = true,
    val isFirstRun: Boolean = true
)
