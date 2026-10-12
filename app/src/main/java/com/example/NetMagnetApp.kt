package com.example

import android.app.Application
import com.example.data.db.AppDatabase

class NetMagnetApp : Application() {

    val database: AppDatabase by lazy {
        AppDatabase.getInstance(this)
    }

    override fun onCreate() {
        super.onCreate()
    }
}
