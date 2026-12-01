package com.ticktickclone.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ticktickclone.AppLanguage
import com.ticktickclone.CalendarType
import com.ticktickclone.CalendarUtils
import com.ticktickclone.FocusSession
import com.ticktickclone.Priority
import com.ticktickclone.S
import com.ticktickclone.Subtask
import com.ticktickclone.TaskItem
import com.ticktickclone.TaskList
import com.ticktickclone.TickTickAiService
import java.time.LocalDate

@Composable
fun PriorityFlagDropdown(
    selected: Priority,
    onSelect: (Priority) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(
                imageVector = Icons.Default.Flag,
                contentDescription = "Priority",
                tint = Color(selected.colorHex)
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            Priority.entries.forEach { p ->
                DropdownMenuItem(
                    text = { Text(p.label) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Flag,
                            contentDescription = null,
                            tint = Color(p.colorHex)
                        )
                    },
                    onClick = {
                        onSelect(p)
                        expanded = false
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TaskCard(
    task: TaskItem,
    calendarType: CalendarType,
    language: AppLanguage,
    isExpanded: Boolean,
    isGenerating: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleExpand: () -> Unit,
    onToggleDone: () -> Unit,
    onChangePriority: (Priority) -> Unit,
    onPickDateTime: () -> Unit,
    onAddSubtask: (String) -> Unit,
    onToggleSubtask: (String) -> Unit,
    onEditSubtask: (Subtask) -> Unit,
    onDeleteSubtask: (String) -> Unit,
    onGenerateSubtasks: () -> Unit
) {
    var newSubTitle by remember { mutableStateOf("") }
    val strings = S(language)

    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier
            .alpha(if (task.isDone) 0.5f else 1f)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Checkbox(
                    checked = task.isDone,
                    onCheckedChange = { onToggleDone() }
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (task.isPinned) {
                            Icon(
                                imageVector = Icons.Default.PushPin,
                                contentDescription = strings.pin,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Text(
                            text = task.title,
                            style = MaterialTheme.typography.bodyLarge,
                            textDecoration = if (task.isDone) TextDecoration.LineThrough else TextDecoration.None,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val dateLabel = if (task.dueDate != null) {
                            val d = CalendarUtils.formatDate(task.dueDate, calendarType, language)
                            if (task.dueTime != null) "$d ${task.dueTime}" else d
                        } else {
                            "+ ${strings.calendar}"
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (task.dueDate != null) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            modifier = Modifier.clickable { onPickDateTime() }
                        ) {
                            Text(
                                text = dateLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        if (task.subtasks.isNotEmpty()) {
                            val doneCount = task.subtasks.count { it.isDone }
                            Text(
                                text = "$doneCount/${task.subtasks.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                PriorityFlagDropdown(selected = task.priority, onSelect = onChangePriority)

                if (isGenerating) {
                    CircularProgressIndicator(
                        modifier = Modifier.padding(8.dp).size(18.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    IconButton(onClick = onGenerateSubtasks) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = "AI Breakdown",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                IconButton(onClick = onToggleExpand) {
                    Icon(
                        imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = "Expand subtasks"
                    )
                }
            }

            AnimatedVisibility(visible = isExpanded) {
                Column(
                    modifier = Modifier.padding(start = 24.dp, top = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    task.subtasks.forEach { sub ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .alpha(if (sub.isDone) 0.5f else 1f)
                                .clickable { onEditSubtask(sub) }
                                .padding(vertical = 2.dp)
                        ) {
                            Icon(
                                imageVector = if (sub.isDone) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                                contentDescription = null,
                                tint = if (sub.isDone) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .size(18.dp)
                                    .clickable { onToggleSubtask(sub.id) }
                            )
                            Spacer(Modifier.width(6.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = sub.title,
                                    style = MaterialTheme.typography.bodySmall,
                                    textDecoration = if (sub.isDone) TextDecoration.LineThrough else TextDecoration.None
                                )
                                if (sub.dueDate != null || sub.dueTime != null) {
                                    val subLabel = listOfNotNull(
                                        sub.dueDate?.let { CalendarUtils.formatDate(it, calendarType, language) },
                                        sub.dueTime
                                    ).joinToString(" ")
                                    Text(
                                        text = subLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            IconButton(
                                onClick = { onDeleteSubtask(sub.id) },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = strings.delete,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.weight(1f).height(34.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.CenterStart,
                                modifier = Modifier.padding(horizontal = 10.dp)
                            ) {
                                if (newSubTitle.isEmpty()) {
                                    Text(
                                        text = "+ Subtask",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                BasicTextField(
                                    value = newSubTitle,
                                    onValueChange = { newSubTitle = it },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodySmall.copy(
                                        color = MaterialTheme.colorScheme.onSurface
                                    ),
                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                    keyboardActions = KeyboardActions(onDone = {
                                        val t = newSubTitle.trim()
                                        if (t.isNotEmpty()) {
                                            onAddSubtask(t)
                                            newSubTitle = ""
                                        }
                                    }),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                        Spacer(Modifier.width(4.dp))
                        IconButton(
                            enabled = newSubTitle.isNotBlank(),
                            onClick = {
                                val t = newSubTitle.trim()
                                if (t.isNotEmpty()) {
                                    onAddSubtask(t)
                                    newSubTitle = ""
                                }
                            },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Add subtask", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EditTaskDialog(
    task: TaskItem,
    lists: List<TaskList>,
    calendarType: CalendarType,
    language: AppLanguage,
    onDismiss: () -> Unit,
    onSave: (TaskItem) -> Unit
) {
    val strings = S(language)
    var title by remember { mutableStateOf(task.title) }
    var dueDate by remember { mutableStateOf(task.dueDate) }
    var dueTime by remember { mutableStateOf(task.dueTime) }
    var priority by remember { mutableStateOf(task.priority) }
    var listId by remember { mutableStateOf(task.listId) }
    var showDatePicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.editTask) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(onClick = { showDatePicker = true }) {
                        Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            if (dueDate != null) {
                                listOfNotNull(
                                    CalendarUtils.formatDate(dueDate, calendarType, language),
                                    dueTime
                                ).joinToString(" ")
                            } else strings.calendar
                        )
                    }
                    PriorityFlagDropdown(selected = priority, onSelect = { priority = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    lists.forEach { list ->
                        FilterChip(
                            selected = listId == list.id,
                            onClick = { listId = list.id },
                            label = { Text(list.name) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = title.isNotBlank(),
                onClick = {
                    onSave(
                        task.copy(
                            title = title.trim(),
                            dueDate = dueDate,
                            dueTime = dueTime,
                            priority = priority,
                            listId = listId
                        )
                    )
                }
            ) { Text(strings.save) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )

    if (showDatePicker) {
        DateTimePickerDialog(
            initialDate = dueDate,
            initialTime = dueTime,
            calendarType = calendarType,
            language = language,
            onDismiss = { showDatePicker = false },
            onConfirm = { d, t ->
                dueDate = d
                dueTime = t
                showDatePicker = false
            }
        )
    }
}

@Composable
fun EditSubtaskDialog(
    subtask: Subtask,
    calendarType: CalendarType,
    language: AppLanguage,
    onDismiss: () -> Unit,
    onSave: (Subtask) -> Unit
) {
    val strings = S(language)
    var title by remember { mutableStateOf(subtask.title) }
    var dueDate by remember { mutableStateOf(subtask.dueDate) }
    var dueTime by remember { mutableStateOf(subtask.dueTime) }
    var showDatePicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.edit) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(onClick = { showDatePicker = true }) {
                    Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        if (dueDate != null) {
                            listOfNotNull(
                                CalendarUtils.formatDate(dueDate, calendarType, language),
                                dueTime
                            ).joinToString(" ")
                        } else strings.calendar
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = title.isNotBlank(),
                onClick = { onSave(subtask.copy(title = title.trim(), dueDate = dueDate, dueTime = dueTime)) }
            ) { Text(strings.save) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )

    if (showDatePicker) {
        DateTimePickerDialog(
            initialDate = dueDate,
            initialTime = dueTime,
            calendarType = calendarType,
            language = language,
            onDismiss = { showDatePicker = false },
            onConfirm = { d, t ->
                dueDate = d
                dueTime = t
                showDatePicker = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateTimePickerDialog(
    initialDate: String?,
    initialTime: String?,
    calendarType: CalendarType,
    language: AppLanguage,
    onDismiss: () -> Unit,
    onConfirm: (date: String?, time: String?) -> Unit
) {
    val strings = S(language)
    val today = remember { LocalDate.now() }
    var selectedDate by remember {
        mutableStateOf(initialDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() })
    }
    var selectedTime by remember { mutableStateOf(initialTime) }
    var showTimePicker by remember { mutableStateOf(false) }

    val baseDate = selectedDate ?: today
    var displayYear by remember {
        mutableIntStateOf(
            if (calendarType == CalendarType.JALALI) CalendarUtils.toJalali(baseDate).year else baseDate.year
        )
    }
    var displayMonth by remember {
        mutableIntStateOf(
            if (calendarType == CalendarType.JALALI) CalendarUtils.toJalali(baseDate).month else baseDate.monthValue
        )
    }

    val cells = remember(displayYear, displayMonth, calendarType) {
        CalendarUtils.monthGrid(displayYear, displayMonth, calendarType)
    }
    val monthTitle = if (calendarType == CalendarType.JALALI) {
        "${CalendarUtils.jalaliMonthName(displayMonth, language)} $displayYear"
    } else {
        "${CalendarUtils.gregorianMonthName(displayMonth, language)} $displayYear"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.calendar) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = selectedDate == today && selectedTime == null,
                        onClick = { selectedDate = today },
                        label = { Text(strings.today) }
                    )
                    FilterChip(
                        selected = selectedDate == today.plusDays(1),
                        onClick = { selectedDate = today.plusDays(1) },
                        label = { Text(strings.tomorrow) }
                    )
                    FilterChip(
                        selected = selectedDate == CalendarUtils.nextSaturday(today),
                        onClick = { selectedDate = CalendarUtils.nextSaturday(today) },
                        label = { Text(strings.nextSaturday) }
                    )
                    FilterChip(
                        selected = selectedDate == today && selectedTime == "20:00",
                        onClick = {
                            selectedDate = today
                            selectedTime = "20:00"
                        },
                        label = { Text(strings.todayNight) }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = {
                        if (displayMonth == 1) {
                            displayMonth = 12
                            displayYear--
                        } else {
                            displayMonth--
                        }
                    }) {
                        Icon(Icons.Filled.KeyboardArrowLeft, contentDescription = "Previous month")
                    }
                    Text(monthTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    IconButton(onClick = {
                        if (displayMonth == 12) {
                            displayMonth = 1
                            displayYear++
                        } else {
                            displayMonth++
                        }
                    }) {
                        Icon(Icons.Filled.KeyboardArrowRight, contentDescription = "Next month")
                    }
                }

                Row(modifier = Modifier.fillMaxWidth()) {
                    strings.weekDaysShort.forEach { dayName ->
                        Text(
                            text = dayName,
                            style = MaterialTheme.typography.labelSmall,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                cells.chunked(7).forEach { week ->
                    Row(modifier = Modifier.fillMaxWidth()) {
                        week.forEach { cellDate ->
                            if (cellDate == null) {
                                Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                            } else {
                                val isPast = cellDate.isBefore(today)
                                val isSelected = cellDate == selectedDate
                                val dayNum = if (calendarType == CalendarType.JALALI) {
                                    CalendarUtils.toJalali(cellDate).day
                                } else {
                                    cellDate.dayOfMonth
                                }
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1f)
                                        .padding(2.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isSelected) MaterialTheme.colorScheme.primary
                                            else Color.Transparent
                                        )
                                        .clickable(enabled = !isPast) { selectedDate = cellDate }
                                ) {
                                    Text(
                                        text = dayNum.toString(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = when {
                                            isSelected -> MaterialTheme.colorScheme.onPrimary
                                            isPast -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.28f)
                                            else -> MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider()

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showTimePicker = true }
                        .padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Schedule, contentDescription = null)
                        Text(selectedTime ?: "Time", style = MaterialTheme.typography.bodyMedium)
                    }
                    if (selectedTime != null) {
                        IconButton(onClick = { selectedTime = null }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Clear time", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(selectedDate?.toString(), selectedTime) }) {
                Text(strings.save)
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = { onConfirm(null, null) }) {
                    Text(strings.delete)
                }
                TextButton(onClick = onDismiss) {
                    Text(strings.cancel)
                }
            }
        }
    )

    if (showTimePicker) {
        val parts = selectedTime?.split(":")?.mapNotNull { it.toIntOrNull() }
        val timeState = rememberTimePickerState(
            initialHour = parts?.getOrNull(0) ?: 9,
            initialMinute = parts?.getOrNull(1) ?: 0,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Time") },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                Button(onClick = {
                    selectedTime = "%02d:%02d".format(timeState.hour, timeState.minute)
                    if (selectedDate == null) selectedDate = today
                    showTimePicker = false
                }) {
                    Text(strings.save)
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
fun QuickAddDialog(
    lists: List<TaskList>,
    defaultListId: String,
    defaultDate: String?,
    calendarType: CalendarType,
    language: AppLanguage,
    onDismiss: () -> Unit,
    onAdd: (TaskItem) -> Unit
) {
    val strings = S(language)
    val today = remember { LocalDate.now() }
    val focusRequester = remember { FocusRequester() }
    var text by remember { mutableStateOf("") }
    var selectedDate by remember { mutableStateOf(defaultDate) }
    var selectedTime by remember { mutableStateOf<String?>(null) }
    var selectedPriority by remember { mutableStateOf(Priority.NONE) }
    var selectedListId by remember { mutableStateOf(defaultListId) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showListMenu by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    fun submit() {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        val parsed = TickTickAiService.parseQuickTask(trimmed, listId = selectedListId, today = today)
        onAdd(
            parsed.copy(
                dueDate = selectedDate ?: parsed.dueDate,
                dueTime = selectedTime ?: parsed.dueTime,
                priority = if (selectedPriority != Priority.NONE) selectedPriority else parsed.priority
            )
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.addTask) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    placeholder = { Text(strings.quickAddHint) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                    modifier = Modifier.fillMaxWidth().focusRequester(focusRequester)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { showDatePicker = true }) {
                        Icon(
                            Icons.Default.CalendarMonth,
                            contentDescription = strings.calendar,
                            tint = if (selectedDate != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    PriorityFlagDropdown(selected = selectedPriority, onSelect = { selectedPriority = it })
                    Box {
                        TextButton(onClick = { showListMenu = true }) {
                            Icon(Icons.Default.Folder, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(lists.firstOrNull { it.id == selectedListId }?.name ?: strings.inbox)
                        }
                        DropdownMenu(expanded = showListMenu, onDismissRequest = { showListMenu = false }) {
                            lists.forEach { list ->
                                DropdownMenuItem(
                                    text = { Text(list.name) },
                                    onClick = {
                                        selectedListId = list.id
                                        showListMenu = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(enabled = text.isNotBlank(), onClick = { submit() }) {
                Text(strings.addTask)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )

    if (showDatePicker) {
        DateTimePickerDialog(
            initialDate = selectedDate,
            initialTime = selectedTime,
            calendarType = calendarType,
            language = language,
            onDismiss = { showDatePicker = false },
            onConfirm = { d, t ->
                selectedDate = d
                selectedTime = t
                showDatePicker = false
            }
        )
    }
}

@Composable
fun TaskReportsDialog(
    tasks: List<TaskItem>,
    calendarType: CalendarType,
    language: AppLanguage,
    onDismiss: () -> Unit
) {
    val strings = S(language)
    val completedTasks = remember(tasks) { tasks.filter { it.isDone } }
    val grouped = remember(completedTasks) {
        completedTasks
            .groupBy { (it.completedAt ?: it.dueDate ?: "").take(10) }
            .toSortedMap(compareByDescending { it })
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.taskReports) },
        text = {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().height(320.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Text(
                        "${strings.tasksCompleted}: ${completedTasks.size}",
                        style = MaterialTheme.typography.labelLarge
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                }
                grouped.forEach { (dayIso, dayTasks) ->
                    item(key = "hdr_$dayIso") {
                        Text(
                            text = if (dayIso.isNotBlank()) CalendarUtils.formatDayHeader(dayIso, calendarType, language) else "-",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    items(dayTasks, key = { it.id }) { task ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = task.title,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val timeStr = CalendarUtils.formatTimeFromIso(task.completedAt ?: "")
                            if (timeStr.isNotEmpty()) {
                                Text(
                                    text = timeStr,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            OutlinedButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}

private fun formatDuration(seconds: Int): String {
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    val s = seconds % 60
    return when {
        h > 0 -> "${h}h ${m}m ${s}s"
        m > 0 -> "${m}m ${s}s"
        else -> "${s}s"
    }
}

@Composable
fun FocusReportsDialog(
    focusSessions: List<FocusSession>,
    calendarType: CalendarType,
    language: AppLanguage,
    onDismiss: () -> Unit
) {
    val strings = S(language)
    val totalFocusMinutes = remember(focusSessions) { focusSessions.sumOf { it.durationSeconds } / 60 }
    val grouped = remember(focusSessions) {
        focusSessions
            .groupBy { it.completedAt.take(10) }
            .toSortedMap(compareByDescending { it })
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.focusReports) },
        text = {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().height(340.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                item {
                    Text(
                        "${strings.totalFocusMinutes}: $totalFocusMinutes",
                        style = MaterialTheme.typography.labelLarge
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                }
                grouped.forEach { (dayIso, daySessions) ->
                    item(key = "fhdr_$dayIso") {
                        Text(
                            text = if (dayIso.isNotBlank()) CalendarUtils.formatDayHeader(dayIso, calendarType, language) else "-",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                        Text(
                            text = strings.dailyTotals,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                    val totalsByTask = daySessions.groupBy { it.taskTitle }
                        .mapValues { (_, list) -> list.sumOf { it.durationSeconds } }
                        .entries.toList()
                    items(totalsByTask, key = { "tot_${dayIso}_${it.key}" }) { (title, totalSec) ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(title, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            Text(formatDuration(totalSec), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Medium)
                        }
                    }
                    item(key = "ind_hdr_$dayIso") {
                        Text(
                            text = strings.individualSessions,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    items(daySessions.reversed(), key = { it.id }) { session ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${session.taskTitle} (${session.mode.name})",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${formatDuration(session.durationSeconds)} · ${CalendarUtils.formatTimeFromIso(session.completedAt)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            OutlinedButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}
