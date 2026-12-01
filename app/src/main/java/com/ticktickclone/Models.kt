package com.ticktickclone

import java.util.UUID

enum class Priority(val label: String, val colorHex: Long) {
    NONE("None", 0xFF9E9E9E),
    LOW("Low", 0xFF3B82F6),
    MEDIUM("Medium", 0xFFF59E0B),
    HIGH("High", 0xFFEF4444)
}

data class Subtask(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val isDone: Boolean = false,
    val dueDate: String? = null,
    val dueTime: String? = null
)

data class TaskItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val notes: String = "",
    val dueDate: String? = null, // ISO-8601 YYYY-MM-DD
    val dueTime: String? = null, // HH:mm
    val endTime: String? = null, // HH:mm
    val priority: Priority = Priority.NONE,
    val listId: String = "inbox",
    val isDone: Boolean = false,
    val isPinned: Boolean = false,
    val completedAt: String? = null, // ISO LocalDateTime e.g. 2026-12-01T18:30
    val subtasks: List<Subtask> = emptyList()
)

data class TaskList(
    val id: String,
    val name: String
)

enum class FocusMode { POMO, STOPWATCH }

data class FocusSession(
    val id: String = UUID.randomUUID().toString(),
    val taskId: String? = null,
    val taskTitle: String,
    val mode: FocusMode,
    val durationSeconds: Int,
    val completedAt: String // ISO LocalDateTime
)

enum class PomoAlertMode { NOTIFICATION, VIBRATION }
enum class AppThemeMode { SYSTEM, LIGHT, DARK }
enum class AppLanguage { EN, FA }
enum class CalendarType { JALALI, GREGORIAN }

data class AppSettings(
    val theme: AppThemeMode = AppThemeMode.SYSTEM,
    val language: AppLanguage = AppLanguage.FA,
    val calendarType: CalendarType = CalendarType.JALALI,
    val notificationsEnabled: Boolean = true,
    val pomoAlertMode: PomoAlertMode = PomoAlertMode.VIBRATION,
    val pomoFocusMinutes: Int = 25,
    val pomoBreakMinutes: Int = 5,
    val retentionDays: Int = 0 // 0 = Never auto-delete
)

data class AiConfig(
    val apiKey: String = "",
    val baseUrl: String = "https://api.openai.com/v1/chat/completions",
    val model: String = "gpt-4o-mini"
)

data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val isUser: Boolean,
    val text: String,
    val timestamp: String
)

data class AiChatResult(
    val reply: String,
    val updatedState: TaskStore.AppState? = null
)
