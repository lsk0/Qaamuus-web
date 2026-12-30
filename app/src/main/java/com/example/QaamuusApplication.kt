package com.example

import android.app.Application
import androidx.work.Configuration
import com.example.data.QaamuusRepository
import com.example.data.local.QaamuusDatabase
import com.example.data.preferences.UserPreferencesRepository
import com.example.notifications.WordOfDayNotifier
import com.example.notifications.WordOfDayScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class QaamuusApplication : Application(), Configuration.Provider {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().build()

    lateinit var database: QaamuusDatabase
        private set

    lateinit var preferencesRepository: UserPreferencesRepository
        private set

    lateinit var repository: QaamuusRepository
        private set

    override fun onCreate() {
        super.onCreate()
        database = QaamuusDatabase.getInstance(this)
        preferencesRepository = UserPreferencesRepository(this)
        repository = QaamuusRepository(
            context = this,
            database = database,
            dao = database.qaamuusDao(),
            prefs = preferencesRepository
        )

        WordOfDayNotifier.ensureChannel(this)
        WordOfDayScheduler.scheduleDaily(this)

        appScope.launch {
            repository.ensureSeeded()
        }
    }
}
