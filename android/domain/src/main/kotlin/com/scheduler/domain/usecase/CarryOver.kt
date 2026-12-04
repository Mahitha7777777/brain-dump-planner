package com.scheduler.domain.usecase

import com.scheduler.domain.model.Entry
import com.scheduler.domain.model.EntryType
import java.time.Instant
import java.time.LocalDate

/** What the user chose for one unfinished task in the Tonight flow. */
sealed interface CarryOverChoice {
    /** Leave it where it is. */
    data object Keep : CarryOverChoice

    data class MoveTo(val date: LocalDate) : CarryOverChoice

    /** The task is no longer needed. */
    data object Cancel : CarryOverChoice
}

/** Nothing here runs on its own: every change needs an explicit [CarryOverChoice] from the user. */
object CarryOver {

    /** Open tasks scheduled for [day]. Reminders are time-bound alerts, so they are not offered. */
    fun candidates(entries: List<Entry>, day: LocalDate): List<Entry> =
        entries.filter { it.type == EntryType.TASK && it.isOpen && it.date == day }

    fun apply(entry: Entry, choice: CarryOverChoice, now: Instant): Entry = when (choice) {
        CarryOverChoice.Keep -> entry
        is CarryOverChoice.MoveTo -> entry.moveTo(choice.date)
        CarryOverChoice.Cancel -> entry.cancel(now)
    }
}
