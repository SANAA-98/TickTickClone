package com.ticktickclone

import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate

object TickTickAiService {

    /**
     * Parses natural-language shortcuts in a task title (dates & priority).
     * Supports English and Persian keywords so quick-add works offline.
     */
    fun parseQuickTask(
        rawInput: String,
        listId: String = "inbox",
        today: LocalDate = LocalDate.now()
    ): TaskItem {
        var text = rawInput.trim()
        var dueDate: String? = null
        var priority = Priority.NONE

        val dateRules = listOf(
            Regex("""(?i)\b(today)\b|امروز""") to today.toString(),
            Regex("""(?i)\b(tomorrow|tmr)\b|فردا""") to today.plusDays(1).toString(),
            Regex("""(?i)\b(next week)\b|هفته بعد""") to today.plusDays(7).toString()
        )
        for ((regex, resolved) in dateRules) {
            if (regex.containsMatchIn(text)) {
                dueDate = resolved
                text = regex.replace(text, " ")
                break
            }
        }

        val priorityRules = listOf(
            Regex("""(?i)(!high|!urgent|\burgent\b|فوری|مهم)""") to Priority.HIGH,
            Regex("""(?i)(!med|!medium)""") to Priority.MEDIUM,
            Regex("""(?i)(!low)""") to Priority.LOW
        )
        for ((regex, p) in priorityRules) {
            if (regex.containsMatchIn(text)) {
                priority = p
                text = regex.replace(text, " ")
                break
            }
        }

        val cleanTitle = text.replace(Regex("""\s+"""), " ").trim().ifEmpty { rawInput.trim() }
        return TaskItem(
            title = cleanTitle,
            dueDate = dueDate,
            priority = priority,
            listId = listId
        )
    }

    fun generateSubtasks(
        taskTitle: String,
        notes: String,
        config: AiConfig
    ): Result<List<String>> {
        if (config.apiKey.isBlank()) {
            // shortcut: offline heuristic fallback when no API key is set; upgrade by adding an API key in AI Settings
            return Result.success(localSubtaskFallback(taskTitle))
        }
        val systemPrompt = "You are TickTick AI. Break the user's task into 3 to 6 short, actionable subtasks. " +
            "Respond ONLY with a JSON array of strings, e.g. [\"Step 1\", \"Step 2\"]."
        val userPrompt = if (notes.isBlank()) "Task: $taskTitle" else "Task: $taskTitle\nNotes: $notes"
        return callChatApi(config, systemPrompt, userPrompt).mapCatching { content ->
            val arr = JSONArray(extractJsonArray(content))
            buildList {
                for (i in 0 until arr.length()) {
                    arr.optString(i).trim().takeIf { it.isNotEmpty() }?.let(::add)
                }
            }.ifEmpty { localSubtaskFallback(taskTitle) }
        }
    }

    fun planFromPrompt(
        prompt: String,
        listId: String,
        config: AiConfig,
        today: LocalDate = LocalDate.now()
    ): Result<List<TaskItem>> {
        if (config.apiKey.isBlank()) {
            // shortcut: offline line/clause splitter when no API key is set; upgrade by adding an API key in AI Settings
            val items = prompt.split(Regex("""[\n;،]+"""))
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .map { parseQuickTask(it, listId, today) }
            return Result.success(items.ifEmpty { listOf(parseQuickTask(prompt, listId, today)) })
        }

        val systemPrompt = """
            You are TickTick AI, a smart productivity planner. Today is $today.
            Convert the user's request into a JSON array of tasks.
            Each object must have:
            - "title": string (concise action)
            - "dueDate": string YYYY-MM-DD or null
            - "priority": one of "NONE", "LOW", "MEDIUM", "HIGH"
            - "subtasks": array of short strings (0 to 4 items)
            Respond ONLY with the JSON array.
        """.trimIndent()

        return callChatApi(config, systemPrompt, prompt).mapCatching { content ->
            val arr = JSONArray(extractJsonArray(content))
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val title = obj.optString("title").trim()
                    if (title.isEmpty()) continue
                    val due = if (obj.isNull("dueDate")) null else obj.optString("dueDate").takeIf { it.matches(Regex("""\d{4}-\d{2}-\d{2}""")) }
                    val prio = runCatching { Priority.valueOf(obj.optString("priority", "NONE")) }.getOrDefault(Priority.NONE)
                    val subsArr = obj.optJSONArray("subtasks") ?: JSONArray()
                    val subs = buildList {
                        for (j in 0 until subsArr.length()) {
                            subsArr.optString(j).trim().takeIf { it.isNotEmpty() }?.let { add(Subtask(title = it)) }
                        }
                    }
                    add(TaskItem(title = title, dueDate = due, priority = prio, listId = listId, subtasks = subs))
                }
            }
        }
    }

    private fun localSubtaskFallback(taskTitle: String): List<String> = listOf(
        "Clarify scope & requirements for: $taskTitle",
        "Gather needed resources or tools",
        "Complete core work for $taskTitle",
        "Review and mark done"
    )

    private fun extractJsonArray(raw: String): String {
        val start = raw.indexOf('[')
        val end = raw.lastIndexOf(']')
        require(start >= 0 && end > start) { "AI response did not contain a JSON array." }
        return raw.substring(start, end + 1)
    }

    private fun callChatApi(config: AiConfig, systemPrompt: String, userPrompt: String): Result<String> = runCatching {
        val conn = (URL(config.baseUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 30_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Authorization", "Bearer ${config.apiKey}")
        }
        val payload = JSONObject()
            .put("model", config.model)
            .put("temperature", 0.3)
            .put(
                "messages",
                JSONArray()
                    .put(JSONObject().put("role", "system").put("content", systemPrompt))
                    .put(JSONObject().put("role", "user").put("content", userPrompt))
            )

        OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(payload.toString()) }

        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        check(code in 200..299) { "HTTP $code: $body" }

        JSONObject(body)
            .getJSONArray("choices")
            .getJSONObject(0)
            .getJSONObject("message")
            .getString("content")
    }
}
