package com.ticktickclone

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate

object TaskStore {
    private const val DATA_FILE = "ticktick_data.json"
    private const val PREFS_NAME = "ticktick_ai_prefs"

    data class AppState(
        val lists: List<TaskList>,
        val tasks: List<TaskItem>
    )

    fun defaultState(today: LocalDate = LocalDate.now()): AppState = AppState(
        lists = listOf(
            TaskList("inbox", "Inbox"),
            TaskList("work", "Work"),
            TaskList("personal", "Personal")
        ),
        tasks = listOf(
            TaskItem(
                title = "Try TickTick AI ✨ to break down a goal",
                notes = "Tap the AI sparkle icon on any task or the AI button at the bottom.",
                dueDate = today.toString(),
                priority = Priority.HIGH,
                listId = "inbox",
                subtasks = listOf(
                    Subtask(title = "Open AI Planner from the bottom bar"),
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

    fun encodeState(lists: List<TaskList>, tasks: List<TaskItem>): String {
        val root = JSONObject()
        val listsArr = JSONArray()
        lists.forEach { list ->
            listsArr.put(JSONObject().put("id", list.id).put("name", list.name))
        }
        val tasksArr = JSONArray()
        tasks.forEach { task ->
            val subArr = JSONArray()
            task.subtasks.forEach { sub ->
                subArr.put(
                    JSONObject()
                        .put("id", sub.id)
                        .put("title", sub.title)
                        .put("isDone", sub.isDone)
                )
            }
            tasksArr.put(
                JSONObject()
                    .put("id", task.id)
                    .put("title", task.title)
                    .put("notes", task.notes)
                    .put("dueDate", task.dueDate ?: JSONObject.NULL)
                    .put("priority", task.priority.name)
                    .put("listId", task.listId)
                    .put("isDone", task.isDone)
                    .put("subtasks", subArr)
            )
        }
        root.put("lists", listsArr)
        root.put("tasks", tasksArr)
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
                                isDone = s.optBoolean("isDone", false)
                            )
                        )
                    }
                }
                val due = if (obj.isNull("dueDate")) null else obj.optString("dueDate").takeIf { it.isNotBlank() }
                val priority = runCatching { Priority.valueOf(obj.optString("priority", "NONE")) }
                    .getOrDefault(Priority.NONE)
                add(
                    TaskItem(
                        id = obj.getString("id"),
                        title = obj.getString("title"),
                        notes = obj.optString("notes", ""),
                        dueDate = due,
                        priority = priority,
                        listId = obj.optString("listId", "inbox"),
                        isDone = obj.optBoolean("isDone", false),
                        subtasks = subs
                    )
                )
            }
        }
        return AppState(lists = lists.ifEmpty { defaultState().lists }, tasks = tasks)
    }

    fun load(context: Context): AppState {
        val file = File(context.filesDir, DATA_FILE)
        if (!file.exists()) return defaultState()
        return runCatching { decodeState(file.readText()) }.getOrElse { defaultState() }
    }

    fun save(context: Context, lists: List<TaskList>, tasks: List<TaskItem>) {
        File(context.filesDir, DATA_FILE).writeText(encodeState(lists, tasks))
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
}
