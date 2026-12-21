package com.xx.minitasks.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import com.xx.minitasks.data.TaskRepository
import com.xx.minitasks.model.AccentColor
import com.xx.minitasks.model.AppSettings
import com.xx.minitasks.model.HapticIntensity
import com.xx.minitasks.model.Task
import com.xx.minitasks.model.TaskType
import com.xx.minitasks.model.ThemeMode
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private enum class Screen { TODAY, ARCHIVE, SETTINGS }

@Composable
fun getAdaptiveTypography(): Typography {
    val configuration = LocalConfiguration.current
    val screenWidth = configuration.screenWidthDp

    val scaleFactor = when {
        screenWidth >= 840 -> 1.35f
        screenWidth >= 600 -> 1.25f
        screenWidth >= 380 -> 1.15f
        else -> 1.05f
    }

    val base = Typography()
    fun TextStyle.scale(): TextStyle {
        return copy(
            fontSize = fontSize * scaleFactor,
            lineHeight = if (lineHeight.isSpecified) lineHeight * scaleFactor else lineHeight
        )
    }

    return Typography(
        displayLarge = base.displayLarge.scale(),
        displayMedium = base.displayMedium.scale(),
        displaySmall = base.displaySmall.scale(),
        headlineLarge = base.headlineLarge.scale(),
        headlineMedium = base.headlineMedium.scale(),
        headlineSmall = base.headlineSmall.scale(),
        titleLarge = base.titleLarge.scale(),
        titleMedium = base.titleMedium.scale(),
        titleSmall = base.titleSmall.scale(),
        bodyLarge = base.bodyLarge.scale(),
        bodyMedium = base.bodyMedium.scale(),
        bodySmall = base.bodySmall.scale(),
        labelLarge = base.labelLarge.scale(),
        labelMedium = base.labelMedium.scale(),
        labelSmall = base.labelSmall.scale()
    )
}

fun formatDateLabel(dateStr: String?, today: LocalDate): String {
    if (dateStr.isNullOrEmpty()) return ""
    val date = try { LocalDate.parse(dateStr) } catch (_: Exception) { return dateStr }
    return when {
        date == today -> "Today"
        date == today.plusDays(1) -> "Tomorrow"
        date == today.minusDays(1) -> "Yesterday"
        date.year == today.year -> date.format(DateTimeFormatter.ofPattern("MMM d"))
        else -> date.format(DateTimeFormatter.ofPattern("MMM d, yyyy"))
    }
}

fun formatCompletedDate(millis: Long?): String {
    if (millis == null || millis == 0L) return ""
    val instant = Instant.ofEpochMilli(millis)
    val dateTime = LocalDateTime.ofInstant(instant, ZoneId.systemDefault())
    val formatter = DateTimeFormatter.ofPattern("MMM d, yyyy · HH:mm")
    return "Completed ${dateTime.format(formatter)}"
}

data class ParsedTaskInput(val cleanTitle: String, val dueDate: LocalDate?)

