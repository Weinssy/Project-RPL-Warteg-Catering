package com.wartegpaksanam.app

import android.app.Application
import com.wartegpaksanam.app.di.AppContainer

class WartegApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
