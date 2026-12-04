package com.scheduler.app

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class SchedulerApp : Application() {

    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.notifications.createChannels()
        // Whenever entries or settings change, alarms are recomputed. The same path runs
        // after a reboot, update or time-zone change because those events start this process.
        appScope.launch { container.coordinator.keepSynced() }
    }
}