fun parseNaturalTaskInput(rawInput: String, today: LocalDate): ParsedTaskInput {
    val text = rawInput.trim()
    val lower = text.lowercase()

    if (lower.contains(" tomorrow")) {
        val title = text.replace(Regex("(?i)\\b(tomorrow)\\b"), "").trim()
        return ParsedTaskInput(title.ifEmpty { text }, today.plusDays(1))
    }
    if (lower.startsWith("tomorrow ")) {
        val title = text.replace(Regex("(?i)^(tomorrow)\\s*"), "").trim()
        return ParsedTaskInput(title.ifEmpty { text }, today.plusDays(1))
    }

    if (lower.contains(" today")) {
        val title = text.replace(Regex("(?i)\\b(today)\\b"), "").trim()
        return ParsedTaskInput(title.ifEmpty { text }, today)
    }

    val inDaysRegex = Regex("(?i)\\bin\\s+(\\d+)\\s+days?\\b")
    val matchInDays = inDaysRegex.find(text)
    if (matchInDays != null) {
        val days = matchInDays.groupValues[1].toIntOrNull() ?: 1
        val title = text.replace(inDaysRegex, "").trim()
        return ParsedTaskInput(title.ifEmpty { text }, today.plusDays(days.toLong()))
    }

    val daysOfWeek = mapOf(
        "monday" to DayOfWeek.MONDAY,
        "tuesday" to DayOfWeek.TUESDAY,
        "wednesday" to DayOfWeek.WEDNESDAY,
        "thursday" to DayOfWeek.THURSDAY,
        "friday" to DayOfWeek.FRIDAY,
        "saturday" to DayOfWeek.SATURDAY,
        "sunday" to DayOfWeek.SUNDAY
    )

    for ((dayName, dayOfWeek) in daysOfWeek) {
        if (lower.contains(" $dayName") || lower.startsWith("$dayName ")) {
            val regex = Regex("(?i)\\b($dayName)\\b")
            val title = text.replace(regex, "").trim()
            var target = today.plusDays(1)
            while (target.dayOfWeek != dayOfWeek) {
                target = target.plusDays(1)
            }
            return ParsedTaskInput(title.ifEmpty { text }, target)
        }
    }

    return ParsedTaskInput(text, null)
}

