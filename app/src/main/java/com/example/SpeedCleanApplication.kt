package com.example

import android.app.Application
import com.example.ads.AdManager
import com.example.data.local.AppDatabase
import com.example.data.local.PreferencesRepository
import com.example.data.scanner.DeviceMetricsProvider
import com.example.data.scanner.JunkAndVideoAnalyzer
import com.example.data.scanner.SafStorageHelper
import com.example.data.scanner.SecurityAnalyzer

class AppContainer(application: Application) {
    val database: AppDatabase by lazy { AppDatabase.getInstance(application) }
    val preferencesRepository: PreferencesRepository by lazy { PreferencesRepository(application) }
    val deviceMetricsProvider: DeviceMetricsProvider by lazy { DeviceMetricsProvider(application) }
    val safStorageHelper: SafStorageHelper by lazy { SafStorageHelper(application) }
    val junkAndVideoAnalyzer: JunkAndVideoAnalyzer by lazy { JunkAndVideoAnalyzer(safStorageHelper) }
    val securityAnalyzer: SecurityAnalyzer by lazy { SecurityAnalyzer(application, safStorageHelper) }
    val adManager: AdManager by lazy { AdManager(application) }
}

class SpeedCleanApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
