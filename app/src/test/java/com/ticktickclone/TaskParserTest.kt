package com.ticktickclone

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class TaskParserTest {

    private val fixedToday = LocalDate.of(2025, 3, 10)

    @Test
    fun parseQuickTask_englishDateAndPriority_cleansTitle() {
        val task = TickTickAiService.parseQuickTask(
            rawInput = "  Submit   report   today   !high  ",
            listId = "work",
            today = fixedToday
        )

        assertEquals("Submit report", task.title)
        assertEquals("2025-03-10", task.dueDate)
        assertEquals(Priority.HIGH, task.priority)
        assertEquals("work", task.listId)
    }

    @Test
    fun parseQuickTask_tomorrowAndMediumLowPriorities() {
        val tmrTask = TickTickAiService.parseQuickTask(
            rawInput = "Buy milk tomorrow !med",
            today = fixedToday
        )
        assertEquals("Buy milk", tmrTask.title)
        assertEquals("2025-03-11", tmrTask.dueDate)
        assertEquals(Priority.MEDIUM, tmrTask.priority)

        val nextWeekTask = TickTickAiService.parseQuickTask(
            rawInput = "Clean desk next week !low",
            today = fixedToday
        )
        assertEquals("Clean desk", nextWeekTask.title)
        assertEquals("2025-03-17", nextWeekTask.dueDate)
        assertEquals(Priority.LOW, nextWeekTask.priority)
    }

    @Test
    fun parseQuickTask_persianDateAndPriorityKeywords() {
        val task = TickTickAiService.parseQuickTask(
            rawInput = "خرید نان فردا فوری",
            listId = "personal",
            today = fixedToday
        )

        assertEquals("خرید نان", task.title)
        assertEquals("2025-03-11", task.dueDate)
        assertEquals(Priority.HIGH, task.priority)
        assertEquals("personal", task.listId)

        val todayPersian = TickTickAiService.parseQuickTask(
            rawInput = "تماس با تیم امروز مهم",
            today = fixedToday
        )
        assertEquals("تماس با تیم", todayPersian.title)
        assertEquals("2025-03-10", todayPersian.dueDate)
        assertEquals(Priority.HIGH, todayPersian.priority)
    }

    @Test
    fun parseQuickTask_onlyKeywords_keepsOriginalTrimmedTitle() {
        val task = TickTickAiService.parseQuickTask(
            rawInput = "  today !high  ",
            today = fixedToday
        )

        assertEquals("today !high", task.title)
        assertEquals("2025-03-10", task.dueDate)
        assertEquals(Priority.HIGH, task.priority)
    }

    @Test
    fun generateSubtasks_offlineFallback_returnsActionableSteps() {
        val result = TickTickAiService.generateSubtasks(
            taskTitle = "Prepare demo",
            notes = "",
            config = AiConfig(apiKey = "")
        )

        assertTrue(result.isSuccess)
        val steps = result.getOrThrow()
        assertEquals(4, steps.size)
        assertTrue(steps.any { it.contains("Prepare demo") })
    }

    @Test
    fun planFromPrompt_offlineFallback_splitsAndParsesClauses() {
        val result = TickTickAiService.planFromPrompt(
            prompt = "Draft spec today !high\nReview PR فردا; Water plants، Call mom !low",
            listId = "work",
            config = AiConfig(apiKey = ""),
            today = fixedToday
        )

        assertTrue(result.isSuccess)
        val tasks = result.getOrThrow()
        assertEquals(4, tasks.size)

        assertEquals("Draft spec", tasks[0].title)
        assertEquals("2025-03-10", tasks[0].dueDate)
        assertEquals(Priority.HIGH, tasks[0].priority)
        assertEquals("work", tasks[0].listId)

        assertEquals("Review PR", tasks[1].title)
        assertEquals("2025-03-11", tasks[1].dueDate)
        assertEquals(Priority.NONE, tasks[1].priority)

        assertEquals("Water plants", tasks[2].title)
        assertNull(tasks[2].dueDate)

        assertEquals("Call mom", tasks[3].title)
        assertEquals(Priority.LOW, tasks[3].priority)
    }

    @Test
    fun taskStore_encodeAndDecodeState_roundTripsListsTasksAndSubtasks() {
        val lists = listOf(
            TaskList("inbox", "Inbox"),
            TaskList("study", "Study")
        )
        val tasks = listOf(
            TaskItem(
                id = "t1",
                title = "Finish Kotlin assignment",
                notes = "Focus on unit tests",
                dueDate = "2025-03-12",
                priority = Priority.HIGH,
                listId = "study",
                isDone = false,
                subtasks = listOf(
                    Subtask(id = "s1", title = "Write parser tests", isDone = true),
                    Subtask(id = "s2", title = "Verify JSON round-trip", isDone = false)
                )
            ),
            TaskItem(
                id = "t2",
                title = "Archive old notes",
                notes = "",
                dueDate = null,
                priority = Priority.LOW,
                listId = "inbox",
                isDone = true,
                subtasks = emptyList()
            )
        )

        val json = TaskStore.encodeState(lists, tasks)
        val decoded = TaskStore.decodeState(json)

        assertEquals(lists, decoded.lists)
        assertEquals(tasks, decoded.tasks)
    }
}
