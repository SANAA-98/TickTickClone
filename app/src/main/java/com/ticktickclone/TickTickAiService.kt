package com.ticktickclone

import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID

object TickTickAiService {

    /**
     * Parses natural-language shortcuts in a task title (dates, time & priority).
     * Supports English and Persian keywords so quick-add works offline.
     */
    fun parseQuickTask(
        rawInput: String,
        listId: String = "inbox",
        today: LocalDate = LocalDate.now()
    ): TaskItem {
        var text = rawInput.trim()
        var dueDate: String? = null
        var dueTime: String? = null
        var priority = Priority.NONE

        // Order matters: multi-word / specific phrases before single words.
        val dateRules: List<Pair<Regex, Pair<LocalDate, String?>>> = listOf(
            Regex("""(?i)(?:^|\s)(today\s+night|tonight|امشب)(?=\s|$)""") to (today to "21:00"),
            Regex("""(?i)(?:^|\s)(next\s+saturday|شنبه\s+بعد)(?=\s|$)""") to (CalendarUtils.nextSaturday(today) to null),
            Regex("""(?i)(?:^|\s)(next\s+week|هفته\s+بعد)(?=\s|$)""") to (today.plusDays(7) to null),
            Regex("""(?:^|\s)(پس[\s\u200c]?فردا)(?=\s|$)""") to (today.plusDays(2) to null),
            Regex("""(?i)(?:^|\s)(tomorrow|tmr|فردا)(?=\s|$)""") to (today.plusDays(1) to null),
            Regex("""(?i)(?:^|\s)(today|امروز)(?=\s|$)""") to (today to null)
        )
        for ((regex, resolved) in dateRules) {
            if (regex.containsMatchIn(text)) {
                dueDate = resolved.first.toString()
                if (resolved.second != null) dueTime = resolved.second
                text = regex.replace(text, " ")
                break
            }
        }

        val timeRegex = Regex("""(?i)(?:^|\s)(?:(?:at|ساعت)\s+)?([01]?\d|2[0-3]):([0-5]\d)(?=\s|$)""")
        timeRegex.find(text)?.let { m ->
            val h = m.groupValues[1].toInt()
            val min = m.groupValues[2].toInt()
            dueTime = "%02d:%02d".format(h, min)
            text = text.removeRange(m.range)
        }

        val priorityRules = listOf(
            Regex("""(?i)(?:^|\s)(!high|!urgent|!p1|urgent|فوری|مهم)(?=\s|$)""") to Priority.HIGH,
            Regex("""(?i)(?:^|\s)(!med|!medium|!p2|متوسط)(?=\s|$)""") to Priority.MEDIUM,
            Regex("""(?i)(?:^|\s)(!low|!p3|کم)(?=\s|$)""") to Priority.LOW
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
            dueTime = dueTime,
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

    fun testConnection(config: AiConfig): Result<String> = runCatching {
        require(config.apiKey.isNotBlank()) { "API key is empty" }
        val messages = JSONArray()
            .put(JSONObject().put("role", "user").put("content", "ping"))
        postChatPayload(config, messages, maxTokens = 5)
        "OK"
    }

    fun chatWithContext(
        question: String,
        state: TaskStore.AppState,
        config: AiConfig,
        today: LocalDate = LocalDate.now()
    ): Result<AiChatResult> {
        if (config.apiKey.isBlank()) {
            return Result.success(localChatFallback(question, state, today))
        }

        val listNames = state.lists.associate { it.id to it.name }
        val pendingLines = state.tasks.filter { !it.isDone }.take(80).joinToString("\n") { t ->
            "- [${t.priority.name}] ${t.title} | list=${listNames[t.listId] ?: t.listId} | due=${t.dueDate ?: "none"} ${t.dueTime ?: ""}"
        }
        val completedLines = state.tasks.filter { it.isDone }.takeLast(40).joinToString("\n") { t ->
            "- ${t.title} | completedAt=${t.completedAt ?: t.dueDate ?: "unknown"}"
        }
        val focusLines = state.focusSessions.takeLast(30).joinToString("\n") { s ->
            "- ${s.taskTitle} (${s.mode.name}, ${s.durationSeconds / 60}m) at ${s.completedAt}"
        }

        val langHint = if (state.settings.language == AppLanguage.FA) "Persian (Farsi)" else "English"
        val systemPrompt = """
            You are TickTick AI, the user's personal productivity assistant.
            Today is $today (${CalendarUtils.formatDate(today.toString(), state.settings.calendarType, state.settings.language)}).
            Reply in $langHint (or match the user's language).
            STYLE RULES:
            - NO Markdown at all: never use **, ##, *, backticks, or markdown bullet formatting.
            - Write in plain, concise, casual/informal tone (در فارسی لحن صمیمی، ساده و کم‌حرف).
            TASK ACTIONS:
            When the user asks to add, edit, complete/check, or delete tasks or subtasks, append an <ACTIONS>[...]</ACTIONS> JSON array at the very end of your reply.
            Supported action objects:
            - {"action":"add","title":"...","list":"Inbox","dueDate":"YYYY-MM-DD","dueTime":"HH:mm","priority":"NONE|LOW|MEDIUM|HIGH","subtasks":["..."]}
            - {"action":"edit","matchTitle":"...","newTitle":"...","dueDate":"...","dueTime":"...","priority":"...","list":"..."}
            - {"action":"complete","matchTitle":"...","isDone":true}
            - {"action":"delete","matchTitle":"..."}
            User Lists: ${state.lists.joinToString(", ") { it.name }}
            Pending Tasks:
            ${pendingLines.ifEmpty { "(none)" }}
            Recently Completed Tasks:
            ${completedLines.ifEmpty { "(none)" }}
            Recent Focus Sessions:
            ${focusLines.ifEmpty { "(none)" }}
        """.trimIndent()

        val messages = JSONArray()
            .put(JSONObject().put("role", "system").put("content", systemPrompt))

        val history = state.chatHistory.takeLast(50)
        val alreadyHasQuestion = history.lastOrNull()?.let { it.isUser && it.text == question } == true
        history.forEach { msg ->
            messages.put(
                JSONObject()
                    .put("role", if (msg.isUser) "user" else "assistant")
                    .put("content", msg.text)
            )
        }
        if (!alreadyHasQuestion) {
            messages.put(JSONObject().put("role", "user").put("content", question))
        }

        return runCatching {
            val rawReply = postChatPayload(config, messages)
            parseAndApplyActions(rawReply, state, today)
        }
    }

    private fun parseAndApplyActions(
        rawReply: String,
        state: TaskStore.AppState,
        today: LocalDate
    ): AiChatResult {
        val actionRegex = Regex("""(?s)<ACTIONS>\s*(\[.*?])\s*</ACTIONS>""")
        val match = actionRegex.find(rawReply)
        var updatedState: TaskStore.AppState? = null

        if (match != null) {
            val actions = runCatching { JSONArray(match.groupValues[1]) }.getOrNull()
            if (actions != null && actions.length() > 0) {
                var lists = state.lists
                var tasks = state.tasks
                var changed = false

                fun resolveListId(name: String?): String {
                    val clean = name?.trim().orEmpty()
                    if (clean.isEmpty()) return "inbox"
                    val existing = lists.firstOrNull {
                        it.name.equals(clean, ignoreCase = true) || it.id.equals(clean, ignoreCase = true)
                    }
                    if (existing != null) return existing.id
                    val newList = TaskList(id = UUID.randomUUID().toString(), name = clean)
                    lists = lists + newList
                    return newList.id
                }

                fun findTaskIndex(matchTitle: String): Int {
                    val exact = tasks.indexOfFirst { it.title.equals(matchTitle, ignoreCase = true) }
                    if (exact >= 0) return exact
                    return tasks.indexOfFirst { it.title.contains(matchTitle, ignoreCase = true) }
                }

                for (i in 0 until actions.length()) {
                    val obj = actions.optJSONObject(i) ?: continue
                    when (obj.optString("action").lowercase()) {
                        "add" -> {
                            val title = obj.optString("title").trim()
                            if (title.isEmpty()) continue
                            val listId = resolveListId(obj.optNullable("list"))
                            val dueDate = obj.optNullable("dueDate")?.takeIf { it.matches(Regex("""\d{4}-\d{2}-\d{2}""")) }
                            val dueTime = obj.optNullable("dueTime")?.takeIf { it.matches(Regex("""\d{2}:\d{2}""")) }
                            val prio = runCatching { Priority.valueOf(obj.optString("priority", "NONE").uppercase()) }
                                .getOrDefault(Priority.NONE)
                            val subsArr = obj.optJSONArray("subtasks") ?: JSONArray()
                            val subs = buildList {
                                for (j in 0 until subsArr.length()) {
                                    subsArr.optString(j).trim().takeIf { it.isNotEmpty() }?.let { add(Subtask(title = it)) }
                                }
                            }
                            tasks = tasks + TaskItem(
                                title = title,
                                dueDate = dueDate,
                                dueTime = dueTime,
                                priority = prio,
                                listId = listId,
                                subtasks = subs
                            )
                            changed = true
                        }
                        "edit" -> {
                            val matchTitle = obj.optString("matchTitle").trim()
                            if (matchTitle.isEmpty()) continue
                            val idx = findTaskIndex(matchTitle)
                            if (idx >= 0) {
                                val cur = tasks[idx]
                                val newTitle = obj.optNullable("newTitle") ?: cur.title
                                val dueDate = if (obj.has("dueDate")) obj.optNullable("dueDate") else cur.dueDate
                                val dueTime = if (obj.has("dueTime")) obj.optNullable("dueTime") else cur.dueTime
                                val prio = obj.optNullable("priority")?.let {
                                    runCatching { Priority.valueOf(it.uppercase()) }.getOrNull()
                                } ?: cur.priority
                                val listId = obj.optNullable("list")?.let { resolveListId(it) } ?: cur.listId
                                tasks = tasks.toMutableList().apply {
                                    set(idx, cur.copy(title = newTitle, dueDate = dueDate, dueTime = dueTime, priority = prio, listId = listId))
                                }
                                changed = true
                            }
                        }
                        "complete" -> {
                            val matchTitle = obj.optString("matchTitle").trim()
                            if (matchTitle.isEmpty()) continue
                            val idx = findTaskIndex(matchTitle)
                            if (idx >= 0) {
                                val cur = tasks[idx]
                                val done = obj.optBoolean("isDone", true)
                                val completedAt = if (done) "${today}T${LocalTime.now().withSecond(0).withNano(0)}" else null
                                tasks = tasks.toMutableList().apply {
                                    set(idx, cur.copy(isDone = done, completedAt = completedAt))
                                }
                                changed = true
                            }
                        }
                        "delete" -> {
                            val matchTitle = obj.optString("matchTitle").trim()
                            if (matchTitle.isEmpty()) continue
                            val idx = findTaskIndex(matchTitle)
                            if (idx >= 0) {
                                tasks = tasks.toMutableList().apply { removeAt(idx) }
                                changed = true
                            }
                        }
                    }
                }
                if (changed) {
                    updatedState = state.copy(lists = lists, tasks = tasks)
                }
            }
        }

        val cleaned = actionRegex.replace(rawReply, "")
            .replace(Regex("""\*\*|__|```[\s\S]*?```|`"""), "")
            .replace(Regex("""(?m)^#{1,6}\s*"""), "")
            .trim()
        return AiChatResult(reply = cleaned, updatedState = updatedState)
    }

    private fun localChatFallback(
        question: String,
        state: TaskStore.AppState,
        today: LocalDate
    ): AiChatResult {
        val trimmed = question.trim()
        val q = trimmed.lowercase()
        val isFa = state.settings.language == AppLanguage.FA || question.any { it in '\u0600'..'\u06FF' }
        val cal = state.settings.calendarType
        val lang = if (isFa) AppLanguage.FA else AppLanguage.EN

        // Offline add action
        val addPrefix = Regex("""(?i)^(?:add|create|اضافه\s*کن|بساز)\s+(.+)$""").find(trimmed)
        if (addPrefix != null) {
            val newTask = parseQuickTask(addPrefix.groupValues[1], today = today)
            val newState = state.copy(tasks = state.tasks + newTask)
            val msg = if (isFa) "باشه، کار «${newTask.title}» اضافه شد." else "Added \"${newTask.title}\"."
            return AiChatResult(msg, newState)
        }

        // Offline complete action
        val donePrefix = Regex("""(?i)^(?:complete|done|finish|تکمیل|انجام\s*شد)\s+(.+)$""").find(trimmed)
        if (donePrefix != null) {
            val target = donePrefix.groupValues[1].trim()
            val idx = state.tasks.indexOfFirst { !it.isDone && it.title.contains(target, ignoreCase = true) }
            if (idx >= 0) {
                val cur = state.tasks[idx]
                val completedAt = "${today}T${LocalTime.now().withSecond(0).withNano(0)}"
                val updated = state.tasks.toMutableList().apply { set(idx, cur.copy(isDone = true, completedAt = completedAt)) }
                val msg = if (isFa) "کار «${cur.title}» انجام شد." else "Marked \"${cur.title}\" as done."
                return AiChatResult(msg, state.copy(tasks = updated))
            }
        }

        fun fmtDate(iso: String?) = CalendarUtils.formatDate(iso, cal, lang)
        fun taskLine(t: TaskItem): String {
            val timePart = t.dueTime?.let { " ($it)" } ?: ""
            val prio = if (t.priority != Priority.NONE) " [${t.priority.label}]" else ""
            return "- ${t.title}$timePart$prio"
        }

        val todayStr = today.toString()
        val tomorrowStr = today.plusDays(1).toString()

        val reply = when {
            "today" in q || "امروز" in q -> {
                val dueToday = state.tasks.filter { !it.isDone && it.dueDate == todayStr }
                val overdue = state.tasks.filter { !it.isDone && it.dueDate != null && it.dueDate < todayStr }
                val doneToday = state.tasks.filter { it.isDone && (it.completedAt?.startsWith(todayStr) == true) }
                val focusMin = state.focusSessions
                    .filter { it.completedAt.startsWith(todayStr) }
                    .sumOf { it.durationSeconds } / 60
                if (isFa) {
                    buildString {
                        appendLine("خلاصه امروز (${fmtDate(todayStr)}):")
                        appendLine("انجام‌شده امروز: ${doneToday.size} کار | تمرکز: $focusMin دقیقه")
                        if (overdue.isNotEmpty()) appendLine("عقب‌افتاده: ${overdue.size} کار")
                        if (dueToday.isEmpty()) append("کاری برای امروز نمونده.")
                        else {
                            appendLine("کارهای امروز (${dueToday.size}):")
                            dueToday.forEach { appendLine(taskLine(it)) }
                        }
                    }.trim()
                } else {
                    buildString {
                        appendLine("Today's Summary (${fmtDate(todayStr)}):")
                        appendLine("Completed today: ${doneToday.size} | Focus: ${focusMin}m")
                        if (overdue.isNotEmpty()) appendLine("Overdue: ${overdue.size} tasks")
                        if (dueToday.isEmpty()) append("No pending tasks for today.")
                        else {
                            appendLine("Due Today (${dueToday.size}):")
                            dueToday.forEach { appendLine(taskLine(it)) }
                        }
                    }.trim()
                }
            }

            "tomorrow" in q || "فردا" in q -> {
                val dueTomorrow = state.tasks.filter { !it.isDone && it.dueDate == tomorrowStr }
                if (isFa) {
                    if (dueTomorrow.isEmpty()) "برنامه فردا (${fmtDate(tomorrowStr)}): فعلا کاری ثبت نشده."
                    else "برنامه فردا (${fmtDate(tomorrowStr)}):\n" + dueTomorrow.joinToString("\n", transform = ::taskLine)
                } else {
                    if (dueTomorrow.isEmpty()) "Tomorrow's Plan (${fmtDate(tomorrowStr)}): No tasks scheduled."
                    else "Tomorrow's Plan (${fmtDate(tomorrowStr)}):\n" + dueTomorrow.joinToString("\n", transform = ::taskLine)
                }
            }

            "7" in q || "next 7" in q || "۷" in q || "هفته آینده" in q -> {
                val endStr = today.plusDays(7).toString()
                val upcoming = state.tasks
                    .filter { !it.isDone && it.dueDate != null && it.dueDate >= todayStr && it.dueDate <= endStr }
                    .sortedBy { it.dueDate }
                if (isFa) {
                    if (upcoming.isEmpty()) "برنامه ۷ روز آینده: کاری برای این بازه ثبت نشده."
                    else "برنامه ۷ روز آینده (${upcoming.size} کار):\n" +
                        upcoming.joinToString("\n") { "${taskLine(it)} — ${fmtDate(it.dueDate)}" }
                } else {
                    if (upcoming.isEmpty()) "Next 7 Days: No scheduled tasks."
                    else "Next 7 Days (${upcoming.size} tasks):\n" +
                        upcoming.joinToString("\n") { "${taskLine(it)} — ${fmtDate(it.dueDate)}" }
                }
            }

            "last week" in q || "هفته قبل" in q || "گذشته" in q -> {
                val weekAgoStr = today.minusDays(7).toString()
                val doneLastWeek = state.tasks.filter { t ->
                    t.isDone && (t.completedAt?.take(10) ?: t.dueDate ?: "") in weekAgoStr..todayStr
                }
                val focusMin = state.focusSessions
                    .filter { it.completedAt.take(10) in weekAgoStr..todayStr }
                    .sumOf { it.durationSeconds } / 60
                if (isFa) {
                    "گزارش ۷ روز گذشته:\nکارهای تکمیل‌شده: ${doneLastWeek.size}\nمجموع تمرکز: $focusMin دقیقه"
                } else {
                    "Last 7 Days:\nTasks completed: ${doneLastWeek.size}\nTotal focus: ${focusMin}m"
                }
            }

            else -> {
                val pending = state.tasks.count { !it.isDone }
                val done = state.tasks.count { it.isDone }
                val totalFocusMin = state.focusSessions.sumOf { it.durationSeconds } / 60
                if (isFa) {
                    "الان $pending کار در انتظار، $done کار انجام‌شده و $totalFocusMin دقیقه تمرکز داری. برای جواب هوشمندتر، کلید API رو توی تنظیمات وارد کن."
                } else {
                    "You have $pending pending tasks, $done completed, and ${totalFocusMin}m total focus logged. Add an API key in Settings for full AI replies."
                }
            }
        }
        return AiChatResult(reply)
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
        val messages = JSONArray()
            .put(JSONObject().put("role", "system").put("content", systemPrompt))
            .put(JSONObject().put("role", "user").put("content", userPrompt))
        postChatPayload(config, messages)
    }

    private fun postChatPayload(config: AiConfig, messages: JSONArray, maxTokens: Int? = null): String {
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
            .put("messages", messages)
        if (maxTokens != null) payload.put("max_tokens", maxTokens)

        OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(payload.toString()) }

        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        check(code in 200..299) { "HTTP $code: $body" }

        return JSONObject(body)
            .getJSONArray("choices")
            .getJSONObject(0)
            .getJSONObject("message")
            .getString("content")
    }

    private fun JSONObject.optNullable(key: String): String? =
        if (isNull(key)) null else optString(key).trim().takeIf { it.isNotEmpty() }
}
