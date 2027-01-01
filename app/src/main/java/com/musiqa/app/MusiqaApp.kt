package com.musiqa.app

import android.app.Application
import com.musiqa.app.data.Store

class MusiqaApp : Application() {
    override fun onCreate() {
        super.onCreate()
        app = this
        Store.init(this)
    }

    companion object {
        lateinit var app: MusiqaApp
            private set
    }
}
