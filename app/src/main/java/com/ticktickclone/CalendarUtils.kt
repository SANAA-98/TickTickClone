package com.ticktickclone

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime

data class JalaliDate(val year: Int, val month: Int, val day: Int)

data class AppStrings(
    val appName: String,
    val inbox: String,
    val today: String,
    val tomorrow: String,
    val next7Days: String,
    val upcoming: String,
    val calendar: String,
    val focus: String,
    val pomo: String,
    val stopwatch: String,
    val tickTickAi: String,
    val settings: String,
    val reports: String,
    val completed: String,
    val todayNight: String,
    val nextSaturday: String,
    val lists: String,
    val newList: String,
    val addTask: String,
    val editTask: String,
    val quickAddHint: String,
    val save: String,
    val cancel: String,
    val delete: String,
    val edit: String,
    val undo: String,
    val pin: String,
    val unpin: String,
    val start: String,
    val pause: String,
    val reset: String,
    val finish: String,
    val focusTime: String,
    val breakTime: String,
    val tasksCompleted: String,
    val totalFocusMinutes: String,
    val focusReports: String,
    val taskReports: String,
    val dailyTotals: String,
    val individualSessions: String,
    val noTasks: String,
    val askAiHint: String,
    val send: String,
    val theme: String,
    val language: String,
    val calendarType: String,
    val notifications: String,
    val pomoAlert: String,
    val retention: String,
    val never: String,
    val exportData: String,
    val importData: String,
    val aiSettings: String,
    val testConnection: String,
    val connectionOk: String,
    val connectionFailed: String,
    val deleteListMessage: String,
    val sectionAppearance: String,
    val sectionCalendarTime: String,
    val sectionNotifications: String,
    val sectionDataBackup: String,
    val sectionTickTickAi: String,
    val summarizeToday: String,
    val tomorrowsPlan: String,
    val next7DaysPlan: String,
    val lastWeek: String,
    val weekDaysShort: List<String>
)

private val EN_STRINGS = AppStrings(
    appName = "TickTick Clone",
    inbox = "Inbox",
    today = "Today",
    tomorrow = "Tomorrow",
    next7Days = "Next 7 Days",
    upcoming = "Upcoming",
    calendar = "Calendar",
    focus = "Focus",
    pomo = "Pomodoro",
    stopwatch = "Stopwatch",
    tickTickAi = "TickTick AI",
    settings = "Settings",
    reports = "Reports",
    completed = "Completed",
    todayNight = "Tonight",
    nextSaturday = "Next Saturday",
    lists = "Lists",
    newList = "New List",
    addTask = "Add Task",
    editTask = "Edit Task",
    quickAddHint = "Add a task...",
    save = "Save",
    cancel = "Cancel",
    delete = "Delete",
    edit = "Edit",
    undo = "Undo",
    pin = "Pin",
    unpin = "Unpin",
    start = "Start",
    pause = "Pause",
    reset = "Reset",
    finish = "Finish",
    focusTime = "Focus (min)",
    breakTime = "Break (min)",
    tasksCompleted = "Tasks Completed",
    totalFocusMinutes = "Focus Minutes",
    focusReports = "Focus Reports",
    taskReports = "Task Reports",
    dailyTotals = "Daily Totals",
    individualSessions = "Individual Sessions",
    noTasks = "No tasks here",
    askAiHint = "Ask TickTick AI...",
    send = "Send",
    theme = "Theme",
    language = "Language",
    calendarType = "Calendar",
    notifications = "Notifications",
    pomoAlert = "Pomodoro Alert",
    retention = "Auto-delete after (days)",
    never = "Never",
    exportData = "Export JSON",
    importData = "Import JSON",
    aiSettings = "AI Settings",
    testConnection = "Test Connection",
    connectionOk = "Connection OK",
    connectionFailed = "Connection failed",
    deleteListMessage = "Move tasks in this list to Inbox or delete them with the list?",
    sectionAppearance = "Appearance",
    sectionCalendarTime = "Calendar & Time",
    sectionNotifications = "Notifications",
    sectionDataBackup = "Data & Backup",
    sectionTickTickAi = "TickTick AI",
    summarizeToday = "Summarize Today",
    tomorrowsPlan = "Tomorrow's Plan",
    next7DaysPlan = "Next 7 Days",
    lastWeek = "Last Week",
    weekDaysShort = listOf("Sat", "Sun", "Mon", "Tue", "Wed", "Thu", "Fri")
)

