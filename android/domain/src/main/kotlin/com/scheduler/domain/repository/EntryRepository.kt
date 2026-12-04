package com.scheduler.domain.repository

import com.scheduler.domain.model.Entry
import com.scheduler.domain.model.OccurrenceOverride
import com.scheduler.domain.model.Recurrence
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/** Storage contract for entries. The Android app implements it with Room. */
interface EntryRepository {
    /**
     * Entries on days in [from, to] (inclusive), with repeating entries already expanded
     * into one [Entry] per occurrence and per-occurrence state applied. Skipped occurrences are omitted.
     * Emits again whenever the underlying data changes.
     */
    fun observeBetween(from: LocalDate, to: LocalDate): Flow<List<Entry>>

    /** Entries whose title or notes contain [query] (case-insensitive). A repeating entry appears once. */
    fun search(query: String): Flow<List<Entry>>

    /** The stored entry (for a repeating entry, the series template that holds the start date). */
    suspend fun get(id: Long): Entry?

    suspend fun getRecurrence(recurrenceId: Long): Recurrence?

    /**
     * Inserts when [Entry.id] is 0, otherwise updates. [recurrence] non-null makes the entry a repeating
     * series (created or updated). [recurrence] null on an entry that had one turns it back into a single
     * entry and discards the rule and its per-occurrence state. Returns the entry id.
     */
    suspend fun save(entry: Entry, recurrence: Recurrence?): Long

    /** Deletes the entry; for a series also its rule and per-occurrence state. */
    suspend fun delete(id: Long)

    suspend fun saveOverride(override: OccurrenceOverride)

    suspend fun clearOverride(entryId: Long, date: LocalDate)
}
