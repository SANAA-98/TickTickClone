package com.ticktickclone

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate

object TaskStore {
    private const val DATA_FILE = "ticktick_data.json"
    private const val PREFS_NAME = "ticktick_ai_prefs"
    private const val MAX_CHAT_HISTORY = 50

    data class AppState(
        val lists: List<TaskList>,
        val tasks: List<TaskItem>,
        val focusSessions: List<FocusSession> = emptyList(),
        val settings: AppSettings = AppSettings(),
        val chatHistory: List<ChatMessage> = emptyList()
    )

    fun defaultState(today: LocalDate = LocalDate.now()): AppState = AppState(
        lists = listOf(
            TaskList("inbox", "Inbox"),
            TaskList("work", "Work"),
            TaskList("personal", "Personal")
        ),
        tasks = listOf(
            TaskItem(
                title = "Try TickTick AI to break down a goal",
                notes = "Tap the AI icon on any task or open TickTick AI.",
                dueDate = today.toString(),
                priority = Priority.HIGH,
                listId = "inbox",
                subtasks = listOf(
                    Subtask(title = "Ask TickTick AI to summarize today"),
                    Subtask(title = "Add your OpenAI-compatible API key in Settings (optional)")
                )
            ),
            TaskItem(
                title = "Plan weekly groceries",
                dueDate = today.plusDays(1).toString(),
                priority = Priority.MEDIUM,
                listId = "personal"
            )
        )
    )

    fun encodeState(lists: List<TaskList>, tasks: List<TaskItem>): String =
        encodeState(AppState(lists = lists, tasks = tasks))

    fun encodeState(state: AppState): String {
        val root = JSONObject()

        val listsArr = JSONArray()
        state.lists.forEach { list ->
            listsArr.put(JSONObject().put("id", list.id).put("name", list.name))
        }

        val tasksArr = JSONArray()
        state.tasks.forEach { task ->
            val subArr = JSONArray()
            task.subtasks.forEach { sub ->
                subArr.put(
                    JSONObject()
                        .put("id", sub.id)
                        .put("title", sub.title)
                        .put("isDone", sub.isDone)
                        .put("dueDate", sub.dueDate ?: JSONObject.NULL)
                        .put("dueTime", sub.dueTime ?: JSONObject.NULL)
                )
            }
            tasksArr.put(
                JSONObject()
                    .put("id", task.id)
                    .put("title", task.title)
                    .put("notes", task.notes)
                    .put("dueDate", task.dueDate ?: JSONObject.NULL)
                    .put("dueTime", task.dueTime ?: JSONObject.NULL)
                    .put("endTime", task.endTime ?: JSONObject.NULL)
                    .put("priority", task.priority.name)
                    .put("listId", task.listId)
                    .put("isDone", task.isDone)
                    .put("isPinned", task.isPinned)
                    .put("completedAt", task.completedAt ?: JSONObject.NULL)
                    .put("subtasks", subArr)
            )
        }

        val sessionsArr = JSONArray()
        state.focusSessions.forEach { s ->
            sessionsArr.put(
                JSONObject()
                    .put("id", s.id)
                    .put("taskId", s.taskId ?: JSONObject.NULL)
                    .put("taskTitle", s.taskTitle)
                    .put("mode", s.mode.name)
                    .put("durationSeconds", s.durationSeconds)
                    .put("completedAt", s.completedAt)
            )
        }

        val settingsObj = JSONObject()
            .put("theme", state.settings.theme.name)
            .put("language", state.settings.language.name)
            .put("calendarType", state.settings.calendarType.name)
            .put("notificationsEnabled", state.settings.notificationsEnabled)
            .put("pomoAlertMode", state.settings.pomoAlertMode.name)
            .put("pomoFocusMinutes", state.settings.pomoFocusMinutes)
            .put("pomoBreakMinutes", state.settings.pomoBreakMinutes)
            .put("retentionDays", state.settings.retentionDays)

        val chatArr = JSONArray()
        state.chatHistory.takeLast(MAX_CHAT_HISTORY).forEach { msg ->
            chatArr.put(
                JSONObject()
                    .put("id", msg.id)
                    .put("isUser", msg.isUser)
                    .put("text", msg.text)
                    .put("timestamp", msg.timestamp)
            )
        }

        root.put("lists", listsArr)
        root.put("tasks", tasksArr)
        root.put("focusSessions", sessionsArr)
        root.put("settings", settingsObj)
        root.put("chatHistory", chatArr)
        return root.toString()
    }

