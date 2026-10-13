package com.example

import android.app.Application
import com.example.data.db.AppDatabase
import com.example.diag.LogCollector

class NetMagnetApp : Application() {

    val database: AppDatabase by lazy {
        AppDatabase.getInstance(this)
    }

    override fun onCreate() {
        super.onCreate()
        // File logging is compiled in ONLY for the "dev" build variant.
        if (BuildConfig.FILE_LOGGING) {
            LogCollector.install(this)
        }
    }
}
