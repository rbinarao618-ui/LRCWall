package com.example.data.runtime

import android.os.SystemClock
import com.example.model.LiveLineState
import com.example.model.LrcParser
import com.example.model.PlaybackSnapshot
import com.example.model.TrackLyrics
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Process-wide live state coordinator shared between MainActivity, LyricLiveWallpaperService,
 * LyricsOverlayService, and MusicNotificationListenerService.
 */
object LiveLyricsRuntime {

    private val _playback = MutableStateFlow(PlaybackSnapshot())
    val playback: StateFlow<PlaybackSnapshot> = _playback.asStateFlow()

    private val _activeTrack = MutableStateFlow<TrackLyrics?>(null)
    val activeTrack: StateFlow<TrackLyrics?> = _activeTrack.asStateFlow()

    private val _liveLineState = MutableStateFlow(LiveLineState())
    val liveLineState: StateFlow<LiveLineState> = _liveLineState.asStateFlow()

    private val _isOverlayRunning = MutableStateFlow(false)
    val isOverlayRunning: StateFlow<Boolean> = _isOverlayRunning.asStateFlow()

    private val _isListenerConnected = MutableStateFlow(false)
    val isListenerConnected: StateFlow<Boolean> = _isListenerConnected.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    @Volatile
    private var cachedParsedTrackId: String? = null
    @Volatile
    private var cachedParsedLines = emptyList<com.example.model.LyricLine>()

    fun updateMediaPlayback(snapshot: PlaybackSnapshot, anchorRealtimeMs: Long = SystemClock.elapsedRealtime()) {
        _playback.value = snapshot.copy(
            updatedAtRealtimeMs = if (anchorRealtimeMs > 0L) anchorRealtimeMs else SystemClock.elapsedRealtime()
        )
        recomputeLiveLine()
    }

    fun setActiveTrack(track: TrackLyrics?) {
        _activeTrack.value = track
        cachedParsedTrackId = track?.id
        cachedParsedLines = track?.parsedLines ?: emptyList()
        recomputeLiveLine()
    }

    fun setOverlayRunning(running: Boolean) {
        _isOverlayRunning.value = running
    }

    fun setListenerConnected(connected: Boolean) {
        _isListenerConnected.value = connected
    }

    fun setStatusMessage(message: String?) {
        _statusMessage.value = message
    }

    fun startOrUpdateManualPreview(track: TrackLyrics, startPositionMs: Long = 0L, playing: Boolean = true) {
        setActiveTrack(track)
        val durationMs = if (track.durationSec > 1.0) (track.durationSec * 1000.0).toLong() else {
            (cachedParsedLines.lastOrNull()?.timestampMs ?: 120_000L) + 6_000L
        }
        _playback.value = PlaybackSnapshot(
            title = track.title,
            artist = track.artist,
            album = track.album,
            packageName = "preview",
            sourceAppLabel = "Preview",
            durationMs = durationMs,
            positionMs = startPositionMs.coerceIn(0L, durationMs),
            playbackSpeed = 1.0f,
            isPlaying = playing,
            updatedAtRealtimeMs = SystemClock.elapsedRealtime(),
            isLiveMediaSession = false
        )
        recomputeLiveLine()
    }

    fun togglePlayPause() {
        val current = _playback.value
        if (!current.hasTrack) return
        val interpolated = currentPositionMs(current)
        _playback.value = current.copy(
            positionMs = interpolated,
            isPlaying = !current.isPlaying,
            updatedAtRealtimeMs = SystemClock.elapsedRealtime()
        )
        recomputeLiveLine()
    }

    fun seekTo(positionMs: Long) {
        val current = _playback.value
        val maxDur = if (current.durationMs > 0L) current.durationMs else Long.MAX_VALUE
        _playback.value = current.copy(
            positionMs = positionMs.coerceIn(0L, maxDur),
            updatedAtRealtimeMs = SystemClock.elapsedRealtime()
        )
        recomputeLiveLine()
    }

    fun currentPositionMs(snapshot: PlaybackSnapshot = _playback.value): Long {
        if (!snapshot.isPlaying) return snapshot.positionMs
        val delta = (SystemClock.elapsedRealtime() - snapshot.updatedAtRealtimeMs).coerceAtLeast(0L)
        val speed = if (snapshot.playbackSpeed > 0.05f) snapshot.playbackSpeed else 1.0f
        val raw = snapshot.positionMs + (delta * speed).toLong()
        return if (snapshot.durationMs > 0L) {
            if (!snapshot.isLiveMediaSession && raw >= snapshot.durationMs) {
                raw % snapshot.durationMs
            } else {
                raw.coerceAtMost(snapshot.durationMs)
            }
        } else raw
    }

    fun recomputeLiveLine(offsetMs: Long = 0L) {
        val track = _activeTrack.value
        val lines = if (track?.id == cachedParsedTrackId) cachedParsedLines else {
            track?.parsedLines.orEmpty().also {
                cachedParsedTrackId = track?.id
                cachedParsedLines = it
            }
        }
        if (lines.isEmpty()) {
            _liveLineState.value = LiveLineState(provider = track?.source.orEmpty())
            return
        }
        val pos = (currentPositionMs() + offsetMs).coerceAtLeast(0L)
        val idx = LrcParser.findActiveIndex(lines, pos).coerceIn(0, lines.lastIndex)
        val line = lines[idx]
        val wordIdx = if (line.hasWordTiming) LrcParser.findActiveWordIndex(line, pos) else -1
        val nextText = lines.getOrNull(idx + 1)?.text.orEmpty()
        val updated = LiveLineState(
            activeIndex = idx,
            totalLines = lines.size,
            currentText = line.text,
            nextText = nextText,
            activeWordIndex = wordIdx,
            isWordSynced = track?.hasWordSync == true || line.hasWordTiming,
            provider = track?.source.orEmpty()
        )
        if (_liveLineState.value != updated) {
            _liveLineState.value = updated
        }
    }
}
