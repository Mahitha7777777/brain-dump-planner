package com.scheduler.domain.usecase

import java.time.DateTimeException
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

data class ParsedQuickAdd(
    val title: String,
    val date: LocalDate?,
    val time: LocalTime?,
)

/**
 * Turns one line such as "call dentist tomorrow 10am" into a title, date and time.
 * Recognised: today, tomorrow, "in N days", full weekday names, "15 may" / "may 15",
 * times like 10am, 10:30pm, 18:30. Anything unrecognised stays in the title.
 * The UI shows the result and lets the user correct it, so the parser prefers
 * leaving text alone over guessing.
 */
object QuickAddParser {

    private val timeAmPm = Regex("""\b(?:at\s+)?(\d{1,2})(?::(\d{2}))?\s*(am|pm)\b""", RegexOption.IGNORE_CASE)
    private val time24 = Regex("""\b(?:at\s+)?([01]?\d|2[0-3]):([0-5]\d)\b""", RegexOption.IGNORE_CASE)
    private val tomorrow = Regex("""\b(?:tomorrow|tmrw)\b""", RegexOption.IGNORE_CASE)
    private val today = Regex("""\btoday\b""", RegexOption.IGNORE_CASE)
    private val inDays = Regex("""\bin\s+(\d{1,3})\s+days?\b""", RegexOption.IGNORE_CASE)
    private val weekday = Regex(
        """\b(?:on\s+|next\s+)?(monday|tuesday|wednesday|thursday|friday|saturday|sunday)\b""",
        RegexOption.IGNORE_CASE,
    )
    private const val MONTHS = "jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|jun(?:e)?|jul(?:y)?|" +
        "aug(?:ust)?|sep(?:t(?:ember)?)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?"
    private val dayMonth = Regex("""\b(?:on\s+)?(\d{1,2})(?:st|nd|rd|th)?\s+($MONTHS)\b""", RegexOption.IGNORE_CASE)
    private val monthDay = Regex("""\b(?:on\s+)?($MONTHS)\s+(\d{1,2})(?:st|nd|rd|th)?\b""", RegexOption.IGNORE_CASE)
    private val danglingWord = Regex("""(?:^|\s)(?:on|at|by|for|in)\s*$""", RegexOption.IGNORE_CASE)

    fun parse(input: String, today: LocalDate): ParsedQuickAdd {
        val removals = mutableListOf<IntRange>()

        val time = findTime(input)?.also { removals += it.second }?.first
        val date = findDate(input, today)?.also { removals += it.second }?.first

        val title = tidy(removeRanges(input, removals))
        return ParsedQuickAdd(title = title, date = date, time = time)
    }

    private fun findTime(input: String): Pair<LocalTime, IntRange>? {
        timeAmPm.find(input)?.let { m ->
            val hour12 = m.groupValues[1].toInt()
            val minute = m.groupValues[2].ifEmpty { "0" }.toInt()
            if (hour12 in 1..12 && minute in 0..59) {
                val pm = m.groupValues[3].equals("pm", ignoreCase = true)
                val hour = (hour12 % 12) + if (pm) 12 else 0
                return LocalTime.of(hour, minute) to m.range
            }
        }
        time24.find(input)?.let { m ->
            return LocalTime.of(m.groupValues[1].toInt(), m.groupValues[2].toInt()) to m.range
        }
        return null
    }

    private fun findDate(input: String, today: LocalDate): Pair<LocalDate, IntRange>? {
        tomorrow.find(input)?.let { return today.plusDays(1) to it.range }
        this.today.find(input)?.let { return today to it.range }
        inDays.find(input)?.let { return today.plusDays(it.groupValues[1].toLong()) to it.range }

        weekday.find(input)?.let { m ->
            val target = DayOfWeek.valueOf(m.groupValues[1].uppercase())
            var delta = (target.value - today.dayOfWeek.value + 7) % 7
            if (delta == 0) delta = 7 // "monday" said on a Monday means next week
            return today.plusDays(delta.toLong()) to m.range
        }

        dayMonth.find(input)?.let { m ->
            resolveDate(m.groupValues[1].toInt(), monthNumber(m.groupValues[2]), today)?.let { return it to m.range }
        }
        monthDay.find(input)?.let { m ->
            resolveDate(m.groupValues[2].toInt(), monthNumber(m.groupValues[1]), today)?.let { return it to m.range }
        }
        return null
    }

    /** The next occurrence of day/month on or after today. Null for impossible dates such as 31 Feb. */
    private fun resolveDate(day: Int, month: Int, today: LocalDate): LocalDate? = try {
        val thisYear = LocalDate.of(today.year, month, day)
        if (thisYear.isBefore(today)) LocalDate.of(today.year + 1, month, day) else thisYear
    } catch (_: DateTimeException) {
        null
    }

    private fun monthNumber(name: String): Int = when (name.take(3).lowercase()) {
        "jan" -> 1; "feb" -> 2; "mar" -> 3; "apr" -> 4; "may" -> 5; "jun" -> 6
        "jul" -> 7; "aug" -> 8; "sep" -> 9; "oct" -> 10; "nov" -> 11; else -> 12
    }

    private fun removeRanges(text: String, ranges: List<IntRange>): String {
        val sb = StringBuilder(text)
        ranges.sortedByDescending { it.first }.forEach { sb.delete(it.first, it.last + 1) }
        return sb.toString()
    }

    private fun tidy(text: String): String {
        var t = text.replace(Regex("""\s+"""), " ").trim()
        while (danglingWord.containsMatchIn(t)) {
            t = t.replace(danglingWord, "").trim()
        }
        return t.replaceFirstChar { it.uppercase() }
    }
}
