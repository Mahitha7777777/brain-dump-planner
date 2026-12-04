package com.scheduler.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.scheduler.app.data.DefaultCategories

@Database(
    entities = [
        EntryEntity::class,
        RecurrenceEntity::class,
        OverrideEntity::class,
        CategoryEntity::class,
        PlanningNightEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class SchedulerDatabase : RoomDatabase() {
    abstract fun dao(): SchedulerDao

    companion object {
        fun create(context: Context): SchedulerDatabase =
            Room.databaseBuilder(context, SchedulerDatabase::class.java, "scheduler.db")
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        // Seed the four starter categories on first run only.
                        DefaultCategories.all.forEach {
                            db.execSQL(
                                "INSERT INTO categories (name, colorArgb) VALUES (?, ?)",
                                arrayOf<Any?>(it.name, it.colorArgb),
                            )
                        }
                    }
                })
                .build()
    }
}
