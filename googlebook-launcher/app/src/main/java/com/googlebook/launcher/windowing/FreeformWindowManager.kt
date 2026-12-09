package com.googlebook.launcher.windowing

import android.app.ActivityOptions
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.os.UserHandle
import android.provider.Settings
import android.util.DisplayMetrics
import android.view.WindowManager
import com.googlebook.launcher.model.DesktopWindowRecord
import com.googlebook.launcher.model.InstalledAppInfo
import com.googlebook.launcher.model.WindowSnapState
import java.util.UUID

data class FreeformEnvironmentStatus(
    val hasFreeformFeature: Boolean,
    val enableFreeformSupportFlag: Boolean,
    val forceResizableActivitiesFlag: Boolean,
    val desktopModeSupported: Boolean
) {
    val isReadyForFreeform: Boolean
        get() = hasFreeformFeature || enableFreeformSupportFlag
}

data class LaunchResult(
    val success: Boolean,
    val windowRecord: DesktopWindowRecord?,
    val diagnosticMessage: String? = null
)

class FreeformWindowManager(private val context: Context) {

    companion object {
        // WindowConfiguration.WINDOWING_MODE_FREEFORM = 5 in AOSP
        private const val WINDOWING_MODE_FREEFORM = 5
        private const val WINDOWING_MODE_FULLSCREEN = 1
        private const val SHELF_RESERVE_DP = 76
        private const val WINDOW_CASCADE_OFFSET_PX = 42
    }

    private val launcherApps =
        context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps
    private val windowManager =
        context.getSystemService(Context.WINDOW_SERVICE) as WindowManager

    private var cascadeIndex = 0

    fun inspectEnvironment(): FreeformEnvironmentStatus {
        val pm = context.packageManager
        val hasFreeformFeature =
            pm.hasSystemFeature(PackageManager.FEATURE_FREEFORM_WINDOW_MANAGEMENT) ||
                pm.hasSystemFeature("android.software.freeform_window_management")
        val hasPcFeature = pm.hasSystemFeature(PackageManager.FEATURE_PC)

        val cr = context.contentResolver
        val freeformFlag = runCatching {
            Settings.Global.getInt(cr, "enable_freeform_support", 0) == 1
        }.getOrDefault(false)

        val forceResizableFlag = runCatching {
            Settings.Global.getInt(cr, "force_resizable_activities", 0) == 1
        }.getOrDefault(false)

        return FreeformEnvironmentStatus(
            hasFreeformFeature = hasFreeformFeature,
            enableFreeformSupportFlag = freeformFlag,
            forceResizableActivitiesFlag = forceResizableFlag,
            desktopModeSupported = hasPcFeature || Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM
        )
    }

