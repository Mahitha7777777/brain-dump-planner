package com.scheduler.app

import android.content.Context
import com.scheduler.app.data.BackupManager
import com.scheduler.app.data.DataStoreSettingsRepository
import com.scheduler.app.data.RoomCategoryRepository
import com.scheduler.app.data.RoomEntryRepository
import com.scheduler.app.data.RoomPlanningRepository
import com.scheduler.app.data.db.SchedulerDatabase
import com.scheduler.app.notify.AlarmCoordinator
import com.scheduler.app.notify.AlarmScheduler
import com.scheduler.app.notify.NotificationHelper
import com.scheduler.domain.repository.CategoryRepository
import com.scheduler.domain.repository.EntryRepository
import com.scheduler.domain.repository.PlanningRepository
import com.scheduler.domain.repository.SettingsRepository
import com.scheduler.domain.usecase.EntryActions

/** Hand-wired dependencies. Small enough that a DI framework would add more than it removes. */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    private val database by lazy { SchedulerDatabase.create(appContext) }

    val entries: EntryRepository by lazy { RoomEntryRepository(database.dao()) }
    val categories: CategoryRepository by lazy { RoomCategoryRepository(database.dao()) }
    val planning: PlanningRepository by lazy { RoomPlanningRepository(database.dao()) }
    val settings: SettingsRepository by lazy { DataStoreSettingsRepository(appContext) }

    val actions by lazy { EntryActions(entries) }
    val backup by lazy { BackupManager(database.dao(), settings) }

    val notifications by lazy { NotificationHelper(appContext) }
    val alarms by lazy { AlarmScheduler(appContext) }
    val coordinator by lazy { AlarmCoordinator(entries, settings, alarms) }
}
