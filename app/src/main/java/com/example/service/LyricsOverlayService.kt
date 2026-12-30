package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.provider.Settings
import android.view.View
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import com.example.LyricWallApp
import com.example.MainActivity
import com.example.R
import com.example.data.runtime.LiveLyricsRuntime
import com.example.engine.LyricSceneRenderer
import com.example.model.LyricLine
import com.example.model.TrackLyrics
import com.example.model.WallpaperSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Displays synced lyrics transparently OVER any active system live wallpaper (e.g. REAndroid Live Wallpaper).
 * Uses FLAG_NOT_TOUCHABLE | FLAG_NOT_FOCUSABLE so 100% of touches pass straight through to the live wallpaper underneath.
 */
class LyricsOverlayService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var windowManager: WindowManager? = null
    private var overlayView: LyricsOverlayView? = null
    private var currentSettings = WallpaperSettings()
    private var currentTrack: TrackLyrics? = null
    private var cachedLines: List<LyricLine> = emptyList()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()

        if (!Settings.canDrawOverlays(this)) {
            LiveLyricsRuntime.setOverlayRunning(false)
            LiveLyricsRuntime.setStatusMessage(getString(R.string.overlay_permission_missing))
            stopSelf()
            return
        }

        startForeground(NOTIFICATION_ID, buildNotification())
        attachOverlayWindow()
        LiveLyricsRuntime.setOverlayRunning(true)

        val app = applicationContext as LyricWallApp
        scope.launch {
            app.container.settingsRepository.settings.collectLatest { settings ->
                currentSettings = settings
                overlayView?.invalidate()
            }
        }
        scope.launch {
            LiveLyricsRuntime.activeTrack.collectLatest { track ->
                currentTrack = track
                cachedLines = track?.parsedLines ?: emptyList()
                overlayView?.invalidate()
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    private fun attachOverlayWindow() {
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val view = LyricsOverlayView(this)
        overlayView = view

        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )

        try {
            windowManager?.addView(view, params)
        } catch (_: Exception) {
            LiveLyricsRuntime.setOverlayRunning(false)
            stopSelf()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        LiveLyricsRuntime.setOverlayRunning(false)
        overlayView?.let { v ->
            v.releaseRenderer()
            runCatching { windowManager?.removeView(v) }
        }
        overlayView = null
        scope.cancel()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.overlay_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.overlay_channel_desc)
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this, 1,
            Intent(this, LyricsOverlayService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(getString(R.string.overlay_notification_title))
            .setContentText(getString(R.string.overlay_notification_text))
            .setContentIntent(openIntent)
            .addAction(0, getString(R.string.overlay_action_stop), stopIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private inner class LyricsOverlayView(context: Context) : View(context) {
        private val renderer = LyricSceneRenderer(context, transparentBackground = true)
        private var lastFrameMs = 0L

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val now = SystemClock.elapsedRealtime()
            val dt = if (lastFrameMs == 0L) 0.016f else (now - lastFrameMs) / 1000f
            lastFrameMs = now

            val snapshot = LiveLyricsRuntime.playback.value
            val shouldHide = currentSettings.overlayAutoHideWhenPaused &&
                snapshot.hasTrack && !snapshot.isPlaying

            if (!shouldHide) {
                val posMs = LiveLyricsRuntime.currentPositionMs(snapshot)
                renderer.drawFrame(
                    canvas = canvas,
                    width = width,
                    height = height,
                    deltaSec = dt,
                    settings = currentSettings,
                    lines = cachedLines,
                    positionMs = posMs,
                    trackTitle = currentTrack?.title ?: snapshot.title,
                    trackArtist = currentTrack?.artist ?: snapshot.artist,
                    isPlaying = snapshot.isPlaying
                )
            }

            postInvalidateDelayed(if (currentSettings.lowPower30Fps) 40L else 24L)
        }

        fun releaseRenderer() {
            renderer.release()
        }
    }

    companion object {
        const val ACTION_STOP = "com.example.action.STOP_OVERLAY"
        private const val CHANNEL_ID = "lyricwall_overlay_channel"
        private const val NOTIFICATION_ID = 4107

        fun start(context: Context) {
            val intent = Intent(context, LyricsOverlayService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, LyricsOverlayService::class.java))
        }
    }
}
