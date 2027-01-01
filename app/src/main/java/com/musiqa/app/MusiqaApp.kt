package com.musiqa.app

import android.app.Application
import com.musiqa.app.data.ArtTheme
import com.musiqa.app.data.SpotifyAuth
import com.musiqa.app.data.Store
import com.musiqa.app.data.Updater
import com.musiqa.app.widget.Widgets

class MusiqaApp : Application() {
    override fun onCreate() {
        super.onCreate()
        app = this
        Store.init(this)
        Updater.init(this)
        SpotifyAuth.init(this)
        Widgets.bind(this)
        ArtTheme.bind(this)
    }

    companion object {
        lateinit var app: MusiqaApp
            private set
    }
}
