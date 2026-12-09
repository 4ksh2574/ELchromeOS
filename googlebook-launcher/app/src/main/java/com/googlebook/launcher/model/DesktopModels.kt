package com.googlebook.launcher.model

import android.content.ComponentName
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.UserHandle

enum class AppCategory(val label: String) {
    ALL("All"),
    PRODUCTIVITY("Productivity"),
    MEDIA("Media"),
    COMMUNICATION("Communication"),
    GAMES("Games"),
    TOOLS("Tools")
}

data class InstalledAppInfo(
    val packageName: String,
    val activityName: String,
    val label: String,
    val icon: Drawable,
    val category: AppCategory,
    val userHandle: UserHandle,
    val componentName: ComponentName,
    val lastUsedTimestamp: Long = 0L
)

enum class WindowSnapState {
    FLOATING,
    LEFT_HALF,
    RIGHT_HALF,
    MAXIMIZED,
    MINIMIZED
}

data class DesktopWindowRecord(
    val id: String,
    val packageName: String,
    val activityName: String,
    val label: String,
    val boundsPx: Rect,
    val snapState: WindowSnapState = WindowSnapState.FLOATING,
    val isFocused: Boolean = true,
    val launchedAt: Long = System.currentTimeMillis()
)

data class GridCellPosition(
    val col: Int,
    val row: Int,
    val colSpan: Int,
    val rowSpan: Int
)

sealed interface DesktopGridItem {
    val id: String
    val cell: GridCellPosition

    data class NativeAppWidget(
        override val id: String,
        val appWidgetId: Int,
        val providerPackage: String,
        val providerClass: String,
        val label: String,
        override val cell: GridCellPosition
    ) : DesktopGridItem

    data class GenerativeWidget(
        override val id: String,
        val spec: GenerativeWidgetSpec,
        override val cell: GridCellPosition
    ) : DesktopGridItem

    data class AppShortcut(
        override val id: String,
        val packageName: String,
        val activityName: String,
        val label: String,
        override val cell: GridCellPosition
    ) : DesktopGridItem
}

data class RecentMediaItem(
    val id: Long,
    val displayName: String,
    val mimeType: String,
    val uri: Uri,
    val dateModifiedSec: Long
)

data class ClipboardEntry(
    val id: String,
    val text: String,
    val timestamp: Long
)

data class SystemStatusState(
    val batteryPercent: Int = 100,
    val isCharging: Boolean = false,
    val wifiConnected: Boolean = false,
    val wifiSsid: String = "Wi-Fi",
    val bluetoothEnabled: Boolean = false,
    val doNotDisturb: Boolean = false,
    val brightnessFraction: Float = 0.75f,
    val volumeFraction: Float = 0.60f,
    val canWriteSettings: Boolean = false,
    val freeformEnabled: Boolean = false,
    val hasOverlayPermission: Boolean = false,
    val hasUsageStatsPermission: Boolean = false,
    val hasAudioPermission: Boolean = false
)

enum class QuickInsertTab(val title: String) {
    SEARCH("Universal"),
    CLIPBOARD("Clipboard"),
    EMOJI("Emoji"),
    FILES("Files"),
    RAMBLER("Rambler")
}
