package com.example.offlinefirstcatalog.di

import android.content.Context
import com.example.offlinefirstcatalog.data.ProductRepository
import com.example.offlinefirstcatalog.data.local.AppDatabase
import com.example.offlinefirstcatalog.data.remote.FakeProductApi
import com.example.offlinefirstcatalog.util.NetworkMonitor

object AppContainer {
    @Volatile private var repository: ProductRepository? = null

    fun getRepository(context: Context): ProductRepository =
        repository ?: synchronized(this) {
            repository ?: ProductRepository(
                dao = AppDatabase.getInstance(context).productDao(),
                api = FakeProductApi(),
                networkMonitor = NetworkMonitor(context)
            ).also { repository = it }
        }
}