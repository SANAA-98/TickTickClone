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
    val isDone: Boolean = false
)

data class TaskItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val notes: String = "",
    val dueDate: String? = null, // ISO-8601 YYYY-MM-DD
    val priority: Priority = Priority.NONE,
    val listId: String = "inbox",
    val isDone: Boolean = false,
    val subtasks: List<Subtask> = emptyList()
)

data class TaskList(
    val id: String,
    val name: String
)

data class AiConfig(
    val apiKey: String = "",
    val baseUrl: String = "https://api.openai.com/v1/chat/completions",
    val model: String = "gpt-4o-mini"
)
