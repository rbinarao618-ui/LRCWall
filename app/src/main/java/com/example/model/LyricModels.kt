package com.example.model

import android.content.ComponentName
import android.graphics.drawable.Drawable

data class LyricWord(
    val startMs: Long,
    val endMs: Long,
    val text: String
)

data class LyricLine(
    val timestampMs: Long,
    val text: String,
    val endMs: Long = -1L,
    val words: List<LyricWord> = emptyList()
) {
    val hasWordTiming: Boolean get() = words.isNotEmpty()
}

data class TrackLyrics(
    val id: String,
    val title: String,
    val artist: String,
    val album: String = "",
    val durationSec: Double = 0.0,
    val syncedLyricsRaw: String? = null,
    val plainLyricsRaw: String? = null,
    val ttmlRaw: String? = null,
    val isrc: String? = null,
    val source: String = "lrclib",
    val isInstrumental: Boolean = false,
    val isCustom: Boolean = false,
    val savedAtMs: Long = System.currentTimeMillis()
) {
    val hasSynced: Boolean
        get() = !ttmlRaw.isNullOrBlank() || !syncedLyricsRaw.isNullOrBlank()

    val hasWordSync: Boolean
        get() = !ttmlRaw.isNullOrBlank() ||
            (syncedLyricsRaw?.contains(Regex("""<\d{1,2}:\d{2}""")) == true)

    val parsedLines: List<LyricLine>
        get() = LrcParser.parse(
            syncedLyricsRaw = syncedLyricsRaw,
            plainLyricsRaw = plainLyricsRaw,
            durationSec = durationSec,
            ttmlRaw = ttmlRaw
        )
}

enum class LyricsProvider(val id: String, val label: String) {
    AUTO("auto", "Auto"),
    LRC_RED("lrc_red", "LRC.RED"),
    LRCLIB("lrclib", "LRCLIB");

    companion object {
        fun fromId(id: String): LyricsProvider = entries.firstOrNull { it.id == id } ?: AUTO
    }
}

enum class LyricRenderType(val id: String, val label: String) {
    CLASSIC_GLOW("classic", "Classic Glow"),
    BRAT("brat", "Brat");

    companion object {
        fun fromId(id: String): LyricRenderType = entries.firstOrNull { it.id == id } ?: CLASSIC_GLOW
    }
}

enum class BratTheme(
    val id: String,
    val label: String,
    val bgHex: Long,
    val textHex: Long
) {
    GREEN("green", "Brat Green", 0xFF8ACE00, 0xFF000000),
    WHITE("white", "White", 0xFFFFFFFF, 0xFF000000),
    BLACK("black", "Black", 0xFF000000, 0xFFFFFFFF);

    companion object {
        fun fromId(id: String): BratTheme = entries.firstOrNull { it.id == id } ?: GREEN
    }
}

enum class LiveBackdrop(
    val id: String,
    val label: String,
    val subtitle: String,
    val accentHex: Long
) {
    WATER_RIPPLES(
        id = "water_ripples",
        label = "Water Ripples",
        subtitle = "Classic pond caustics & touch rings",
        accentHex = 0xFF5CE1E6
    ),
    HOLO_BEAMS(
        id = "holo_beams",
        label = "Holo Beams",
        subtitle = "Retro bokeh orbs & phase streaks",
        accentHex = 0xFF9D8CFF
    ),
    COSMIC_DRIFT(
        id = "cosmic_drift",
        label = "Cosmic Drift",
        subtitle = "Parallax nebula & star bursts",
        accentHex = 0xFF63D2FF
    ),
    AURORA_SILK(
        id = "aurora_silk",
        label = "Aurora Silk",
        subtitle = "Harmonic ribbons bending to touch",
        accentHex = 0xFF5BE4A8
    ),
    CUSTOM_PHOTO(
        id = "custom_photo",
        label = "Custom Photo",
        subtitle = "Your photo with touch embers",
        accentHex = 0xFFFFB86B
    );

    companion object {
        fun fromId(id: String): LiveBackdrop = entries.firstOrNull { it.id == id } ?: HOLO_BEAMS
    }
}