private val FA_STRINGS = AppStrings(
    appName = "تیک‌تیک",
    inbox = "Inbox",
    today = "امروز",
    tomorrow = "فردا",
    next7Days = "۷ روز آینده",
    upcoming = "پیش‌رو",
    calendar = "تقویم",
    focus = "تمرکز",
    pomo = "پومودورو",
    stopwatch = "کرنومتر",
    tickTickAi = "هوش مصنوعی تیک‌تیک",
    settings = "تنظیمات",
    reports = "گزارش‌ها",
    completed = "تکمیل‌شده‌ها",
    todayNight = "امشب",
    nextSaturday = "شنبه بعد",
    lists = "فهرست‌ها",
    newList = "فهرست جدید",
    addTask = "افزودن کار",
    editTask = "ویرایش کار",
    quickAddHint = "افزودن کار...",
    save = "ذخیره",
    cancel = "لغو",
    delete = "حذف",
    edit = "ویرایش",
    undo = "بازگردانی",
    pin = "سنجاق",
    unpin = "برداشتن سنجاق",
    start = "شروع",
    pause = "توقف",
    reset = "بازنشانی",
    finish = "پایان",
    focusTime = "تمرکز (دقیقه)",
    breakTime = "استراحت (دقیقه)",
    tasksCompleted = "کارهای انجام‌شده",
    totalFocusMinutes = "دقایق تمرکز",
    focusReports = "گزارش‌های تمرکز",
    taskReports = "گزارش‌های کارها",
    dailyTotals = "مجموع روزانه",
    individualSessions = "جلسات فردی",
    noTasks = "کاری وجود ندارد",
    askAiHint = "از هوش مصنوعی بپرسید...",
    send = "ارسال",
    theme = "پوسته",
    language = "زبان",
    calendarType = "نوع تقویم",
    notifications = "اعلان‌ها",
    pomoAlert = "هشدار پومودورو",
    retention = "حذف خودکار پس از (روز)",
    never = "هرگز",
    exportData = "خروجی JSON",
    importData = "ورودی JSON",
    aiSettings = "تنظیمات هوش مصنوعی",
    testConnection = "تست اتصال",
    connectionOk = "اتصال برقرار شد",
    connectionFailed = "خطا در اتصال",
    deleteListMessage = "تسک‌های این پوشه به Inbox منتقل شوند یا همراه پوشه حذف شوند؟",
    sectionAppearance = "ظاهر",
    sectionCalendarTime = "تقویم و زمان",
    sectionNotifications = "اعلان‌ها",
    sectionDataBackup = "داده‌ها و پشتیبان",
    sectionTickTickAi = "هوش مصنوعی تیک‌تیک",
    summarizeToday = "خلاصه امروز",
    tomorrowsPlan = "برنامه فردا",
    next7DaysPlan = "برنامه ۷ روز آینده",
    lastWeek = "هفته قبل",
    weekDaysShort = listOf("ش", "ی", "د", "س", "چ", "پ", "ج")
)

fun S(language: AppLanguage): AppStrings = when (language) {
    AppLanguage.EN -> EN_STRINGS
    AppLanguage.FA -> FA_STRINGS
}

