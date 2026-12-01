package com.ticktickclone

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class TaskParserTest {

    private val fixedToday = LocalDate.of(2026, 12, 1) // Tuesday

    @Test
    fun calendarUtils_jalaliGregorianRoundTrip_andNextSaturday() {
        val jalali = CalendarUtils.toJalali(fixedToday)
        assertEquals(JalaliDate(1405, 9, 10), jalali)
        assertEquals(fixedToday, CalendarUtils.toGregorian(1405, 9, 10))

        // 2026-12-01 is Tuesday -> next Saturday is 2026-12-05
        val sat = CalendarUtils.nextSaturday(fixedToday)
        assertEquals(LocalDate.of(2026, 12, 5), sat)
        // From Saturday -> following Saturday (+7 days)
        assertEquals(LocalDate.of(2026, 12, 12), CalendarUtils.nextSaturday(sat))
    }

    @Test
    fun calendarUtils_formatDayHeader_andFormatTimeFromIso() {
        assertEquals(
            "سه‌شنبه 10 آذر 1405",
            CalendarUtils.formatDayHeader("2026-12-01", CalendarType.JALALI, AppLanguage.FA)
        )
        assertEquals(
            "Tue, Dec 1, 2026",
            CalendarUtils.formatDayHeader("2026-12-01", CalendarType.GREGORIAN, AppLanguage.EN)
        )

        assertEquals("14:05", CalendarUtils.formatTimeFromIso("2026-12-01T14:05:30"))
        assertEquals("09:30", CalendarUtils.formatTimeFromIso("2026-12-01T09:30"))
        assertEquals("", CalendarUtils.formatTimeFromIso("invalid"))
    }

    @Test
    fun strings_faInboxAndDeleteListMessage() {
        val fa = S(AppLanguage.FA)
        assertEquals("Inbox", fa.inbox)
        assertTrue(fa.deleteListMessage.endsWith("؟"))
    }

    @Test
    fun parseQuickTask_englishDateTimeAndPriority_cleansTitle() {
        val task = TickTickAiService.parseQuickTask(
            rawInput = "  Submit   report   today at 14:30  !high  ",
            listId = "work",
            today = fixedToday
        )

        assertEquals("Submit report", task.title)
        assertEquals("2026-12-01", task.dueDate)
        assertEquals("14:30", task.dueTime)
        assertEquals(Priority.HIGH, task.priority)
        assertEquals("work", task.listId)

        val tonight = TickTickAiService.parseQuickTask("Read book tonight !low", today = fixedToday)
        assertEquals("Read book", tonight.title)
        assertEquals("2026-12-01", tonight.dueDate)
        assertEquals("21:00", tonight.dueTime)
        assertEquals(Priority.LOW, tonight.priority)
    }

    @Test
    fun parseQuickTask_persianDateAndPriorityKeywords() {
        val tmr = TickTickAiService.parseQuickTask(
            rawInput = "خرید نان فردا فوری",
            listId = "personal",
            today = fixedToday
        )
        assertEquals("خرید نان", tmr.title)
        assertEquals("2026-12-02", tmr.dueDate)
        assertEquals(Priority.HIGH, tmr.priority)
        assertEquals("personal", tmr.listId)

        val dayAfter = TickTickAiService.parseQuickTask(
            rawInput = "جلسه تیم پس‌فردا ساعت 09:15 متوسط",
            today = fixedToday
        )
        assertEquals("جلسه تیم", dayAfter.title)
        assertEquals("2026-12-03", dayAfter.dueDate)
        assertEquals("09:15", dayAfter.dueTime)
        assertEquals(Priority.MEDIUM, dayAfter.priority)
    }

    @Test
    fun parseQuickTask_onlyKeywords_keepsOriginalTrimmedTitle() {
        val task = TickTickAiService.parseQuickTask(
            rawInput = "  today !high  ",
            today = fixedToday
        )
        assertEquals("today !high", task.title)
        assertEquals("2026-12-01", task.dueDate)
        assertEquals(Priority.HIGH, task.priority)
    }

    @Test
    fun generateSubtasks_andPlanFromPrompt_offlineFallback() {
        val subRes = TickTickAiService.generateSubtasks(
            taskTitle = "Prepare demo",
            notes = "",
            config = AiConfig(apiKey = "")
        )
        assertTrue(subRes.isSuccess)
        val steps = subRes.getOrThrow()
        assertEquals(4, steps.size)
        assertTrue(steps.any { it.contains("Prepare demo") })

        val planRes = TickTickAiService.planFromPrompt(
            prompt = "Draft spec today !high\nReview PR فردا; Water plants، Call mom !low",
            listId = "work",
            config = AiConfig(apiKey = ""),
            today = fixedToday
        )
        assertTrue(planRes.isSuccess)
        val tasks = planRes.getOrThrow()
        assertEquals(4, tasks.size)
        assertEquals("Draft spec", tasks[0].title)
        assertEquals("2026-12-01", tasks[0].dueDate)
        assertEquals(Priority.HIGH, tasks[0].priority)
        assertEquals("Review PR", tasks[1].title)
        assertEquals("2026-12-02", tasks[1].dueDate)
        assertNull(tasks[2].dueDate)
        assertEquals(Priority.LOW, tasks[3].priority)
    }

    @Test
    fun chatWithContext_offlineFallback_todayNext7DaysAndLastWeek() {
        val state = TaskStore.AppState(
            lists = listOf(TaskList("inbox", "Inbox")),
            tasks = listOf(
                TaskItem(id = "1", title = "Ship v2", dueDate = "2026-12-01", dueTime = "10:00", priority = Priority.HIGH),
                TaskItem(id = "2", title = "Write docs", dueDate = "2026-12-04", priority = Priority.MEDIUM),
                TaskItem(id = "3", title = "Done task", isDone = true, completedAt = "2026-12-01T09:00")
            ),
            focusSessions = listOf(
                FocusSession(
                    id = "f1",
                    taskId = "1",
                    taskTitle = "Ship v2",
                    mode = FocusMode.POMO,
                    durationSeconds = 1500,
                    completedAt = "2026-12-01T09:30"
                )
            ),
            settings = AppSettings(language = AppLanguage.EN, calendarType = CalendarType.GREGORIAN)
        )
        val cfg = AiConfig(apiKey = "")

        val todayReply = TickTickAiService.chatWithContext("Summarize Today", state, cfg, fixedToday).getOrThrow().reply
        assertTrue(todayReply.contains("Today's Summary"))
        assertTrue(todayReply.contains("Completed today: 1 | Focus: 25m"))
        assertTrue(todayReply.contains("Ship v2"))
        assertFalse(todayReply.contains("<ACTIONS>"))
        assertFalse(todayReply.contains("**"))

        val next7Reply = TickTickAiService.chatWithContext("Next 7 Days", state, cfg, fixedToday).getOrThrow().reply
        assertTrue(next7Reply.contains("Next 7 Days (2 tasks)"))
        assertTrue(next7Reply.contains("Write docs"))

        val lastWeekReply = TickTickAiService.chatWithContext("Last Week", state, cfg, fixedToday).getOrThrow().reply
        assertTrue(lastWeekReply.contains("Last 7 Days"))
        assertTrue(lastWeekReply.contains("Tasks completed: 1"))
        assertTrue(lastWeekReply.contains("Total focus: 25m"))
    }

    @Test
    fun chatWithContext_offlineAddAndCompleteActions_updateStateWithoutActionsOrMarkdown() {
        val state = TaskStore.AppState(
            lists = listOf(TaskList("inbox", "Inbox")),
            tasks = listOf(
                TaskItem(id = "1", title = "Ship v3", dueDate = "2026-12-01")
            ),
            settings = AppSettings(language = AppLanguage.EN, calendarType = CalendarType.GREGORIAN)
        )
        val cfg = AiConfig(apiKey = "")

        val addRes = TickTickAiService.chatWithContext("add Buy coffee tomorrow !high", state, cfg, fixedToday).getOrThrow()
        assertNotNull(addRes.updatedState)
        assertEquals(2, addRes.updatedState!!.tasks.size)
        val added = addRes.updatedState!!.tasks.last()
        assertEquals("Buy coffee", added.title)
        assertEquals("2026-12-02", added.dueDate)
        assertEquals(Priority.HIGH, added.priority)
        assertFalse(addRes.reply.contains("<ACTIONS>"))
        assertFalse(addRes.reply.contains("**"))

        val completeRes = TickTickAiService.chatWithContext("complete Ship v3", state, cfg, fixedToday).getOrThrow()
        assertNotNull(completeRes.updatedState)
        val completed = completeRes.updatedState!!.tasks.first()
        assertTrue(completed.isDone)
        assertTrue(completed.completedAt?.startsWith("2026-12-01") == true)
        assertFalse(completeRes.reply.contains("<ACTIONS>"))
        assertFalse(completeRes.reply.contains("##"))
    }

    @Test
    fun taskStore_encodeDecodeState_roundTripsAllFieldsIncludingIsPinned() {
        val state = TaskStore.AppState(
            lists = listOf(TaskList("inbox", "Inbox"), TaskList("study", "Study")),
            tasks = listOf(
                TaskItem(
                    id = "t1",
                    title = "Finish Kotlin assignment",
                    notes = "Focus on unit tests",
                    dueDate = "2026-12-02",
                    dueTime = "14:00",
                    endTime = "15:30",
                    priority = Priority.HIGH,
                    listId = "study",
                    isDone = false,
                    isPinned = true,
                    completedAt = null,
                    subtasks = listOf(
                        Subtask(id = "s1", title = "Write parser tests", isDone = true, dueDate = "2026-12-01", dueTime = "18:00"),
                        Subtask(id = "s2", title = "Verify JSON round-trip", isDone = false)
                    )
                ),
                TaskItem(
                    id = "t2",
                    title = "Archive old notes",
                    dueDate = null,
                    priority = Priority.LOW,
                    listId = "inbox",
                    isDone = true,
                    isPinned = false,
                    completedAt = "2026-12-01T12:15"
                )
            ),
            focusSessions = listOf(
                FocusSession(
                    id = "fs1",
                    taskId = "t1",
                    taskTitle = "Finish Kotlin assignment",
                    mode = FocusMode.STOPWATCH,
                    durationSeconds = 900,
                    completedAt = "2026-12-01T11:00"
                )
            ),
            settings = AppSettings(
                theme = AppThemeMode.DARK,
                language = AppLanguage.EN,
                calendarType = CalendarType.GREGORIAN,
                notificationsEnabled = false,
                pomoAlertMode = PomoAlertMode.NOTIFICATION,
                pomoFocusMinutes = 40,
                pomoBreakMinutes = 10,
                retentionDays = 30
            ),
            chatHistory = listOf(
                ChatMessage(id = "c1", isUser = true, text = "Summarize Today", timestamp = "2026-12-01T10:00"),
                ChatMessage(id = "c2", isUser = false, text = "1 task due today.", timestamp = "2026-12-01T10:00")
            )
        )

        val json = TaskStore.encodeState(state)
        val decoded = TaskStore.decodeState(json)

        assertEquals(state, decoded)
        assertTrue(decoded.tasks[0].isPinned)
        assertFalse(decoded.tasks[1].isPinned)
    }

    @Test
    fun taskStore_chatHistory_isCappedAt50Messages() {
        val messages = (0 until 51).map { i ->
            ChatMessage(id = "m$i", isUser = i % 2 == 0, text = "msg $i", timestamp = "2026-12-01T10:00")
        }
        val state = TaskStore.AppState(
            lists = listOf(TaskList("inbox", "Inbox")),
            tasks = emptyList(),
            chatHistory = messages
        )

        val decoded = TaskStore.decodeState(TaskStore.encodeState(state))

        assertEquals(50, decoded.chatHistory.size)
        assertEquals("m1", decoded.chatHistory.first().id)
        assertEquals("m50", decoded.chatHistory.last().id)
    }

    @Test
    fun taskStore_purgeExpired_removesOldCompletedTasksAndSessionsOnly() {
        val state = TaskStore.AppState(
            lists = listOf(TaskList("inbox", "Inbox")),
            tasks = listOf(
                TaskItem(id = "pending-old", title = "Still open", dueDate = "2026-11-01", isDone = false),
                TaskItem(id = "done-old", title = "Old done", isDone = true, completedAt = "2026-11-15T10:00"),
                TaskItem(id = "done-recent", title = "Recent done", isDone = true, completedAt = "2026-11-28T10:00")
            ),
            focusSessions = listOf(
                FocusSession(id = "s-old", taskTitle = "Old", mode = FocusMode.POMO, durationSeconds = 600, completedAt = "2026-11-10T09:00"),
                FocusSession(id = "s-recent", taskTitle = "Recent", mode = FocusMode.POMO, durationSeconds = 1200, completedAt = "2026-11-29T09:00")
            ),
            settings = AppSettings(retentionDays = 7)
        )

        val purged = TaskStore.purgeExpired(state, today = fixedToday)

        assertEquals(listOf("pending-old", "done-recent"), purged.tasks.map { it.id })
        assertEquals(listOf("s-recent"), purged.focusSessions.map { it.id })
    }
}
