package com.xx.minitasks.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import com.xx.minitasks.data.TaskRepository
import com.xx.minitasks.model.AccentColor
import com.xx.minitasks.model.AppSettings
import com.xx.minitasks.model.EndConditionType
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

private enum class Screen { TODAY, PLANNED, ARCHIVE, SETTINGS }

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

    if (currentScreen != Screen.TODAY) {
        BackHandler {
            currentScreen = Screen.TODAY
        }
    }

    if (settings.isFirstRun) {
        QuickWalkthroughDialog(
            onDismiss = {
                val updated = settings.copy(isFirstRun = false)
                settings = updated
                repository.saveSettings(updated)
            }
        )
    }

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

    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val currentSettings = repository.loadSettings()
                settings = currentSettings
                tasks = repository.refreshRecurringIfNeeded(repository.loadTasks(), currentSettings)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val today = repository.logicalToday(settings.resetHour)

    LaunchedEffect(today) {
        tasks = repository.refreshRecurringIfNeeded(repository.loadTasks(), settings)
    }

    val isWeekday = today.dayOfWeek != DayOfWeek.SATURDAY && today.dayOfWeek != DayOfWeek.SUNDAY
    val isWeekend = today.dayOfWeek == DayOfWeek.SATURDAY || today.dayOfWeek == DayOfWeek.SUNDAY

    val todayRecurring = tasks.filter { task ->
        if (!task.isRecurring) return@filter false

        if (task.endType == EndConditionType.ON_DATE && task.endDate != null) {
            try {
                val end = LocalDate.parse(task.endDate)
                if (today.isAfter(end)) return@filter false
            } catch (_: Exception) {}
        }
        if (task.endType == EndConditionType.AFTER_COUNT && task.endAfterCount != null) {
            if (task.history.size >= task.endAfterCount) return@filter false
        }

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
                .safeDrawingPadding()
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
                                    Screen.PLANNED -> "Planned Tasks"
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
                                IconButton(onClick = { currentScreen = Screen.PLANNED }) {
                                    Icon(Icons.Rounded.CalendarMonth, contentDescription = "Planned Tasks")
                                }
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
                    onAdd = { title, type, dueDate, startDate, interval, endType, endDate, endAfterCount ->
                        val newTask = Task(
                            title = title.trim(),
                            type = type,
                            dueDate = if (type == TaskType.GENERAL) dueDate else null,
                            startDate = if (type.isRecurring) startDate else null,
                            interval = if (type.isRecurring) interval else 1,
                            createdDayOfWeek = today.dayOfWeek.value,
                            endType = if (type.isRecurring) endType else EndConditionType.NEVER,
                            endDate = if (type.isRecurring && endType == EndConditionType.ON_DATE) endDate else null,
                            endAfterCount = if (type.isRecurring && endType == EndConditionType.AFTER_COUNT) endAfterCount else null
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

                Screen.PLANNED -> PlannedContent(
                    modifier = Modifier.padding(innerPadding),
                    tasks = tasks,
                    today = today,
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
                                    completedDate = if (nowDone) todayStr else null,
                                    completedAtMillis = if (nowDone) System.currentTimeMillis() else null,
                                    history = newHistory
                                )
                            }
                        }
                        updateTasks(updated)
                        if (!task.isCompleted) {
                            showUndo("Completed \"${task.title}\"", prev)
                        }
                    },
                    onDelete = { task ->
                        taskFeedback(false)
                        val prev = tasks
                        updateTasks(tasks.filterNot { it.id == task.id })
                        showUndo("Deleted \"${task.title}\"", prev)
                    },
                    onUpdateTask = { updatedTask ->
                        val prev = tasks
                        val updated = tasks.map { if (it.id == updatedTask.id) updatedTask else it }
                        updateTasks(updated)
                        showUndo("Updated \"${updatedTask.title}\"", prev)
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
    onAdd: (String, TaskType, String?, String?, Int, EndConditionType, String?, Int?) -> Unit,
    onToggle: (Task) -> Unit,
    onSkip: (Task) -> Unit,
    onDelete: (Task) -> Unit
) {
    var inputText by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf(TaskType.GENERAL) }
    var selectedDueDate by remember { mutableStateOf<String?>(today.toString()) }
    var selectedStartDate by remember { mutableStateOf<String?>(today.toString()) }
    var selectedInterval by remember { mutableIntStateOf(1) }
    var selectedEndType by remember { mutableStateOf(EndConditionType.NEVER) }
    var selectedEndDate by remember { mutableStateOf<String?>(today.plusMonths(1).toString()) }
    var selectedEndAfterCount by remember { mutableIntStateOf(10) }
    var showDueDatePicker by remember { mutableStateOf(false) }
    var showStartDatePicker by remember { mutableStateOf(false) }
    var showEndDatePicker by remember { mutableStateOf(false) }
    var showCountInputDialog by remember { mutableStateOf(false) }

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

    if (showEndDatePicker) {
        val initialMillis = selectedEndDate?.let {
            try {
                LocalDate.parse(it).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
            } catch (_: Exception) { null }
        } ?: System.currentTimeMillis()

        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showEndDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { millis ->
                        val pickedDate = Instant.ofEpochMilli(millis)
                            .atZone(ZoneOffset.UTC)
                            .toLocalDate()
                        selectedEndDate = pickedDate.toString()
                    }
                    showEndDatePicker = false
                }) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEndDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showCountInputDialog) {
        var tempCountText by remember { mutableStateOf(selectedEndAfterCount.toString()) }
        AlertDialog(
            onDismissRequest = { showCountInputDialog = false },
            title = { Text("Repetition Count", style = MaterialTheme.typography.titleLarge) },
            text = {
                OutlinedTextField(
                    value = tempCountText,
                    onValueChange = { tempCountText = it.filter { c -> c.isDigit() } },
                    label = { Text("Number of times") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val cnt = tempCountText.toIntOrNull()?.coerceAtLeast(1) ?: 10
                    selectedEndAfterCount = cnt
                    selectedEndType = EndConditionType.AFTER_COUNT
                    showCountInputDialog = false
                }) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCountInputDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    val todayStr = today.toString()
    val uncompletedGeneral = general.filter { !it.isCompleted }
    val dueToday = uncompletedGeneral.filter { it.dueDate == null || it.dueDate == todayStr }
    val overdue = uncompletedGeneral.filter { it.dueDate != null && it.dueDate < todayStr }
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
        val listState = rememberLazyListState()

        LaunchedEffect(allDoneToday) {
            if (allDoneToday) {
                listState.animateScrollToItem(0)
            }
        }

        LazyColumn(
            state = listState,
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
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                softWrap = false
                            )
                            Text(
                                text = "Take a breath · Momentum maintained 🌿",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false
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
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                // Row 1: Compact Task Types side-by-side
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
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
                    Column(
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.padding(bottom = 2.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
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

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                        ) {
                            Text(
                                "Ends:",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 2.dp, end = 2.dp)
                            )

                            FilterChip(
                                selected = selectedEndType == EndConditionType.NEVER,
                                onClick = { selectedEndType = EndConditionType.NEVER },
                                label = { Text("Never", style = MaterialTheme.typography.labelSmall) }
                            )

                            FilterChip(
                                selected = selectedEndType == EndConditionType.ON_DATE,
                                onClick = {
                                    selectedEndType = EndConditionType.ON_DATE
                                    showEndDatePicker = true
                                },
                                label = {
                                    val labelText = if (selectedEndType == EndConditionType.ON_DATE && selectedEndDate != null) {
                                        "On: ${formatDateLabel(selectedEndDate, today)}"
                                    } else "On date"
                                    Text(labelText, style = MaterialTheme.typography.labelSmall)
                                }
                            )

                            FilterChip(
                                selected = selectedEndType == EndConditionType.AFTER_COUNT,
                                onClick = {
                                    selectedEndType = EndConditionType.AFTER_COUNT
                                    showCountInputDialog = true
                                },
                                label = {
                                    val labelText = if (selectedEndType == EndConditionType.AFTER_COUNT) {
                                        "After: ${selectedEndAfterCount}x"
                                    } else "After count"
                                    Text(labelText, style = MaterialTheme.typography.labelSmall)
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

                                onAdd(parsed.cleanTitle, selectedType, targetDueDate, targetStartDate, targetInterval, selectedEndType, selectedEndDate, selectedEndAfterCount)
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

                                onAdd(parsed.cleanTitle, selectedType, targetDueDate, targetStartDate, targetInterval, selectedEndType, selectedEndDate, selectedEndAfterCount)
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlannedContent(
    modifier: Modifier,
    tasks: List<Task>,
    today: LocalDate,
    onToggle: (Task) -> Unit,
    onDelete: (Task) -> Unit,
    onUpdateTask: (Task) -> Unit
) {
    var editingTask by remember { mutableStateOf<Task?>(null) }

    if (editingTask != null) {
        val task = editingTask!!
        var editTitle by remember { mutableStateOf(task.title) }
        var editType by remember { mutableStateOf(task.type) }
        var editInterval by remember { mutableStateOf(task.interval.toString()) }
        var editDate by remember { mutableStateOf(task.startDate ?: task.dueDate ?: today.toString()) }
        var showDatePicker by remember { mutableStateOf(false) }
        var editEndType by remember { mutableStateOf(task.endType) }
        var editEndDate by remember { mutableStateOf(task.endDate ?: today.plusMonths(1).toString()) }
        var editEndAfterCount by remember { mutableIntStateOf(task.endAfterCount ?: 10) }
        var showEndDatePicker by remember { mutableStateOf(false) }
        var showEditCountInputDialog by remember { mutableStateOf(false) }

        if (showDatePicker) {
            val initialMillis = try {
                LocalDate.parse(editDate).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
            } catch (_: Exception) { System.currentTimeMillis() }

            val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
            DatePickerDialog(
                onDismissRequest = { showDatePicker = false },
                confirmButton = {
                    TextButton(onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            val picked = Instant.ofEpochMilli(millis)
                                .atZone(ZoneOffset.UTC)
                                .toLocalDate()
                            editDate = picked.toString()
                        }
                        showDatePicker = false
                    }) {
                        Text("OK")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDatePicker = false }) {
                        Text("Cancel")
                    }
                }
            ) {
                DatePicker(state = datePickerState)
            }
        }

        if (showEndDatePicker) {
            val initialMillis = try {
                LocalDate.parse(editEndDate).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
            } catch (_: Exception) { System.currentTimeMillis() }

            val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
            DatePickerDialog(
                onDismissRequest = { showEndDatePicker = false },
                confirmButton = {
                    TextButton(onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            val picked = Instant.ofEpochMilli(millis)
                                .atZone(ZoneOffset.UTC)
                                .toLocalDate()
                            editEndDate = picked.toString()
                        }
                        showEndDatePicker = false
                    }) {
                        Text("OK")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showEndDatePicker = false }) {
                        Text("Cancel")
                    }
                }
            ) {
                DatePicker(state = datePickerState)
            }
        }

        if (showEditCountInputDialog) {
            var tempCountText by remember { mutableStateOf(editEndAfterCount.toString()) }
            AlertDialog(
                onDismissRequest = { showEditCountInputDialog = false },
                title = { Text("Repetition Count", style = MaterialTheme.typography.titleLarge) },
                text = {
                    OutlinedTextField(
                        value = tempCountText,
                        onValueChange = { tempCountText = it.filter { c -> c.isDigit() } },
                        label = { Text("Number of times") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        val cnt = tempCountText.toIntOrNull()?.coerceAtLeast(1) ?: 10
                        editEndAfterCount = cnt
                        editEndType = EndConditionType.AFTER_COUNT
                        showEditCountInputDialog = false
                    }) {
                        Text("OK")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showEditCountInputDialog = false }) {
                        Text("Cancel")
                    }
                }
            )
        }

        AlertDialog(
            onDismissRequest = { editingTask = null },
            title = { Text("Edit Task", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    OutlinedTextField(
                        value = editTitle,
                        onValueChange = { editTitle = it },
                        label = { Text("Task Title") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Frequency / Type", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                        ) {
                            TaskType.entries.forEach { type ->
                                FilterChip(
                                    selected = editType == type,
                                    onClick = { editType = type },
                                    label = { Text(type.label, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            if (editType.isRecurring) "Start Date" else "Due Date",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        OutlinedButton(
                            onClick = { showDatePicker = true },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(formatDateLabel(editDate, today))
                        }
                    }

                    if (editType.isRecurring) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Interval", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                            ) {
                                val unitLabel = if (editType == TaskType.WEEKLY) "wk" else "d"
                                listOf(1, 2, 3, 4, 7).forEach { valInt ->
                                    FilterChip(
                                        selected = editInterval.toIntOrNull() == valInt,
                                        onClick = { editInterval = valInt.toString() },
                                        label = { Text("$valInt $unitLabel", style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("End Condition", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                            ) {
                                FilterChip(
                                    selected = editEndType == EndConditionType.NEVER,
                                    onClick = { editEndType = EndConditionType.NEVER },
                                    label = { Text("Never", style = MaterialTheme.typography.labelSmall) }
                                )

                                FilterChip(
                                    selected = editEndType == EndConditionType.ON_DATE,
                                    onClick = {
                                        editEndType = EndConditionType.ON_DATE
                                        showEndDatePicker = true
                                    },
                                    label = {
                                        val labelText = if (editEndType == EndConditionType.ON_DATE) {
                                            "On: ${formatDateLabel(editEndDate, today)}"
                                        } else "On date"
                                        Text(labelText, style = MaterialTheme.typography.labelSmall)
                                    }
                                )

                                FilterChip(
                                    selected = editEndType == EndConditionType.AFTER_COUNT,
                                    onClick = {
                                        editEndType = EndConditionType.AFTER_COUNT
                                        showEditCountInputDialog = true
                                    },
                                    label = {
                                        val labelText = if (editEndType == EndConditionType.AFTER_COUNT) {
                                            "After: ${editEndAfterCount}x"
                                        } else "After count"
                                        Text(labelText, style = MaterialTheme.typography.labelSmall)
                                    }
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val intervalVal = editInterval.toIntOrNull()?.coerceAtLeast(1) ?: 1
                        val updated = task.copy(
                            title = editTitle.ifEmpty { task.title },
                            type = editType,
                            interval = intervalVal,
                            startDate = if (editType.isRecurring) editDate else task.startDate,
                            dueDate = if (!editType.isRecurring) editDate else task.dueDate,
                            endType = if (editType.isRecurring) editEndType else EndConditionType.NEVER,
                            endDate = if (editType.isRecurring && editEndType == EndConditionType.ON_DATE) editEndDate else null,
                            endAfterCount = if (editType.isRecurring && editEndType == EndConditionType.AFTER_COUNT) editEndAfterCount else null
                        )
                        onUpdateTask(updated)
                        editingTask = null
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingTask = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    val recurringTasks = tasks.filter { it.isRecurring }
    val thirtyDaysLaterStr = today.plusDays(30).toString()
    val todayStr = today.toString()
    val oneOffPlanned = tasks.filter {
        !it.isRecurring && !it.isCompleted && it.dueDate != null && it.dueDate >= todayStr && it.dueDate <= thirtyDaysLaterStr
    }.sortedBy { it.dueDate }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Section 1: Recurring Tasks Overview at the Beginning
        Text(
            text = "Recurring Habits Overview",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold
        )

        if (recurringTasks.isEmpty()) {
            Text(
                text = "No recurring habits configured.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                recurringTasks.forEach { task ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f), RoundedCornerShape(8.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(text = "⚡", style = MaterialTheme.typography.bodyMedium)
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = task.title,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = buildString {
                                    append(task.type.label)
                                    if (task.interval > 1) append(" (every ${task.interval} days)")
                                    if (task.startDate != null) append(" · Starts ${formatDateLabel(task.startDate, today)}")
                                    when (task.endType) {
                                        EndConditionType.ON_DATE -> if (task.endDate != null) append(" · Ends ${formatDateLabel(task.endDate, today)}")
                                        EndConditionType.AFTER_COUNT -> if (task.endAfterCount != null) append(" · Ends after ${task.endAfterCount}x (${task.history.size}/${task.endAfterCount})")
                                        EndConditionType.NEVER -> {}
                                    }
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                            )
                        }
                        IconButton(onClick = { editingTask = task }) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit")
                        }
                        IconButton(onClick = { onDelete(task) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete")
                        }
                    }
                }
            }
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

        // Section 2: One-off Tasks with Dates (Today & Next 30 Days)
        Text(
            text = "Planned Tasks (Today & Next 30 Days)",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold
        )

        if (oneOffPlanned.isEmpty()) {
            Text(
                text = "No tasks planned for today or the next 30 days.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                oneOffPlanned.forEach { task ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = task.isCompleted,
                            onCheckedChange = { onToggle(task) }
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = task.title,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            val dateLabel = formatDateLabel(task.dueDate, today)
                            if (dateLabel.isNotEmpty()) {
                                Text(
                                    text = dateLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        IconButton(onClick = { editingTask = task }) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit")
                        }
                        IconButton(onClick = { onDelete(task) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete")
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

        item {
            OutlinedButton(
                onClick = {
                    onUpdate(settings.copy(isFirstRun = true))
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Info, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Replay Quick Walkthrough")
            }
        }

        item { HorizontalDivider(Modifier.padding(vertical = 8.dp)) }

        item {
            Text("FEEDBACK & RATING", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        }

        item {
            val context = LocalContext.current
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.2f)
                ),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Star,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Enjoying DailyTick?",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                "Your rating and feedback help us improve!",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = {
                                val packageName = context.packageName
                                val marketIntent = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$packageName")).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                try {
                                    context.startActivity(marketIntent)
                                } catch (_: Exception) {
                                    val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$packageName")).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                    try { context.startActivity(webIntent) } catch (_: Exception) {}
                                }
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.StarRate, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Rate App")
                        }

                        OutlinedButton(
                            onClick = {
                                val emailIntent = Intent(Intent.ACTION_SENDTO).apply {
                                    data = Uri.parse("mailto:physicsnik@gmail.com")
                                    putExtra(Intent.EXTRA_SUBJECT, "DailyTick Feedback (v1.4)")
                                }
                                try {
                                    context.startActivity(emailIntent)
                                } catch (_: Exception) {
                                    clipboardManager.setText(AnnotatedString("physicsnik@gmail.com"))
                                    statusMessage = "Feedback email copied: physicsnik@gmail.com"
                                }
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.Mail, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Feedback")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickWalkthroughDialog(
    onDismiss: () -> Unit
) {
    var currentPage by remember { mutableIntStateOf(0) }
    val pages = remember {
        listOf(
            WalkthroughPage(
                icon = Icons.Rounded.FlashOn,
                title = "Natural Language Entry",
                subtitle = "Smart & Instant Scheduling",
                description = "Simply type tasks like \"Buy groceries tomorrow\" or \"Gym Friday\". DailyTick automatically detects dates and schedules your task."
            ),
            WalkthroughPage(
                icon = Icons.Rounded.Repeat,
                title = "Habits & Consistency",
                subtitle = "Build Daily Momentum",
                description = "Track recurring daily, weekday, or weekly habits. Swipe right to complete and maintain visual 7-day streak dots!"
            ),
            WalkthroughPage(
                icon = Icons.Rounded.CalendarMonth,
                title = "30-Day Planning & Themes",
                subtitle = "Customizable & Private",
                description = "View your 30-day schedule in Planned view, switch to true OLED Black mode, and back up data locally anytime."
            )
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = null,
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                    modifier = Modifier.size(64.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = pages[currentPage].icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = pages[currentPage].title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = pages[currentPage].subtitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Text(
                    text = pages[currentPage].description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    lineHeight = 20.sp
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    pages.indices.forEach { index ->
                        Box(
                            modifier = Modifier
                                .size(if (index == currentPage) 10.dp else 6.dp)
                                .clip(CircleShape)
                                .background(
                                    if (index == currentPage) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
                                )
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (currentPage < pages.size - 1) {
                        currentPage++
                    } else {
                        onDismiss()
                    }
                },
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(if (currentPage < pages.size - 1) "Next" else "Get Started")
            }
        },
        dismissButton = {
            if (currentPage < pages.size - 1) {
                TextButton(onClick = onDismiss) {
                    Text("Skip")
                }
            }
        },
        shape = RoundedCornerShape(24.dp)
    )
}

private data class WalkthroughPage(
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val title: String,
    val subtitle: String,
    val description: String
)
