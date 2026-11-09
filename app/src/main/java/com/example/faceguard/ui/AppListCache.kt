package com.example.faceguard.ui

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import com.example.faceguard.core.Prefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class AppItem(val pkg: String, val label: String)

object AppListCache {
    private val iconCache = LruCache<String, ImageBitmap>(200)
    private val cacheScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    var cachedApps: List<AppItem>? = null
        private set

    @Volatile
    var protectedPkgsCache: Set<String>? = null
        private set

    fun getProtectedPkgs(): Set<String> {
        val cached = protectedPkgsCache
        if (cached != null) return cached
        val fromPrefs = Prefs.protectedPkgs
        protectedPkgsCache = fromPrefs
        return fromPrefs
    }

    fun setProtectedPkgs(newPkgs: Set<String>) {
        protectedPkgsCache = newPkgs
        cacheScope.launch {
            Prefs.protectedPkgs = newPkgs
        }
    }

    suspend fun getOrLoadApps(ctx: Context): List<AppItem> {
        cachedApps?.let { return it }
        return withContext(Dispatchers.IO) {
            val pm = ctx.packageManager
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val activities = pm.queryIntentActivities(intent, 0)
            val list = activities.asSequence()
                .filter { it.activityInfo.packageName != ctx.packageName }
                .map { ri ->
                    val pkg = ri.activityInfo.packageName
                    val label = ri.loadLabel(pm).toString()
                    AppItem(pkg, label)
                }
                .distinctBy { it.pkg }
                .sortedBy { it.label.lowercase() }
                .toList()
            cachedApps = list

            // Pre-warm icon cache in background
            cacheScope.launch {
                for (item in list) {
                    if (iconCache.get(item.pkg) == null) {
                        try {
                            val d = pm.getApplicationIcon(item.pkg)
                            val bmp = d.toBitmap(72, 72).asImageBitmap()
                            iconCache.put(item.pkg, bmp)
                        } catch (_: Exception) {}
                    }
                }
            }

            list
        }
    }

    fun getIcon(pkg: String): ImageBitmap? {
        return iconCache.get(pkg)
    }

    suspend fun loadIcon(pm: PackageManager, pkg: String): ImageBitmap? {
        iconCache.get(pkg)?.let { return it }
        return withContext(Dispatchers.IO) {
            try {
                val d = pm.getApplicationIcon(pkg)
                val bmp = d.toBitmap(72, 72).asImageBitmap()
                iconCache.put(pkg, bmp)
                bmp
            } catch (e: Exception) {
                null
            }
        }
    }
}
