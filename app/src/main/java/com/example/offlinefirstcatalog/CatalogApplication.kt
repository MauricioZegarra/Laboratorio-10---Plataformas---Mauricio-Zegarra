package com.example.offlinefirstcatalog

import android.app.Application
import com.example.offlinefirstcatalog.sync.SyncScheduler

class CatalogApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        SyncScheduler.schedulePeriodicSync(this)
    }
}