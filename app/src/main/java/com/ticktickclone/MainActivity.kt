package com.ticktickclone

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.ticktickclone.ui.AiScreen
import com.ticktickclone.ui.CalendarScreen
import com.ticktickclone.ui.FocusReportsDialog
import com.ticktickclone.ui.FocusScreen
import com.ticktickclone.ui.QuickAddDialog
import com.ticktickclone.ui.SettingsScreen
import com.ticktickclone.ui.TaskReportsDialog
import com.ticktickclone.ui.TasksScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID

private val BrandPrimary = Color(0xFF337196)
private val LightBrandScheme = lightColorScheme(
    primary = BrandPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD0E4F2),
    onPrimaryContainer = Color(0xFF0A2E44)
)
private val DarkBrandScheme = darkColorScheme(
    primary = BrandPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF1F4B66),
    onPrimaryContainer = Color(0xFFD0E4F2)
)

private enum class BottomTab { TASKS, CALENDAR, FOCUS, AI, SETTINGS }

private sealed interface TaskFilter {
    data object Today : TaskFilter
    data object Tomorrow : TaskFilter
    data object Next7Days : TaskFilter
    data class ListView(val listId: String) : TaskFilter
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TickTickRoot()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun TickTickRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val drawerState = rememberDrawerState(DrawerValue.Closed)

    var appState by remember { mutableStateOf(TaskStore.purgeExpired(TaskStore.load(context))) }
    var aiConfig by remember { mutableStateOf(TaskStore.loadAiConfig(context)) }
    var currentTab by remember { mutableStateOf(BottomTab.TASKS) }
    var taskFilter by remember { mutableStateOf<TaskFilter>(TaskFilter.Today) }

    var showQuickAdd by remember { mutableStateOf(false) }
    var showTaskReports by remember { mutableStateOf(false) }
    var showFocusReports by remember { mutableStateOf(false) }
    var showNewListDialog by remember { mutableStateOf(false) }
    var listToDelete by remember { mutableStateOf<TaskList?>(null) }

    // Lifted Focus/Pomo state so switching tabs preserves running timer
    var focusMode by remember { mutableStateOf(FocusMode.POMO) }
    var focusRunning by remember { mutableStateOf(false) }
    var focusElapsedSeconds by remember { mutableIntStateOf(0) }
    var focusTaskId by remember { mutableStateOf<String?>(null) }
    var focusTaskTitle by remember { mutableStateOf<String?>(null) }
    var isAiLoading by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {}

    fun updateState(newState: TaskStore.AppState) {
        val cleaned = TaskStore.purgeExpired(newState)
        appState = cleaned
        TaskStore.save(context, cleaned)
        ReminderScheduler.syncAll(context, cleaned)
    }