@Composable
private fun rememberTaskFeedback(settings: AppSettings): (Boolean) -> Unit {
    val context = LocalContext.current
    val view = androidx.compose.ui.platform.LocalView.current
    val vibrator = remember {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            val manager = context.applicationContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? android.os.VibratorManager
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.applicationContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    return { isComplete ->
        if (settings.hapticIntensity != HapticIntensity.OFF) {
            try {
                val duration = when (settings.hapticIntensity) {
                    HapticIntensity.LIGHT -> if (isComplete) 30L else 15L
                    HapticIntensity.MEDIUM -> if (isComplete) 60L else 35L
                    HapticIntensity.STRONG -> if (isComplete) 95L else 55L
                    HapticIntensity.OFF -> 0L
                }
                if (duration > 0) {
                    view.performHapticFeedback(
                        if (isComplete) android.view.HapticFeedbackConstants.LONG_PRESS else android.view.HapticFeedbackConstants.KEYBOARD_TAP
                    )
                    if (vibrator?.hasVibrator() == true) {
                        vibrator.vibrate(VibrationEffect.createOneShot(duration, VibrationEffect.DEFAULT_AMPLITUDE))
                    }
                }
            } catch (_: Exception) {}
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskApp(repository: TaskRepository) {
    var settings by remember { mutableStateOf(repository.loadSettings()) }
    var tasks by remember {
        mutableStateOf(repository.refreshRecurringIfNeeded(repository.loadTasks(), settings))
    }
    var currentScreen by remember { mutableStateOf(Screen.TODAY) }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val taskFeedback = rememberTaskFeedback(settings)

    fun updateTasks(newList: List<Task>) {
        tasks = newList
        repository.saveTasks(newList)
    }

    fun showUndo(message: String, previousList: List<Task>) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = message,
                actionLabel = "Undo",
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                updateTasks(previousList)
            }
        }
    }

    val today = repository.logicalToday(settings.resetHour)
    val isWeekday = today.dayOfWeek != DayOfWeek.SATURDAY && today.dayOfWeek != DayOfWeek.SUNDAY
    val isWeekend = today.dayOfWeek == DayOfWeek.SATURDAY || today.dayOfWeek == DayOfWeek.SUNDAY

    val todayRecurring = tasks.filter { task ->
        if (task.startDate != null) {
            try {
                val start = LocalDate.parse(task.startDate)
                if (today.isBefore(start)) return@filter false
                if (task.interval > 1) {
                    val daysBetween = java.time.temporal.ChronoUnit.DAYS.between(start, today)
                    if (daysBetween % task.interval != 0L) return@filter false
                }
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

    val todayStr = today.toString()
    val activeGeneral = tasks.filter { !it.isRecurring && (!it.isCompleted || it.completedDate == todayStr) }
    val archivedGeneral = tasks.filter { !it.isRecurring && it.isCompleted && it.completedDate != todayStr }
        .sortedByDescending { it.completedAtMillis ?: 0L }

    val generalForToday = activeGeneral.filter { task ->
        task.isCompleted || task.dueDate == null || task.dueDate <= todayStr
    }

    val totalToday = todayRecurring.size + generalForToday.size
    val doneToday = todayRecurring.count { it.isCompleted || it.isSkippedToday } + generalForToday.count { it.isCompleted }

    AppTheme(settings = settings) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            if (settings.showAds) {
                BannerAdView()
            }
            Scaffold(
                modifier = Modifier.weight(1f),
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    TopAppBar(
                        title = {
                            Text(
                                when (currentScreen) {
                                    Screen.TODAY -> "Today"
                                    Screen.ARCHIVE -> "Archive"
                                    Screen.SETTINGS -> "Settings"
                                },
                                fontWeight = FontWeight.SemiBold
                            )
                        },
                        navigationIcon = {
                            if (currentScreen != Screen.TODAY) {
                                IconButton(onClick = { currentScreen = Screen.TODAY }) {
                                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                                }
                            }
                        },
                        actions = {
                            if (currentScreen == Screen.TODAY) {
                                IconButton(onClick = { currentScreen = Screen.ARCHIVE }) {
                                    Icon(Icons.Rounded.Inventory2, contentDescription = "Archive")
                                }
                                IconButton(onClick = { currentScreen = Screen.SETTINGS }) {
                                    Icon(Icons.Rounded.Settings, contentDescription = "Settings")
                                }
                            }
                        }
                    )
                }
            ) { innerPadding ->
            when (currentScreen) {
                Screen.TODAY -> TodayContent(
                    modifier = Modifier.padding(innerPadding),
                    today = today,
                    recurring = todayRecurring,
                    general = activeGeneral,
                    doneCount = doneToday,
                    totalCount = totalToday,
                    showStreaks = settings.showStreaks,
                    onAdd = { title, type, dueDate, startDate, interval ->
                        val newTask = Task(
                            title = title.trim(),
                            type = type,
                            dueDate = if (type == TaskType.GENERAL) dueDate else null,
                            startDate = if (type.isRecurring) startDate else null,
                            interval = if (type.isRecurring) interval else 1,
                            createdDayOfWeek = today.dayOfWeek.value
                        )
                        updateTasks(tasks + newTask)
                    },
                    onToggle = { task ->
                        taskFeedback(!task.isCompleted)
                        val prev = tasks
                        val cycleKey = repository.currentCycleKey(task.type, today)
                        val updated = tasks.map {
                            if (it.id != task.id) it
                            else {
                                val nowDone = !it.isCompleted
                                val newHistory = if (nowDone) (it.history + todayStr).distinct() else it.history.filter { h -> h != todayStr }
                                it.copy(
                                    isCompleted = nowDone,
                                    isSkippedToday = false,
                                    streak = if (it.isRecurring) {
                                        if (nowDone) it.streak + 1 else (it.streak - 1).coerceAtLeast(0)
                                    } else it.streak,
                                    lastCompletedCycle = if (nowDone) cycleKey else null,
                                    completedAtMillis = if (nowDone) System.currentTimeMillis() else null,
                                    completedDate = if (nowDone) todayStr else null,
                                    history = newHistory
                                )
                            }
                        }
                        updateTasks(updated)
                        if (!task.isCompleted) {
                            showUndo("Completed \"${task.title}\"", prev)
                        }
                    },
                    onSkip = { task ->
                        taskFeedback(false)
                        val prev = tasks
                        val updated = tasks.map {
                            if (it.id == task.id) it.copy(isSkippedToday = true, isCompleted = false) else it
                        }
                        updateTasks(updated)
                        showUndo("Skipped \"${task.title}\" for today", prev)
                    },
                    onDelete = { task ->
                        taskFeedback(false)
                        val prev = tasks
                        updateTasks(tasks.filterNot { it.id == task.id })
                        showUndo("Deleted \"${task.title}\"", prev)
                    }
                )

                Screen.ARCHIVE -> ArchiveContent(
                    modifier = Modifier.padding(innerPadding),
                    archived = archivedGeneral,
                    onRestore = { task ->
                        taskFeedback(true)
                        updateTasks(tasks.map {
                            if (it.id == task.id) it.copy(isCompleted = false, completedAtMillis = null) else it
                        })
                    },
                    onClearAll = {
                        taskFeedback(false)
                        val prev = tasks
                        updateTasks(tasks.filter { it.isRecurring || !it.isCompleted })
                        showUndo("Cleared archive", prev)
                    }
                )

                Screen.SETTINGS -> SettingsContent(
                    modifier = Modifier.padding(innerPadding),
                    settings = settings,
                    repository = repository,
                    onUpdate = { updated ->
                        settings = updated
                        repository.saveSettings(updated)
                    },
                    onReloadTasks = {
                        tasks = repository.loadTasks()
                    }
                )
            }
        }
      }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TodayContent(
    modifier: Modifier,
    today: LocalDate,
    recurring: List<Task>,
    general: List<Task>,
    doneCount: Int,
    totalCount: Int,
    showStreaks: Boolean,
    onAdd: (String, TaskType, String?, String?, Int) -> Unit,
    onToggle: (Task) -> Unit,
    onSkip: (Task) -> Unit,
    onDelete: (Task) -> Unit
) {
    var inputText by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf(TaskType.GENERAL) }
    var selectedDueDate by remember { mutableStateOf<String?>(today.toString()) }
    var selectedStartDate by remember { mutableStateOf<String?>(today.toString()) }
    var selectedInterval by remember { mutableIntStateOf(1) }
    var showDueDatePicker by remember { mutableStateOf(false) }
    var showStartDatePicker by remember { mutableStateOf(false) }

    if (showDueDatePicker) {
        val initialMillis = selectedDueDate?.let {
            try {
                LocalDate.parse(it).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
            } catch (_: Exception) { null }
        } ?: System.currentTimeMillis()

        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDueDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { millis ->
                        val pickedDate = Instant.ofEpochMilli(millis)
                            .atZone(ZoneOffset.UTC)
                            .toLocalDate()
                        selectedDueDate = pickedDate.toString()
                    }
                    showDueDatePicker = false
                }) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDueDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showStartDatePicker) {
        val initialMillis = selectedStartDate?.let {
            try {
                LocalDate.parse(it).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
            } catch (_: Exception) { null }
        } ?: System.currentTimeMillis()

        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showStartDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { millis ->
                        val pickedDate = Instant.ofEpochMilli(millis)
                            .atZone(ZoneOffset.UTC)
                            .toLocalDate()
                        selectedStartDate = pickedDate.toString()
                    }
                    showStartDatePicker = false
                }) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showStartDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    val todayStr = today.toString()
    val uncompletedGeneral = general.filter { !it.isCompleted }
    val dueToday = uncompletedGeneral.filter { it.dueDate == null || it.dueDate == todayStr }
    val overdue = uncompletedGeneral.filter { it.dueDate != null && it.dueDate < todayStr }
    val upcoming = uncompletedGeneral.filter { it.dueDate != null && it.dueDate > todayStr }
    val finishedToday = general.filter { it.isCompleted && it.completedDate == todayStr }

    Column(modifier = modifier.fillMaxSize()) {
        if (totalCount > 0) {
            val progress = (doneCount.toFloat() / totalCount.toFloat()).coerceIn(0f, 1f)
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
            )
            Text(
                text = "$doneCount / $totalCount done",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
            )
        }

        val allDoneToday = totalCount > 0 && doneCount >= totalCount

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (allDoneToday) {
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                        ),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "All tasks complete",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Take a breath · Momentum maintained 🌿",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (recurring.isNotEmpty()) {
                item {
                    SectionHeader("Daily & Recurring")
                }
                items(recurring, key = { it.id }) { task ->
                    SwipeableTaskRow(
                        task = task,
                        today = today,
                        showStreaks = showStreaks,
                        onToggle = { onToggle(task) },
                        onSkip = { onSkip(task) },
                        onDelete = { onDelete(task) }
                    )
                }
            }

            if (overdue.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(4.dp))
                    SectionHeader("Overdue")
                }
                items(overdue, key = { it.id }) { task ->
                    SwipeableTaskRow(
                        task = task,
                        today = today,
                        showStreaks = false,
                        onToggle = { onToggle(task) },
                        onSkip = null,
                        onDelete = { onDelete(task) }
                    )
                }
            }

            if (dueToday.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(4.dp))
                    SectionHeader("Due Today")
                }
                items(dueToday, key = { it.id }) { task ->
                    SwipeableTaskRow(
                        task = task,
                        today = today,
                        showStreaks = false,
                        onToggle = { onToggle(task) },
                        onSkip = null,
                        onDelete = { onDelete(task) }
                    )
                }
            }

            if (upcoming.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(4.dp))
                    SectionHeader("Upcoming")
                }
                items(upcoming, key = { it.id }) { task ->
                    SwipeableTaskRow(
                        task = task,
                        today = today,
                        showStreaks = false,
                        onToggle = { onToggle(task) },
                        onSkip = null,
                        onDelete = { onDelete(task) }
                    )
                }
            }

            if (finishedToday.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(4.dp))
                    SectionHeader("Completed Today")
                }
                items(finishedToday, key = { it.id }) { task ->
                    SwipeableTaskRow(
                        task = task,
                        today = today,
                        showStreaks = false,
                        onToggle = { onToggle(task) },
                        onSkip = null,
                        onDelete = { onDelete(task) }
                    )
                }
            }

            if (recurring.isEmpty() && general.isEmpty() && totalCount == 0) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 64.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "All clear. Add a task below.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        Surface(
            tonalElevation = 3.dp,
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                // Row 1: Compact Task Types side-by-side
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp)
                        .horizontalScroll(rememberScrollState())
                ) {
                    TaskType.entries.forEach { type ->
                        FilterChip(
                            selected = selectedType == type,
                            onClick = { selectedType = type },
                            label = { Text(type.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                // Row 2: Separated options row for the selected task type
                if (selectedType == TaskType.GENERAL) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                            .horizontalScroll(rememberScrollState())
                    ) {
                        val tomorrowStr = today.plusDays(1).toString()
                        val isTodaySelected = selectedDueDate == null || selectedDueDate == todayStr
                        val isTomorrowSelected = selectedDueDate == tomorrowStr
                        val isCustomSelected = !isTodaySelected && !isTomorrowSelected

                        FilterChip(
                            selected = isTodaySelected,
                            onClick = { selectedDueDate = todayStr },
                            label = { Text("Today", style = MaterialTheme.typography.labelSmall) }
                        )
                        FilterChip(
                            selected = isTomorrowSelected,
                            onClick = { selectedDueDate = tomorrowStr },
                            label = { Text("Tomorrow", style = MaterialTheme.typography.labelSmall) }
                        )
                        FilterChip(
                            selected = isCustomSelected,
                            onClick = { showDueDatePicker = true },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.CalendarToday,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                            },
                            label = {
                                Text(
                                    if (isCustomSelected && selectedDueDate != null) {
                                        formatDateLabel(selectedDueDate, today)
                                    } else "Date",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        )
                    }
                } else {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                            .horizontalScroll(rememberScrollState())
                    ) {
                        FilterChip(
                            selected = true,
                            onClick = { showStartDatePicker = true },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.CalendarToday,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                            },
                            label = {
                                Text(
                                    "Start: ${formatDateLabel(selectedStartDate ?: today.toString(), today)}",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        )

                        Text(
                            "Freq:",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 2.dp, end = 2.dp)
                        )

                        val unitLabel = if (selectedType == TaskType.WEEKLY) "wk" else "d"
                        listOf(1, 2, 3, 4).forEach { valInt ->
                            FilterChip(
                                selected = selectedInterval == valInt,
                                onClick = { selectedInterval = valInt },
                                label = {
                                    Text(
                                        "${valInt}$unitLabel",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = {
                            Text(if (selectedType.isRecurring) "Add ${selectedType.label.lowercase()} task..." else "Add task...")
                        },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = {
                            if (inputText.isNotBlank()) {
                                val parsed = parseNaturalTaskInput(inputText, today)
                                val isRecurring = selectedType.isRecurring
                                val targetDueDate = if (!isRecurring) {
                                    parsed.dueDate?.toString() ?: (selectedDueDate ?: today.toString())
                                } else null
                                val targetStartDate = if (isRecurring) (selectedStartDate ?: today.toString()) else null
                                val targetInterval = if (isRecurring) selectedInterval else 1

                                onAdd(parsed.cleanTitle, selectedType, targetDueDate, targetStartDate, targetInterval)
                                inputText = ""
                            }
                        })
                    )
                    Spacer(Modifier.width(8.dp))
                    FilledIconButton(
                        onClick = {
                            if (inputText.isNotBlank()) {
                                val parsed = parseNaturalTaskInput(inputText, today)
                                val isRecurring = selectedType.isRecurring
                                val targetDueDate = if (!isRecurring) {
                                    parsed.dueDate?.toString() ?: (selectedDueDate ?: today.toString())
                                } else null
                                val targetStartDate = if (isRecurring) (selectedStartDate ?: today.toString()) else null
                                val targetInterval = if (isRecurring) selectedInterval else 1

                                onAdd(parsed.cleanTitle, selectedType, targetDueDate, targetStartDate, targetInterval)
                                inputText = ""
                            }
                        }
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Add task")
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(vertical = 2.dp, horizontal = 4.dp)
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeableTaskRow(
    task: Task,
    today: LocalDate,
    showStreaks: Boolean,
    onToggle: () -> Unit,
    onSkip: (() -> Unit)?,
    onDelete: () -> Unit
) {
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            when (value) {
                SwipeToDismissBoxValue.StartToEnd -> {
                    onToggle()
                    false
                }
                SwipeToDismissBoxValue.EndToStart -> {
                    if (onSkip != null) onSkip() else onDelete()
                    false
                }
                SwipeToDismissBoxValue.Settled -> false
            }
        }
    )

    SwipeToDismissBox(
        state = dismissState,
        backgroundContent = {
            val direction = dismissState.dismissDirection
            val color by animateColorAsState(
                targetValue = when (direction) {
                    SwipeToDismissBoxValue.StartToEnd -> MaterialTheme.colorScheme.primaryContainer
                    SwipeToDismissBoxValue.EndToStart -> MaterialTheme.colorScheme.errorContainer
                    SwipeToDismissBoxValue.Settled -> Color.Transparent
                },
                label = "swipeBg"
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(12.dp))
                    .background(color)
                    .padding(horizontal = 16.dp),
                contentAlignment = if (direction == SwipeToDismissBoxValue.StartToEnd) Alignment.CenterStart else Alignment.CenterEnd
            ) {
                if (direction == SwipeToDismissBoxValue.StartToEnd) {
                    Icon(Icons.Rounded.Check, contentDescription = "Complete")
                } else if (direction == SwipeToDismissBoxValue.EndToStart) {
                    Icon(
                        if (onSkip != null) Icons.Rounded.SkipNext else Icons.Rounded.Delete,
                        contentDescription = "Action"
                    )
                }
            }
        }
    ) {
        TaskRow(
            task = task,
            today = today,
            showStreaks = showStreaks,
            onToggle = onToggle,
            onSkip = onSkip,
            onDelete = onDelete
        )
    }
}

@Composable
private fun ConsistencyDots(task: Task, today: LocalDate) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val todayIso = today.toString()
        for (i in 6 downTo 0) {
            val date = today.minusDays(i.toLong()).toString()
            val isDone = task.history.contains(date) || (date == todayIso && task.isCompleted)
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(
                        if (isDone) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f)
                    )
            )
        }
    }
}

@Composable
private fun TaskRow(
    task: Task,
    today: LocalDate,
    showStreaks: Boolean,
    onToggle: () -> Unit,
    onSkip: (() -> Unit)?,
    onDelete: () -> Unit
) {
    val bgColor by animateColorAsState(
        targetValue = if (task.isCompleted || task.isSkippedToday) {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        label = "rowBg"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .clickable { onToggle() }
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = task.isCompleted,
            onCheckedChange = { onToggle() }
        )

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = task.title,
                style = MaterialTheme.typography.bodyLarge,
                textDecoration = if (task.isCompleted || task.isSkippedToday) {
                    TextDecoration.LineThrough
                } else TextDecoration.None,
                color = if (task.isCompleted || task.isSkippedToday) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else MaterialTheme.colorScheme.onSurface
            )
            if (task.isRecurring) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val freqText = buildString {
                        append(if (task.isSkippedToday) "${task.type.label} · Skipped" else task.type.label)
                        if (task.interval > 1) {
                            val unit = if (task.type == TaskType.WEEKLY) "wk" else "d"
                            append(" (Every ${task.interval}$unit)")
                        }
                    }
                    Text(
                        text = freqText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    ConsistencyDots(task = task, today = today)
                    if (showStreaks && task.streak > 0) {
                        Text(
                            text = "${task.streak}d",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            } else if (task.dueDate != null) {
                val dateText = formatDateLabel(task.dueDate, today)
                val isOverdue = try { LocalDate.parse(task.dueDate).isBefore(today) } catch (_: Exception) { false }
                Text(
                    text = if (isOverdue) "Overdue · $dateText" else dateText,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isOverdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (onSkip != null && !task.isCompleted && !task.isSkippedToday) {
            IconButton(onClick = onSkip) {
                Icon(
                    Icons.Rounded.SkipNext,
                    contentDescription = "Skip today",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        IconButton(onClick = onDelete) {
            Icon(
                Icons.Rounded.Close,
                contentDescription = "Delete",
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
            )
        }
    }
}

@Composable
private fun ArchiveContent(
    modifier: Modifier,
    archived: List<Task>,
    onRestore: (Task) -> Unit,
    onClearAll: () -> Unit
) {
    Column(modifier = modifier.fillMaxSize().padding(16.dp)) {
        if (archived.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    "No completed tasks yet.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onClearAll) {
                    Text("Clear Archive")
                }
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(archived, key = { it.id }) { task ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = task.title,
                                style = MaterialTheme.typography.bodyLarge,
                                textDecoration = TextDecoration.LineThrough,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            val completedDateText = formatCompletedDate(task.completedAtMillis)
                            if (completedDateText.isNotEmpty()) {
                                Text(
                                    text = completedDateText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                )
                            }
                        }
                        IconButton(onClick = { onRestore(task) }) {
                            Icon(Icons.Rounded.Replay, contentDescription = "Restore")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsContent(
    modifier: Modifier,
    settings: AppSettings,
    repository: TaskRepository,
    onUpdate: (AppSettings) -> Unit,
    onReloadTasks: () -> Unit
) {
    val clipboardManager = LocalClipboardManager.current
    var showImportDialog by remember { mutableStateOf(false) }
    var importText by remember { mutableStateOf("") }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            title = { Text("Import Backup JSON") },
            text = {
                OutlinedTextField(
                    value = importText,
                    onValueChange = { importText = it },
                    placeholder = { Text("Paste JSON here...") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val success = repository.importTasksJson(importText)
                    if (success) {
                        onReloadTasks()
                        statusMessage = "Imported successfully!"
                    } else {
                        statusMessage = "Failed to parse JSON."
                    }
                    showImportDialog = false
                }) {
                    Text("Import")
                }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text("APPEARANCE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        }

        item {
            Text("Theme Mode", style = MaterialTheme.typography.bodyLarge)
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(top = 6.dp)
            ) {
                ThemeMode.entries.forEach { mode ->
                    FilterChip(
                        selected = settings.themeMode == mode,
                        onClick = { onUpdate(settings.copy(themeMode = mode)) },
                        label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
        }

        item {
            Text("Accent Color", style = MaterialTheme.typography.bodyLarge)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 6.dp)
            ) {
                AccentColor.entries.forEach { color ->
                    FilterChip(
                        selected = settings.accentColor == color,
                        onClick = { onUpdate(settings.copy(accentColor = color)) },
                        label = { Text(color.label, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
        }

        item {
            Text("Haptic Intensity", style = MaterialTheme.typography.bodyLarge)
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(top = 6.dp)
            ) {
                HapticIntensity.entries.forEach { intensity ->
                    FilterChip(
                        selected = settings.hapticIntensity == intensity,
                        onClick = { onUpdate(settings.copy(hapticIntensity = intensity)) },
                        label = { Text(intensity.label, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
        }

        item { HorizontalDivider(Modifier.padding(vertical = 8.dp)) }

        item {
            Text("PREFERENCES", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Show streak counter", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "Display subtle day counts on recurring tasks",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = settings.showStreaks,
                    onCheckedChange = { onUpdate(settings.copy(showStreaks = it)) }
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Auto-archive completed tasks", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "Automatically move completed one-off tasks to archive",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = settings.autoArchive,
                    onCheckedChange = { onUpdate(settings.copy(autoArchive = it)) }
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Show banner ads", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "Display top banner ads (disabled for ad-free experience)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = settings.showAds,
                    onCheckedChange = { onUpdate(settings.copy(showAds = it)) }
                )
            }
        }

        item {
            Column {
                Text(
                    "Daily reset hour: ${settings.resetHour}:00",
                    style = MaterialTheme.typography.bodyLarge
                )
                Text(
                    "Recurring tasks refresh at this hour each day",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Slider(
                    value = settings.resetHour.toFloat(),
                    onValueChange = { onUpdate(settings.copy(resetHour = it.toInt())) },
                    valueRange = 0f..6f,
                    steps = 5
                )
            }
        }

        item { HorizontalDivider(Modifier.padding(vertical = 8.dp)) }

        item {
            Text("BACKUP & RESTORE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = {
                    val json = repository.exportTasksJson()
                    clipboardManager.setText(AnnotatedString(json))
                    statusMessage = "Exported JSON copied to clipboard!"
                }) {
                    Text("Export JSON")
                }
                OutlinedButton(onClick = {
                    importText = ""
                    showImportDialog = true
                }) {
                    Text("Import JSON")
                }
            }
            if (statusMessage != null) {
                Text(
                    text = statusMessage!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        }

        item { HorizontalDivider(Modifier.padding(vertical = 8.dp)) }

        item {
            Text("ABOUT & LEGAL", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        }

        item {
            val context = LocalContext.current
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                TextButton(onClick = {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://physicsnik.github.io/momentum/privacy-policy.html"))
                    context.startActivity(intent)
                }) {
                    Text("Privacy Policy")
                }
                TextButton(onClick = {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://physicsnik.github.io/momentum/terms.html"))
                    context.startActivity(intent)
                }) {
                    Text("Terms of Service")
                }
            }
        }
    }
}
