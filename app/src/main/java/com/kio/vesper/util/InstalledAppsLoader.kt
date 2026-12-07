package com.kio.vesper.util

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.kio.vesper.data.InstalledAppItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object InstalledAppsLoader {

    private const val MAX_CACHED_ICONS = 72
    private const val ICON_SIZE_PX = 128

    private val iconCache = object : LruCache<String, ImageBitmap>(MAX_CACHED_ICONS) {}
    private val labelCache = HashMap<String, String>()

    @Volatile
    private var cachedApps: List<InstalledAppItem>? = null

    fun getCachedLaunchableApps(lockedPackages: Set<String>): List<InstalledAppItem>? {
        val snapshot = cachedApps ?: return null
        return snapshot
            .map { item ->
                val locked = lockedPackages.contains(item.packageName)
                if (item.isLocked == locked) item else item.copy(isLocked = locked)
            }
            .sortedWith(
                compareByDescending<InstalledAppItem> { it.isLocked }
                    .thenBy(String.CASE_INSENSITIVE_ORDER) { it.label }
            )
    }

    fun getCachedLabel(packageName: String): String? = synchronized(labelCache) {
        labelCache[packageName]
    }

    fun getCachedIcon(packageName: String): ImageBitmap? = synchronized(iconCache) {
        iconCache.get(packageName)
    }

    fun clearIconCache() = synchronized(iconCache) {
        iconCache.evictAll()
    }

    suspend fun loadLaunchableApps(
        context: Context,
        lockedPackages: Set<String>
    ): List<InstalledAppItem> = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val pm = appContext.packageManager
        val selfPkg = appContext.packageName
        val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }

        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(
                launcherIntent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(launcherIntent, PackageManager.MATCH_ALL)
        }

        val seenPackages = HashSet<String>()
        val items = ArrayList<InstalledAppItem>(resolveInfos.size)

        for (info in resolveInfos) {
            val activityInfo = info.activityInfo ?: continue
            val pkg = activityInfo.packageName ?: continue
            if (pkg == selfPkg || !seenPackages.add(pkg)) continue

            val appInfo = activityInfo.applicationInfo
            val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 &&
                (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0
            val label = info.loadLabel(pm)?.toString()?.takeIf { it.isNotBlank() } ?: pkg

            items.add(
                InstalledAppItem(
                    packageName = pkg,
                    label = label,
                    isSystemApp = isSystem,
                    isLocked = lockedPackages.contains(pkg)
                )
            )
        }

        items.sortWith(compareByDescending<InstalledAppItem> { it.isLocked }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.label })
        synchronized(labelCache) {
            for (i in 0 until items.size) {
                val item = items[i]
                labelCache[item.packageName] = item.label
            }
        }
        cachedApps = items
        items
    }

    suspend fun warmLaunchableApps(context: Context, lockedPackages: Set<String>) {
        val items = loadLaunchableApps(context, lockedPackages)
        val appContext = context.applicationContext
        withContext(Dispatchers.IO) {
            val pm = appContext.packageManager
            val topCount = minOf(items.size, 12)
            for (i in 0 until topCount) {
                cacheAppIconSync(pm, items[i].packageName)
            }
        }
    }

    suspend fun prewarmLockedPackages(context: Context, lockedPackages: Set<String>) {
        if (lockedPackages.isEmpty()) return
        val appContext = context.applicationContext
        withContext(Dispatchers.IO) {
            val pm = appContext.packageManager
            for (pkg in lockedPackages) {
                getAppLabel(appContext, pkg)
                cacheAppIconSync(pm, pkg)
            }
        }
    }

    private fun cacheAppIconSync(pm: PackageManager, pkg: String): ImageBitmap? {
        getCachedIcon(pkg)?.let { return it }
        return runCatching {
            val drawable = pm.getApplicationIcon(pkg)
            val bitmap = drawableToBitmap(drawable, ICON_SIZE_PX)
            val imageBitmap = bitmap.asImageBitmap()
            imageBitmap.prepareToDraw()
            synchronized(iconCache) {
                iconCache.put(pkg, imageBitmap)
            }
            imageBitmap
        }.getOrNull()
    }

    suspend fun loadAppIcon(context: Context, packageName: String): ImageBitmap? {
        getCachedIcon(packageName)?.let { return it }
        val appContext = context.applicationContext
        return withContext(Dispatchers.IO) {
            runCatching {
                val drawable = appContext.packageManager.getApplicationIcon(packageName)
                val bitmap = drawableToBitmap(drawable, ICON_SIZE_PX)
                val imageBitmap = bitmap.asImageBitmap()
                imageBitmap.prepareToDraw()
                synchronized(iconCache) {
                    iconCache.put(packageName, imageBitmap)
                }
                imageBitmap
            }.getOrNull()
        }
    }

    suspend fun loadAppLabel(context: Context, packageName: String): String {
        getCachedLabel(packageName)?.let { return it }
        return withContext(Dispatchers.IO) {
            getAppLabel(context, packageName)
        }
    }

    fun getAppLabel(context: Context, packageName: String): String {
        getCachedLabel(packageName)?.let { return it }
        val appContext = context.applicationContext
        val resolved = runCatching {
            val pm = appContext.packageManager
            val appInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(packageName, 0)
            }
            pm.getApplicationLabel(appInfo).toString()
        }.getOrDefault(packageName)
        synchronized(labelCache) {
            labelCache[packageName] = resolved
        }
        return resolved
    }

    private fun drawableToBitmap(drawable: Drawable, sizePx: Int): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            val bmp = drawable.bitmap
            if (bmp.width == sizePx && bmp.height == sizePx) {
                return bmp
            }
            if (bmp.width > 0 && bmp.height > 0 && bmp.width <= sizePx && bmp.height <= sizePx) {
                return bmp
            }
            if (bmp.width > sizePx || bmp.height > sizePx) {
                return Bitmap.createScaledBitmap(bmp, sizePx, sizePx, true)
            }
        }
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, sizePx, sizePx)
        drawable.draw(canvas)
        return bitmap
    }
}
