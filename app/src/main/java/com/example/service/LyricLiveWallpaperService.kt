package com.example.service

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.service.wallpaper.WallpaperService
import android.view.MotionEvent
import android.view.SurfaceHolder
import com.example.LyricWallApp
import com.example.data.runtime.LiveLyricsRuntime
import com.example.engine.LyricSceneRenderer
import com.example.model.TrackLyrics
import com.example.model.WallpaperSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class LyricLiveWallpaperService : WallpaperService() {

    override fun onCreateEngine(): Engine = LyricEngine()

    inner class LyricEngine : Engine() {
        private val handler = Handler(Looper.getMainLooper())
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        private val renderer by lazy { LyricSceneRenderer(applicationContext, transparentBackground = false) }

        private var visible = false
        private var lastFrameMs = 0L
        private var currentSettings = WallpaperSettings()
        private var currentTrack: TrackLyrics? = null
        private var cachedLines = emptyList<com.example.model.LyricLine>()

        private val drawRunnable = object : Runnable {
            override fun run() {
                drawFrame()
                if (visible) {
                    val delay = if (currentSettings.lowPower30Fps) 33L else 16L
                    handler.postDelayed(this, delay)
                }
            }
        }

        override fun onCreate(surfaceHolder: SurfaceHolder) {
            super.onCreate(surfaceHolder)
            setTouchEventsEnabled(true)

            val app = applicationContext as LyricWallApp
            scope.launch {
                app.container.settingsRepository.settings.collectLatest { s ->
                    currentSettings = s
                    if (currentTrack == null && !s.pinnedTrackId.isNullOrBlank()) {
                        val pinned = app.container.lyricsRepository.findById(s.pinnedTrackId)
                        if (pinned != null) {
                            currentTrack = pinned
                            cachedLines = pinned.parsedLines
                            LiveLyricsRuntime.setActiveTrack(pinned)
                        }
                    }
                }
            }

            scope.launch {
                LiveLyricsRuntime.activeTrack.collectLatest { track ->
                    currentTrack = track
                    cachedLines = track?.parsedLines ?: emptyList()
                }
            }
        }

        override fun onVisibilityChanged(visible: Boolean) {
            this.visible = visible
            if (visible) {
                lastFrameMs = SystemClock.elapsedRealtime()
                handler.removeCallbacks(drawRunnable)
                handler.post(drawRunnable)
            } else {
                handler.removeCallbacks(drawRunnable)
            }
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            super.onSurfaceDestroyed(holder)
            visible = false
            handler.removeCallbacks(drawRunnable)
        }

        override fun onTouchEvent(event: MotionEvent) {
            super.onTouchEvent(event)
            val intensity = currentSettings.touchIntensity.factor
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> renderer.onTouch(event.x, event.y, isDrag = false, intensity = intensity)
                MotionEvent.ACTION_MOVE -> renderer.onTouch(event.x, event.y, isDrag = true, intensity = intensity)
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> renderer.onTouchRelease()
            }
        }

        override fun onOffsetsChanged(
            xOffset: Float,
            yOffset: Float,
            xOffsetStep: Float,
            yOffsetStep: Float,
            xPixelOffset: Int,
            yPixelOffset: Int
        ) {
            super.onOffsetsChanged(xOffset, yOffset, xOffsetStep, yOffsetStep, xPixelOffset, yPixelOffset)
            renderer.setParallaxOffset(xOffset)
        }

        private fun drawFrame() {
            val holder = surfaceHolder
            val now = SystemClock.elapsedRealtime()
            val dt = if (lastFrameMs == 0L) 0.016f else (now - lastFrameMs) / 1000f
            lastFrameMs = now

            val canvas = try {
                holder.lockCanvas()
            } catch (_: Exception) {
                null
            } ?: return

            try {
                val snapshot = LiveLyricsRuntime.playback.value
                val posMs = LiveLyricsRuntime.currentPositionMs(snapshot)
                val track = currentTrack
                renderer.drawFrame(
                    canvas = canvas,
                    width = canvas.width,
                    height = canvas.height,
                    deltaSec = dt,
                    settings = currentSettings,
                    lines = cachedLines,
                    positionMs = posMs,
                    trackTitle = track?.title ?: snapshot.title,
                    trackArtist = track?.artist ?: snapshot.artist,
                    isPlaying = snapshot.isPlaying
                )
            } finally {
                try {
                    holder.unlockCanvasAndPost(canvas)
                } catch (_: Exception) {
                }
            }
        }

        override fun onDestroy() {
            super.onDestroy()
            handler.removeCallbacks(drawRunnable)
            scope.cancel()
            renderer.release()
        }
    }
}
