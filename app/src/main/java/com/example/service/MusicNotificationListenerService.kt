package com.example.service

import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.example.LyricWallApp
import com.example.data.repository.LyricsResult
import com.example.data.runtime.LiveLyricsRuntime
import com.example.model.LyricsProvider
import com.example.model.PlaybackSnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Connects directly to Android's MediaSessionManager (Spotify, YouTube Music, Apple Music, Tidal,
 * Poweramp, VLC, etc.) to synchronize playback position and update live wallpaper lyrics line-by-line
 * (and word-by-word for LRC.RED TTML tracks) in real time.
 */
class MusicNotificationListenerService : NotificationListenerService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var mediaSessionManager: MediaSessionManager? = null
    private var activeController: MediaController? = null
    private var lastFetchedKey: String = ""
    private var lastProvider: LyricsProvider = LyricsProvider.AUTO
    private var currentProvider: LyricsProvider = LyricsProvider.AUTO
    private var currentOffsetMs: Long = 0L
    private var syncPollerJob: Job? = null

    private val sessionListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        bindBestController(controllers)
    }

    private val controllerCallback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) {
            pushFromController(activeController)
        }

        override fun onPlaybackStateChanged(state: PlaybackState?) {
            pushFromController(activeController)
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        LiveLyricsRuntime.setListenerConnected(true)

        val app = applicationContext as LyricWallApp
        scope.launch {
            app.container.settingsRepository.settings.collectLatest { settings ->
                currentOffsetMs = settings.lyricOffsetMs
                if (settings.lyricsProvider != currentProvider) {
                    currentProvider = settings.lyricsProvider
                    // Re-fetch current song when user switches provider (e.g. to LRC.RED)
                    lastFetchedKey = ""
                    pushFromController(activeController)
                }
            }
        }

        try {
            mediaSessionManager = getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
            val cn = ComponentName(this, MusicNotificationListenerService::class.java)
            mediaSessionManager?.addOnActiveSessionsChangedListener(sessionListener, cn)
            bindBestController(mediaSessionManager?.getActiveSessions(cn))
        } catch (_: SecurityException) {
            LiveLyricsRuntime.setListenerConnected(false)
        }

        startRealtimeSyncPoller()
    }

    private fun startRealtimeSyncPoller() {
        syncPollerJob?.cancel()
        syncPollerJob = scope.launch {
            while (isActive) {
                activeController?.let { ctrl ->
                    runCatching { pushFromController(ctrl) }
                } ?: run {
                    val cn = ComponentName(this@MusicNotificationListenerService, MusicNotificationListenerService::class.java)
                    runCatching { bindBestController(mediaSessionManager?.getActiveSessions(cn)) }
                }
                LiveLyricsRuntime.recomputeLiveLine(currentOffsetMs)
                delay(400L)
            }
        }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        LiveLyricsRuntime.setListenerConnected(false)
        syncPollerJob?.cancel()
        detachController()
        runCatching { mediaSessionManager?.removeOnActiveSessionsChangedListener(sessionListener) }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val cn = ComponentName(this, MusicNotificationListenerService::class.java)
        runCatching {
            val controllers = mediaSessionManager?.getActiveSessions(cn)
            if (activeController == null || !controllers.isNullOrEmpty()) {
                bindBestController(controllers)
            }
        }
    }

    private fun bindBestController(controllers: List<MediaController>?) {
        if (controllers.isNullOrEmpty()) return
        val chosen = controllers.firstOrNull {
            it.playbackState?.state == PlaybackState.STATE_PLAYING
        } ?: controllers.first()

        if (activeController?.sessionToken != chosen.sessionToken) {
            detachController()
            activeController = chosen
            chosen.registerCallback(controllerCallback)
        }
        pushFromController(chosen)
    }

    private fun detachController() {
        runCatching { activeController?.unregisterCallback(controllerCallback) }
        activeController = null
    }

    private fun resolveAppLabel(packageName: String): String {
        return runCatching {
            val pm = packageManager
            val appInfo = pm.getApplicationInfo(packageName, 0)
            pm.getApplicationLabel(appInfo).toString()
        }.getOrDefault(packageName.substringAfterLast('.').replaceFirstChar { it.uppercase() })
    }

    private fun pushFromController(controller: MediaController?) {
        controller ?: return
        val meta = controller.metadata ?: return
        val title = meta.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: meta.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?: return
        val artist = meta.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: meta.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: ""
        val album = meta.getString(MediaMetadata.METADATA_KEY_ALBUM) ?: ""
        val durationMs = meta.getLong(MediaMetadata.METADATA_KEY_DURATION).coerceAtLeast(0L)
        val pb = controller.playbackState
        val isPlaying = pb?.state == PlaybackState.STATE_PLAYING
        val speed = pb?.playbackSpeed?.takeIf { it > 0.05f } ?: 1.0f
        val rawPos = (pb?.position ?: 0L).coerceAtLeast(0L)
        val anchorTime = pb?.lastPositionUpdateTime?.takeIf { it > 0L } ?: SystemClock.elapsedRealtime()

        LiveLyricsRuntime.updateMediaPlayback(
            snapshot = PlaybackSnapshot(
                title = title,
                artist = artist,
                album = album,
                packageName = controller.packageName,
                sourceAppLabel = resolveAppLabel(controller.packageName),
                durationMs = durationMs,
                positionMs = rawPos,
                playbackSpeed = speed,
                isPlaying = isPlaying,
                isLiveMediaSession = true
            ),
            anchorRealtimeMs = anchorTime
        )

        val key = "${title.lowercase()}|${artist.lowercase()}"
        if (key != lastFetchedKey || currentProvider != lastProvider) {
            lastFetchedKey = key
            lastProvider = currentProvider
            scope.launch {
                val app = applicationContext as LyricWallApp
                when (val result = app.container.lyricsRepository.fetchForNowPlaying(
                    title = title,
                    artist = artist,
                    album = album,
                    durationMs = durationMs,
                    provider = currentProvider
                )) {
                    is LyricsResult.Success -> {
                        LiveLyricsRuntime.setActiveTrack(result.data)
                    }
                    is LyricsResult.Error -> {
                        LiveLyricsRuntime.setActiveTrack(null)
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        syncPollerJob?.cancel()
        detachController()
        runCatching { mediaSessionManager?.removeOnActiveSessionsChangedListener(sessionListener) }
        scope.cancel()
    }
}
