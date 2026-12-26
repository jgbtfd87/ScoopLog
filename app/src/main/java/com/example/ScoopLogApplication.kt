package com.example

import android.app.Application
import com.example.data.LitterRepository
import com.example.data.local.AppDatabase
import com.example.data.local.PreferencesRepository
import com.example.drawer.OverlayHost
import com.example.notifications.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ScoopLogApplication : Application() {

    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database: AppDatabase by lazy { AppDatabase.getInstance(this) }
    val preferencesRepository: PreferencesRepository by lazy { PreferencesRepository(this) }
    val repository: LitterRepository by lazy { LitterRepository(this, database, preferencesRepository) }

    override fun onCreate() {
        super.onCreate()
        ReminderScheduler.createChannels(this)
        OverlayHost.start(this)
        applicationScope.launch {
            repository.ensureDefaultBoxes()
            repository.rescheduleAllReminders()
        }
    }
}
