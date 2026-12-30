package com.example.data.repository

import android.app.WallpaperInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.service.wallpaper.WallpaperService
import com.example.model.ExternalWallpaperInfo
import com.example.service.LyricLiveWallpaperService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class ExternalWallpaperRepository(private val context: Context) {

    suspend fun queryInstalledLiveWallpapers(): List<ExternalWallpaperInfo> =
        withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val intent = Intent(WallpaperService.SERVICE_INTERFACE)
            val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentServices(
                    intent,
                    PackageManager.ResolveInfoFlags.of(PackageManager.GET_META_DATA.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentServices(intent, PackageManager.GET_META_DATA)
            }

            val ownClass = LyricLiveWallpaperService::class.java.name
            val keywords = listOf(
                "reandroid", "reborn", "phasebeam", "phase beam",
                "nexus", "galax", "water", "microbes", "holo",
                "lwp", "livewallpaper", "live wallpaper"
            )

            resolved
                .filter { info ->
                    val si = info.serviceInfo ?: return@filter false
                    !(si.packageName == context.packageName && si.name == ownClass)
                }
                .mapNotNull { info ->
                    val si = info.serviceInfo ?: return@mapNotNull null
                    val label = runCatching { info.loadLabel(pm).toString() }
                        .getOrDefault(si.name.substringAfterLast('.'))
                    val icon = runCatching { info.loadIcon(pm) }.getOrNull()
                    val desc = runCatching {
                        val wpInfo = WallpaperInfo(context, info)
                        wpInfo.loadDescription(pm)?.toString()
                    }.getOrNull()

                    val combined = "${si.packageName} $label ${desc.orEmpty()}".lowercase()
                    val isReAndroidOrClassic = keywords.any { combined.contains(it) }

                    ExternalWallpaperInfo(
                        componentName = ComponentName(si.packageName, si.name),
                        label = label,
                        packageName = si.packageName,
                        description = desc,
                        icon = icon,
                        isReAndroidOrClassic = isReAndroidOrClassic
                    )
                }
                .sortedWith(
                    compareByDescending<ExternalWallpaperInfo> { it.isReAndroidOrClassic }
                        .thenBy { it.label.lowercase() }
                )
        }
}
