package com.ticktickclone.ui

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ticktickclone.AiConfig
import com.ticktickclone.AppLanguage
import com.ticktickclone.AppSettings
import com.ticktickclone.AppThemeMode
import com.ticktickclone.CalendarType
import com.ticktickclone.CalendarUtils
import com.ticktickclone.ChatMessage
import com.ticktickclone.FocusMode
import com.ticktickclone.FocusSession
import com.ticktickclone.PomoAlertMode
import com.ticktickclone.ReminderScheduler
import com.ticktickclone.S
import com.ticktickclone.Subtask
import com.ticktickclone.TaskItem
import com.ticktickclone.TaskStore
import com.ticktickclone.TickTickAiService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalDateTime

@Composable
fun TasksScreen(
    tasks: List<TaskItem>,
    settings: AppSettings,
    aiConfig: AiConfig,
    onUpdateTasks: (List<TaskItem>) -> Unit,
    onError: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val strings = S(settings.language)
    var expandedTaskIds by remember { mutableStateOf(setOf<String>()) }
    var generatingTaskIds by remember { mutableStateOf(setOf<String>()) }
    var showCompleted by remember { mutableStateOf(false) }
    var pickingForTask by remember { mutableStateOf<TaskItem?>(null) }
    var pickingForSubtask by remember { mutableStateOf<Pair<String, Subtask>?>(null) }

    val activeTasks = remember(tasks) { tasks.filter { !it.isDone } }
    val completedTasks = remember(tasks) { tasks.filter { it.isDone } }

    if (tasks.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(strings.noTasks, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(activeTasks, key = { it.id }) { task ->
                TaskCard(
                    task = task,
                    calendarType = settings.calendarType,
                    language = settings.language,
                    isExpanded = task.id in expandedTaskIds,
                    isGenerating = task.id in generatingTaskIds,
                    onToggleExpand = {
                        expandedTaskIds = if (task.id in expandedTaskIds) {
                            expandedTaskIds - task.id
                        } else {
                            expandedTaskIds + task.id
                        }
                    },
                    onToggleDone = {
                        val nowStr = LocalDateTime.now().toString().take(16)
                        onUpdateTasks(tasks.map {
                            if (it.id == task.id) it.copy(isDone = true, completedAt = nowStr) else it
                        })
                    },
                    onChangePriority = { prio ->
                        onUpdateTasks(tasks.map { if (it.id == task.id) it.copy(priority = prio) else it })
                    },
                    onPickDateTime = { pickingForTask = task },
                    onAddSubtask = { subTitle ->
                        onUpdateTasks(tasks.map {
                            if (it.id == task.id) it.copy(subtasks = it.subtasks + Subtask(title = subTitle)) else it
                        })
                    },
                    onToggleSubtask = { subId ->
                        onUpdateTasks(tasks.map { t ->
                            if (t.id == task.id) {
                                t.copy(subtasks = t.subtasks.map { s ->
                                    if (s.id == subId) s.copy(isDone = !s.isDone) else s
                                })
                            } else t
                        })
                    },
                    onDeleteSubtask = { subId ->
                        onUpdateTasks(tasks.map { t ->
                            if (t.id == task.id) t.copy(subtasks = t.subtasks.filterNot { it.id == subId }) else t
                        })
                    },
                    onPickSubtaskDateTime = { sub -> pickingForSubtask = task.id to sub },
                    onDelete = { onUpdateTasks(tasks.filterNot { it.id == task.id }) },
                    onGenerateSubtasks = {
                        if (task.id !in generatingTaskIds) {
                            generatingTaskIds = generatingTaskIds + task.id
                            scope.launch {
                                val res = withContext(Dispatchers.IO) {
                                    TickTickAiService.generateSubtasks(task.title, task.notes, aiConfig)
                                }
                                generatingTaskIds = generatingTaskIds - task.id
                                res.onSuccess { list ->
                                    val subs = list.map { Subtask(title = it) }
                                    onUpdateTasks(tasks.map {
                                        if (it.id == task.id) it.copy(subtasks = it.subtasks + subs) else it
                                    })
                                    expandedTaskIds = expandedTaskIds + task.id
                                }.onFailure { onError(it.message ?: "AI error") }
                            }
                        }
                    }
                )
            }

            if (completedTasks.isNotEmpty()) {
                item(key = "completed_header") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showCompleted = !showCompleted }
                            .padding(vertical = 8.dp, horizontal = 4.dp)
                    ) {
                        Text(
                            text = "${strings.completed} (${completedTasks.size})",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = if (showCompleted) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (showCompleted) {
                    items(completedTasks, key = { it.id }) { task ->
                        TaskCard(
                            task = task,
                            calendarType = settings.calendarType,
                            language = settings.language,
                            isExpanded = task.id in expandedTaskIds,
                            isGenerating = false,
                            onToggleExpand = {
                                expandedTaskIds = if (task.id in expandedTaskIds) {
                                    expandedTaskIds - task.id
                                } else {
                                    expandedTaskIds + task.id
                                }
                            },
                            onToggleDone = {
                                onUpdateTasks(tasks.map {
                                    if (it.id == task.id) it.copy(isDone = false, completedAt = null) else it
                                })
                            },
                            onChangePriority = { prio ->
                                onUpdateTasks(tasks.map { if (it.id == task.id) it.copy(priority = prio) else it })
                            },
                            onPickDateTime = { pickingForTask = task },
                            onAddSubtask = {},
                            onToggleSubtask = { subId ->
                                onUpdateTasks(tasks.map { t ->
                                    if (t.id == task.id) {
                                        t.copy(subtasks = t.subtasks.map { s ->
                                            if (s.id == subId) s.copy(isDone = !s.isDone) else s
                                        })
                                    } else t
                                })
                            },
                            onDeleteSubtask = { subId ->
                                onUpdateTasks(tasks.map { t ->
                                    if (t.id == task.id) t.copy(subtasks = t.subtasks.filterNot { it.id == subId }) else t
                                })
                            },
                            onPickSubtaskDateTime = { sub -> pickingForSubtask = task.id to sub },
                            onDelete = { onUpdateTasks(tasks.filterNot { it.id == task.id }) },
                            onGenerateSubtasks = {}
                        )
                    }
                }
            }
        }
    }

    pickingForTask?.let { target ->
        DateTimePickerDialog(
            initialDate = target.dueDate,
            initialTime = target.dueTime,
            calendarType = settings.calendarType,
            language = settings.language,
            onDismiss = { pickingForTask = null },
            onConfirm = { d, t ->
                onUpdateTasks(tasks.map {
                    if (it.id == target.id) it.copy(dueDate = d, dueTime = t) else it
                })
                pickingForTask = null
            }
        )
    }

    pickingForSubtask?.let { (taskId, sub) ->
        DateTimePickerDialog(
            initialDate = sub.dueDate,
            initialTime = sub.dueTime,
            calendarType = settings.calendarType,
            language = settings.language,
            onDismiss = { pickingForSubtask = null },
            onConfirm = { d, t ->
                onUpdateTasks(tasks.map { task ->
                    if (task.id == taskId) {
                        task.copy(subtasks = task.subtasks.map { s ->
                            if (s.id == sub.id) s.copy(dueDate = d, dueTime = t) else s
                        })
                    } else task
                })
                pickingForSubtask = null
            }
        )
    }
}

