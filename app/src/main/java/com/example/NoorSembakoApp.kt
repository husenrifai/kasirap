package com.example

import android.app.Application
import com.example.data.local.AppPreferences
import com.example.data.local.NoorDatabase
import com.example.data.remote.GoogleSheetsApiClient
import com.example.data.repository.PosRepository
import com.example.service.BluetoothPrinterService
import com.example.util.FeedbackHelper

class AppContainer(application: Application) {
    val database: NoorDatabase by lazy { NoorDatabase.getInstance(application) }
    val preferences: AppPreferences by lazy { AppPreferences(application) }
    val apiClient: GoogleSheetsApiClient by lazy { GoogleSheetsApiClient() }
    val repository: PosRepository by lazy {
        PosRepository(
            dao = database.posDao(),
            prefs = preferences,
            api = apiClient,
        )
    }
    val printerService: BluetoothPrinterService by lazy { BluetoothPrinterService(application) }
    val feedbackHelper: FeedbackHelper by lazy { FeedbackHelper(application) }
}

class NoorSembakoApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
