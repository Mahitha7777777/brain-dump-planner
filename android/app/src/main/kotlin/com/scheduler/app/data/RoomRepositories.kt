package com.scheduler.app.data

import com.scheduler.app.data.db.CategoryEntity
import com.scheduler.app.data.db.PlanningNightEntity
import com.scheduler.app.data.db.SchedulerDao
import com.scheduler.app.data.db.toDomain
import com.scheduler.app.data.db.toEntity
import com.scheduler.domain.model.Category
import com.scheduler.domain.model.Entry
import com.scheduler.domain.model.OccurrenceOverride
import com.scheduler.domain.model.Recurrence
import com.scheduler.domain.repository.CategoryRepository
import com.scheduler.domain.repository.EntryRepository
import com.scheduler.domain.repository.PlanningRepository
import com.scheduler.domain.usecase.SeriesExpander
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.LocalTime

class RoomEntryRepository(private val dao: SchedulerDao) : EntryRepository {

    override fun observeBetween(from: LocalDate, to: LocalDate): Flow<List<Entry>> =
        combine(
            dao.observeSingles(from.toEpochDay(), to.toEpochDay()),
            dao.observeSeries(to.toEpochDay()),
            dao.observeRules(),
            dao.observeOverrides(),
        ) { singles, series, rules, overrides ->
            val ruleById = rules.associate { it.id to it.toDomain() }
            val overridesByEntry = overrides.groupBy { it.entryId }
            val expanded = series.flatMap { template ->
                val rule = template.recurrenceId?.let(ruleById::get) ?: return@flatMap emptyList()
                val byDate = overridesByEntry[template.id].orEmpty().map { it.toDomain() }.associateBy { it.date }
                SeriesExpander.expand(template.toDomain(), rule, byDate, from, to)
            }
            (singles.map { it.toDomain() } + expanded)
                .sortedWith(compareBy({ it.date }, { it.time ?: LocalTime.MAX }, { it.id }))
        }

    override fun search(query: String): Flow<List<Entry>> {
        val escaped = query.trim().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
        return dao.search("%$escaped%").map { rows -> rows.map { it.toDomain() } }
    }

    override suspend fun get(id: Long): Entry? = dao.getEntry(id)?.toDomain()

    override suspend fun getRecurrence(recurrenceId: Long): Recurrence? = dao.getRule(recurrenceId)?.toDomain()

    override suspend fun save(entry: Entry, recurrence: Recurrence?): Long =
        dao.saveEntry(entry.toEntity(), recurrence?.toEntity())

    override suspend fun delete(id: Long) = dao.removeEntry(id)

    override suspend fun saveOverride(override: OccurrenceOverride) = dao.upsertOverride(override.toEntity())

    override suspend fun clearOverride(entryId: Long, date: LocalDate) =
        dao.clearOverride(entryId, date.toEpochDay())
}

class RoomCategoryRepository(private val dao: SchedulerDao) : CategoryRepository {
    override fun observeAll(): Flow<List<Category>> = dao.observeCategories().map { rows -> rows.map { it.toDomain() } }

    override suspend fun save(category: Category): Long =
        if (category.id == 0L) {
            dao.insertCategory(category.toEntity())
        } else {
            dao.updateCategory(CategoryEntity(category.id, category.name, category.colorArgb))
            category.id
        }

    override suspend fun delete(id: Long) = dao.deleteCategory(id)
}

class RoomPlanningRepository(private val dao: SchedulerDao) : PlanningRepository {
    override fun observeNights(): Flow<Set<LocalDate>> =
        dao.observeNights().map { days -> days.map(LocalDate::ofEpochDay).toSet() }

    override suspend fun markPlanned(night: LocalDate) = dao.insertNight(PlanningNightEntity(night.toEpochDay()))
}