enum class LyricFontStyle(
    val id: String,
    val label: String,
    val sample: String
) {
    PLAYFAIR("playfair", "Playfair", "Poetic Serif"),
    JAKARTA("jakarta", "Jakarta", "Clean Modern"),
    SPACE("space", "Space", "Retro Holo"),
    JETBRAINS("jetbrains", "Mono", "Timecode"),
    NARROW("narrow", "Narrow", "Brat Sans");

    companion object {
        fun fromId(id: String): LyricFontStyle = entries.firstOrNull { it.id == id } ?: PLAYFAIR
    }
}

enum class LyricAlign(val id: String, val label: String) {
    LEFT("left", "Left"),
    CENTER("center", "Center"),
    RIGHT("right", "Right");

    companion object {
        fun fromId(id: String): LyricAlign = entries.firstOrNull { it.id == id } ?: CENTER
    }
}

enum class TouchIntensity(val id: String, val label: String, val factor: Float) {
    OFF("off", "Off", 0f),
    SUBTLE("subtle", "Subtle", 0.55f),
    VIVID("vivid", "Vivid", 1.0f);

    companion object {
        fun fromId(id: String): TouchIntensity = entries.firstOrNull { it.id == id } ?: VIVID
    }
}

enum class WallpaperMode(val id: String, val label: String) {
    BUILTIN("builtin", "Built-in Live Wall"),
    OVERLAY("overlay", "Overlay on Any Wall");

    companion object {
        fun fromId(id: String): WallpaperMode = entries.firstOrNull { it.id == id } ?: BUILTIN
    }
}

data class WallpaperSettings(
    val mode: WallpaperMode = WallpaperMode.BUILTIN,
    val backdrop: LiveBackdrop = LiveBackdrop.HOLO_BEAMS,
    val customPhotoUri: String? = null,
    val renderType: LyricRenderType = LyricRenderType.CLASSIC_GLOW,
    val bratTheme: BratTheme = BratTheme.GREEN,
    val bratBlurAmount: Float = 0.42f, // 0..1 mapped to subtle authentic low-res blur
    val bratWordByWord: Boolean = true,
    val bratSolidBackground: Boolean = false,
    val lyricsProvider: LyricsProvider = LyricsProvider.AUTO,
    val fontStyle: LyricFontStyle = LyricFontStyle.PLAYFAIR,
    val textSizeSp: Float = 27f,
    val verticalPosition: Float = 0.50f,
    val align: LyricAlign = LyricAlign.CENTER,
    val visibleContextLines: Int = 3,
    val glowIntensity: Float = 0.65f,
    val dimOverlay: Float = 0.32f,
    val touchIntensity: TouchIntensity = TouchIntensity.VIVID,
    val lyricOffsetMs: Long = 0L,
    val lowPower30Fps: Boolean = false,
    val overlayAutoHideWhenPaused: Boolean = true,
    val selectedExternalWallpaperPkg: String? = null,
    val selectedExternalWallpaperCls: String? = null,
    val selectedExternalWallpaperLabel: String? = null,
    val pinnedTrackId: String? = null
)

data class PlaybackSnapshot(
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val packageName: String = "",
    val sourceAppLabel: String = "",
    val durationMs: Long = 0L,
    val positionMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val isPlaying: Boolean = false,
    val updatedAtRealtimeMs: Long = 0L,
    val isLiveMediaSession: Boolean = false
) {
    val hasTrack: Boolean get() = title.isNotBlank()
}

data class LiveLineState(
    val activeIndex: Int = -1,
    val totalLines: Int = 0,
    val currentText: String = "",
    val nextText: String = "",
    val activeWordIndex: Int = -1,
    val isWordSynced: Boolean = false,
    val provider: String = ""
)

data class ExternalWallpaperInfo(
    val componentName: ComponentName,
    val label: String,
    val packageName: String,
    val description: String?,
    val icon: Drawable?,
    val isReAndroidOrClassic: Boolean
)