    LaunchedEffect(Unit) {
        ReminderScheduler.syncAll(context, appState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val settings = appState.settings
    val strings = S(settings.language)
    val resolvedFocusTitle = focusTaskTitle ?: strings.focus

    LaunchedEffect(focusRunning, focusMode, settings.pomoFocusMinutes) {
        val targetSeconds = settings.pomoFocusMinutes * 60
        while (focusRunning) {
            delay(1000L)
            focusElapsedSeconds++
            if (focusMode == FocusMode.POMO && focusElapsedSeconds >= targetSeconds) {
                focusRunning = false
                ReminderScheduler.notifyPomo(
                    context = context,
                    title = strings.pomo,
                    body = resolvedFocusTitle,
                    mode = settings.pomoAlertMode,
                    notificationsEnabled = true
                )
                val session = FocusSession(
                    taskId = focusTaskId,
                    taskTitle = resolvedFocusTitle,
                    mode = focusMode,
                    durationSeconds = focusElapsedSeconds,
                    completedAt = LocalDateTime.now().toString().take(16)
                )
                updateState(appState.copy(focusSessions = appState.focusSessions + session))
                focusElapsedSeconds = 0
            }
        }
    }

    val darkTheme = when (settings.theme) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }
    val layoutDir = if (settings.language == AppLanguage.FA) LayoutDirection.Rtl else LayoutDirection.Ltr

    val today = LocalDate.now()
    val todayStr = today.toString()
    val tomorrowStr = today.plusDays(1).toString()
    val next7Str = today.plusDays(7).toString()

    val activeListId = when (val f = taskFilter) {
        is TaskFilter.ListView -> f.listId
        else -> "inbox"
    }

    val filteredTasks = remember(appState.tasks, taskFilter, todayStr) {
        val base = when (val f = taskFilter) {
            TaskFilter.Today -> appState.tasks.filter { it.dueDate == todayStr }
            TaskFilter.Tomorrow -> appState.tasks.filter { it.dueDate == tomorrowStr }
            TaskFilter.Next7Days -> appState.tasks.filter {
                it.dueDate != null && it.dueDate >= todayStr && it.dueDate <= next7Str
            }
            is TaskFilter.ListView -> appState.tasks.filter { it.listId == f.listId }
        }
        base.sortedWith(
            compareBy<TaskItem> { it.isDone }
                .thenByDescending { it.isPinned }
                .thenByDescending { it.priority.ordinal }
                .thenBy { it.dueDate ?: "9999-12-31" }
        )
    }

    val topTitle = when (currentTab) {
        BottomTab.TASKS -> when (val f = taskFilter) {
            TaskFilter.Today -> strings.today
            TaskFilter.Tomorrow -> strings.tomorrow
            TaskFilter.Next7Days -> strings.next7Days
            is TaskFilter.ListView -> appState.lists.firstOrNull { it.id == f.listId }?.name ?: strings.inbox
        }
        BottomTab.CALENDAR -> strings.calendar
        BottomTab.FOCUS -> strings.focus
        BottomTab.AI -> strings.tickTickAi
        BottomTab.SETTINGS -> strings.settings
    }

    fun sendAiMessage(prompt: String) {
        val trimmed = prompt.trim()
        if (trimmed.isEmpty() || isAiLoading) return
        val userMsg = ChatMessage(isUser = true, text = trimmed, timestamp = LocalDateTime.now().toString())
        val stateWithUser = appState.copy(chatHistory = (appState.chatHistory + userMsg).takeLast(50))
        updateState(stateWithUser)
        isAiLoading = true
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                TickTickAiService.chatWithContext(trimmed, stateWithUser, aiConfig)
            }
            isAiLoading = false
            val replyText = res.getOrNull()?.reply ?: "Error: ${res.exceptionOrNull()?.message ?: "Unknown"}"
            val aiMsg = ChatMessage(isUser = false, text = replyText, timestamp = LocalDateTime.now().toString())
            val latest = appState
            val base = res.getOrNull()?.updatedState ?: latest
            updateState(
                base.copy(
                    settings = latest.settings,
                    focusSessions = latest.focusSessions,
                    chatHistory = (latest.chatHistory + aiMsg).takeLast(50)
                )
            )
        }
    }

    fun deleteTaskWithUndo(target: TaskItem) {
        updateState(appState.copy(tasks = appState.tasks.filterNot { it.id == target.id }))
        scope.launch {
            val res = snackbarHostState.showSnackbar(
                message = "${strings.delete}: ${target.title}",
                actionLabel = strings.undo,
                duration = SnackbarDuration.Short
            )
            if (res == SnackbarResult.ActionPerformed) {
                updateState(appState.copy(tasks = listOf(target) + appState.tasks))
            }
        }
    }

    MaterialTheme(colorScheme = if (darkTheme) DarkBrandScheme else LightBrandScheme) {
        CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
            ModalNavigationDrawer(
                drawerState = drawerState,
                gesturesEnabled = currentTab == BottomTab.TASKS,
                drawerContent = {
                    ModalDrawerSheet(modifier = Modifier.fillMaxWidth(0.70f)) {
                        Text(
                            text = strings.appName,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp)
                        )
                        NavigationDrawerItem(
                            label = { Text(strings.inbox) },
                            selected = taskFilter == TaskFilter.ListView("inbox"),
                            icon = { Icon(Icons.Default.Inbox, contentDescription = null) },
                            onClick = {
                                taskFilter = TaskFilter.ListView("inbox")
                                scope.launch { drawerState.close() }
                            },
                            modifier = Modifier.padding(horizontal = 12.dp)
                        )
                        NavigationDrawerItem(
                            label = { Text(strings.today) },
                            selected = taskFilter == TaskFilter.Today,
                            icon = { Icon(Icons.Default.Today, contentDescription = null) },
                            onClick = {
                                taskFilter = TaskFilter.Today
                                scope.launch { drawerState.close() }
                            },
                            modifier = Modifier.padding(horizontal = 12.dp)
                        )
                        NavigationDrawerItem(
                            label = { Text(strings.tomorrow) },
                            selected = taskFilter == TaskFilter.Tomorrow,
                            icon = { Icon(Icons.Default.DateRange, contentDescription = null) },
                            onClick = {
                                taskFilter = TaskFilter.Tomorrow
                                scope.launch { drawerState.close() }
                            },
                            modifier = Modifier.padding(horizontal = 12.dp)
                        )
                        NavigationDrawerItem(
                            label = { Text(strings.next7Days) },
                            selected = taskFilter == TaskFilter.Next7Days,
                            icon = { Icon(Icons.Default.CalendarMonth, contentDescription = null) },
                            onClick = {
                                taskFilter = TaskFilter.Next7Days
                                scope.launch { drawerState.close() }
                            },
                            modifier = Modifier.padding(horizontal = 12.dp)
                        )

                        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(strings.lists, style = MaterialTheme.typography.labelLarge)
                            IconButton(onClick = { showNewListDialog = true }) {
                                Icon(Icons.Default.Add, contentDescription = strings.newList)
                            }
                        }

                        appState.lists.filter { it.id != "inbox" }.forEach { list ->
                            val selected = taskFilter == TaskFilter.ListView(list.id)
                            Surface(
                                shape = RoundedCornerShape(28.dp),
                                color = if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 2.dp)
                                    .clip(RoundedCornerShape(28.dp))
                                    .combinedClickable(
                                        onClick = {
                                            taskFilter = TaskFilter.ListView(list.id)
                                            scope.launch { drawerState.close() }
                                        },
                                        onLongClick = { listToDelete = list }
                                    )
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                                ) {
                                    Icon(Icons.Default.Folder, contentDescription = null)
                                    Spacer(Modifier.width(12.dp))
                                    Text(list.name, style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }
            ) {
                Scaffold(
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    topBar = {
                        TopAppBar(
                            title = { Text(topTitle, fontWeight = FontWeight.SemiBold) },
                            navigationIcon = {
                                if (currentTab == BottomTab.TASKS) {
                                    IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                        Icon(Icons.Default.Menu, contentDescription = null)
                                    }
                                }
                            },
                            actions = {
                                when (currentTab) {
                                    BottomTab.TASKS, BottomTab.CALENDAR -> {
                                        IconButton(onClick = { showTaskReports = true }) {
                                            Icon(Icons.Default.MoreVert, contentDescription = strings.taskReports)
                                        }
                                    }
                                    BottomTab.FOCUS -> {
                                        IconButton(onClick = { showFocusReports = true }) {
                                            Icon(Icons.Default.MoreVert, contentDescription = strings.focusReports)
                                        }
                                    }
                                    else -> Unit
                                }
                            }
                        )
                    },
                    floatingActionButton = {
                        if (currentTab == BottomTab.TASKS || currentTab == BottomTab.CALENDAR) {
                            FloatingActionButton(
                                onClick = { showQuickAdd = true },
                                shape = CircleShape,
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ) {
                                Icon(Icons.Default.Add, contentDescription = strings.addTask)
                            }
                        }
                    },
                    bottomBar = {
                        NavigationBar {
                            NavigationBarItem(
                                selected = currentTab == BottomTab.TASKS,
                                onClick = { currentTab = BottomTab.TASKS },
                                icon = { Icon(Icons.Default.CheckBox, contentDescription = strings.today) },
                                label = null,
                                alwaysShowLabel = false
                            )
                            NavigationBarItem(
                                selected = currentTab == BottomTab.CALENDAR,
                                onClick = { currentTab = BottomTab.CALENDAR },
                                icon = { Icon(Icons.Default.CalendarMonth, contentDescription = strings.calendar) },
                                label = null,
                                alwaysShowLabel = false
                            )
                            NavigationBarItem(
                                selected = currentTab == BottomTab.FOCUS,
                                onClick = { currentTab = BottomTab.FOCUS },
                                icon = { Icon(Icons.Default.Timer, contentDescription = strings.focus) },
                                label = null,
                                alwaysShowLabel = false
                            )
                            NavigationBarItem(
                                selected = currentTab == BottomTab.AI,
                                onClick = { currentTab = BottomTab.AI },
                                icon = { Icon(Icons.Default.AutoAwesome, contentDescription = strings.tickTickAi) },
                                label = null,
                                alwaysShowLabel = false
                            )
                            NavigationBarItem(
                                selected = currentTab == BottomTab.SETTINGS,
                                onClick = { currentTab = BottomTab.SETTINGS },
                                icon = { Icon(Icons.Default.Settings, contentDescription = strings.settings) },
                                label = null,
                                alwaysShowLabel = false
                            )
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .consumeWindowInsets(innerPadding)
                    ) {
                        when (currentTab) {
                            BottomTab.TASKS -> TasksScreen(
                                tasks = filteredTasks,
                                lists = appState.lists,
                                settings = settings,
                                aiConfig = aiConfig,
                                onUpdateTasks = { updatedFiltered ->
                                    val updatedById = updatedFiltered.associateBy { it.id }
                                    val filteredIds = filteredTasks.map { it.id }.toSet()
                                    val keptOther = appState.tasks.filterNot { it.id in filteredIds }
                                    updateState(appState.copy(tasks = updatedById.values.toList() + keptOther))
                                },
                                onDeleteTask = ::deleteTaskWithUndo,
                                onError = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                            )

                            BottomTab.CALENDAR -> CalendarScreen(
                                tasks = appState.tasks,
                                settings = settings,
                                onUpdateTasks = { updateState(appState.copy(tasks = it)) },
                                onDeleteTask = ::deleteTaskWithUndo
                            )

                            BottomTab.FOCUS -> FocusScreen(
                                tasks = appState.tasks,
                                settings = settings,
                                focusMode = focusMode,
                                isRunning = focusRunning,
                                elapsedSeconds = focusElapsedSeconds,
                                selectedTaskTitle = resolvedFocusTitle,
                                onSelectMode = { mode ->
                                    focusRunning = false
                                    focusElapsedSeconds = 0
                                    focusMode = mode
                                },
                                onToggleRunning = { focusRunning = !focusRunning },
                                onFinish = {
                                    focusRunning = false
                                    if (focusElapsedSeconds > 0) {
                                        val session = FocusSession(
                                            taskId = focusTaskId,
                                            taskTitle = resolvedFocusTitle,
                                            mode = focusMode,
                                            durationSeconds = focusElapsedSeconds,
                                            completedAt = LocalDateTime.now().toString().take(16)
                                        )
                                        updateState(appState.copy(focusSessions = appState.focusSessions + session))
                                    }
                                    focusElapsedSeconds = 0
                                },
                                onReset = {
                                    focusRunning = false
                                    focusElapsedSeconds = 0
                                },
                                onSelectTask = { id, title ->
                                    focusTaskId = id
                                    focusTaskTitle = title
                                },
                                onUpdateSettings = { updateState(appState.copy(settings = it)) }
                            )

                            BottomTab.AI -> AiScreen(
                                state = appState,
                                isLoading = isAiLoading,
                                isVisible = currentTab == BottomTab.AI,
                                onSendPrompt = ::sendAiMessage,
                                onMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                            )

                            BottomTab.SETTINGS -> SettingsScreen(
                                context = context,
                                state = appState,
                                aiConfig = aiConfig,
                                onUpdateSettings = { updateState(appState.copy(settings = it)) },
                                onImportState = { imported -> updateState(imported) },
                                onSaveAiConfig = { cfg ->
                                    aiConfig = cfg
                                    TaskStore.saveAiConfig(context, cfg)
                                },
                                onMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                            )
                        }
                    }
                }
            }

            if (showQuickAdd) {
                QuickAddDialog(
                    lists = appState.lists,
                    defaultListId = activeListId,
                    defaultDate = when (taskFilter) {
                        TaskFilter.Today -> todayStr
                        TaskFilter.Tomorrow -> tomorrowStr
                        else -> null
                    },
                    calendarType = settings.calendarType,
                    language = settings.language,
                    onDismiss = { showQuickAdd = false },
                    onAdd = { newTask ->
                        updateState(appState.copy(tasks = listOf(newTask) + appState.tasks))
                        showQuickAdd = false
                    }
                )
            }

            if (showTaskReports) {
                TaskReportsDialog(
                    tasks = appState.tasks,
                    calendarType = settings.calendarType,
                    language = settings.language,
                    onDismiss = { showTaskReports = false }
                )
            }

            if (showFocusReports) {
                FocusReportsDialog(
                    focusSessions = appState.focusSessions,
                    calendarType = settings.calendarType,
                    language = settings.language,
                    onDismiss = { showFocusReports = false }
                )
            }

            if (showNewListDialog) {
                var newName by remember { mutableStateOf("") }
                AlertDialog(
                    onDismissRequest = { showNewListDialog = false },
                    title = { Text(strings.newList) },
                    text = {
                        OutlinedTextField(
                            value = newName,
                            onValueChange = { newName = it },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    },
                    confirmButton = {
                        Button(
                            enabled = newName.isNotBlank(),
                            onClick = {
                                val created = TaskList(UUID.randomUUID().toString(), newName.trim())
                                updateState(appState.copy(lists = appState.lists + created))
                                taskFilter = TaskFilter.ListView(created.id)
                                showNewListDialog = false
                            }
                        ) { Text(strings.save) }
                    },
                    dismissButton = {
                        TextButton(onClick = { showNewListDialog = false }) { Text(strings.cancel) }
                    }
                )
            }

            listToDelete?.let { targetList ->
                fun performListDelete(moveToInbox: Boolean) {
                    val prevLists = appState.lists
                    val prevTasks = appState.tasks
                    val nextTasks = if (moveToInbox) {
                        prevTasks.map { if (it.listId == targetList.id) it.copy(listId = "inbox") else it }
                    } else {
                        prevTasks.filterNot { it.listId == targetList.id }
                    }
                    updateState(
                        appState.copy(
                            lists = prevLists.filterNot { it.id == targetList.id },
                            tasks = nextTasks
                        )
                    )
                    if (taskFilter == TaskFilter.ListView(targetList.id)) {
                        taskFilter = TaskFilter.ListView("inbox")
                    }
                    listToDelete = null
                    scope.launch {
                        val res = snackbarHostState.showSnackbar(
                            message = "${strings.delete}: ${targetList.name}",
                            actionLabel = strings.undo,
                            duration = SnackbarDuration.Short
                        )
                        if (res == SnackbarResult.ActionPerformed) {
                            updateState(appState.copy(lists = prevLists, tasks = prevTasks))
                        }
                    }
                }

                AlertDialog(
                    onDismissRequest = { listToDelete = null },
                    title = { Text("${strings.delete}: ${targetList.name}") },
                    text = { Text(strings.deleteListMessage) },
                    confirmButton = {
                        Button(onClick = { performListDelete(moveToInbox = true) }) { Text(strings.inbox) }
                    },
                    dismissButton = {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { performListDelete(moveToInbox = false) }) { Text(strings.delete) }
                            TextButton(onClick = { listToDelete = null }) { Text(strings.cancel) }
                        }
                    }
                )
            }
        }
    }
}
