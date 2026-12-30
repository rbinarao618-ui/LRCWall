package com.example.ui.components

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.runtime.LiveLyricsRuntime
import com.example.engine.LyricSceneRenderer
import com.example.model.LyricLine
import com.example.model.TrackLyrics
import com.example.model.WallpaperSettings

/**
 * Interactive touch-reactive preview rendering the EXACT same LyricSceneRenderer used by
 * LyricLiveWallpaperService, so users can test water ripples, Holo beams, aurora bends, and
 * synced lyric typography right inside Studio & Style.
 */
@Composable
fun LiveStagePreview(
    settings: WallpaperSettings,
    track: TrackLyrics?,
    positionMs: Long,
    isPlaying: Boolean,
    modifier: Modifier = Modifier
) {
    val lines = remember(track?.id, track?.syncedLyricsRaw, track?.plainLyricsRaw) {
        track?.parsedLines ?: emptyList()
    }
    AndroidView(
        modifier = modifier,
        factory = { context ->
            InteractiveStageView(context)
        },
        update = { view ->
            view.updateState(
                settings = settings,
                lines = lines,
                positionMs = positionMs,
                trackTitle = track?.title.orEmpty(),
                trackArtist = track?.artist.orEmpty(),
                isPlaying = isPlaying
            )
        }
    )
}

private class InteractiveStageView(context: Context) : View(context) {
    private val renderer = LyricSceneRenderer(context, transparentBackground = false)
    private var lastFrameMs = 0L
    private var settings = WallpaperSettings()
    private var lines: List<LyricLine> = emptyList()
    private var fallbackPositionMs = 0L
    private var trackTitle = ""
    private var trackArtist = ""
    private var isPlaying = false

    fun updateState(
        settings: WallpaperSettings,
        lines: List<LyricLine>,
        positionMs: Long,
        trackTitle: String,
        trackArtist: String,
        isPlaying: Boolean
    ) {
        this.settings = settings
        this.lines = lines
        this.fallbackPositionMs = positionMs
        this.trackTitle = trackTitle
        this.trackArtist = trackArtist
        this.isPlaying = isPlaying
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        val factor = settings.touchIntensity.factor
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                renderer.onTouch(event.x, event.y, isDrag = false, intensity = factor)
                invalidate()
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                renderer.onTouch(event.x, event.y, isDrag = true, intensity = factor)
                invalidate()
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                renderer.onTouchRelease()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val now = SystemClock.elapsedRealtime()
        val dt = if (lastFrameMs == 0L) 0.016f else (now - lastFrameMs) / 1000f
        lastFrameMs = now

        val snap = LiveLyricsRuntime.playback.value
        val livePos = if (snap.hasTrack) LiveLyricsRuntime.currentPositionMs(snap) else fallbackPositionMs

        renderer.drawFrame(
            canvas = canvas,
            width = width,
            height = height,
            deltaSec = dt,
            settings = settings,
            lines = lines,
            positionMs = livePos,
            trackTitle = trackTitle.ifBlank { snap.title },
            trackArtist = trackArtist.ifBlank { snap.artist },
            isPlaying = isPlaying || snap.isPlaying
        )

        postInvalidateOnAnimation()
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        renderer.release()
    }
}
