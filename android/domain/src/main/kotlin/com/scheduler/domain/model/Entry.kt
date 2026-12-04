package com.scheduler.domain.model

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

enum class EntryType { TASK, REMINDER }

enum class Priority { LOW, NORMAL, HIGH }

/** OPEN and DONE are the normal lifecycle. CANCELLED means "no longer needed" and is kept for history. */
enum class EntryStatus { OPEN, DONE, CANCELLED }

/** A task or reminder that belongs to one calendar day. Immutable: state changes return a copy. */
data class Entry(
    val id: Long = 0,
    val type: EntryType,
    val title: String,
    val notes: String = "",
    val date: LocalDate,
    val time: LocalTime? = null,
    val priority: Priority = Priority.NORMAL,
    val categoryId: Long? = null,
    val status: EntryStatus = EntryStatus.OPEN,
    /** Minutes before [time] to alert. Null means use the app default. */
    val alertOffsetMinutes: Int? = null,
    val recurrenceId: Long? = null,
    val completedAt: Instant? = null,
    val cancelledAt: Instant? = null,
) {
    init {
        require(title.isNotBlank()) { "Title must not be blank" }
        require(title.length <= MAX_TITLE) { "Title must be at most $MAX_TITLE characters" }
        require(alertOffsetMinutes == null || alertOffsetMinutes >= 0) { "Alert offset must not be negative" }
    }

    val isOpen get() = status == EntryStatus.OPEN

    fun complete(now: Instant) = copy(status = EntryStatus.DONE, completedAt = now, cancelledAt = null)

    fun cancel(now: Instant) = copy(status = EntryStatus.CANCELLED, cancelledAt = now, completedAt = null)

    /** Undo done or cancelled. */
    fun reopen() = copy(status = EntryStatus.OPEN, completedAt = null, cancelledAt = null)

    fun moveTo(newDate: LocalDate) = copy(date = newDate)

    companion object {
        const val MAX_TITLE = 200
    }
}