    fun decodeState(json: String): AppState {
        val root = JSONObject(json)

        val listsArr = root.optJSONArray("lists") ?: JSONArray()
        val lists = buildList {
            for (i in 0 until listsArr.length()) {
                val obj = listsArr.getJSONObject(i)
                add(TaskList(obj.getString("id"), obj.getString("name")))
            }
        }

        val tasksArr = root.optJSONArray("tasks") ?: JSONArray()
        val tasks = buildList {
            for (i in 0 until tasksArr.length()) {
                val obj = tasksArr.getJSONObject(i)
                val subArr = obj.optJSONArray("subtasks") ?: JSONArray()
                val subs = buildList {
                    for (j in 0 until subArr.length()) {
                        val s = subArr.getJSONObject(j)
                        add(
                            Subtask(
                                id = s.getString("id"),
                                title = s.getString("title"),
                                isDone = s.optBoolean("isDone", false),
                                dueDate = s.optNullableString("dueDate"),
                                dueTime = s.optNullableString("dueTime")
                            )
                        )
                    }
                }
                val priority = enumOrDefault(obj.optString("priority", "NONE"), Priority.NONE)
                add(
                    TaskItem(
                        id = obj.getString("id"),
                        title = obj.getString("title"),
                        notes = obj.optString("notes", ""),
                        dueDate = obj.optNullableString("dueDate"),
                        dueTime = obj.optNullableString("dueTime"),
                        endTime = obj.optNullableString("endTime"),
                        priority = priority,
                        listId = obj.optString("listId", "inbox"),
                        isDone = obj.optBoolean("isDone", false),
                        isPinned = obj.optBoolean("isPinned", false),
                        completedAt = obj.optNullableString("completedAt"),
                        subtasks = subs
                    )
                )
            }
        }

        val sessionsArr = root.optJSONArray("focusSessions") ?: JSONArray()
        val sessions = buildList {
            for (i in 0 until sessionsArr.length()) {
                val obj = sessionsArr.getJSONObject(i)
                add(
                    FocusSession(
                        id = obj.getString("id"),
                        taskId = obj.optNullableString("taskId"),
                        taskTitle = obj.optString("taskTitle", ""),
                        mode = enumOrDefault(obj.optString("mode", "POMO"), FocusMode.POMO),
                        durationSeconds = obj.optInt("durationSeconds", 0),
                        completedAt = obj.optString("completedAt", "")
                    )
                )
            }
        }

        val sObj = root.optJSONObject("settings")
        val settings = if (sObj == null) {
            AppSettings()
        } else {
            AppSettings(
                theme = enumOrDefault(sObj.optString("theme"), AppThemeMode.SYSTEM),
                language = enumOrDefault(sObj.optString("language"), AppLanguage.FA),
                calendarType = enumOrDefault(sObj.optString("calendarType"), CalendarType.JALALI),
                notificationsEnabled = sObj.optBoolean("notificationsEnabled", true),
                pomoAlertMode = enumOrDefault(sObj.optString("pomoAlertMode"), PomoAlertMode.VIBRATION),
                pomoFocusMinutes = sObj.optInt("pomoFocusMinutes", 25).coerceIn(1, 180),
                pomoBreakMinutes = sObj.optInt("pomoBreakMinutes", 5).coerceIn(1, 60),
                retentionDays = sObj.optInt("retentionDays", 0).coerceAtLeast(0)
            )
        }

        val chatArr = root.optJSONArray("chatHistory") ?: JSONArray()
        val chatHistory = buildList {
            for (i in 0 until chatArr.length()) {
                val obj = chatArr.getJSONObject(i)
                add(
                    ChatMessage(
                        id = obj.getString("id"),
                        isUser = obj.optBoolean("isUser", false),
                        text = obj.optString("text", ""),
                        timestamp = obj.optString("timestamp", "")
                    )
                )
            }
        }.takeLast(MAX_CHAT_HISTORY)

        return AppState(
            lists = lists.ifEmpty { defaultState().lists },
            tasks = tasks,
            focusSessions = sessions,
            settings = settings,
            chatHistory = chatHistory
        )
    }

