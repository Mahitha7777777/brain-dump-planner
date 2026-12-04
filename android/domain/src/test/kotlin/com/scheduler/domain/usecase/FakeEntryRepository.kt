package com.scheduler.domain.usecase

import com.scheduler.domain.model.Entry
import com.scheduler.domain.model.OccurrenceOverride
import com.scheduler.domain.model.Recurrence
import com.scheduler.domain.repository.EntryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import java.time.LocalDate

/** In-memory repository that mirrors the contract documented on [EntryRepository]. */
class FakeEntryRepository : EntryRepository {
    val entries = linkedMapOf<Long, Entry>()
    val rules = linkedMapOf<Long, Recurrence>()
    val overrides = mutableMapOf<Pair<Long, LocalDate>, OccurrenceOverride>()
    private var nextId = 1L
    private var nextRuleId = 1L

    override fun observeBetween(from: LocalDate, to: LocalDate): Flow<List<Entry>> = flowOf(expanded(from, to))

    fun expanded(from: LocalDate, to: LocalDate): List<Entry> =
        entries.values.flatMap { e ->
            val rule = e.recurrenceId?.let { rules[it] }
            if (rule == null) {
                listOf(e).filter { it.date in from..to }
            } else {
                val ov = overrides.filterKeys { it.first == e.id }.mapKeys { it.key.second }
                SeriesExpander.expand(e, rule, ov, from, to)
            }
        }.sortedWith(compareBy({ it.date }, { it.id }))

    override fun search(query: String): Flow<List<Entry>> =
        flowOf(entries.values.filter { it.title.contains(query, true) || it.notes.contains(query, true) })

    override suspend fun get(id: Long) = entries[id]

    override suspend fun getRecurrence(recurrenceId: Long) = rules[recurrenceId]

    override suspend fun save(entry: Entry, recurrence: Recurrence?): Long {
        val id = if (entry.id == 0L) nextId++ else entry.id
        val old = entries[id]
        var ruleId = entry.recurrenceId ?: old?.recurrenceId
        if (recurrence == null) {
            ruleId?.let { rules.remove(it) }
            overrides.keys.removeAll { it.first == id }
            ruleId = null
        } else {
            if (ruleId == null) ruleId = nextRuleId++
            rules[ruleId] = recurrence.copy(id = ruleId)
        }
        entries[id] = entry.copy(id = id, recurrenceId = ruleId)
        return id
    }

    override suspend fun delete(id: Long) {
        entries.remove(id)?.recurrenceId?.let { rules.remove(it) }
        overrides.keys.removeAll { it.first == id }
    }

    override suspend fun saveOverride(override: OccurrenceOverride) {
        overrides[override.entryId to override.date] = override
    }

    override suspend fun clearOverride(entryId: Long, date: LocalDate) {
        overrides.remove(entryId to date)
    }
}
