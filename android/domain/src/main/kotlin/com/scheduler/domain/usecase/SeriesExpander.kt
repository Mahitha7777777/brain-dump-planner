package com.scheduler.domain.usecase

import com.scheduler.domain.model.Entry
import com.scheduler.domain.model.EntryStatus
import com.scheduler.domain.model.OccurrenceOverride
import com.scheduler.domain.model.Recurrence
import java.time.LocalDate

/** Turns a repeating entry (template + rule) into one concrete [Entry] per occurrence. */
object SeriesExpander {

    fun expand(
        template: Entry,
        rule: Recurrence,
        overrides: Map<LocalDate, OccurrenceOverride>,
        from: LocalDate,
        to: LocalDate,
    ): List<Entry> =
        RecurrenceExpander.occurrences(template.date, rule, from, to).mapNotNull { day ->
            val override = overrides[day]
            if (override?.skipped == true) {
                null
            } else {
                template.copy(
                    date = day,
                    status = override?.status ?: EntryStatus.OPEN,
                    completedAt = override?.completedAt,
                    cancelledAt = override?.cancelledAt,
                )
            }
        }
}
