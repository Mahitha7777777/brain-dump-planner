package com.scheduler.app.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** Dates are stored as epoch days, times as minute-of-day, instants as epoch milliseconds. */

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val colorArgb: Long,
)

@Entity(tableName = "recurrences")
data class RecurrenceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val frequency: String,
    val repeatInterval: Int,
    /** Bit 0 = Monday ... bit 6 = Sunday. */
    val weekdayMask: Int,
    val endEpochDay: Long?,
    val occurrenceCount: Int?,
)

@Entity(
    tableName = "entries",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("dateEpochDay"), Index("categoryId"), Index("recurrenceId")],
)
data class EntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String,
    val title: String,
    val notes: String,
    val dateEpochDay: Long,
    val minuteOfDay: Int?,
    val priority: String,
    val categoryId: Long?,
    val status: String,
    val alertOffsetMinutes: Int?,
    val recurrenceId: Long?,
    val completedAtMs: Long?,
    val cancelledAtMs: Long?,
)

@Entity(
    tableName = "overrides",
    primaryKeys = ["entryId", "dateEpochDay"],
    foreignKeys = [
        ForeignKey(
            entity = EntryEntity::class,
            parentColumns = ["id"],
            childColumns = ["entryId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("entryId")],
)
data class OverrideEntity(
    val entryId: Long,
    val dateEpochDay: Long,
    val status: String,
    val skipped: Boolean,
    val completedAtMs: Long?,
    val cancelledAtMs: Long?,
)

@Entity(tableName = "planning_nights")
data class PlanningNightEntity(
    @PrimaryKey val dateEpochDay: Long,
)
