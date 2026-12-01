package com.ticktickclone

import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate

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

    fun chatWithContext(
        question: String,
        state: TaskStore.AppState,
        config: AiConfig,
        today: LocalDate = LocalDate.now()
    ): Result<String> {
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
            Reply concisely in $langHint (or match the user's language).
            User Lists: ${state.lists.joinToString(", ") { it.name }}
            Pending Tasks:
            ${pendingLines.ifEmpty { "(none)" }}
            Recently Completed Tasks:
            ${completedLines.ifEmpty { "(none)" }}
            Recent Focus Sessions:
            ${focusLines.ifEmpty { "(none)" }}
        """.trimIndent()

        return callChatApi(config, systemPrompt, question)
    }

    private fun localChatFallback(
        question: String,
        state: TaskStore.AppState,
        today: LocalDate
    ): String {
        val q = question.lowercase()
        val isFa = state.settings.language == AppLanguage.FA || question.any { it in '\u0600'..'\u06FF' }
        val cal = state.settings.calendarType
        val lang = if (isFa) AppLanguage.FA else AppLanguage.EN

        fun fmtDate(iso: String?) = CalendarUtils.formatDate(iso, cal, lang)
        fun taskLine(t: TaskItem): String {
            val timePart = t.dueTime?.let { " ($it)" } ?: ""
            val prio = if (t.priority != Priority.NONE) " [${t.priority.label}]" else ""
            return "• ${t.title}$timePart$prio"
        }

        val todayStr = today.toString()
        val tomorrowStr = today.plusDays(1).toString()

        return when {
            "today" in q || "امروز" in q -> {
                val dueToday = state.tasks.filter { !it.isDone && it.dueDate == todayStr }
                val overdue = state.tasks.filter { !it.isDone && it.dueDate != null && it.dueDate < todayStr }
                val doneToday = state.tasks.filter { it.isDone && (it.completedAt?.startsWith(todayStr) == true) }
                val focusMin = state.focusSessions
                    .filter { it.completedAt.startsWith(todayStr) }
                    .sumOf { it.durationSeconds } / 60
                if (isFa) {
                    buildString {
                        appendLine("📅 خلاصه امروز (${fmtDate(todayStr)}):")
                        appendLine("• انجام‌شده امروز: ${doneToday.size} کار | تمرکز: $focusMin دقیقه")
                        if (overdue.isNotEmpty()) appendLine("• عقب‌افتاده: ${overdue.size} کار")
                        if (dueToday.isEmpty()) append("• کار باقی‌مانده‌ای برای امروز نیست.")
                        else {
                            appendLine("کارهای امروز (${dueToday.size}):")
                            dueToday.forEach { appendLine(taskLine(it)) }
                        }
                    }.trim()
                } else {
                    buildString {
                        appendLine("📅 Today's Summary (${fmtDate(todayStr)}):")
                        appendLine("• Completed today: ${doneToday.size} | Focus: ${focusMin}m")
                        if (overdue.isNotEmpty()) appendLine("• Overdue: ${overdue.size} tasks")
                        if (dueToday.isEmpty()) append("• No pending tasks for today.")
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
                    if (dueTomorrow.isEmpty()) "🌅 برنامه فردا (${fmtDate(tomorrowStr)}): هیچ کاری ثبت نشده است."
                    else "🌅 برنامه فردا (${fmtDate(tomorrowStr)}):\n" + dueTomorrow.joinToString("\n", transform = ::taskLine)
                } else {
                    if (dueTomorrow.isEmpty()) "🌅 Tomorrow's Plan (${fmtDate(tomorrowStr)}): No tasks scheduled."
                    else "🌅 Tomorrow's Plan (${fmtDate(tomorrowStr)}):\n" + dueTomorrow.joinToString("\n", transform = ::taskLine)
                }
            }

            "7" in q || "next 7" in q || "۷" in q || "هفته آینده" in q -> {
                val endStr = today.plusDays(7).toString()
                val upcoming = state.tasks
                    .filter { !it.isDone && it.dueDate != null && it.dueDate >= todayStr && it.dueDate <= endStr }
                    .sortedBy { it.dueDate }
                if (isFa) {
                    if (upcoming.isEmpty()) "📆 برنامه ۷ روز آینده: کاری برای این بازه ثبت نشده است."
                    else "📆 برنامه ۷ روز آینده (${upcoming.size} کار):\n" +
                        upcoming.joinToString("\n") { "${taskLine(it)} — ${fmtDate(it.dueDate)}" }
                } else {
                    if (upcoming.isEmpty()) "📆 Next 7 Days: No scheduled tasks."
                    else "📆 Next 7 Days (${upcoming.size} tasks):\n" +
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
                    "📊 گزارش ۷ روز گذشته:\n• کارهای تکمیل‌شده: ${doneLastWeek.size}\n• مجموع تمرکز: $focusMin دقیقه"
                } else {
                    "📊 Last 7 Days:\n• Tasks completed: ${doneLastWeek.size}\n• Total focus: ${focusMin}m"
                }
            }

            else -> {
                val pending = state.tasks.count { !it.isDone }
                val done = state.tasks.count { it.isDone }
                val totalFocusMin = state.focusSessions.sumOf { it.durationSeconds } / 60
                if (isFa) {
                    "🤖 وضعیت کلی: $pending کار در انتظار، $done کار انجام‌شده و $totalFocusMin دقیقه تمرکز ثبت شده است. (برای پاسخ هوشمندتر، کلید API را در تنظیمات وارد کنید.)"
                } else {
                    "🤖 Overview: $pending pending tasks, $done completed, and ${totalFocusMin}m total focus logged. (Add an API key in Settings for full AI replies.)"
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