object CalendarUtils {
    private val jalaliMonthsFa = listOf(
        "فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند"
    )
    private val jalaliMonthsEn = listOf(
        "Farvardin", "Ordibehesht", "Khordad", "Tir", "Mordad", "Shahrivar",
        "Mehr", "Aban", "Azar", "Dey", "Bahman", "Esfand"
    )
    private val gregorianMonthsFa = listOf(
        "ژانویه", "فوریه", "مارس", "آوریل", "مه", "ژوئن",
        "ژوئیه", "اوت", "سپتامبر", "اکتبر", "نوامبر", "دسامبر"
    )
    private val gregorianMonthsEn = listOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun",
        "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
    )
    private val weekDaysFa = listOf("شنبه", "یکشنبه", "دوشنبه", "سه‌شنبه", "چهارشنبه", "پنج‌شنبه", "جمعه")
    private val weekDaysEn = listOf("Sat", "Sun", "Mon", "Tue", "Wed", "Thu", "Fri")

    fun toJalali(date: LocalDate): JalaliDate {
        val gy = date.year
        val gm = date.monthValue
        val gd = date.dayOfMonth
        val gdm = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
        val gy2 = if (gm > 2) gy + 1 else gy
        var days = 355666 + (365 * gy) + ((gy2 + 3) / 4) - ((gy2 + 99) / 100) + ((gy2 + 399) / 400) + gd + gdm[gm - 1]
        var jy = -1595 + (33 * (days / 12053))
        days %= 12053
        jy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            jy += (days - 1) / 365
            days = (days - 1) % 365
        }
        val jm = if (days < 186) 1 + (days / 31) else 7 + ((days - 186) / 30)
        val jd = 1 + if (days < 186) (days % 31) else ((days - 186) % 30)
        return JalaliDate(jy, jm, jd)
    }

    fun toGregorian(year: Int, month: Int, day: Int): LocalDate {
        val jy = year + 1595
        var days = -355668 + (365 * jy) + ((jy / 33) * 8) + (((jy % 33) + 3) / 4) + day +
            if (month < 7) (month - 1) * 31 else ((month - 7) * 30) + 186
        var gy = 400 * (days / 146097)
        days %= 146097
        if (days > 36524) {
            gy += 100 * (--days / 36524)
            days %= 36524
            if (days >= 365) days++
        }
        gy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            gy += (days - 1) / 365
            days = (days - 1) % 365
        }
        var gd = days + 1
        val isLeap = (gy % 4 == 0 && gy % 100 != 0) || (gy % 400 == 0)
        val salA = intArrayOf(0, 31, if (isLeap) 29 else 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)
        var gm = 0
        while (gm < 13 && gd > salA[gm]) {
            gd -= salA[gm]
            gm++
        }
        return LocalDate.of(gy, gm, gd)
    }

    fun jalaliMonthLength(year: Int, month: Int): Int = when (month) {
        in 1..6 -> 31
        in 7..11 -> 30
        12 -> if (toJalali(toGregorian(year, 12, 29).plusDays(1)).year == year) 30 else 29
        else -> throw IllegalArgumentException("Invalid Jalali month: $month")
    }

    fun jalaliMonthName(month: Int, language: AppLanguage): String =
        if (language == AppLanguage.FA) jalaliMonthsFa[month - 1] else jalaliMonthsEn[month - 1]

    fun gregorianMonthName(month: Int, language: AppLanguage): String =
        if (language == AppLanguage.FA) gregorianMonthsFa[month - 1] else gregorianMonthsEn[month - 1]

    fun formatDate(isoDate: String?, calendarType: CalendarType, language: AppLanguage): String {
        if (isoDate.isNullOrBlank()) return ""
        val date = runCatching { LocalDate.parse(isoDate.take(10)) }.getOrNull() ?: return isoDate
        return when (calendarType) {
            CalendarType.JALALI -> {
                val j = toJalali(date)
                "${j.day} ${jalaliMonthName(j.month, language)} ${j.year}"
            }
            CalendarType.GREGORIAN -> {
                if (language == AppLanguage.FA) {
                    "${date.dayOfMonth} ${gregorianMonthName(date.monthValue, language)} ${date.year}"
                } else {
                    "${gregorianMonthName(date.monthValue, language)} ${date.dayOfMonth}, ${date.year}"
                }
            }
        }
    }

    fun formatDateTime(isoDateTime: String?, calendarType: CalendarType, language: AppLanguage): String {
        if (isoDateTime.isNullOrBlank()) return ""
        val dt = runCatching { LocalDateTime.parse(isoDateTime) }.getOrNull()
        if (dt != null) {
            val d = formatDate(dt.toLocalDate().toString(), calendarType, language)
            val t = "%02d:%02d".format(dt.hour, dt.minute)
            return "$d $t"
        }
        return formatDate(isoDateTime, calendarType, language)
    }

    fun formatDayHeader(isoDate: String, calendarType: CalendarType, language: AppLanguage): String {
        val date = runCatching { LocalDate.parse(isoDate.take(10)) }.getOrNull() ?: return isoDate
        val idx = (date.dayOfWeek.value + 1) % 7 // Saturday = 0 .. Friday = 6
        val dayName = if (language == AppLanguage.FA) weekDaysFa[idx] else weekDaysEn[idx]
        val formatted = formatDate(isoDate, calendarType, language)
        return if (language == AppLanguage.FA) "$dayName $formatted" else "$dayName, $formatted"
    }

    fun formatTimeFromIso(isoDateTime: String): String {
        val dt = runCatching { LocalDateTime.parse(isoDateTime) }.getOrNull()
        if (dt != null) return "%02d:%02d".format(dt.hour, dt.minute)
        val afterT = isoDateTime.substringAfter('T', "")
        return if (afterT.length >= 5 && afterT[2] == ':') afterT.substring(0, 5) else ""
    }

    fun nextSaturday(from: LocalDate = LocalDate.now()): LocalDate {
        val diff = (DayOfWeek.SATURDAY.value - from.dayOfWeek.value + 7) % 7
        return from.plusDays(if (diff == 0) 7L else diff.toLong())
    }

    fun monthGrid(year: Int, month: Int, calendarType: CalendarType): List<LocalDate?> {
        val (first, len) = when (calendarType) {
            CalendarType.JALALI -> toGregorian(year, month, 1) to jalaliMonthLength(year, month)
            CalendarType.GREGORIAN -> LocalDate.of(year, month, 1).let { it to it.lengthOfMonth() }
        }
        val leadingNulls = (first.dayOfWeek.value + 1) % 7
        val cells = ArrayList<LocalDate?>(leadingNulls + len + 6)
        repeat(leadingNulls) { cells.add(null) }
        for (i in 0 until len) cells.add(first.plusDays(i.toLong()))
        val trailingNulls = (7 - (cells.size % 7)) % 7
        repeat(trailingNulls) { cells.add(null) }
        return cells
    }
}