@Composable
fun CalendarScreen(
    tasks: List<TaskItem>,
    settings: AppSettings,
    onUpdateTasks: (List<TaskItem>) -> Unit
) {
    val strings = S(settings.language)
    var dayCount by remember { mutableIntStateOf(3) }
    var startDate by remember { mutableStateOf(LocalDate.now()) }
    var editingTask by remember { mutableStateOf<TaskItem?>(null) }

    val days = remember(startDate, dayCount) { (0 until dayCount).map { startDate.plusDays(it.toLong()) } }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { startDate = startDate.minusDays(dayCount.toLong()) }) {
                    Icon(Icons.Default.ChevronLeft, contentDescription = null)
                }
                TextButton(onClick = { startDate = LocalDate.now() }) { Text(strings.today) }
                IconButton(onClick = { startDate = startDate.plusDays(dayCount.toLong()) }) {
                    Icon(Icons.Default.ChevronRight, contentDescription = null)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = dayCount == 1, onClick = { dayCount = 1 }, label = { Text("1D") })
                FilterChip(selected = dayCount == 3, onClick = { dayCount = 3 }, label = { Text("3D") })
            }
        }

        Row(modifier = Modifier.fillMaxWidth().padding(start = 48.dp, bottom = 6.dp)) {
            days.forEach { d ->
                Text(
                    text = CalendarUtils.formatDate(d.toString(), settings.calendarType, settings.language),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(horizontal = 2.dp)
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 96.dp)
        ) {
            items((6..23).toList()) { hour ->
                val hourStr = "%02d:00".format(hour)
                Row(
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = hourStr,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(48.dp).padding(top = 4.dp)
                    )
                    days.forEach { day ->
                        val dayIso = day.toString()
                        val slotTasks = tasks.filter { t ->
                            t.dueDate == dayIso && t.dueTime?.startsWith("%02d:".format(hour)) == true
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .padding(1.dp)
                                .background(
                                    MaterialTheme.colorScheme.surfaceContainerLow,
                                    RoundedCornerShape(4.dp)
                                )
                        ) {
                            Column(modifier = Modifier.padding(2.dp)) {
                                slotTasks.forEach { t ->
                                    Surface(
                                        color = Color(t.priority.colorHex).copy(alpha = 0.2f),
                                        shape = RoundedCornerShape(4.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { editingTask = t }
                                    ) {
                                        Text(
                                            text = "${t.dueTime} ${t.title}",
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                HorizontalDivider(thickness = 0.5.dp)
            }
        }
    }

    editingTask?.let { target ->
        DateTimePickerDialog(
            initialDate = target.dueDate,
            initialTime = target.dueTime,
            calendarType = settings.calendarType,
            language = settings.language,
            onDismiss = { editingTask = null },
            onConfirm = { d, t ->
                onUpdateTasks(tasks.map {
                    if (it.id == target.id) it.copy(dueDate = d, dueTime = t) else it
                })
                editingTask = null
            }
        )
    }
}

@Composable
fun FocusScreen(
    tasks: List<TaskItem>,
    settings: AppSettings,
    onUpdateSettings: (AppSettings) -> Unit,
    onLogSession: (FocusSession) -> Unit
) {
    val context = LocalContext.current
    val strings = S(settings.language)
    var mode by remember { mutableStateOf(FocusMode.POMO) }
    var isRunning by remember { mutableStateOf(false) }
    var elapsedSeconds by remember { mutableIntStateOf(0) }
    var selectedTask by remember { mutableStateOf<TaskItem?>(null) }
    var customFocusTitle by remember { mutableStateOf(strings.focus) }
    var showTaskPicker by remember { mutableStateOf(false) }

    val totalPomoSeconds = settings.pomoFocusMinutes * 60

    LaunchedEffect(isRunning, mode, totalPomoSeconds) {
        while (isRunning) {
            delay(1000L)
            elapsedSeconds++
            if (mode == FocusMode.POMO && elapsedSeconds >= totalPomoSeconds) {
                isRunning = false
                ReminderScheduler.notifyPomo(
                    context = context,
                    title = strings.pomo,
                    body = selectedTask?.title ?: customFocusTitle,
                    mode = settings.pomoAlertMode,
                    notificationsEnabled = settings.notificationsEnabled
                )
                onLogSession(
                    FocusSession(
                        taskId = selectedTask?.id,
                        taskTitle = selectedTask?.title ?: customFocusTitle,
                        mode = mode,
                        durationSeconds = elapsedSeconds,
                        completedAt = LocalDateTime.now().toString().take(16)
                    )
                )
                elapsedSeconds = 0
            }
        }
    }

    val displaySeconds = if (mode == FocusMode.POMO) {
        (totalPomoSeconds - elapsedSeconds).coerceAtLeast(0)
    } else {
        elapsedSeconds
    }
    val progress = if (mode == FocusMode.POMO && totalPomoSeconds > 0) {
        1f - (elapsedSeconds.toFloat() / totalPomoSeconds.toFloat())
    } else {
        ((elapsedSeconds % 60) / 60f)
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        TabRow(selectedTabIndex = if (mode == FocusMode.POMO) 0 else 1) {
            Tab(
                selected = mode == FocusMode.POMO,
                onClick = { isRunning = false; elapsedSeconds = 0; mode = FocusMode.POMO },
                text = { Text(strings.pomo) }
            )
            Tab(
                selected = mode == FocusMode.STOPWATCH,
                onClick = { isRunning = false; elapsedSeconds = 0; mode = FocusMode.STOPWATCH },
                text = { Text(strings.stopwatch) }
            )
        }

        AssistChip(
            onClick = { showTaskPicker = true },
            label = { Text("${strings.focus} > ${selectedTask?.title ?: customFocusTitle}") }
        )

        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(210.dp)) {
            val trackColor = MaterialTheme.colorScheme.surfaceVariant
            val activeColor = MaterialTheme.colorScheme.primary
            Canvas(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                drawArc(
                    color = trackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(width = 14.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    color = activeColor,
                    startAngle = -90f,
                    sweepAngle = 360f * progress.coerceIn(0f, 1f),
                    useCenter = false,
                    style = Stroke(width = 14.dp.toPx(), cap = StrokeCap.Round)
                )
            }
            Text(
                text = "%02d:%02d".format(displaySeconds / 60, displaySeconds % 60),
                style = MaterialTheme.typography.displayMedium,
                fontWeight = FontWeight.Bold
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = { isRunning = !isRunning }) {
                Icon(if (isRunning) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(if (isRunning) strings.pause else strings.start)
            }
            if (elapsedSeconds > 0) {
                OutlinedButton(onClick = {
                    isRunning = false
                    onLogSession(
                        FocusSession(
                            taskId = selectedTask?.id,
                            taskTitle = selectedTask?.title ?: customFocusTitle,
                            mode = mode,
                            durationSeconds = elapsedSeconds,
                            completedAt = LocalDateTime.now().toString().take(16)
                        )
                    )
                    elapsedSeconds = 0
                }) {
                    Icon(Icons.Default.Stop, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text(strings.finish)
                }
            }
            IconButton(onClick = { isRunning = false; elapsedSeconds = 0 }) {
                Icon(Icons.Default.Refresh, contentDescription = strings.reset)
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = settings.pomoAlertMode == PomoAlertMode.NOTIFICATION,
                onClick = { onUpdateSettings(settings.copy(pomoAlertMode = PomoAlertMode.NOTIFICATION)) },
                leadingIcon = { Icon(Icons.Default.Notifications, contentDescription = null) },
                label = { Text(strings.notifications) }
            )
            FilterChip(
                selected = settings.pomoAlertMode == PomoAlertMode.VIBRATION,
                onClick = { onUpdateSettings(settings.copy(pomoAlertMode = PomoAlertMode.VIBRATION)) },
                leadingIcon = { Icon(Icons.Default.Vibration, contentDescription = null) },
                label = { Text(strings.pomoAlert) }
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(15, 25, 45).forEach { mins ->
                FilterChip(
                    selected = settings.pomoFocusMinutes == mins,
                    onClick = { onUpdateSettings(settings.copy(pomoFocusMinutes = mins)) },
                    label = { Text("${mins}m") }
                )
            }
        }
    }

    if (showTaskPicker) {
        var customInput by remember { mutableStateOf(customFocusTitle) }
        AlertDialog(
            onDismissRequest = { showTaskPicker = false },
            title = { Text(strings.focus) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = customInput,
                        onValueChange = { customInput = it },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyColumn(modifier = Modifier.height(180.dp)) {
                        items(tasks.filter { !it.isDone }, key = { it.id }) { t ->
                            Text(
                                text = t.title,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedTask = t
                                        showTaskPicker = false
                                    }
                                    .padding(vertical = 8.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    selectedTask = null
                    customFocusTitle = customInput.trim().ifEmpty { strings.focus }
                    showTaskPicker = false
                }) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = { showTaskPicker = false }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
fun AiScreen(
    state: TaskStore.AppState,
    aiConfig: AiConfig,
    onAppendMessages: (List<ChatMessage>) -> Unit
) {
    val scope = rememberCoroutineScope()
    val strings = S(state.settings.language)
    var input by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }

    fun sendPrompt(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || isLoading) return
        val nowStr = LocalDateTime.now().toString().take(16)
        val userMsg = ChatMessage(isUser = true, text = trimmed, timestamp = nowStr)
        onAppendMessages(listOf(userMsg))
        input = ""
        isLoading = true
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                TickTickAiService.chatWithContext(trimmed, state, aiConfig)
            }
            isLoading = false
            val replyText = res.getOrElse { "Error: ${it.message ?: "Unknown"}" }
            val aiMsg = ChatMessage(
                isUser = false,
                text = replyText,
                timestamp = LocalDateTime.now().toString().take(16)
            )
            onAppendMessages(listOf(aiMsg))
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AssistChip(onClick = { sendPrompt(strings.summarizeToday) }, label = { Text(strings.summarizeToday) })
            AssistChip(onClick = { sendPrompt(strings.tomorrowsPlan) }, label = { Text(strings.tomorrowsPlan) })
            AssistChip(onClick = { sendPrompt(strings.next7DaysPlan) }, label = { Text(strings.next7DaysPlan) })
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth().padding(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(state.chatHistory, key = { it.id }) { msg ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (msg.isUser) Arrangement.End else Arrangement.Start
                ) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (msg.isUser) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            }
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(0.86f)
                    ) {
                        Text(
                            text = msg.text,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
            if (isLoading) {
                item { CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp) }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text(strings.askAiHint) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { sendPrompt(input) }),
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { sendPrompt(input) }, enabled = input.isNotBlank() && !isLoading) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = strings.send)
            }
        }
    }
}

@Composable
fun SettingsScreen(
    context: Context,
    state: TaskStore.AppState,
    aiConfig: AiConfig,
    onUpdateSettings: (AppSettings) -> Unit,
    onImportState: (TaskStore.AppState) -> Unit,
    onSaveAiConfig: (AiConfig) -> Unit,
    onMessage: (String) -> Unit
) {
    val settings = state.settings
    val strings = S(settings.language)

    var apiKey by remember(aiConfig) { mutableStateOf(aiConfig.apiKey) }
    var baseUrl by remember(aiConfig) { mutableStateOf(aiConfig.baseUrl) }
    var model by remember(aiConfig) { mutableStateOf(aiConfig.model) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use {
                    it.write(TaskStore.exportJson(state).toByteArray(Charsets.UTF_8))
                }
            }.onSuccess { onMessage("Exported") }
                .onFailure { onMessage(it.message ?: "Export failed") }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val json = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                TaskStore.importJson(json).getOrThrow()
            }.onSuccess { imported ->
                onImportState(imported)
                onMessage("Imported")
            }.onFailure { onMessage(it.message ?: "Import failed") }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(strings.theme, style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppThemeMode.entries.forEach { mode ->
                FilterChip(
                    selected = settings.theme == mode,
                    onClick = { onUpdateSettings(settings.copy(theme = mode)) },
                    label = { Text(mode.name) }
                )
            }
        }

        Text(strings.language, style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppLanguage.entries.forEach { lang ->
                FilterChip(
                    selected = settings.language == lang,
                    onClick = { onUpdateSettings(settings.copy(language = lang)) },
                    label = { Text(lang.name) }
                )
            }
        }

        Text(strings.calendarType, style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CalendarType.entries.forEach { cal ->
                FilterChip(
                    selected = settings.calendarType == cal,
                    onClick = { onUpdateSettings(settings.copy(calendarType = cal)) },
                    label = { Text(cal.name) }
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(strings.notifications, style = MaterialTheme.typography.titleSmall)
            Switch(
                checked = settings.notificationsEnabled,
                onCheckedChange = { onUpdateSettings(settings.copy(notificationsEnabled = it)) }
            )
        }

        Text(strings.retention, style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0, 7, 30, 90).forEach { days ->
                FilterChip(
                    selected = settings.retentionDays == days,
                    onClick = { onUpdateSettings(settings.copy(retentionDays = days)) },
                    label = { Text(if (days == 0) strings.never else "${days}d") }
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { exportLauncher.launch("ticktick_backup.json") }) {
                Text(strings.exportData)
            }
            OutlinedButton(onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) }) {
                Text(strings.importData)
            }
        }

        HorizontalDivider()
        Text(strings.aiSettings, style = MaterialTheme.typography.titleSmall)
        OutlinedTextField(
            value = apiKey,
            onValueChange = { apiKey = it },
            label = { Text("API Key") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = baseUrl,
            onValueChange = { baseUrl = it },
            label = { Text("Base URL") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = model,
            onValueChange = { model = it },
            label = { Text("Model") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Button(onClick = {
            onSaveAiConfig(AiConfig(apiKey = apiKey, baseUrl = baseUrl, model = model))
            onMessage("AI Settings saved")
        }) {
            Text(strings.save)
        }
    }
}