    fun purgeExpired(state: AppState, today: LocalDate = LocalDate.now()): AppState {
        val days = state.settings.retentionDays
        if (days <= 0) return state
        val cutoff = today.minusDays(days.toLong())
        val keptTasks = state.tasks.filter { task ->
            if (!task.isDone) true
            else parseDatePrefix(task.completedAt ?: task.dueDate)?.let { !it.isBefore(cutoff) } ?: true
        }
        val keptSessions = state.focusSessions.filter { session ->
            parseDatePrefix(session.completedAt)?.let { !it.isBefore(cutoff) } ?: true
        }
        return state.copy(tasks = keptTasks, focusSessions = keptSessions)
    }

    fun exportJson(state: AppState): String = encodeState(state)

    fun importJson(json: String): Result<AppState> = runCatching {
        val obj = JSONObject(json)
        require(obj.has("tasks") || obj.has("lists")) { "Invalid backup JSON: missing tasks or lists." }
        decodeState(json)
    }

    fun load(context: Context): AppState {
        val file = File(context.filesDir, DATA_FILE)
        if (!file.exists()) return defaultState()
        val loaded = runCatching { decodeState(file.readText()) }.getOrElse { defaultState() }
        return purgeExpired(loaded)
    }

    fun save(context: Context, state: AppState) {
        val capped = if (state.chatHistory.size > MAX_CHAT_HISTORY) {
            state.copy(chatHistory = state.chatHistory.takeLast(MAX_CHAT_HISTORY))
        } else {
            state
        }
        File(context.filesDir, DATA_FILE).writeText(encodeState(capped))
    }

    fun save(context: Context, lists: List<TaskList>, tasks: List<TaskItem>) {
        save(context, AppState(lists = lists, tasks = tasks))
    }

    fun loadAiConfig(context: Context): AiConfig {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return AiConfig(
            apiKey = prefs.getString("api_key", "") ?: "",
            baseUrl = prefs.getString("base_url", "https://api.openai.com/v1/chat/completions")
                ?: "https://api.openai.com/v1/chat/completions",
            model = prefs.getString("model", "gpt-4o-mini") ?: "gpt-4o-mini"
        )
    }

    fun saveAiConfig(context: Context, config: AiConfig) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString("api_key", config.apiKey.trim())
            .putString("base_url", config.baseUrl.trim().ifEmpty { "https://api.openai.com/v1/chat/completions" })
            .putString("model", config.model.trim().ifEmpty { "gpt-4o-mini" })
            .apply()
    }

    private fun JSONObject.optNullableString(key: String): String? =
        if (isNull(key)) null else optString(key).takeIf { it.isNotBlank() }

    private fun parseDatePrefix(iso: String?): LocalDate? =
        iso?.takeIf { it.length >= 10 }?.let { runCatching { LocalDate.parse(it.substring(0, 10)) }.getOrNull() }

    private inline fun <reified T : Enum<T>> enumOrDefault(raw: String, fallback: T): T =
        runCatching { enumValueOf<T>(raw) }.getOrDefault(fallback)
}
