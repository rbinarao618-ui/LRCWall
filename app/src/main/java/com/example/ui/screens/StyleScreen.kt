package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatAlignLeft
import androidx.compose.material.icons.automirrored.outlined.FormatAlignRight
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FormatAlignCenter
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.BratTheme
import com.example.model.LyricAlign
import com.example.model.LyricFontStyle
import com.example.model.LyricRenderType
import com.example.model.LyricsProvider
import com.example.model.TouchIntensity
import com.example.model.TrackLyrics
import com.example.model.WallpaperSettings
import com.example.ui.PermissionStatus
import com.example.ui.components.LiveStagePreview
import com.example.ui.theme.AmberWarm
import com.example.ui.theme.ArchivoNarrowFontFamily
import com.example.ui.theme.CyanPulse
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PlayfairDisplayFontFamily
import com.example.ui.theme.PlusJakartaSansFontFamily
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.SuccessMint
import com.example.util.WallpaperIntents
import kotlin.math.roundToInt

@Composable
fun StyleScreen(
    settings: WallpaperSettings,
    activeTrack: TrackLyrics?,
    positionMs: Long,
    isPlaying: Boolean,
    permissions: PermissionStatus,
    onRenderTypeChange: (LyricRenderType) -> Unit,
    onBratThemeChange: (BratTheme) -> Unit,
    onBratBlurChange: (Float) -> Unit,
    onBratWordByWordChange: (Boolean) -> Unit,
    onBratSolidBgChange: (Boolean) -> Unit,
    onSaveBratCard: () -> Unit,
    onProviderChange: (LyricsProvider) -> Unit,
    onFontStyleChange: (LyricFontStyle) -> Unit,
    onTextSizeChange: (Float) -> Unit,
    onVerticalPosChange: (Float) -> Unit,
    onAlignChange: (LyricAlign) -> Unit,
    onContextLinesChange: (Int) -> Unit,
    onGlowChange: (Float) -> Unit,
    onDimChange: (Float) -> Unit,
    onTouchIntensityChange: (TouchIntensity) -> Unit,
    onOffsetChange: (Long) -> Unit,
    onLowPowerChange: (Boolean) -> Unit,
    onAutoHideChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val bratGreen = Color(0xFF8ACE00)
    val lrcRedAccent = Color(0xFFFF5E6C)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Compact pinned live preview stage
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .height(175.dp)
                .testTag("style_live_preview"),
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(
                1.dp,
                if (settings.renderType == LyricRenderType.BRAT) {
                    bratGreen.copy(alpha = 0.7f)
                } else {
                    MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)
                }
            ),
            color = MaterialTheme.colorScheme.surfaceContainerLowest
        ) {
            LiveStagePreview(
                settings = settings,
                track = activeTrack,
                positionMs = positionMs,
                isPlaying = isPlaying,
                modifier = Modifier.fillMaxSize()
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Brat & Render Type section
            item {
                StyleSectionCard(
                    title = "Lyrics Type & Brat Mode",
                    icon = Icons.Outlined.AutoAwesome
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LyricRenderType.entries.forEach { type ->
                            val selected = settings.renderType == type
                            val isBrat = type == LyricRenderType.BRAT
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .clickable { onRenderTypeChange(type) }
                                    .testTag("style_render_${type.id}"),
                                shape = RoundedCornerShape(14.dp),
                                color = when {
                                    selected && isBrat -> bratGreen
                                    selected -> CyanPulse.copy(alpha = 0.16f)
                                    else -> MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = when {
                                        selected && isBrat -> bratGreen
                                        selected -> CyanPulse
                                        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                                    }
                                )
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = if (isBrat) "brat" else type.label,
                                        fontFamily = if (isBrat) ArchivoNarrowFontFamily else null,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = when {
                                            selected && isBrat -> Color.Black
                                            selected -> CyanPulse
                                            else -> MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                }
                            }
                        }
                    }

                    if (settings.renderType == LyricRenderType.BRAT) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            BratTheme.entries.forEach { theme ->
                                val selected = settings.bratTheme == theme
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clickable { onBratThemeChange(theme) }
                                        .testTag("style_brat_theme_${theme.id}"),
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color(theme.bgHex),
                                    border = BorderStroke(
                                        width = if (selected) 2.5.dp else 1.dp,
                                        color = if (selected) CyanPulse else Color.White.copy(alpha = 0.25f)
                                    )
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = theme.label.lowercase(),
                                            fontFamily = ArchivoNarrowFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(theme.textHex)
                                        )
                                    }
                                }
                            }
                        }

                        LabeledSlider(
                            label = "Low-Res Soft Blur",
                            valueText = "${(settings.bratBlurAmount * 100).roundToInt()}%",
                            value = settings.bratBlurAmount,
                            valueRange = 0f..1f,
                            onValueChange = onBratBlurChange
                        )

                        ToggleRow(
                            title = "Word-by-word reveal",
                            subtitle = "Pop each word in as it plays on LRC.RED TTML tracks.",
                            checked = settings.bratWordByWord,
                            onCheckedChange = onBratWordByWordChange
                        )

                        ToggleRow(
                            title = "Solid Brat cover background",
                            subtitle = "Off keeps touchable scenes & REAndroid visible beneath the lyric card.",
                            checked = settings.bratSolidBackground,
                            onCheckedChange = onBratSolidBgChange
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilledTonalButton(
                                onClick = onSaveBratCard,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("style_save_brat_card"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Download,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "  ${stringResource(R.string.action_save_brat_card)}",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                            Surface(
                                modifier = Modifier
                                    .height(48.dp)
                                    .clickable {
                                        runCatching {
                                            uriHandler.openUri("https://github.com/Jalpan04/brat-text-generator")
                                        }
                                    }
                                    .testTag("open_brat_repo_link"),
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Text(
                                        text = "Source",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = bratGreen
                                    )
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                                        contentDescription = "Open brat-text-generator on GitHub",
                                        tint = bratGreen,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Lyrics Source Provider + lrc.red link
            item {
                StyleSectionCard(
                    title = "Lyrics Provider & LRC.RED",
                    icon = Icons.Outlined.Subtitles
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LyricsProvider.entries.forEach { provider ->
                            val selected = settings.lyricsProvider == provider
                            val accent = if (provider == LyricsProvider.LRC_RED) lrcRedAccent else CyanPulse
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clickable { onProviderChange(provider) }
                                    .testTag("style_provider_${provider.id}"),
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) accent.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                                )
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = provider.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) accent else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clickable {
                                runCatching { uriHandler.openUri("https://lrc.red") }
                            }
                            .testTag("style_open_lrc_red_link"),
                        shape = RoundedCornerShape(12.dp),
                        color = lrcRedAccent.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, lrcRedAccent.copy(alpha = 0.48f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Visit https://lrc.red",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = lrcRedAccent
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                                contentDescription = "Open lrc.red",
                                tint = lrcRedAccent,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            // Typography card
            item {
                StyleSectionCard(
                    title = "Typography",
                    icon = Icons.Outlined.TextFields
                ) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(LyricFontStyle.entries) { font ->
                            val selected = settings.fontStyle == font
                            val composeFamily: FontFamily = when (font) {
                                LyricFontStyle.PLAYFAIR -> PlayfairDisplayFontFamily
                                LyricFontStyle.JAKARTA -> PlusJakartaSansFontFamily
                                LyricFontStyle.SPACE -> SpaceGroteskFontFamily
                                LyricFontStyle.JETBRAINS -> JetBrainsMonoFontFamily
                                LyricFontStyle.NARROW -> ArchivoNarrowFontFamily
                            }
                            Surface(
                                modifier = Modifier
                                    .height(52.dp)
                                    .clickable { onFontStyleChange(font) }
                                    .testTag("font_style_${font.id}"),
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) {
                                    CyanPulse.copy(alpha = 0.16f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) CyanPulse else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                                )
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 14.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = font.label,
                                        fontFamily = composeFamily,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (selected) CyanPulse else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    LabeledSlider(
                        label = "Text Size",
                        valueText = "${settings.textSizeSp.roundToInt()} sp",
                        value = settings.textSizeSp,
                        valueRange = 18f..44f,
                        onValueChange = onTextSizeChange
                    )

                    LabeledSlider(
                        label = "Glow Halo",
                        valueText = "${(settings.glowIntensity * 100).roundToInt()}%",
                        value = settings.glowIntensity,
                        valueRange = 0f..1f,
                        onValueChange = onGlowChange
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Alignment",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            LyricAlign.entries.forEach { align ->
                                val selected = settings.align == align
                                Surface(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clickable { onAlignChange(align) }
                                        .testTag("align_${align.id}"),
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) {
                                        CyanPulse.copy(alpha = 0.18f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    },
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) CyanPulse else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                                    )
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = when (align) {
                                                LyricAlign.LEFT -> Icons.AutoMirrored.Outlined.FormatAlignLeft
                                                LyricAlign.CENTER -> Icons.Outlined.FormatAlignCenter
                                                LyricAlign.RIGHT -> Icons.AutoMirrored.Outlined.FormatAlignRight
                                            },
                                            contentDescription = align.label,
                                            tint = if (selected) CyanPulse else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Stage & Timing card
            item {
                StyleSectionCard(
                    title = "Stage & Timing",
                    icon = Icons.Outlined.TouchApp
                ) {
                    LabeledSlider(
                        label = "Vertical Position",
                        valueText = "${(settings.verticalPosition * 100).roundToInt()}%",
                        value = settings.verticalPosition,
                        valueRange = 0.18f..0.82f,
                        onValueChange = onVerticalPosChange
                    )

                    LabeledSlider(
                        label = "Background Dim",
                        valueText = "${(settings.dimOverlay * 100).roundToInt()}%",
                        value = settings.dimOverlay,
                        valueRange = 0f..0.85f,
                        onValueChange = onDimChange
                    )

                    LabeledSlider(
                        label = "Lyric Timing Offset",
                        valueText = "${"%+.1f".format(settings.lyricOffsetMs / 1000f)}s",
                        value = settings.lyricOffsetMs.toFloat(),
                        valueRange = -5000f..5000f,
                        onValueChange = { onOffsetChange((it / 100f).roundToInt() * 100L) }
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Visible Lines",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(1, 3, 5).forEach { count ->
                                val selected = settings.visibleContextLines == count
                                Surface(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clickable { onContextLinesChange(count) }
                                        .testTag("context_lines_$count"),
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) {
                                        CyanPulse.copy(alpha = 0.18f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    },
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) CyanPulse else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                                    )
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "$count",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = if (selected) CyanPulse else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Touch Effects",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TouchIntensity.entries.forEach { level ->
                                val selected = settings.touchIntensity == level
                                Surface(
                                    modifier = Modifier
                                        .height(48.dp)
                                        .clickable { onTouchIntensityChange(level) }
                                        .testTag("touch_intensity_${level.id}"),
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) {
                                        AmberWarm.copy(alpha = 0.18f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    },
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) AmberWarm else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                                    )
                                ) {
                                    Box(
                                        modifier = Modifier.padding(horizontal = 12.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = level.label,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (selected) AmberWarm else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Performance & Overlay Behavior
            item {
                StyleSectionCard(
                    title = "Overlay & Battery",
                    icon = Icons.Outlined.Speed
                ) {
                    ToggleRow(
                        title = "Auto-hide overlay when paused",
                        subtitle = "Keep REAndroid completely unobstructed while music stops.",
                        checked = settings.overlayAutoHideWhenPaused,
                        onCheckedChange = onAutoHideChange
                    )
                    ToggleRow(
                        title = "Battery Saver (30 FPS)",
                        subtitle = "Lower frame cadence on OLED / older devices.",
                        checked = settings.lowPower30Fps,
                        onCheckedChange = onLowPowerChange
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SystemPermissionShortcut(
                            title = "Overlay Access",
                            status = if (permissions.overlayGranted) "Granted" else "Open Settings",
                            granted = permissions.overlayGranted,
                            icon = Icons.Outlined.Layers,
                            onClick = { WallpaperIntents.openOverlayPermissionSettings(context) },
                            modifier = Modifier.weight(1f)
                        )
                        SystemPermissionShortcut(
                            title = "Media Listener",
                            status = if (permissions.mediaListenerGranted) "Active" else "Open Settings",
                            granted = permissions.mediaListenerGranted,
                            icon = Icons.Outlined.NotificationsActive,
                            onClick = { WallpaperIntents.openNotificationListenerSettings(context) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun StyleSectionCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = CyanPulse,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            content()
        }
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelMedium,
                color = CyanPulse
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = CyanPulse,
                activeTrackColor = CyanPulse,
                inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest
            )
        )
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = CyanPulse
            )
        )
    }
}

@Composable
private fun SystemPermissionShortcut(
    title: String,
    status: String,
    granted: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (granted) {
            SuccessMint.copy(alpha = 0.12f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        border = BorderStroke(
            1.dp,
            if (granted) SuccessMint.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outline
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (granted) SuccessMint else CyanPulse,
                modifier = Modifier.size(18.dp)
            )
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = status,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (granted) SuccessMint else AmberWarm
                )
            }
        }
    }
}
