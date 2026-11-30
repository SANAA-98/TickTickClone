package com.ticktickclone

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.rememberDrawerState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.UUID

private sealed interface NavView {
    data object Today : NavView
    data object Upcoming : NavView
    data class ListView(val listId: String) : NavView
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val colors = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()
            MaterialTheme(colorScheme = colors) {
                TickTickApp()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TickTickApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val drawerState = rememberDrawerState(DrawerValue.Closed)

    val initialState = remember { TaskStore.load(context) }
    var lists by remember { mutableStateOf(initialState.lists) }
    var tasks by remember { mutableStateOf(initialState.tasks) }
    var aiConfig by remember { mutableStateOf(TaskStore.loadAiConfig(context)) }
    var currentView by remember { mutableStateOf<NavView>(NavView.ListView("inbox")) }

    var showSettingsDialog by remember { mutableStateOf(false) }
    var showNewListDialog by remember { mutableStateOf(false) }
    var showAiPlannerDialog by remember { mutableStateOf(false) }
    var generatingTaskIds by remember { mutableStateOf(setOf<String>()) }
    var expandedTaskIds by remember { mutableStateOf(setOf<String>()) }

    val today = LocalDate.now()
    val todayStr = today.toString()

    fun persist(newLists: List<TaskList> = lists, newTasks: List<TaskItem> = tasks) {
        lists = newLists
        tasks = newTasks
        TaskStore.save(context, newLists, newTasks)
    }

    val activeListId = when (val v = currentView) {
        is NavView.ListView -> v.listId
        NavView.Today, NavView.Upcoming -> "inbox"
    }

    val viewTitle = when (val v = currentView) {
        NavView.Today -> "Today"
        NavView.Upcoming -> "Upcoming"
        is NavView.ListView -> lists.firstOrNull { it.id == v.listId }?.name ?: "Inbox"
    }

    val filteredTasks = remember(tasks, currentView, todayStr) {
        val base = when (val v = currentView) {
            NavView.Today -> tasks.filter { it.dueDate == todayStr }
            NavView.Upcoming -> tasks.filter { it.dueDate != null && it.dueDate >= todayStr }
            is NavView.ListView -> tasks.filter { it.listId == v.listId }
        }
        base.sortedWith(
            compareBy<TaskItem> { it.isDone }
                .thenByDescending { it.priority.ordinal }
                .thenBy { it.dueDate ?: "9999-12-31" }
        )
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet {
                Text(
                    text = "TickTick Clone",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp)
                )
                NavigationDrawerItem(
                    label = { Text("Inbox") },
                    selected = currentView == NavView.ListView("inbox"),
                    icon = { Icon(Icons.Default.Inbox, contentDescription = null) },
                    onClick = {
                        currentView = NavView.ListView("inbox")
                        scope.launch { drawerState.close() }
                    },
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
                NavigationDrawerItem(
                    label = { Text("Today") },
                    selected = currentView == NavView.Today,
                    icon = { Icon(Icons.Default.Today, contentDescription = null) },
                    onClick = {
                        currentView = NavView.Today
                        scope.launch { drawerState.close() }
                    },
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
                NavigationDrawerItem(
                    label = { Text("Upcoming") },
                    selected = currentView == NavView.Upcoming,
                    icon = { Icon(Icons.Default.DateRange, contentDescription = null) },
                    onClick = {
                        currentView = NavView.Upcoming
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
                    Text("Lists", style = MaterialTheme.typography.labelLarge)
                    IconButton(onClick = { showNewListDialog = true }) {
                        Icon(Icons.Default.Add, contentDescription = "New list")
                    }
                }

                lists.filter { it.id != "inbox" }.forEach { list ->
                    NavigationDrawerItem(
                        label = { Text(list.name) },
                        selected = currentView == NavView.ListView(list.id),
                        icon = { Icon(Icons.Default.Folder, contentDescription = null) },
                        onClick = {
                            currentView = NavView.ListView(list.id)
                            scope.launch { drawerState.close() }
                        },
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                }
            }
        }
    ) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = { Text(viewTitle, fontWeight = FontWeight.SemiBold) },
                    navigationIcon = {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(Icons.Default.Menu, contentDescription = "Open menu")
                        }
                    },
                    actions = {
                        IconButton(onClick = { showSettingsDialog = true }) {
                            Icon(Icons.Default.Settings, contentDescription = "AI Settings")
                        }
                    }
                )
            },
            floatingActionButton = {
                ExtendedFloatingActionButton(
                    onClick = { showAiPlannerDialog = true },
                    icon = { Icon(Icons.Default.AutoAwesome, contentDescription = null) },
                    text = { Text("TickTick AI") }
                )
            },
            bottomBar = {
                QuickAddBar(
                    lists = lists,
                    defaultListId = activeListId,
                    defaultDueToday = currentView == NavView.Today,
                    onAddTask = { newTask ->
                        persist(newTasks = listOf(newTask) + tasks)
                    }
                )
            }
        ) { innerPadding ->
            if (filteredTasks.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No tasks here. Add one below or tap TickTick AI ✨",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filteredTasks, key = { it.id }) { task ->
                        TaskCard(
                            task = task,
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
                                persist(
                                    newTasks = tasks.map {
                                        if (it.id == task.id) it.copy(isDone = !it.isDone) else it
                                    }
                                )
                            },
                            onToggleSubtask = { subId ->
                                persist(
                                    newTasks = tasks.map { t ->
                                        if (t.id == task.id) {
                                            t.copy(
                                                subtasks = t.subtasks.map { s ->
                                                    if (s.id == subId) s.copy(isDone = !s.isDone) else s
                                                }
                                            )
                                        } else t
                                    }
                                )
                            },
                            onDelete = {
                                persist(newTasks = tasks.filterNot { it.id == task.id })
                            },
                            onGenerateSubtasks = {
                                if (task.id !in generatingTaskIds) {
                                    generatingTaskIds = generatingTaskIds + task.id
                                    scope.launch {
                                        val result = withContext(Dispatchers.IO) {
                                            TickTickAiService.generateSubtasks(task.title, task.notes, aiConfig)
                                        }
                                        generatingTaskIds = generatingTaskIds - task.id
                                        result.onSuccess { generated ->
                                            val newSubs = generated.map { Subtask(title = it) }
                                            persist(
                                                newTasks = tasks.map {
                                                    if (it.id == task.id) it.copy(subtasks = it.subtasks + newSubs) else it
                                                }
                                            )
                                            expandedTaskIds = expandedTaskIds + task.id
                                        }.onFailure { err ->
                                            snackbarHostState.showSnackbar("AI error: ${err.message ?: "Unknown error"}")
                                        }
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    if (showSettingsDialog) {
        AiSettingsDialog(
            initial = aiConfig,
            onDismiss = { showSettingsDialog = false },
            onSave = { updated ->
                aiConfig = updated
                TaskStore.saveAiConfig(context, updated)
                showSettingsDialog = false
            }
        )
    }

    if (showNewListDialog) {
        NewListDialog(
            onDismiss = { showNewListDialog = false },
            onCreate = { name ->
                val newList = TaskList(id = UUID.randomUUID().toString(), name = name)
                persist(newLists = lists + newList)
                currentView = NavView.ListView(newList.id)
                showNewListDialog = false
            }
        )
    }

    if (showAiPlannerDialog) {
        AiPlannerDialog(
            listId = activeListId,
            aiConfig = aiConfig,
            onDismiss = { showAiPlannerDialog = false },
            onAddTasks = { planned ->
                persist(newTasks = planned + tasks)
                showAiPlannerDialog = false
            },
            onError = { msg ->
                scope.launch { snackbarHostState.showSnackbar(msg) }
            }
        )
    }
}

@Composable
private fun TaskCard(
    task: TaskItem,
    isExpanded: Boolean,
    isGenerating: Boolean,
    onToggleExpand: () -> Unit,
    onToggleDone: () -> Unit,
    onToggleSubtask: (String) -> Unit,
    onDelete: () -> Unit,
    onGenerateSubtasks: () -> Unit
) {
    val priorityColor = Color(task.priority.colorHex)
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(4.dp, 28.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(priorityColor)
                )
                Checkbox(
                    checked = task.isDone,
                    onCheckedChange = { onToggleDone() }
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { if (task.subtasks.isNotEmpty()) onToggleExpand() }
                ) {
                    Text(
                        text = task.title,
                        style = MaterialTheme.typography.bodyLarge,
                        textDecoration = if (task.isDone) TextDecoration.LineThrough else TextDecoration.None,
                        color = if (task.isDone) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (task.dueDate != null || task.subtasks.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            task.dueDate?.let { due ->
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer
                                ) {
                                    Text(
                                        text = due,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            if (task.subtasks.isNotEmpty()) {
                                val doneCount = task.subtasks.count { it.isDone }
                                Text(
                                    text = "$doneCount/${task.subtasks.size} subtasks",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                if (isGenerating) {
                    CircularProgressIndicator(
                        modifier = Modifier.padding(8.dp).size(20.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    IconButton(onClick = onGenerateSubtasks) {
                        Text("✨", style = MaterialTheme.typography.titleMedium)
                    }
                }

                if (task.subtasks.isNotEmpty()) {
                    IconButton(onClick = onToggleExpand) {
                        Icon(
                            imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = "Toggle subtasks"
                        )
                    }
                }

                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Delete task",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }

            AnimatedVisibility(visible = isExpanded && task.subtasks.isNotEmpty()) {
                Column(modifier = Modifier.padding(start = 36.dp, top = 4.dp)) {
                    task.subtasks.forEach { sub ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onToggleSubtask(sub.id) }
                        ) {
                            Checkbox(
                                checked = sub.isDone,
                                onCheckedChange = { onToggleSubtask(sub.id) }
                            )
                            Text(
                                text = sub.title,
                                style = MaterialTheme.typography.bodyMedium,
                                textDecoration = if (sub.isDone) TextDecoration.LineThrough else TextDecoration.None,
                                color = if (sub.isDone) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickAddBar(
    lists: List<TaskList>,
    defaultListId: String,
    defaultDueToday: Boolean,
    onAddTask: (TaskItem) -> Unit
) {
    var input by remember { mutableStateOf("") }
    var showOptions by remember { mutableStateOf(false) }
    var selectedPriority by remember { mutableStateOf<Priority?>(null) }
    var selectedDueOffset by remember { mutableStateOf<Long?>(null) }
    var selectedListId by remember(defaultListId) { mutableStateOf(defaultListId) }

    fun submit() {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return
        val today = LocalDate.now()
        val parsed = TickTickAiService.parseQuickTask(trimmed, listId = selectedListId, today = today)
        val resolvedDue = selectedDueOffset?.let { today.plusDays(it).toString() }
            ?: parsed.dueDate
            ?: if (defaultDueToday) today.toString() else null
        val resolvedPriority = selectedPriority ?: parsed.priority
        onAddTask(parsed.copy(dueDate = resolvedDue, priority = resolvedPriority))
        input = ""
        selectedPriority = null
        selectedDueOffset = null
    }

    Surface(
        tonalElevation = 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            AnimatedVisibility(visible = showOptions) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(bottom = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = selectedDueOffset == 0L,
                        onClick = { selectedDueOffset = if (selectedDueOffset == 0L) null else 0L },
                        label = { Text("Today") }
                    )
                    FilterChip(
                        selected = selectedDueOffset == 1L,
                        onClick = { selectedDueOffset = if (selectedDueOffset == 1L) null else 1L },
                        label = { Text("Tomorrow") }
                    )
                    Priority.entries.filter { it != Priority.NONE }.forEach { p ->
                        FilterChip(
                            selected = selectedPriority == p,
                            onClick = { selectedPriority = if (selectedPriority == p) null else p },
                            label = { Text(p.label) },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(Color(p.colorHex))
                                )
                            }
                        )
                    }
                    lists.forEach { list ->
                        FilterChip(
                            selected = selectedListId == list.id,
                            onClick = { selectedListId = list.id },
                            label = { Text(list.name) }
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(onClick = { showOptions = !showOptions }) {
                    Icon(Icons.Default.Tune, contentDescription = "Quick add options")
                }
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    placeholder = { Text("Quick add (e.g. Call Alex tomorrow !high)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { submit() }, enabled = input.isNotBlank()) {
                    Icon(Icons.Default.Add, contentDescription = "Add task")
                }
            }
        }
    }
}

@Composable
private fun AiSettingsDialog(
    initial: AiConfig,
    onDismiss: () -> Unit,
    onSave: (AiConfig) -> Unit
) {
    var apiKey by remember { mutableStateOf(initial.apiKey) }
    var baseUrl by remember { mutableStateOf(initial.baseUrl) }
    var model by remember { mutableStateOf(initial.model) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("TickTick AI Settings") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Leave API key blank to use built-in offline heuristics.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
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
            }
        },
        confirmButton = {
            Button(onClick = { onSave(AiConfig(apiKey = apiKey, baseUrl = baseUrl, model = model)) }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun NewListDialog(
    onDismiss: () -> Unit,
    onCreate: (String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New List") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("List name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { onCreate(name.trim()) },
                enabled = name.isNotBlank()
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun AiPlannerDialog(
    listId: String,
    aiConfig: AiConfig,
    onDismiss: () -> Unit,
    onAddTasks: (List<TaskItem>) -> Unit,
    onError: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var prompt by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var previewTasks by remember { mutableStateOf<List<TaskItem>>(emptyList()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("TickTick AI Planner ✨") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    label = { Text("Describe a goal or brain-dump") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
                if (isLoading) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text("Planning tasks…", style = MaterialTheme.typography.bodySmall)
                    }
                }
                if (previewTasks.isNotEmpty()) {
                    Text(
                        text = "Generated (${previewTasks.size}):",
                        style = MaterialTheme.typography.labelLarge
                    )
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().height(160.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(previewTasks, key = { it.id }) { item ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(Color(item.priority.colorHex))
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = item.title + (item.dueDate?.let { " ($it)" } ?: ""),
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (previewTasks.isEmpty()) {
                Button(
                    enabled = prompt.isNotBlank() && !isLoading,
                    onClick = {
                        isLoading = true
                        scope.launch {
                            val result = withContext(Dispatchers.IO) {
                                TickTickAiService.planFromPrompt(prompt, listId, aiConfig)
                            }
                            isLoading = false
                            result.onSuccess { items ->
                                if (items.isEmpty()) {
                                    onError("AI returned no tasks.")
                                } else {
                                    previewTasks = items
                                }
                            }.onFailure { err ->
                                onError("AI error: ${err.message ?: "Unknown error"}")
                            }
                        }
                    }
                ) {
                    Text("Generate")
                }
            } else {
                Button(onClick = { onAddTasks(previewTasks) }) {
                    Text("Add ${previewTasks.size} Tasks")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
