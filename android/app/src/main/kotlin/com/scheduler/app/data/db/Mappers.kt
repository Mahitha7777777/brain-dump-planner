package com.scheduler.app.data.db

import com.scheduler.domain.model.Category
import com.scheduler.domain.model.Entry
import com.scheduler.domain.model.EntryStatus
import com.scheduler.domain.model.EntryType
import com.scheduler.domain.model.Frequency
import com.scheduler.domain.model.OccurrenceOverride
import com.scheduler.domain.model.Priority
import com.scheduler.domain.model.Recurrence
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

private fun Long?.toInstant(): Instant? = this?.let(Instant::ofEpochMilli)

fun EntryEntity.toDomain() = Entry(
    id = id,
    type = EntryType.valueOf(type),
    title = title,
    notes = notes,
    date = LocalDate.ofEpochDay(dateEpochDay),
    time = minuteOfDay?.let { LocalTime.of(it / 60, it % 60) },
    priority = Priority.valueOf(priority),
    categoryId = categoryId,
    status = EntryStatus.valueOf(status),
    alertOffsetMinutes = alertOffsetMinutes,
    recurrenceId = recurrenceId,
    completedAt = completedAtMs.toInstant(),
    cancelledAt = cancelledAtMs.toInstant(),
)

fun Entry.toEntity() = EntryEntity(
    id = id,
    type = type.name,
    title = title,
    notes = notes,
    dateEpochDay = date.toEpochDay(),
    minuteOfDay = time?.let { it.hour * 60 + it.minute },
    priority = priority.name,
    categoryId = categoryId,
    status = status.name,
    alertOffsetMinutes = alertOffsetMinutes,
    recurrenceId = recurrenceId,
    completedAtMs = completedAt?.toEpochMilli(),
    cancelledAtMs = cancelledAt?.toEpochMilli(),
)

fun RecurrenceEntity.toDomain() = Recurrence(
    id = id,
    frequency = Frequency.valueOf(frequency),
    interval = repeatInterval,
    weekdays = DayOfWeek.entries.filter { weekdayMask and (1 shl (it.value - 1)) != 0 }.toSet(),
    endDate = endEpochDay?.let(LocalDate::ofEpochDay),
    count = occurrenceCount,
)

fun Recurrence.toEntity() = RecurrenceEntity(
    id = id,
    frequency = frequency.name,
    repeatInterval = interval,
    weekdayMask = weekdays.fold(0) { mask, day -> mask or (1 shl (day.value - 1)) },
    endEpochDay = endDate?.toEpochDay(),
    occurrenceCount = count,
)

fun OverrideEntity.toDomain() = OccurrenceOverride(
    entryId = entryId,
    date = LocalDate.ofEpochDay(dateEpochDay),
    status = EntryStatus.valueOf(status),
    skipped = skipped,
    completedAt = completedAtMs.toInstant(),
    cancelledAt = cancelledAtMs.toInstant(),
)

fun OccurrenceOverride.toEntity() = OverrideEntity(
    entryId = entryId,
    dateEpochDay = date.toEpochDay(),
    status = status.name,
    skipped = skipped,
    completedAtMs = completedAt?.toEpochMilli(),
    cancelledAtMs = cancelledAt?.toEpochMilli(),
)

fun CategoryEntity.toDomain() = Category(id = id, name = name, colorArgb = colorArgb)

fun Category.toEntity() = CategoryEntity(id = id, name = name, colorArgb = colorArgb)
