package com.scheduler.domain.repository

import com.scheduler.domain.model.Category
import com.scheduler.domain.model.Settings
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

interface CategoryRepository {
    fun observeAll(): Flow<List<Category>>

    /** Inserts when [Category.id] is 0, otherwise updates. */
    suspend fun save(category: Category): Long

    /** Entries in the deleted category become uncategorised. */
    suspend fun delete(id: Long)
}

/** Nights on which the user completed the "plan tomorrow" flow. Drives the streak. */
interface PlanningRepository {
    fun observeNights(): Flow<Set<LocalDate>>

    suspend fun markPlanned(night: LocalDate)
}

interface SettingsRepository {
    val settings: Flow<Settings>

    suspend fun update(transform: (Settings) -> Settings)
}
