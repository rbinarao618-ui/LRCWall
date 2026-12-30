package com.example.ui

import android.app.Application
import android.content.ComponentName
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.LyricWallApp
import com.example.data.repository.LyricsResult
import com.example.data.runtime.LiveLyricsRuntime
import com.example.model.BratTheme
import com.example.model.ExternalWallpaperInfo
import com.example.model.LiveBackdrop
import com.example.model.LiveLineState
import com.example.model.LyricAlign
import com.example.model.LyricFontStyle
import com.example.model.LyricRenderType
import com.example.model.LyricsProvider
import com.example.model.PlaybackSnapshot
import com.example.model.TouchIntensity
import com.example.model.TrackLyrics
import com.example.model.WallpaperMode
import com.example.model.WallpaperSettings
import com.example.service.LyricsOverlayService
import com.example.util.BratCardExporter
import com.example.util.WallpaperIntents
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface SearchUiState {
    data object Idle : SearchUiState
    data object Loading : SearchUiState
    data class Success(val tracks: List<TrackLyrics>) : SearchUiState
    data class Error(val message: String) : SearchUiState
}

data class PermissionStatus(
    val overlayGranted: Boolean = false,
    val mediaListenerGranted: Boolean = false
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as LyricWallApp
    private val settingsRepo = app.container.settingsRepository
    private val lyricsRepo = app.container.lyricsRepository
    private val externalWallRepo = app.container.externalWallpaperRepository

    val settings: StateFlow<WallpaperSettings> = settingsRepo.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), WallpaperSettings())

    val cachedTracks: StateFlow<List<TrackLyrics>> = lyricsRepo.cachedTracks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeTrack: StateFlow<TrackLyrics?> = LiveLyricsRuntime.activeTrack
    val playback: StateFlow<PlaybackSnapshot> = LiveLyricsRuntime.playback
    val liveLineState: StateFlow<LiveLineState> = LiveLyricsRuntime.liveLineState
    val isOverlayRunning: StateFlow<Boolean> = LiveLyricsRuntime.isOverlayRunning
    val statusMessage: StateFlow<String?> = LiveLyricsRuntime.statusMessage

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _syncedOnly = MutableStateFlow(true)
    val syncedOnly: StateFlow<Boolean> = _syncedOnly.asStateFlow()

    private val _searchState = MutableStateFlow<SearchUiState>(SearchUiState.Idle)
    val searchState: StateFlow<SearchUiState> = _searchState.asStateFlow()

    private val _externalWallpapers = MutableStateFlow<List<ExternalWallpaperInfo>>(emptyList())
    val externalWallpapers: StateFlow<List<ExternalWallpaperInfo>> = _externalWallpapers.asStateFlow()

    private val _isScanningWallpapers = MutableStateFlow(false)
    val isScanningWallpapers: StateFlow<Boolean> = _isScanningWallpapers.asStateFlow()

    private val _permissions = MutableStateFlow(PermissionStatus())
    val permissions: StateFlow<PermissionStatus> = _permissions.asStateFlow()

    private val _tickerPositionMs = MutableStateFlow(0L)
    val tickerPositionMs: StateFlow<Long> = _tickerPositionMs.asStateFlow()

    private val _inspectingTrack = MutableStateFlow<TrackLyrics?>(null)
    val inspectingTrack: StateFlow<TrackLyrics?> = _inspectingTrack.asStateFlow()

    init {
        refreshPermissions()
        scanExternalWallpapers()
        restorePinnedTrack()
        startPositionTicker()
    }

    private fun startPositionTicker() {
        viewModelScope.launch {
            while (true) {
                _tickerPositionMs.value = LiveLyricsRuntime.currentPositionMs()
                LiveLyricsRuntime.recomputeLiveLine(settings.value.lyricOffsetMs)
                delay(150L)
            }
        }
    }

    private fun restorePinnedTrack() {
        viewModelScope.launch {
            settingsRepo.settings.collect { s ->
                if (LiveLyricsRuntime.activeTrack.value == null && !s.pinnedTrackId.isNullOrBlank()) {
                    val saved = lyricsRepo.findById(s.pinnedTrackId)
                    if (saved != null) {
                        LiveLyricsRuntime.startOrUpdateManualPreview(saved, startPositionMs = 0L, playing = false)
                    }
                }
            }
        }
    }

    fun refreshPermissions() {
        val ctx = getApplication<Application>()
        _permissions.value = PermissionStatus(
            overlayGranted = WallpaperIntents.canDrawOverlays(ctx),
            mediaListenerGranted = WallpaperIntents.isNotificationListenerEnabled(ctx)
        )
    }

    fun scanExternalWallpapers() {
        viewModelScope.launch {
            _isScanningWallpapers.value = true
            _externalWallpapers.value = externalWallRepo.queryInstalledLiveWallpapers()
            _isScanningWallpapers.value = false
        }
    }

    fun onSearchQueryChange(value: String) {
        _searchQuery.value = value
        if (value.isBlank()) {
            _searchState.value = SearchUiState.Idle
        }
    }

    fun toggleSyncedOnly() {
        _syncedOnly.update { !it }
        if (_searchQuery.value.isNotBlank()) {
            performSearch()
        }
    }

    fun setLyricsProvider(provider: LyricsProvider) {
        viewModelScope.launch {
            settingsRepo.update { it.copy(lyricsProvider = provider) }
            if (_searchQuery.value.isNotBlank()) {
                performSearch(providerOverride = provider)
            }
        }
    }

    fun performSearch(overrideQuery: String? = null, providerOverride: LyricsProvider? = null) {
        val q = (overrideQuery ?: _searchQuery.value).trim()
        if (overrideQuery != null) _searchQuery.value = q
        if (q.isEmpty()) {
            _searchState.value = SearchUiState.Idle
            return
        }
        val activeProvider = providerOverride ?: settings.value.lyricsProvider
        viewModelScope.launch {
            _searchState.value = SearchUiState.Loading
            when (val res = lyricsRepo.searchOnline(q, _syncedOnly.value, activeProvider)) {
                is LyricsResult.Success -> _searchState.value = SearchUiState.Success(res.data)
                is LyricsResult.Error -> _searchState.value = SearchUiState.Error(res.message)
            }
        }
    }

    fun refreshCurrentTrackLyrics() {
        val pb = LiveLyricsRuntime.playback.value
        val active = LiveLyricsRuntime.activeTrack.value
        val title = pb.title.ifBlank { active?.title.orEmpty() }
        val artist = pb.artist.ifBlank { active?.artist.orEmpty() }
        if (title.isBlank()) {
            LiveLyricsRuntime.setStatusMessage("Search or play a song first.")
            return
        }
        viewModelScope.launch {
            val provider = settings.value.lyricsProvider
            when (val res = lyricsRepo.fetchForNowPlaying(title, artist, pb.album, pb.durationMs, provider)) {
                is LyricsResult.Success -> {
                    LiveLyricsRuntime.setActiveTrack(res.data)
                    settingsRepo.update { it.copy(pinnedTrackId = res.data.id) }
                    val label = if (res.data.source == "lrc.red") "LRC.RED" else "LRCLIB"
                    LiveLyricsRuntime.setStatusMessage("Lyrics synced from $label.")
                }
                is LyricsResult.Error -> {
                    LiveLyricsRuntime.setStatusMessage(res.message)
                }
            }
        }
    }

    fun useTrackOnWallpaper(track: TrackLyrics, startPlaying: Boolean = true) {
        viewModelScope.launch {
            lyricsRepo.saveTrack(track)
            settingsRepo.update { it.copy(pinnedTrackId = track.id) }
            LiveLyricsRuntime.startOrUpdateManualPreview(track, startPositionMs = 0L, playing = startPlaying)
            LiveLyricsRuntime.setStatusMessage("Loaded \"${track.title}\" onto live wallpaper.")
        }
    }

    fun saveCustomLyrics(title: String, artist: String, body: String) {
        if (body.isBlank()) return
        viewModelScope.launch {
            val saved = lyricsRepo.saveCustomLrc(title, artist, body)
            settingsRepo.update { it.copy(pinnedTrackId = saved.id) }
            LiveLyricsRuntime.startOrUpdateManualPreview(saved, startPositionMs = 0L, playing = true)
            LiveLyricsRuntime.setStatusMessage("Saved custom lyrics for \"${saved.title}\".")
        }
    }

    fun saveCurrentBratCard() {
        val lineText = liveLineState.value.currentText
            .ifBlank { activeTrack.value?.title.orEmpty() }
            .ifBlank { "brat lyrics" }
        val theme = settings.value.bratTheme
        val blur = settings.value.bratBlurAmount
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                BratCardExporter.saveBratCard(ctx, lineText, theme, blur)
            }
            result.onSuccess { filename ->
                LiveLyricsRuntime.setStatusMessage("Saved $filename to Pictures/LyricWall.")
            }.onFailure { err ->
                LiveLyricsRuntime.setStatusMessage("Could not save card: ${err.localizedMessage}")
            }
        }
    }

    fun deleteCachedTrack(id: String) {
        viewModelScope.launch {
            lyricsRepo.deleteTrack(id)
            if (LiveLyricsRuntime.activeTrack.value?.id == id) {
                LiveLyricsRuntime.setActiveTrack(null)
            }
            if (settings.value.pinnedTrackId == id) {
                settingsRepo.update { it.copy(pinnedTrackId = null) }
            }
        }
    }

    fun inspectTrack(track: TrackLyrics?) {
        _inspectingTrack.value = track
    }

    fun togglePlayPause() = LiveLyricsRuntime.togglePlayPause()

    fun seekTo(positionMs: Long) {
        LiveLyricsRuntime.seekTo(positionMs)
        _tickerPositionMs.value = positionMs
    }

    fun clearStatusMessage() = LiveLyricsRuntime.setStatusMessage(null)

    fun setMode(mode: WallpaperMode) {
        viewModelScope.launch { settingsRepo.update { it.copy(mode = mode) } }
    }

    fun setBackdrop(backdrop: LiveBackdrop) {
        viewModelScope.launch { settingsRepo.update { it.copy(backdrop = backdrop) } }
    }

    fun setRenderType(type: LyricRenderType) {
        viewModelScope.launch { settingsRepo.update { it.copy(renderType = type) } }
    }

    fun setBratTheme(theme: BratTheme) {
        viewModelScope.launch { settingsRepo.update { it.copy(bratTheme = theme) } }
    }

    fun setBratBlur(blur: Float) {
        viewModelScope.launch { settingsRepo.update { it.copy(bratBlurAmount = blur.coerceIn(0f, 1f)) } }
    }

    fun setBratWordByWord(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.update { it.copy(bratWordByWord = enabled) } }
    }

    fun setBratSolidBackground(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.update { it.copy(bratSolidBackground = enabled) } }
    }

    fun setCustomPhotoUri(uri: String) {
        viewModelScope.launch {
            settingsRepo.update {
                it.copy(customPhotoUri = uri, backdrop = LiveBackdrop.CUSTOM_PHOTO)
            }
        }
    }

    fun setFontStyle(style: LyricFontStyle) {
        viewModelScope.launch { settingsRepo.update { it.copy(fontStyle = style) } }
    }

    fun setTextSize(sizeSp: Float) {
        viewModelScope.launch { settingsRepo.update { it.copy(textSizeSp = sizeSp.coerceIn(18f, 44f)) } }
    }

    fun setVerticalPosition(pos: Float) {
        viewModelScope.launch { settingsRepo.update { it.copy(verticalPosition = pos.coerceIn(0.18f, 0.82f)) } }
    }

    fun setAlign(align: LyricAlign) {
        viewModelScope.launch { settingsRepo.update { it.copy(align = align) } }
    }

    fun setVisibleContextLines(count: Int) {
        viewModelScope.launch { settingsRepo.update { it.copy(visibleContextLines = count) } }
    }

    fun setGlowIntensity(glow: Float) {
        viewModelScope.launch { settingsRepo.update { it.copy(glowIntensity = glow.coerceIn(0f, 1f)) } }
    }

    fun setDimOverlay(dim: Float) {
        viewModelScope.launch { settingsRepo.update { it.copy(dimOverlay = dim.coerceIn(0f, 0.85f)) } }
    }

    fun setTouchIntensity(intensity: TouchIntensity) {
        viewModelScope.launch { settingsRepo.update { it.copy(touchIntensity = intensity) } }
    }

    fun adjustOffsetMs(deltaMs: Long) {
        viewModelScope.launch {
            settingsRepo.update {
                it.copy(lyricOffsetMs = (it.lyricOffsetMs + deltaMs).coerceIn(-5000L, 5000L))
            }
        }
    }

    fun setOffsetMs(offsetMs: Long) {
        viewModelScope.launch {
            settingsRepo.update { it.copy(lyricOffsetMs = offsetMs.coerceIn(-5000L, 5000L)) }
        }
    }

    fun setLowPower30Fps(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.update { it.copy(lowPower30Fps = enabled) } }
    }

    fun setOverlayAutoHide(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.update { it.copy(overlayAutoHideWhenPaused = enabled) } }
    }

    fun selectAndLaunchExternalWallpaper(info: ExternalWallpaperInfo) {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            settingsRepo.update {
                it.copy(
                    mode = WallpaperMode.OVERLAY,
                    selectedExternalWallpaperPkg = info.packageName,
                    selectedExternalWallpaperCls = info.componentName.className,
                    selectedExternalWallpaperLabel = info.label
                )
            }
        }
        WallpaperIntents.launchLiveWallpaperPicker(ctx, info.componentName)
    }

    fun layerLyricsOverExternal(info: ExternalWallpaperInfo) {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            settingsRepo.update {
                it.copy(
                    mode = WallpaperMode.OVERLAY,
                    selectedExternalWallpaperPkg = info.packageName,
                    selectedExternalWallpaperCls = info.componentName.className,
                    selectedExternalWallpaperLabel = info.label
                )
            }
        }
        if (WallpaperIntents.canDrawOverlays(ctx)) {
            LyricsOverlayService.start(ctx)
            LiveLyricsRuntime.setStatusMessage("Overlay active — touches pass through to ${info.label}.")
        } else {
            WallpaperIntents.openOverlayPermissionSettings(ctx)
            LiveLyricsRuntime.setStatusMessage("Grant overlay permission to float lyrics over ${info.label}.")
        }
    }

    fun toggleOverlayService() {
        val ctx = getApplication<Application>()
        if (LiveLyricsRuntime.isOverlayRunning.value) {
            LyricsOverlayService.stop(ctx)
        } else if (WallpaperIntents.canDrawOverlays(ctx)) {
            LyricsOverlayService.start(ctx)
        } else {
            WallpaperIntents.openOverlayPermissionSettings(ctx)
            LiveLyricsRuntime.setStatusMessage("Enable \"Display over other apps\" first.")
        }
    }
}