    fun computeWorkspaceBoundsPx(): Rect {
        val density = context.resources.displayMetrics.density
        val shelfPx = (SHELF_RESERVE_DP * density).toInt()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val metrics = windowManager.currentWindowMetrics
            val b = metrics.bounds
            val cutout = metrics.windowInsets.getInsetsIgnoringVisibility(
                android.view.WindowInsets.Type.displayCutout()
            )
            Rect(
                cutout.left,
                cutout.top,
                (b.width() - cutout.right).coerceAtLeast(cutout.left + 480),
                (b.height() - shelfPx).coerceAtLeast(cutout.top + 360)
            )
        } else {
            val dm = DisplayMetrics()
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.getRealMetrics(dm)
            Rect(0, 0, dm.widthPixels, (dm.heightPixels - shelfPx).coerceAtLeast(360))
        }
    }

    fun computeBoundsForSnap(snapState: WindowSnapState): Rect {
        val ws = computeWorkspaceBoundsPx()
        val w = ws.width()
        val h = ws.height()
        val pad = (18 * context.resources.displayMetrics.density).toInt()

        return when (snapState) {
            WindowSnapState.MAXIMIZED -> Rect(
                ws.left + pad / 2,
                ws.top + pad / 2,
                ws.right - pad / 2,
                ws.bottom - pad / 2
            )
            WindowSnapState.LEFT_HALF -> Rect(
                ws.left + pad / 2,
                ws.top + pad / 2,
                ws.left + w / 2 - pad / 4,
                ws.bottom - pad / 2
            )
            WindowSnapState.RIGHT_HALF -> Rect(
                ws.left + w / 2 + pad / 4,
                ws.top + pad / 2,
                ws.right - pad / 2,
                ws.bottom - pad / 2
            )
            WindowSnapState.FLOATING, WindowSnapState.MINIMIZED -> {
                val maxW = (w - pad * 2).coerceAtLeast(320)
                val maxH = (h - pad * 2).coerceAtLeast(240)
                val winW = (w * 0.56f).toInt().coerceIn(320.coerceAtMost(maxW), maxW)
                val winH = (h * 0.78f).toInt().coerceIn(240.coerceAtMost(maxH), maxH)
                val maxCascadeX = (w - winW - pad * 2).coerceAtLeast(0)
                val maxCascadeY = (h - winH - pad * 2).coerceAtLeast(0)
                val step = (cascadeIndex++ % 5) * WINDOW_CASCADE_OFFSET_PX
                val left = ws.left + (pad * 2 + step).coerceAtMost(pad + maxCascadeX)
                val top = ws.top + (pad * 2 + step / 2).coerceAtMost(pad + maxCascadeY)
                Rect(
                    left,
                    top,
                    (left + winW).coerceAtMost(ws.right - pad),
                    (top + winH).coerceAtMost(ws.bottom - pad)
                )
            }
        }
    }

    fun launchAppInFreeform(
        app: InstalledAppInfo,
        snapState: WindowSnapState = WindowSnapState.FLOATING,
        customBounds: Rect? = null
    ): LaunchResult {
        val bounds = customBounds ?: computeBoundsForSnap(snapState)
        val env = inspectEnvironment()
        val displayId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            context.display?.displayId ?: 0
        } else {
            0
        }

        val options = buildFreeformActivityOptions(
            bounds = bounds,
            displayId = displayId,
            windowingMode = if (snapState == WindowSnapState.MAXIMIZED && !env.isReadyForFreeform) {
                WINDOWING_MODE_FULLSCREEN
            } else {
                WINDOWING_MODE_FREEFORM
            }
        )

        val record = DesktopWindowRecord(
            id = UUID.randomUUID().toString(),
            packageName = app.packageName,
            activityName = app.activityName,
            label = app.label,
            boundsPx = bounds,
            snapState = snapState,
            isFocused = true
        )

        return try {
            if (app.userHandle == Process.myUserHandle()) {
                val launchIntent = Intent(Intent.ACTION_MAIN).apply {
                    addCategory(Intent.CATEGORY_LAUNCHER)
                    component = app.componentName
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED or
                        Intent.FLAG_ACTIVITY_MULTIPLE_TASK
                    if (snapState == WindowSnapState.LEFT_HALF || snapState == WindowSnapState.RIGHT_HALF) {
                        addFlags(Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT)
                    }
                }
                context.startActivity(launchIntent, options.toBundle())
            } else {
                launcherApps.startMainActivity(
                    app.componentName,
                    app.userHandle,
                    bounds,
                    options.toBundle()
                )
            }

            val warning = if (!env.isReadyForFreeform) {
                "Launched with freeform bounds, but Developer Options > Enable freeform windows is off on this ROM."
            } else null

            LaunchResult(success = true, windowRecord = record, diagnosticMessage = warning)
        } catch (ex: SecurityException) {
            // Retry via LauncherApps without custom flags if OEM blocks cross-task flags
            fallbackLauncherStart(app.componentName, app.userHandle, bounds, options.toBundle(), record, ex.message)
        } catch (ex: ActivityNotFoundException) {
            LaunchResult(success = false, windowRecord = null, diagnosticMessage = "Activity not found: ${ex.message}")
        } catch (ex: Exception) {
            LaunchResult(success = false, windowRecord = null, diagnosticMessage = ex.message ?: "Launch failed")
        }
    }

    fun repositionExistingWindow(
        window: DesktopWindowRecord,
        app: InstalledAppInfo?,
        targetSnap: WindowSnapState
    ): DesktopWindowRecord? {
        val newBounds = computeBoundsForSnap(targetSnap)
        if (app != null && targetSnap != WindowSnapState.MINIMIZED) {
            val options = buildFreeformActivityOptions(
                bounds = newBounds,
                displayId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    context.display?.displayId ?: 0
                } else 0,
                windowingMode = WINDOWING_MODE_FREEFORM
            )
            runCatching {
                val intent = Intent(Intent.ACTION_MAIN).apply {
                    addCategory(Intent.CATEGORY_LAUNCHER)
                    component = app.componentName
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                    if (targetSnap == WindowSnapState.LEFT_HALF || targetSnap == WindowSnapState.RIGHT_HALF) {
                        addFlags(Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT)
                    }
                }
                context.startActivity(intent, options.toBundle())
            }
        }
        return window.copy(
            boundsPx = newBounds,
            snapState = targetSnap,
            isFocused = targetSnap != WindowSnapState.MINIMIZED
        )
    }

    fun bringHomeToFront() {
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
        }
        runCatching { context.startActivity(homeIntent) }
    }

    fun openDeveloperOptions() {
        val intent = Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        runCatching { context.startActivity(intent) }.onFailure {
            val fallback = Intent(Settings.ACTION_SETTINGS).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            runCatching { context.startActivity(fallback) }
        }
    }

    fun getAdbEnableCommands(): List<String> = listOf(
        "adb shell settings put global enable_freeform_support 1",
        "adb shell settings put global force_resizable_activities 1",
        "adb shell settings put global enable_non_resizable_multi_window 1",
        "adb shell appops set ${context.packageName} BIND_APPWIDGET allow",
        "adb shell appops set ${context.packageName} SYSTEM_ALERT_WINDOW allow"
    )

    private fun buildFreeformActivityOptions(
        bounds: Rect,
        displayId: Int,
        windowingMode: Int
    ): ActivityOptions {
        val options = ActivityOptions.makeBasic()
        options.setLaunchBounds(bounds)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            options.launchDisplayId = displayId
        }
        // Reflective invocation of @hide ActivityOptions.setLaunchWindowingMode(int)
        // so the project compiles cleanly against public compileSdk 35 while activating
        // WINDOWING_MODE_FREEFORM (5) on Android 11-16+.
        runCatching {
            val method = ActivityOptions::class.java.getMethod(
                "setLaunchWindowingMode",
                Int::class.javaPrimitiveType
            )
            method.invoke(options, windowingMode)
        }
        return options
    }

    private fun fallbackLauncherStart(
        componentName: ComponentName,
        userHandle: UserHandle,
        bounds: Rect,
        bundle: Bundle,
        record: DesktopWindowRecord,
        reason: String?
    ): LaunchResult {
        return try {
            launcherApps.startMainActivity(componentName, userHandle, bounds, bundle)
            LaunchResult(success = true, windowRecord = record, diagnosticMessage = reason)
        } catch (ex: Exception) {
            LaunchResult(success = false, windowRecord = null, diagnosticMessage = ex.message)
        }
    }
}
