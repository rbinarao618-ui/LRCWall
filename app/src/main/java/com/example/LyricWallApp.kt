package com.example

import android.app.Application
import com.example.data.local.LyricWallDatabase
import com.example.data.preferences.SettingsRepository
import com.example.data.remote.LrcLibNetwork
import com.example.data.remote.LrcRedClient
import com.example.data.repository.ExternalWallpaperRepository
import com.example.data.repository.LyricsRepository

class AppContainer(app: Application) {
    val database: LyricWallDatabase by lazy { LyricWallDatabase.getInstance(app) }
    val settingsRepository: SettingsRepository by lazy { SettingsRepository(app) }
    val lrcRedClient: LrcRedClient by lazy { LrcRedClient() }
    val lyricsRepository: LyricsRepository by lazy {
        LyricsRepository(
            dao = database.cachedTrackDao(),
            api = LrcLibNetwork.api,
            lrcRed = lrcRedClient
        )
    }
    val externalWallpaperRepository: ExternalWallpaperRepository by lazy {
        ExternalWallpaperRepository(app)
    }
}

class LyricWallApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
