package com.ticktickclone.ui

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PushPin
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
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
import com.ticktickclone.PomoAlertMode
import com.ticktickclone.Priority
import com.ticktickclone.S
import com.ticktickclone.Subtask
import com.ticktickclone.TaskItem
import com.ticktickclone.TaskList
import com.ticktickclone.TaskStore
import com.ticktickclone.TickTickAiService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalDateTime

@Composable
fun TasksScreen(
    tasks: List<TaskItem>,
    lists: List<TaskList>,
    settings: AppSettings,
    aiConfig: AiConfig,
    onUpdateTasks: (List<TaskItem>) -> Unit,
    onDeleteTask: (TaskItem) -> Unit,
    onError: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val strings = S(settings.language)
    var expandedTaskIds by remember { mutableStateOf(setOf<String>()) }
    var generatingTaskIds by remember { mutableStateOf(setOf<String>()) }
    var showCompleted by remember { mutableStateOf(false) }
    var pickingForTask by remember { mutableStateOf<TaskItem?>(null) }
    var editingTask by remember { mutableStateOf<TaskItem?>(null) }
    var editingSubtask by remember { mutableStateOf<Pair<String, Subtask>?>(null) }
    var longPressedTask by remember { mutableStateOf<TaskItem?>(null) }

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
                    onClick = { editingTask = task },
                    onLongClick = { longPressedTask = task },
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
                    onEditSubtask = { sub -> editingSubtask = task.id to sub },
                    onDeleteSubtask = { subId ->
                        onUpdateTasks(tasks.map { t ->
                            if (t.id == task.id) t.copy(subtasks = t.subtasks.filterNot { it.id == subId }) else t
                        })
                    },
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
                            onClick = { editingTask = task },
                            onLongClick = { longPressedTask = task },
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
                            onEditSubtask = { sub -> editingSubtask = task.id to sub },
                            onDeleteSubtask = { subId ->
                                onUpdateTasks(tasks.map { t ->
                                    if (t.id == task.id) t.copy(subtasks = t.subtasks.filterNot { it.id == subId }) else t
                                })
                            },
                            onGenerateSubtasks = {}
                        )
                    }
                }
            }
        }
    }

    longPressedTask?.let { target ->
        AlertDialog(
            onDismissRequest = { longPressedTask = null },
            title = { Text(target.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onUpdateTasks(tasks.map {
                                    if (it.id == target.id) it.copy(isPinned = !it.isPinned) else it
                                })
                                longPressedTask = null
                            }
                            .padding(vertical = 10.dp)
                    ) {
                        Icon(Icons.Default.PushPin, contentDescription = null)
                        Text(if (target.isPinned) strings.unpin else strings.pin)
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onDeleteTask(target)
                                longPressedTask = null
                            }
                            .padding(vertical = 10.dp)
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Text(strings.delete, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { longPressedTask = null }) { Text(strings.cancel) }
            }
        )
    }

    editingTask?.let { target ->
        EditTaskDialog(
            task = target,
            lists = lists,
            calendarType = settings.calendarType,
            language = settings.language,
            onDismiss = { editingTask = null },
            onSave = { updated ->
                onUpdateTasks(tasks.map { if (it.id == updated.id) updated else it })
                editingTask = null
            }
        )
    }

    editingSubtask?.let { (taskId, sub) ->
        EditSubtaskDialog(
            subtask = sub,
            calendarType = settings.calendarType,
            language = settings.language,
            onDismiss = { editingSubtask = null },
            onSave = { updatedSub ->
                onUpdateTasks(tasks.map { t ->
                    if (t.id == taskId) {
                        t.copy(subtasks = t.subtasks.map { s -> if (s.id == updatedSub.id) updatedSub else s })
                    } else t
                })
                editingSubtask = null
            }
        )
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
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CalendarScreen(
    tasks: List<TaskItem>,
    settings: AppSettings,
    onUpdateTasks: (List<TaskItem>) -> Unit,
    onDeleteTask: (TaskItem) -> Unit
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
                    Icon(Icons.Filled.KeyboardArrowLeft, contentDescription = null)
                }
                TextButton(onClick = { startDate = LocalDate.now() }) { Text(strings.today) }
                IconButton(onClick = { startDate = startDate.plusDays(dayCount.toLong()) }) {
                    Icon(Icons.Filled.KeyboardArrowRight, contentDescription = null)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = dayCount == 1, onClick = { dayCount = 1 }, label = { Text("1D") })
                FilterChip(selected = dayCount == 3, onClick = { dayCount = 3 }, label = { Text("3D") })
            }
        }

        // Day headers + pinned untimed tasks row (sorted by priority & colored by priority)
        Row(modifier = Modifier.fillMaxWidth().padding(start = 48.dp, bottom = 6.dp)) {
            days.forEach { d ->
                val dayIso = d.toString()
                val untimed = tasks
                    .filter { it.dueDate == dayIso && it.dueTime.isNullOrBlank() }
                    .sortedByDescending { it.priority.ordinal }
                Column(modifier = Modifier.weight(1f).padding(horizontal = 2.dp)) {
                    Text(
                        text = CalendarUtils.formatDate(dayIso, settings.calendarType, settings.language),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    untimed.take(3).forEach { t ->
                        val chipColor = if (t.priority != Priority.NONE) {
                            Color(t.priority.colorHex)
                        } else {
                            MaterialTheme.colorScheme.primary
                        }
                        Surface(
                            color = chipColor,
                            contentColor = Color.White,
                            shape = RoundedCornerShape(4.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp)
                                .combinedClickable(
                                    onClick = { editingTask = t },
                                    onLongClick = { onDeleteTask(t) }
                                )
                        ) {
                            Text(
                                text = t.title,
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
        HorizontalDivider(thickness = 1.dp)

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
                                            .combinedClickable(
                                                onClick = { editingTask = t },
                                                onLongClick = { onDeleteTask(t) }
                                            )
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
    focusMode: FocusMode,
    isRunning: Boolean,
    elapsedSeconds: Int,
    selectedTaskTitle: String,
    onSelectMode: (FocusMode) -> Unit,
    onToggleRunning: () -> Unit,
    onFinish: () -> Unit,
    onReset: () -> Unit,
    onSelectTask: (id: String?, title: String) -> Unit,
    onUpdateSettings: (AppSettings) -> Unit
) {
    val strings = S(settings.language)
    var showTaskPicker by remember { mutableStateOf(false) }

    val totalPomoSeconds = settings.pomoFocusMinutes * 60
    val displaySeconds = if (focusMode == FocusMode.POMO) {
        (totalPomoSeconds - elapsedSeconds).coerceAtLeast(0)
    } else {
        elapsedSeconds
    }
    val progress = if (focusMode == FocusMode.POMO && totalPomoSeconds > 0) {
        1f - (elapsedSeconds.toFloat() / totalPomoSeconds.toFloat())
    } else {
        ((elapsedSeconds % 60) / 60f)
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        TabRow(selectedTabIndex = if (focusMode == FocusMode.POMO) 0 else 1) {
            Tab(
                selected = focusMode == FocusMode.POMO,
                onClick = { onSelectMode(FocusMode.POMO) },
                text = { Text(strings.pomo) }
            )
            Tab(
                selected = focusMode == FocusMode.STOPWATCH,
                onClick = { onSelectMode(FocusMode.STOPWATCH) },
                text = { Text(strings.stopwatch) }
            )
        }

        AssistChip(
            onClick = { showTaskPicker = true },
            label = { Text("${strings.focus} > $selectedTaskTitle") }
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
            Button(onClick = onToggleRunning) {
                Icon(if (isRunning) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(if (isRunning) strings.pause else strings.start)
            }
            if (elapsedSeconds > 0) {
                OutlinedButton(onClick = onFinish) {
                    Icon(Icons.Default.Stop, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text(strings.finish)
                }
            }
            IconButton(onClick = onReset) {
                Icon(Icons.Default.Refresh, contentDescription = strings.reset)
            }
        }

        if (focusMode == FocusMode.POMO) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = settings.pomoAlertMode == PomoAlertMode.NOTIFICATION,
                    onClick = { onUpdateSettings(settings.copy(pomoAlertMode = PomoAlertMode.NOTIFICATION)) },
                    label = { Icon(Icons.Default.Notifications, contentDescription = null) }
                )
                FilterChip(
                    selected = settings.pomoAlertMode == PomoAlertMode.VIBRATION,
                    onClick = { onUpdateSettings(settings.copy(pomoAlertMode = PomoAlertMode.VIBRATION)) },
                    label = { Icon(Icons.Default.Vibration, contentDescription = null) }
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
    }

    if (showTaskPicker) {
        var customInput by remember { mutableStateOf(selectedTaskTitle) }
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
                                        onSelectTask(t.id, t.title)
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
                    onSelectTask(null, customInput.trim().ifEmpty { strings.focus })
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
    isVisible: Boolean,
    onApplyResult: (userMsg: ChatMessage, aiMsg: ChatMessage, updatedState: TaskStore.AppState?) -> Unit
) {
    val scope = rememberCoroutineScope()
    val strings = S(state.settings.language)
    val listState = rememberLazyListState()
    var input by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }

    LaunchedEffect(state.chatHistory.size, isVisible) {
        if (isVisible && state.chatHistory.isNotEmpty()) {
            listState.animateScrollToItem(state.chatHistory.lastIndex)
        }
    }

    fun sendPrompt(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || isLoading) return
        val userMsg = ChatMessage(isUser = true, text = trimmed, timestamp = LocalDateTime.now().toString())
        val stateWithUser = state.copy(chatHistory = state.chatHistory + userMsg)
        input = ""
        isLoading = true
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                TickTickAiService.chatWithContext(trimmed, stateWithUser, aiConfig)
            }
            isLoading = false
            val replyText = res.getOrNull()?.reply ?: "Error: ${res.exceptionOrNull()?.message ?: "Unknown"}"
            val aiMsg = ChatMessage(
                isUser = false,
                text = replyText,
                timestamp = LocalDateTime.now().toString()
            )
            onApplyResult(userMsg, aiMsg, res.getOrNull()?.updatedState)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AssistChip(onClick = { sendPrompt(strings.summarizeToday) }, label = { Text(strings.summarizeToday) })
            AssistChip(onClick = { sendPrompt(strings.tomorrowsPlan) }, label = { Text(strings.tomorrowsPlan) })
            AssistChip(onClick = { sendPrompt(strings.next7DaysPlan) }, label = { Text(strings.next7DaysPlan) })
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth().padding(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(state.chatHistory, key = { _, msg -> msg.id }) { index, msg ->
                val datePart = msg.timestamp.take(10)
                val showDateHeader = datePart.length == 10 &&
                    (index == 0 || state.chatHistory[index - 1].timestamp.take(10) != datePart)
                if (showDateHeader) {
                    Text(
                        text = CalendarUtils.formatDayHeader(datePart, state.settings.calendarType, state.settings.language),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                    )
                }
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
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = msg.text,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            val timeStr = CalendarUtils.formatTimeFromIso(msg.timestamp)
                            if (timeStr.isNotEmpty()) {
                                Text(
                                    text = timeStr,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.align(Alignment.End).alpha(0.65f).padding(top = 2.dp)
                                )
                            }
                        }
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
private fun SettingsSection(
    title: String,
    initiallyExpanded: Boolean = false,
    content: @Composable () -> Unit
) {
    var expanded by remember { mutableStateOf(initiallyExpanded) }
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth().clickable { expanded = !expanded }
            ) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = null
                )
            }
            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    content()
                }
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
    val scope = rememberCoroutineScope()
    val settings = state.settings
    val strings = S(settings.language)

    var apiKey by remember(aiConfig) { mutableStateOf(aiConfig.apiKey) }
    var baseUrl by remember(aiConfig) { mutableStateOf(aiConfig.baseUrl) }
    var model by remember(aiConfig) { mutableStateOf(aiConfig.model) }
    var testingConnection by remember { mutableStateOf(false) }
    var connectionStatus by remember { mutableStateOf<String?>(null) }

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
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SettingsSection(title = strings.sectionAppearance, initiallyExpanded = true) {
            Text(strings.theme, style = MaterialTheme.typography.labelMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppThemeMode.entries.forEach { mode ->
                    FilterChip(
                        selected = settings.theme == mode,
                        onClick = { onUpdateSettings(settings.copy(theme = mode)) },
                        label = { Text(mode.name) }
                    )
                }
            }
        }

        SettingsSection(title = strings.sectionCalendarTime) {
            Text(strings.language, style = MaterialTheme.typography.labelMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppLanguage.entries.forEach { lang ->
                    FilterChip(
                        selected = settings.language == lang,
                        onClick = { onUpdateSettings(settings.copy(language = lang)) },
                        label = { Text(lang.name) }
                    )
                }
            }
            Text(strings.calendarType, style = MaterialTheme.typography.labelMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CalendarType.entries.forEach { cal ->
                    FilterChip(
                        selected = settings.calendarType == cal,
                        onClick = { onUpdateSettings(settings.copy(calendarType = cal)) },
                        label = { Text(cal.name) }
                    )
                }
            }
        }

        SettingsSection(title = strings.sectionNotifications) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(strings.notifications, style = MaterialTheme.typography.bodyMedium)
                Switch(
                    checked = settings.notificationsEnabled,
                    onCheckedChange = { onUpdateSettings(settings.copy(notificationsEnabled = it)) }
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = settings.pomoAlertMode == PomoAlertMode.NOTIFICATION,
                    onClick = { onUpdateSettings(settings.copy(pomoAlertMode = PomoAlertMode.NOTIFICATION)) },
                    label = { Icon(Icons.Default.Notifications, contentDescription = null) }
                )
                FilterChip(
                    selected = settings.pomoAlertMode == PomoAlertMode.VIBRATION,
                    onClick = { onUpdateSettings(settings.copy(pomoAlertMode = PomoAlertMode.VIBRATION)) },
                    label = { Icon(Icons.Default.Vibration, contentDescription = null) }
                )
            }
        }

        SettingsSection(title = strings.sectionDataBackup) {
            Text(strings.retention, style = MaterialTheme.typography.labelMedium)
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
        }

        SettingsSection(title = strings.sectionTickTickAi) {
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
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(onClick = {
                    onSaveAiConfig(AiConfig(apiKey = apiKey, baseUrl = baseUrl, model = model))
                    onMessage(strings.save)
                }) {
                    Text(strings.save)
                }
                OutlinedButton(
                    enabled = !testingConnection,
                    onClick = {
                        val cfg = AiConfig(apiKey = apiKey, baseUrl = baseUrl, model = model)
                        onSaveAiConfig(cfg)
                        testingConnection = true
                        connectionStatus = null
                        scope.launch {
                            val res = withContext(Dispatchers.IO) {
                                TickTickAiService.testConnection(cfg)
                            }
                            testingConnection = false
                            connectionStatus = if (res.isSuccess) strings.connectionOk
                            else "${strings.connectionFailed}: ${res.exceptionOrNull()?.message.orEmpty()}"
                        }
                    }
                ) {
                    if (testingConnection) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Text(strings.testConnection)
                    }
                }
            }
            connectionStatus?.let { status ->
                Text(
                    text = status,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (status == strings.connectionOk) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                )
            }
        }
    }
}
