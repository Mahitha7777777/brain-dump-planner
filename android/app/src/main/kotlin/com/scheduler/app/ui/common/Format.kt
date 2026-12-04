package com.scheduler.app.ui.common

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.text.format.DateFormat
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale

private val timeFormat = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)

fun LocalTime.label(): String = format(timeFormat)

fun LocalDate.longLabel(): String = format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.getDefault()))

fun LocalDate.shortLabel(): String = format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault()))

fun YearMonth.label(): String = format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault()))

fun weekRangeLabel(days: List<LocalDate>): String {
    val f = DateTimeFormatter.ofPattern("d MMM", Locale.getDefault())
    return "${days.first().format(f)} – ${days.last().format(f)}"
}

fun DayOfWeek.narrow(): String = getDisplayName(TextStyle.NARROW, Locale.getDefault())

fun DayOfWeek.short(): String = getDisplayName(TextStyle.SHORT, Locale.getDefault())

fun Int.alertLabel(): String = when {
    this == 0 -> "At time of event"
    this % 60 == 0 -> "${this / 60} h before"
    else -> "$this min before"
}

fun showDatePicker(context: Context, current: LocalDate, onPick: (LocalDate) -> Unit) {
    DatePickerDialog(
        context,
        { _, y, m, d -> onPick(LocalDate.of(y, m + 1, d)) },
        current.year, current.monthValue - 1, current.dayOfMonth,
    ).show()
}

fun showTimePicker(context: Context, current: LocalTime, onPick: (LocalTime) -> Unit) {
    TimePickerDialog(
        context,
        { _, h, m -> onPick(LocalTime.of(h, m)) },
        current.hour, current.minute, DateFormat.is24HourFormat(context),
    ).show()
}
