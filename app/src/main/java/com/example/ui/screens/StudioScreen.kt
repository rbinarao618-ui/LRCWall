package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.BratTheme
import com.example.model.LiveBackdrop
import com.example.model.LiveLineState
import com.example.model.LrcParser
import com.example.model.LyricRenderType
import com.example.model.PlaybackSnapshot
import com.example.model.TrackLyrics
import com.example.model.WallpaperMode
import com.example.model.WallpaperSettings
import com.example.ui.PermissionStatus
import com.example.ui.components.LiveStagePreview
import com.example.ui.theme.AmberWarm
import com.example.ui.theme.ArchivoNarrowFontFamily
import com.example.ui.theme.CyanPulse
import com.example.ui.theme.SuccessMint
import com.example.ui.theme.VioletBeam
import com.example.util.WallpaperIntents

@Composable
fun StudioScreen(
    settings: WallpaperSettings,
    activeTrack: TrackLyrics?,
    playback: PlaybackSnapshot,
    liveLineState: LiveLineState,
    positionMs: Long,
    isOverlayRunning: Boolean,
    permissions: PermissionStatus,
    onModeChange: (WallpaperMode) -> Unit,
    onRenderTypeChange: (LyricRenderType) -> Unit,
    onBratThemeChange: (BratTheme) -> Unit,
    onSaveBratCard: () -> Unit,
    onBackdropSelect: (LiveBackdrop) -> Unit,
    onToggleOverlay: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeek: (Long) -> Unit,
    onOffsetAdjust: (Long) -> Unit,
    onRefreshLyrics: () -> Unit,
    onNavigateToLyrics: () -> Unit,
    onNavigateToWalls: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val bratGreen = Color(0xFF8ACE00)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = stringResource(R.string.studio_tagline),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = if (isOverlayRunning || playback.isLiveMediaSession) {
                        SuccessMint.copy(alpha = 0.16f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    border = BorderStroke(
                        1.dp,
                        if (isOverlayRunning || playback.isLiveMediaSession) {
                            SuccessMint.copy(alpha = 0.55f)
                        } else {
                            MaterialTheme.colorScheme.outline
                        }
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        isOverlayRunning -> SuccessMint
                                        playback.isLiveMediaSession -> SuccessMint
                                        else -> CyanPulse
                                    }
                                )
                        )
                        Text(
                            text = when {
                                isOverlayRunning -> "OVERLAY ON"
                                playback.isLiveMediaSession && playback.sourceAppLabel.isNotBlank() ->
                                    "LIVE • ${playback.sourceAppLabel.uppercase()}"
                                else -> settings.backdrop.label.uppercase()
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // Interactive live canvas preview stage
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(330.dp)
                    .testTag("studio_live_preview"),
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(
                    1.dp,
                    if (settings.renderType == LyricRenderType.BRAT) {
                        bratGreen.copy(alpha = 0.7f)
                    } else {
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)
                    }
                ),
                tonalElevation = 4.dp
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    LiveStagePreview(
                        settings = settings,
                        track = activeTrack,
                        positionMs = positionMs,
                        isPlaying = playback.isPlaying,
                        modifier = Modifier.fillMaxSize()
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.48f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.TouchApp,
                                    contentDescription = null,
                                    tint = CyanPulse,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "TAP & DRAG",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.92f)
                                )
                            }
                        }
                        if (activeTrack != null) {
                            val badgeLabel = when {
                                activeTrack.source == "lrc.red" && activeTrack.hasWordSync -> "LRC.RED • WORD"
                                activeTrack.source == "lrc.red" -> "LRC.RED"
                                activeTrack.hasWordSync -> "WORD SYNC"
                                activeTrack.hasSynced -> "LRC SYNCED"
                                else -> "PLAIN"
                            }
                            Surface(
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.56f),
                                border = BorderStroke(
                                    1.dp,
                                    if (activeTrack.source == "lrc.red") {
                                        bratGreen.copy(alpha = 0.7f)
                                    } else {
                                        AmberWarm.copy(alpha = 0.6f)
                                    }
                                )
                            ) {
                                Text(
                                    text = badgeLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (activeTrack.source == "lrc.red") bratGreen else AmberWarm,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }

                    // Live line-by-line indicator strip at bottom
                    if (liveLineState.totalLines > 0) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.68f))
                                    )
                                )
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Line ${liveLineState.activeIndex + 1} / ${liveLineState.totalLines}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CyanPulse
                                )
                                if (settings.mode == WallpaperMode.OVERLAY && !settings.selectedExternalWallpaperLabel.isNullOrBlank()) {
                                    Text(
                                        text = "Over: ${settings.selectedExternalWallpaperLabel}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.82f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Quick Lyrics Render Type switch: Classic Glow vs Brat (with theme dots + Save Card)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LyricRenderType.entries.forEach { type ->
                    val selected = settings.renderType == type
                    val isBrat = type == LyricRenderType.BRAT
                    Surface(
                        modifier = Modifier
                            .height(48.dp)
                            .clickable { onRenderTypeChange(type) }
                            .testTag("render_type_${type.id}"),
                        shape = RoundedCornerShape(14.dp),
                        color = when {
                            selected && isBrat -> bratGreen
                            selected -> CyanPulse.copy(alpha = 0.18f)
                            else -> MaterialTheme.colorScheme.surfaceContainer
                        },
                        border = BorderStroke(
                            1.dp,
                            when {
                                selected && isBrat -> bratGreen
                                selected -> CyanPulse
                                else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
                            }
                        )
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (isBrat) "brat" else type.label,
                                fontFamily = if (isBrat) ArchivoNarrowFontFamily else null,
                                fontWeight = if (isBrat) FontWeight.Bold else FontWeight.Medium,
                                style = MaterialTheme.typography.titleMedium,
                                color = when {
                                    selected && isBrat -> Color.Black
                                    selected -> CyanPulse
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                }

                Spacer(Modifier.weight(1f))

                if (settings.renderType == LyricRenderType.BRAT) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BratTheme.entries.forEach { theme ->
                            val selected = settings.bratTheme == theme
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(Color(theme.bgHex))
                                    .border(
                                        width = if (selected) 2.5.dp else 1.dp,
                                        color = if (selected) CyanPulse else Color.White.copy(alpha = 0.35f),
                                        shape = CircleShape
                                    )
                                    .clickable { onBratThemeChange(theme) }
                                    .testTag("brat_swatch_${theme.id}")
                            )
                        }
                        IconButton(
                            onClick = onSaveBratCard,
                            modifier = Modifier.testTag("save_brat_card_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Download,
                                contentDescription = stringResource(R.string.action_save_brat_card),
                                tint = bratGreen
                            )
                        }
                    }
                }
            }
        }

        // Mode switcher (Built-in vs Touch-through overlay for REAndroid)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                WallpaperMode.entries.forEach { mode ->
                    val selected = settings.mode == mode
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (selected) MaterialTheme.colorScheme.surfaceContainerHigh
                                else Color.Transparent
                            )
                            .border(
                                width = if (selected) 1.dp else 0.dp,
                                color = if (selected) CyanPulse.copy(alpha = 0.55f) else Color.Transparent,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable { onModeChange(mode) }
                            .testTag("mode_tab_${mode.id}")
                            .padding(vertical = 12.dp, horizontal = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (mode == WallpaperMode.BUILTIN) {
                                    Icons.Outlined.Wallpaper
                                } else {
                                    Icons.Outlined.Layers
                                },
                                contentDescription = null,
                                tint = if (selected) CyanPulse else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) MaterialTheme.colorScheme.onSurface
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Primary CTA Card
        item {
            if (settings.mode == WallpaperMode.BUILTIN) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { WallpaperIntents.launchOwnLiveWallpaperPicker(context) },
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("set_live_wallpaper_button"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CyanPulse,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Wallpaper,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.action_set_live_wallpaper),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                    FilledTonalButton(
                        onClick = onNavigateToLyrics,
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("open_lyrics_search_button"),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = stringResource(R.string.action_search_lyrics),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, VioletBeam.copy(alpha = 0.35f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.overlay_explanation),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onToggleOverlay,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("toggle_overlay_button"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isOverlayRunning) AmberWarm else CyanPulse,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                )
                            ) {
                                Icon(
                                    imageVector = if (isOverlayRunning) Icons.Rounded.Stop else Icons.Rounded.Layers,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (isOverlayRunning) {
                                        stringResource(R.string.action_stop_overlay)
                                    } else {
                                        stringResource(R.string.action_start_overlay)
                                    },
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                            FilledTonalButton(
                                onClick = onNavigateToWalls,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("browse_external_walls_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text("Pick Wall")
                            }
                        }
                    }
                }
            }
        }

        // Now Playing / Scrubber Control Card
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(CyanPulse.copy(alpha = 0.28f), VioletBeam.copy(alpha = 0.35f))
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.MusicNote,
                                contentDescription = null,
                                tint = CyanPulse,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeTrack?.title ?: playback.title.ifBlank { "No track loaded" },
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = buildString {
                                    val artistText = activeTrack?.artist
                                        ?: playback.artist.ifBlank { "Tap search to fetch LRC.RED / LRCLIB" }
                                    append(artistText)
                                    if (playback.isLiveMediaSession && playback.sourceAppLabel.isNotBlank()) {
                                        append(" • ${playback.sourceAppLabel}")
                                    }
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = onRefreshLyrics,
                            modifier = Modifier.testTag("refresh_lyrics_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = stringResource(R.string.action_refresh_lyrics),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable {
                                    if (activeTrack == null && !playback.hasTrack) {
                                        onNavigateToLyrics()
                                    } else {
                                        onTogglePlayPause()
                                    }
                                }
                                .testTag("studio_play_pause_button"),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, CyanPulse.copy(alpha = 0.4f))
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = when {
                                        activeTrack == null && !playback.hasTrack -> Icons.Outlined.Search
                                        playback.isPlaying -> Icons.Outlined.Pause
                                        else -> Icons.Rounded.PlayArrow
                                    },
                                    contentDescription = if (playback.isPlaying) "Pause preview" else "Play preview",
                                    tint = CyanPulse,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                    }

                    val durationMs = playback.durationMs.coerceAtLeast(
                        ((activeTrack?.durationSec ?: 0.0) * 1000.0).toLong()
                    )
                    if (durationMs > 0L) {
                        Column {
                            Slider(
                                value = positionMs.coerceIn(0L, durationMs).toFloat(),
                                onValueChange = { onSeek(it.toLong()) },
                                valueRange = 0f..durationMs.toFloat(),
                                colors = SliderDefaults.colors(
                                    thumbColor = CyanPulse,
                                    activeTrackColor = CyanPulse,
                                    inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                                )
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = LrcParser.formatTimestamp(positionMs),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "Sync ${"%+.1f".format(settings.lyricOffsetMs / 1000f)}s",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AmberWarm
                                    )
                                    Surface(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clickable { onOffsetAdjust(-500L) }
                                            .testTag("offset_minus_button"),
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                                    ) {
                                        Text(
                                            text = "−0.5",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                        )
                                    }
                                    Surface(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clickable { onOffsetAdjust(500L) }
                                            .testTag("offset_plus_button"),
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                                    ) {
                                        Text(
                                            text = "+0.5",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = LrcParser.formatTimestamp(durationMs),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Quick Backdrop Picker Strip
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Touchable Scenes",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "See all",
                        style = MaterialTheme.typography.labelLarge,
                        color = CyanPulse,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onNavigateToWalls() }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                }
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(LiveBackdrop.entries) { backdrop ->
                        val selected = settings.backdrop == backdrop
                        BackdropChipCard(
                            backdrop = backdrop,
                            selected = selected,
                            onClick = { onBackdropSelect(backdrop) }
                        )
                    }
                }
            }
        }

        // Permissions readiness badges
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PermissionBadgeCard(
                    label = "Media Sync",
                    granted = permissions.mediaListenerGranted,
                    onClick = { WallpaperIntents.openNotificationListenerSettings(context) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("permission_media_card")
                )
                PermissionBadgeCard(
                    label = "Overlay Layer",
                    granted = permissions.overlayGranted,
                    onClick = { WallpaperIntents.openOverlayPermissionSettings(context) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("permission_overlay_card")
                )
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun BackdropChipCard(
    backdrop: LiveBackdrop,
    selected: Boolean,
    onClick: () -> Unit
) {
    val previewRes = when (backdrop) {
        LiveBackdrop.WATER_RIPPLES -> R.drawable.img_backdrop_ripples
        LiveBackdrop.HOLO_BEAMS -> R.drawable.img_backdrop_holo
        LiveBackdrop.COSMIC_DRIFT -> R.drawable.img_backdrop_cosmic
        LiveBackdrop.AURORA_SILK -> R.drawable.img_backdrop_aurora
        LiveBackdrop.CUSTOM_PHOTO -> R.drawable.img_backdrop_cosmic
    }
    val previewPainter = if (LocalInspectionMode.current) painterResource(previewRes) else null

    Surface(
        modifier = Modifier
            .width(120.dp)
            .height(92.dp)
            .clickable(onClick = onClick)
            .testTag("quick_backdrop_${backdrop.id}"),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) CyanPulse else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
        ),
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            AsyncImage(
                model = previewRes,
                contentDescription = backdrop.label,
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Black.copy(alpha = 0.1f), Color.Black.copy(alpha = 0.78f))
                        )
                    )
            )
            Text(
                text = backdrop.label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) CyanPulse else Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp)
            )
        }
    }
}

@Composable
private fun PermissionBadgeCard(
    label: String,
    granted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = if (granted) {
            SuccessMint.copy(alpha = 0.10f)
        } else {
            AmberWarm.copy(alpha = 0.10f)
        },
        border = BorderStroke(
            1.dp,
            if (granted) SuccessMint.copy(alpha = 0.4f) else AmberWarm.copy(alpha = 0.4f)
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = if (granted) SuccessMint else AmberWarm,
                modifier = Modifier.size(18.dp)
            )
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (granted) "Enabled" else "Tap to allow",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (granted) SuccessMint else AmberWarm
                )
            }
        }
    }
}
