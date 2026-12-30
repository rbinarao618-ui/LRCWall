package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.MainViewModel
import com.example.ui.screens.LyricsScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.screens.StyleScreen
import com.example.ui.screens.WallsScreen
import com.example.ui.theme.CyanPulse
import com.example.ui.theme.LyricWallTheme

const val ROUTE_STUDIO = "studio"
const val ROUTE_LYRICS = "lyrics"
const val ROUTE_WALLS = "walls"
const val ROUTE_STYLE = "style"

private data class NavDestination(
    val route: String,
    val labelRes: Int,
    val icon: ImageVector,
    val selectedIcon: ImageVector
)

private val Destinations = listOf(
    NavDestination(ROUTE_STUDIO, R.string.nav_studio, Icons.Outlined.AutoAwesome, Icons.Rounded.AutoAwesome),
    NavDestination(ROUTE_LYRICS, R.string.nav_lyrics, Icons.Outlined.LibraryMusic, Icons.Rounded.LibraryMusic),
    NavDestination(ROUTE_WALLS, R.string.nav_walls, Icons.Outlined.Wallpaper, Icons.Rounded.Wallpaper),
    NavDestination(ROUTE_STYLE, R.string.nav_style, Icons.Outlined.Tune, Icons.Rounded.Tune)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            LyricWallTheme {
                LyricWallRoot()
            }
        }
    }
}

@Composable
private fun LyricWallRoot(vm: MainViewModel = viewModel()) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route ?: ROUTE_STUDIO

    val settings by vm.settings.collectAsStateWithLifecycle()
    val activeTrack by vm.activeTrack.collectAsStateWithLifecycle()
    val playback by vm.playback.collectAsStateWithLifecycle()
    val liveLineState by vm.liveLineState.collectAsStateWithLifecycle()
    val positionMs by vm.tickerPositionMs.collectAsStateWithLifecycle()
    val isOverlayRunning by vm.isOverlayRunning.collectAsStateWithLifecycle()
    val permissions by vm.permissions.collectAsStateWithLifecycle()
    val cachedTracks by vm.cachedTracks.collectAsStateWithLifecycle()
    val searchQuery by vm.searchQuery.collectAsStateWithLifecycle()
    val syncedOnly by vm.syncedOnly.collectAsStateWithLifecycle()
    val searchState by vm.searchState.collectAsStateWithLifecycle()
    val inspectingTrack by vm.inspectingTrack.collectAsStateWithLifecycle()
    val externalWallpapers by vm.externalWallpapers.collectAsStateWithLifecycle()
    val isScanningWallpapers by vm.isScanningWallpapers.collectAsStateWithLifecycle()
    val statusMessage by vm.statusMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                vm.refreshPermissions()
                vm.scanExternalWallpapers()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(statusMessage) {
        statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            vm.clearStatusMessage()
        }
    }

    fun navigateTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        tonalElevation = 2.dp
                    ) {
                        Destinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTab(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.icon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(dest.labelRes),
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                    selectedTextColor = CyanPulse,
                                    indicatorColor = CyanPulse,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag("nav_${dest.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.windowInsetsPadding(WindowInsets(0, 0, 0, 0))
                    ) {
                        Destinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTab(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.icon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                    selectedTextColor = CyanPulse,
                                    indicatorColor = CyanPulse
                                )
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = ROUTE_STUDIO,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(ROUTE_STUDIO) {
                        StudioScreen(
                            settings = settings,
                            activeTrack = activeTrack,
                            playback = playback,
                            liveLineState = liveLineState,
                            positionMs = positionMs,
                            isOverlayRunning = isOverlayRunning,
                            permissions = permissions,
                            onModeChange = vm::setMode,
                            onRenderTypeChange = vm::setRenderType,
                            onBratThemeChange = vm::setBratTheme,
                            onSaveBratCard = vm::saveCurrentBratCard,
                            onBackdropSelect = vm::setBackdrop,
                            onToggleOverlay = vm::toggleOverlayService,
                            onTogglePlayPause = vm::togglePlayPause,
                            onSeek = vm::seekTo,
                            onOffsetAdjust = vm::adjustOffsetMs,
                            onRefreshLyrics = vm::refreshCurrentTrackLyrics,
                            onNavigateToLyrics = { navigateTab(ROUTE_LYRICS) },
                            onNavigateToWalls = { navigateTab(ROUTE_WALLS) }
                        )
                    }
                    composable(ROUTE_LYRICS) {
                        LyricsScreen(
                            searchQuery = searchQuery,
                            syncedOnly = syncedOnly,
                            lyricsProvider = settings.lyricsProvider,
                            searchState = searchState,
                            cachedTracks = cachedTracks,
                            activeTrackId = activeTrack?.id,
                            inspectingTrack = inspectingTrack,
                            positionMs = positionMs,
                            onSearchQueryChange = vm::onSearchQueryChange,
                            onToggleSyncedOnly = vm::toggleSyncedOnly,
                            onProviderChange = vm::setLyricsProvider,
                            onPerformSearch = { vm.performSearch() },
                            onUseTrack = { track ->
                                vm.useTrackOnWallpaper(track, startPlaying = true)
                                navigateTab(ROUTE_STUDIO)
                            },
                            onInspectTrack = vm::inspectTrack,
                            onDeleteTrack = vm::deleteCachedTrack,
                            onSaveCustomLrc = { t, a, b ->
                                vm.saveCustomLyrics(t, a, b)
                                navigateTab(ROUTE_STUDIO)
                            },
                            onSeekToLine = vm::seekTo
                        )
                    }
                    composable(ROUTE_WALLS) {
                        WallsScreen(
                            settings = settings,
                            externalWallpapers = externalWallpapers,
                            isScanning = isScanningWallpapers,
                            onRescanWallpapers = vm::scanExternalWallpapers,
                            onLaunchExternal = vm::selectAndLaunchExternalWallpaper,
                            onLayerLyricsOver = vm::layerLyricsOverExternal,
                            onSelectBackdrop = { backdrop ->
                                vm.setBackdrop(backdrop)
                                navigateTab(ROUTE_STUDIO)
                            },
                            onCustomPhotoSelected = { uri ->
                                vm.setCustomPhotoUri(uri)
                                navigateTab(ROUTE_STUDIO)
                            }
                        )
                    }
                    composable(ROUTE_STYLE) {
                        StyleScreen(
                            settings = settings,
                            activeTrack = activeTrack,
                            positionMs = positionMs,
                            isPlaying = playback.isPlaying,
                            permissions = permissions,
                            onRenderTypeChange = vm::setRenderType,
                            onBratThemeChange = vm::setBratTheme,
                            onBratBlurChange = vm::setBratBlur,
                            onBratWordByWordChange = vm::setBratWordByWord,
                            onBratSolidBgChange = vm::setBratSolidBackground,
                            onSaveBratCard = vm::saveCurrentBratCard,
                            onProviderChange = vm::setLyricsProvider,
                            onFontStyleChange = vm::setFontStyle,
                            onTextSizeChange = vm::setTextSize,
                            onVerticalPosChange = vm::setVerticalPosition,
                            onAlignChange = vm::setAlign,
                            onContextLinesChange = vm::setVisibleContextLines,
                            onGlowChange = vm::setGlowIntensity,
                            onDimChange = vm::setDimOverlay,
                            onTouchIntensityChange = vm::setTouchIntensity,
                            onOffsetChange = vm::setOffsetMs,
                            onLowPowerChange = vm::setLowPower30Fps,
                            onAutoHideChange = vm::setOverlayAutoHide
                        )
                    }
                }
            }
        }
    }
}
