package com.example

import android.app.Application
import androidx.room.withTransaction
import com.example.data.local.AppDatabase
import com.example.data.repository.FocusRepository
import com.example.data.repository.SettingsRepository
import com.example.service.SoundAlertManager
import com.example.service.TimerEngine

class AppContainer(application: Application) {
    private val database: AppDatabase by lazy { AppDatabase.getInstance(application) }
    val focusRepository: FocusRepository by lazy {
        FocusRepository(
            presetDao = database.presetDao(),
            sessionHistoryDao = database.sessionHistoryDao(),
            tagHistoryDao = database.tagHistoryDao(),
            titleColorDao = database.titleColorDao(),
            activityScheduleDao = database.activityScheduleDao(),
            dailyGoalItemDao = database.dailyGoalItemDao(),
            scheduledSessionDao = database.scheduledSessionDao(),
            runInTransaction = { block -> database.withTransaction { block() } },
        )
    }
    val settingsRepository: SettingsRepository by lazy { SettingsRepository(application) }
    val soundAlertManager: SoundAlertManager by lazy { SoundAlertManager(application) }
    val timerEngine: TimerEngine by lazy {
        TimerEngine(
            focusRepository = focusRepository,
            settingsRepository = settingsRepository,
            soundAlertManager = soundAlertManager,
        )
    }
}

class FocusFloatApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
