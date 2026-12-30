package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.BratTheme
import com.example.model.LiveBackdrop
import com.example.model.LyricAlign
import com.example.model.LyricFontStyle
import com.example.model.LyricRenderType
import com.example.model.LyricsProvider
import com.example.model.TouchIntensity
import com.example.model.WallpaperMode
import com.example.model.WallpaperSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.lyricWallDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "lyricwall_settings"
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val MODE = stringPreferencesKey("mode")
        val BACKDROP = stringPreferencesKey("backdrop")
        val CUSTOM_PHOTO_URI = stringPreferencesKey("custom_photo_uri")
        val RENDER_TYPE = stringPreferencesKey("render_type")
        val BRAT_THEME = stringPreferencesKey("brat_theme")
        val BRAT_BLUR = floatPreferencesKey("brat_blur")
        val BRAT_WORD_BY_WORD = booleanPreferencesKey("brat_word_by_word")
        val BRAT_SOLID_BG = booleanPreferencesKey("brat_solid_bg")
        val LYRICS_PROVIDER = stringPreferencesKey("lyrics_provider")
        val FONT_STYLE = stringPreferencesKey("font_style")
        val TEXT_SIZE_SP = floatPreferencesKey("text_size_sp")
        val VERTICAL_POSITION = floatPreferencesKey("vertical_position")
        val ALIGN = stringPreferencesKey("align")
        val VISIBLE_LINES = intPreferencesKey("visible_lines")
        val GLOW_INTENSITY = floatPreferencesKey("glow_intensity")
        val DIM_OVERLAY = floatPreferencesKey("dim_overlay")
        val TOUCH_INTENSITY = stringPreferencesKey("touch_intensity")
        val LYRIC_OFFSET_MS = longPreferencesKey("lyric_offset_ms")
        val LOW_POWER_30_FPS = booleanPreferencesKey("low_power_30_fps")
        val OVERLAY_AUTO_HIDE = booleanPreferencesKey("overlay_auto_hide")
        val EXTERNAL_WALL_PKG = stringPreferencesKey("external_wall_pkg")
        val EXTERNAL_WALL_CLS = stringPreferencesKey("external_wall_cls")
        val EXTERNAL_WALL_LABEL = stringPreferencesKey("external_wall_label")
        val PINNED_TRACK_ID = stringPreferencesKey("pinned_track_id")
    }

    val settings: Flow<WallpaperSettings> = context.lyricWallDataStore.data.map { prefs ->
        readSettings(prefs)
    }

    private fun readSettings(prefs: Preferences): WallpaperSettings = WallpaperSettings(
        mode = WallpaperMode.fromId(prefs[Keys.MODE] ?: WallpaperMode.BUILTIN.id),
        backdrop = LiveBackdrop.fromId(prefs[Keys.BACKDROP] ?: LiveBackdrop.HOLO_BEAMS.id),
        customPhotoUri = prefs[Keys.CUSTOM_PHOTO_URI],
        renderType = LyricRenderType.fromId(prefs[Keys.RENDER_TYPE] ?: LyricRenderType.CLASSIC_GLOW.id),
        bratTheme = BratTheme.fromId(prefs[Keys.BRAT_THEME] ?: BratTheme.GREEN.id),
        bratBlurAmount = prefs[Keys.BRAT_BLUR] ?: 0.42f,
        bratWordByWord = prefs[Keys.BRAT_WORD_BY_WORD] ?: true,
        bratSolidBackground = prefs[Keys.BRAT_SOLID_BG] ?: false,
        lyricsProvider = LyricsProvider.fromId(prefs[Keys.LYRICS_PROVIDER] ?: LyricsProvider.AUTO.id),
        fontStyle = LyricFontStyle.fromId(prefs[Keys.FONT_STYLE] ?: LyricFontStyle.PLAYFAIR.id),
        textSizeSp = prefs[Keys.TEXT_SIZE_SP] ?: 27f,
        verticalPosition = prefs[Keys.VERTICAL_POSITION] ?: 0.50f,
        align = LyricAlign.fromId(prefs[Keys.ALIGN] ?: LyricAlign.CENTER.id),
        visibleContextLines = prefs[Keys.VISIBLE_LINES] ?: 3,
        glowIntensity = prefs[Keys.GLOW_INTENSITY] ?: 0.65f,
        dimOverlay = prefs[Keys.DIM_OVERLAY] ?: 0.32f,
        touchIntensity = TouchIntensity.fromId(prefs[Keys.TOUCH_INTENSITY] ?: TouchIntensity.VIVID.id),
        lyricOffsetMs = prefs[Keys.LYRIC_OFFSET_MS] ?: 0L,
        lowPower30Fps = prefs[Keys.LOW_POWER_30_FPS] ?: false,
        overlayAutoHideWhenPaused = prefs[Keys.OVERLAY_AUTO_HIDE] ?: true,
        selectedExternalWallpaperPkg = prefs[Keys.EXTERNAL_WALL_PKG],
        selectedExternalWallpaperCls = prefs[Keys.EXTERNAL_WALL_CLS],
        selectedExternalWallpaperLabel = prefs[Keys.EXTERNAL_WALL_LABEL],
        pinnedTrackId = prefs[Keys.PINNED_TRACK_ID]
    )

    suspend fun update(transform: (WallpaperSettings) -> WallpaperSettings) {
        context.lyricWallDataStore.edit { prefs ->
            val next = transform(readSettings(prefs))
            prefs[Keys.MODE] = next.mode.id
            prefs[Keys.BACKDROP] = next.backdrop.id
            if (next.customPhotoUri != null) {
                prefs[Keys.CUSTOM_PHOTO_URI] = next.customPhotoUri
            } else {
                prefs.remove(Keys.CUSTOM_PHOTO_URI)
            }
            prefs[Keys.RENDER_TYPE] = next.renderType.id
            prefs[Keys.BRAT_THEME] = next.bratTheme.id
            prefs[Keys.BRAT_BLUR] = next.bratBlurAmount
            prefs[Keys.BRAT_WORD_BY_WORD] = next.bratWordByWord
            prefs[Keys.BRAT_SOLID_BG] = next.bratSolidBackground
            prefs[Keys.LYRICS_PROVIDER] = next.lyricsProvider.id
            prefs[Keys.FONT_STYLE] = next.fontStyle.id
            prefs[Keys.TEXT_SIZE_SP] = next.textSizeSp
            prefs[Keys.VERTICAL_POSITION] = next.verticalPosition
            prefs[Keys.ALIGN] = next.align.id
            prefs[Keys.VISIBLE_LINES] = next.visibleContextLines
            prefs[Keys.GLOW_INTENSITY] = next.glowIntensity
            prefs[Keys.DIM_OVERLAY] = next.dimOverlay
            prefs[Keys.TOUCH_INTENSITY] = next.touchIntensity.id
            prefs[Keys.LYRIC_OFFSET_MS] = next.lyricOffsetMs
            prefs[Keys.LOW_POWER_30_FPS] = next.lowPower30Fps
            prefs[Keys.OVERLAY_AUTO_HIDE] = next.overlayAutoHideWhenPaused
            if (next.selectedExternalWallpaperPkg != null) {
                prefs[Keys.EXTERNAL_WALL_PKG] = next.selectedExternalWallpaperPkg
            } else {
                prefs.remove(Keys.EXTERNAL_WALL_PKG)
            }
            if (next.selectedExternalWallpaperCls != null) {
                prefs[Keys.EXTERNAL_WALL_CLS] = next.selectedExternalWallpaperCls
            } else {
                prefs.remove(Keys.EXTERNAL_WALL_CLS)
            }
            if (next.selectedExternalWallpaperLabel != null) {
                prefs[Keys.EXTERNAL_WALL_LABEL] = next.selectedExternalWallpaperLabel
            } else {
                prefs.remove(Keys.EXTERNAL_WALL_LABEL)
            }
            if (next.pinnedTrackId != null) {
                prefs[Keys.PINNED_TRACK_ID] = next.pinnedTrackId
            } else {
                prefs.remove(Keys.PINNED_TRACK_ID)
            }
        }
    }
}
