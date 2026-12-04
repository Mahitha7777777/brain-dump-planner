package com.scheduler.domain.usecase

import com.scheduler.domain.model.Entry
import com.scheduler.domain.model.EntryStatus
import com.scheduler.domain.model.OccurrenceOverride
import com.scheduler.domain.model.Recurrence
import com.scheduler.domain.repository.EntryRepository
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Which occurrences of a repeating entry an edit, move or delete applies to. */
enum class EditScope { THIS, THIS_AND_FOLLOWING, ALL }

/**
 * Every user action on entries goes through here, so repeating entries behave the same
 * from every screen. [item] is always the entry as displayed (for a repeating entry,
 * one occurrence: its [Entry.date] is the occurrence date).
 */
class EntryActions(
    private val repository: EntryRepository,
    private val now: () -> Instant = Instant::now,
) {

    suspend fun create(entry: Entry, recurrence: Recurrence?): Long =
        repository.save(entry.copy(id = 0, recurrenceId = null), recurrence)

    suspend fun setDone(item: Entry, done: Boolean) =
        setStatus(item, if (done) EntryStatus.DONE else EntryStatus.OPEN)

    /** "No longer needed". Kept in history, can be restored. */
    suspend fun cancel(item: Entry) = setStatus(item, EntryStatus.CANCELLED)

    suspend fun restore(item: Entry) = setStatus(item, EntryStatus.OPEN)

    /**
     * Saves [edited] over [original]. [scope] only matters when [original] is part of a series.
     * [recurrence] is the rule to apply (null = does not repeat).
     */
    suspend fun update(original: Entry, edited: Entry, recurrence: Recurrence?, scope: EditScope) {
        val seriesId = original.recurrenceId
        if (seriesId == null) {
            repository.save(edited.copy(id = original.id, recurrenceId = null), recurrence)
            return
        }
        val template = requireNotNull(repository.get(original.id)) { "Entry ${original.id} not found" }
        val oldRule = requireNotNull(repository.getRecurrence(seriesId)) { "Rule for entry ${original.id} not found" }
        val fresh = edited.copy(status = EntryStatus.OPEN, completedAt = null, cancelledAt = null)

        when (effectiveScope(scope, original, template)) {
            EditScope.ALL -> {
                val shift = ChronoUnit.DAYS.between(original.date, edited.date)
                repository.save(
                    fresh.copy(id = template.id, recurrenceId = template.recurrenceId, date = template.date.plusDays(shift)),
                    recurrence,
                )
            }

            EditScope.THIS -> {
                repository.saveOverride(OccurrenceOverride(original.id, original.date, skipped = true))
                // Keep the status the user saw, so editing a done occurrence does not reopen it.
                repository.save(edited.copy(id = 0, recurrenceId = null), null)
            }

            EditScope.THIS_AND_FOLLOWING -> {
                endBefore(template, oldRule, original.date)
                repository.save(fresh.copy(id = 0, recurrenceId = null), recurrence)
            }
        }
    }

    /** Moves an entry to another day. For a series, [scope] decides how much moves. */
    suspend fun move(item: Entry, newDate: LocalDate, scope: EditScope) {
        if (newDate == item.date) return
        val rule = item.recurrenceId?.let { repository.getRecurrence(it) }
        update(item, item.copy(date = newDate), rule, scope)
    }

    suspend fun delete(item: Entry, scope: EditScope) {
        val seriesId = item.recurrenceId
        if (seriesId == null) {
            repository.delete(item.id)
            return
        }
        val template = requireNotNull(repository.get(item.id)) { "Entry ${item.id} not found" }
        when (effectiveScope(scope, item, template)) {
            EditScope.ALL -> repository.delete(item.id)
            EditScope.THIS -> repository.saveOverride(OccurrenceOverride(item.id, item.date, skipped = true))
            EditScope.THIS_AND_FOLLOWING -> {
                val rule = requireNotNull(repository.getRecurrence(seriesId)) { "Rule for entry ${item.id} not found" }
                endBefore(template, rule, item.date)
            }
        }
    }

    private suspend fun setStatus(item: Entry, status: EntryStatus) {
        val at = now()
        if (item.recurrenceId != null) {
            if (status == EntryStatus.OPEN) {
                repository.clearOverride(item.id, item.date)
            } else {
                repository.saveOverride(
                    OccurrenceOverride(
                        entryId = item.id,
                        date = item.date,
                        status = status,
                        completedAt = at.takeIf { status == EntryStatus.DONE },
                        cancelledAt = at.takeIf { status == EntryStatus.CANCELLED },
                    ),
                )
            }
        } else {
            val updated = when (status) {
                EntryStatus.DONE -> item.complete(at)
                EntryStatus.CANCELLED -> item.cancel(at)
                EntryStatus.OPEN -> item.reopen()
            }
            repository.save(updated, null)
        }
    }

    /** "This and following" on the first occurrence is the same as "all". */
    private fun effectiveScope(scope: EditScope, item: Entry, template: Entry): EditScope =
        if (scope == EditScope.THIS_AND_FOLLOWING && !item.date.isAfter(template.date)) EditScope.ALL else scope

    private suspend fun endBefore(template: Entry, rule: Recurrence, firstRemovedDay: LocalDate) {
        repository.save(template, rule.copy(endDate = firstRemovedDay.minusDays(1), count = null))
    }
}
