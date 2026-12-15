package com.example.finalproject

import android.app.Application
import com.example.finalproject.core.di.AppContainer

class WarehouseApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
