package com.googlebook.launcher.data

import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.net.Uri
import android.os.Build
import android.os.UserManager
import android.provider.Settings
import com.googlebook.launcher.model.AppCategory
import com.googlebook.launcher.model.InstalledAppInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AppRepository(private val context: Context) {

    private val launcherApps =
        context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps
    private val userManager =
        context.getSystemService(Context.USER_SERVICE) as UserManager
    private val usageStatsManager =
        context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager

    suspend fun loadInstalledApps(): List<InstalledAppInfo> = withContext(Dispatchers.IO) {
        val recentUsageMap = queryRecentUsageMap()
        val selfPkg = context.packageName
        val results = mutableListOf<InstalledAppInfo>()
        val seenKeys = HashSet<String>()

        for (profile in userManager.userProfiles) {
            val activities: List<LauncherActivityInfo> = runCatching {
                launcherApps.getActivityList(null, profile)
            }.getOrDefault(emptyList())

            for (info in activities) {
                val pkg = info.applicationInfo.packageName
                if (pkg == selfPkg) continue
                val key = "$pkg/${info.componentName.className}/${profile.hashCode()}"
                if (!seenKeys.add(key)) continue

                results.add(
                    InstalledAppInfo(
                        packageName = pkg,
                        activityName = info.componentName.className,
                        label = info.label?.toString().orEmpty().ifBlank { pkg },
                        icon = info.getBadgedIcon(0),
                        category = mapAndroidCategory(info.applicationInfo),
                        userHandle = profile,
                        componentName = info.componentName,
                        lastUsedTimestamp = recentUsageMap[pkg] ?: 0L
                    )
                )
            }
        }

        results.sortedBy { it.label.lowercase() }
    }

    fun openAppInfo(packageName: String) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        runCatching { context.startActivity(intent) }
    }

    private fun queryRecentUsageMap(): Map<String, Long> {
        val manager = usageStatsManager ?: return emptyMap()
        val now = System.currentTimeMillis()
        val dayAgo = now - 24L * 60L * 60L * 1000L
        return runCatching {
            manager.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, dayAgo, now)
                ?.associate { it.packageName to it.lastTimeUsed }
                ?: emptyMap()
        }.getOrDefault(emptyMap())
    }

    private fun mapAndroidCategory(appInfo: ApplicationInfo): AppCategory {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            when (appInfo.category) {
                ApplicationInfo.CATEGORY_GAME -> return AppCategory.GAMES
                ApplicationInfo.CATEGORY_AUDIO,
                ApplicationInfo.CATEGORY_VIDEO,
                ApplicationInfo.CATEGORY_IMAGE -> return AppCategory.MEDIA
                ApplicationInfo.CATEGORY_SOCIAL,
                ApplicationInfo.CATEGORY_NEWS -> return AppCategory.COMMUNICATION
                ApplicationInfo.CATEGORY_PRODUCTIVITY -> return AppCategory.PRODUCTIVITY
                ApplicationInfo.CATEGORY_MAPS,
                ApplicationInfo.CATEGORY_ACCESSIBILITY -> return AppCategory.TOOLS
            }
        }

        val pkg = appInfo.packageName.lowercase()
        return when {
            pkg.contains("docs") || pkg.contains("drive") || pkg.contains("office") ||
                pkg.contains("calendar") || pkg.contains("notes") || pkg.contains("keep") ->
                AppCategory.PRODUCTIVITY
            pkg.contains("music") || pkg.contains("spotify") || pkg.contains("youtube") ||
                pkg.contains("video") || pkg.contains("photos") || pkg.contains("gallery") ->
                AppCategory.MEDIA
            pkg.contains("mail") || pkg.contains("chat") || pkg.contains("meet") ||
                pkg.contains("messages") || pkg.contains("whatsapp") || pkg.contains("slack") ->
                AppCategory.COMMUNICATION
            else -> AppCategory.TOOLS
        }
    }
}
