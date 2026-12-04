package com.scheduler.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
abstract class SchedulerDao {

    // ---- entries ----

    @Query(
        "SELECT * FROM entries WHERE recurrenceId IS NULL AND dateEpochDay BETWEEN :from AND :to " +
            "ORDER BY dateEpochDay, minuteOfDay, id",
    )
    abstract fun observeSingles(from: Long, to: Long): Flow<List<EntryEntity>>

    /** Series templates that start on or before [to]. Whether they occur in a range is decided by the domain. */
    @Query("SELECT * FROM entries WHERE recurrenceId IS NOT NULL AND dateEpochDay <= :to")
    abstract fun observeSeries(to: Long): Flow<List<EntryEntity>>

    @Query("SELECT * FROM recurrences")
    abstract fun observeRules(): Flow<List<RecurrenceEntity>>

    @Query("SELECT * FROM overrides")
    abstract fun observeOverrides(): Flow<List<OverrideEntity>>

    @Query(
        "SELECT * FROM entries WHERE title LIKE :pattern ESCAPE '\\' OR notes LIKE :pattern ESCAPE '\\' " +
            "ORDER BY dateEpochDay DESC, id DESC",
    )
    abstract fun search(pattern: String): Flow<List<EntryEntity>>

    @Query("SELECT * FROM entries WHERE id = :id")
    abstract suspend fun getEntry(id: Long): EntryEntity?

    @Query("SELECT * FROM recurrences WHERE id = :id")
    abstract suspend fun getRule(id: Long): RecurrenceEntity?

    @Insert
    protected abstract suspend fun insertEntry(entry: EntryEntity): Long

    @Update
    protected abstract suspend fun updateEntry(entry: EntryEntity)

    @Query("DELETE FROM entries WHERE id = :id")
    protected abstract suspend fun deleteEntryRow(id: Long)

    @Insert
    protected abstract suspend fun insertRule(rule: RecurrenceEntity): Long

    @Update
    protected abstract suspend fun updateRule(rule: RecurrenceEntity)

    @Query("DELETE FROM recurrences WHERE id = :id")
    protected abstract suspend fun deleteRuleRow(id: Long)

    @Query("DELETE FROM overrides WHERE entryId = :entryId")
    protected abstract suspend fun deleteOverridesFor(entryId: Long)

    @Transaction
    open suspend fun saveEntry(entry: EntryEntity, rule: RecurrenceEntity?): Long {
        val oldRuleId = if (entry.id != 0L) getEntry(entry.id)?.recurrenceId else null
        val newRuleId: Long? = when {
            rule == null -> null
            oldRuleId != null -> {
                updateRule(rule.copy(id = oldRuleId))
                oldRuleId
            }
            else -> insertRule(rule.copy(id = 0))
        }
        val toSave = entry.copy(recurrenceId = newRuleId)
        val id = if (entry.id == 0L) {
            insertEntry(toSave)
        } else {
            updateEntry(toSave)
            entry.id
        }
        if (rule == null && oldRuleId != null) {
            deleteOverridesFor(id)
            deleteRuleRow(oldRuleId)
        }
        return id
    }

    @Transaction
    open suspend fun removeEntry(id: Long) {
        val ruleId = getEntry(id)?.recurrenceId
        deleteEntryRow(id) // overrides go with it (ON DELETE CASCADE)
        if (ruleId != null) deleteRuleRow(ruleId)
    }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun upsertOverride(override: OverrideEntity)

    @Query("DELETE FROM overrides WHERE entryId = :entryId AND dateEpochDay = :dateEpochDay")
    abstract suspend fun clearOverride(entryId: Long, dateEpochDay: Long)

    // ---- categories ----

    @Query("SELECT * FROM categories ORDER BY name COLLATE NOCASE")
    abstract fun observeCategories(): Flow<List<CategoryEntity>>

    @Insert
    abstract suspend fun insertCategory(category: CategoryEntity): Long

    @Update
    abstract suspend fun updateCategory(category: CategoryEntity)

    @Query("DELETE FROM categories WHERE id = :id")
    abstract suspend fun deleteCategory(id: Long)

    @Query("SELECT COUNT(*) FROM categories")
    abstract suspend fun categoryCount(): Int

    // ---- planning nights ----

    @Query("SELECT dateEpochDay FROM planning_nights")
    abstract fun observeNights(): Flow<List<Long>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun insertNight(night: PlanningNightEntity)

    // ---- backup ----

    @Query("SELECT * FROM categories") abstract suspend fun allCategories(): List<CategoryEntity>
    @Query("SELECT * FROM recurrences") abstract suspend fun allRules(): List<RecurrenceEntity>
    @Query("SELECT * FROM entries") abstract suspend fun allEntries(): List<EntryEntity>
    @Query("SELECT * FROM overrides") abstract suspend fun allOverrides(): List<OverrideEntity>
    @Query("SELECT dateEpochDay FROM planning_nights") abstract suspend fun allNights(): List<Long>

    @Query("DELETE FROM overrides") protected abstract suspend fun clearOverrides()
    @Query("DELETE FROM entries") protected abstract suspend fun clearEntries()
    @Query("DELETE FROM recurrences") protected abstract suspend fun clearRules()
    @Query("DELETE FROM categories") protected abstract suspend fun clearCategories()
    @Query("DELETE FROM planning_nights") protected abstract suspend fun clearNights()

    @Insert protected abstract suspend fun insertCategories(items: List<CategoryEntity>)
    @Insert protected abstract suspend fun insertRules(items: List<RecurrenceEntity>)
    @Insert protected abstract suspend fun insertEntries(items: List<EntryEntity>)
    @Insert protected abstract suspend fun insertOverrides(items: List<OverrideEntity>)
    @Insert protected abstract suspend fun insertNights(items: List<PlanningNightEntity>)

    /** All-or-nothing: if any insert fails, the transaction rolls back and the old data stays. */
    @Transaction
    open suspend fun replaceAll(
        categories: List<CategoryEntity>,
        rules: List<RecurrenceEntity>,
        entries: List<EntryEntity>,
        overrides: List<OverrideEntity>,
        nights: List<PlanningNightEntity>,
    ) {
        clearOverrides()
        clearEntries()
        clearRules()
        clearCategories()
        clearNights()
        insertCategories(categories)
        insertRules(rules)
        insertEntries(entries)
        insertOverrides(overrides)
        insertNights(nights)
    }
}
