package com.googlebook.launcher.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.googlebook.launcher.model.DesktopWindowRecord
import com.googlebook.launcher.model.InstalledAppInfo
import com.googlebook.launcher.model.SystemStatusState
import com.googlebook.launcher.model.WindowSnapState
import com.googlebook.launcher.ui.theme.GlowbarSpectrum
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BottomShelf(
    installedApps: List<InstalledAppInfo>,
    pinnedPackages: List<String>,
    runningWindows: List<DesktopWindowRecord>,
    systemStatus: SystemStatusState,
    isAppDrawerOpen: Boolean,
    isQuickInsertOpen: Boolean,
    isQuickSettingsOpen: Boolean,
    onToggleAppDrawer: () -> Unit,
    onToggleQuickInsert: () -> Unit,
    onToggleQuickSettings: () -> Unit,
    onActivateMagicPointer: () -> Unit,
    onLaunchApp: (InstalledAppInfo, WindowSnapState) -> Unit,
    onWindowAction: (String, WindowSnapState) -> Unit,
    onCloseWindowRecord: (String) -> Unit,
    onTogglePin: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var timeText by remember { mutableStateOf("") }
    var dateText by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        val timeFmt = SimpleDateFormat("h:mm a", Locale.getDefault())
        val dateFmt = SimpleDateFormat("EEE, MMM d", Locale.getDefault())
        while (true) {
            val now = Date()
            timeText = timeFmt.format(now)
            dateText = dateFmt.format(now)
            delay(15_000)
        }
    }

    val shelfApps = remember(installedApps, pinnedPackages, runningWindows) {
        val pinnedList = pinnedPackages.mapNotNull { pkg ->
            installedApps.firstOrNull { it.packageName == pkg }
        }
        val runningUnpinned = runningWindows.mapNotNull { win ->
            if (win.packageName in pinnedPackages) null
            else installedApps.firstOrNull { it.packageName == win.packageName }
        }
        pinnedList + runningUnpinned
    }

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.90f),
        tonalElevation = 10.dp,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .height(62.dp)
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                shape = RoundedCornerShape(28.dp)
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Left: G-Launcher Button + Quick Insert Universal Search Pill
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (isAppDrawerOpen) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    modifier = Modifier
                        .size(44.dp)
                        .border(
                            width = 1.5.dp,
                            brush = Brush.linearGradient(GlowbarSpectrum),
                            shape = CircleShape
                        )
                        .clip(CircleShape)
                        .clickable { onToggleAppDrawer() }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Apps,
                            contentDescription = "App Drawer",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (isQuickInsertOpen) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    modifier = Modifier
                        .height(42.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { onToggleQuickInsert() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Quick Insert",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Quick Insert",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Center: Pinned & Running App Shelf Icons with Taskbar Window Indicators
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp)
                    .horizontalScroll(rememberScrollState())
            ) {
                shelfApps.forEach { app ->
                    val windowRecord = runningWindows.firstOrNull { it.packageName == app.packageName }
                    val isPinned = app.packageName in pinnedPackages
                    var menuExpanded by remember { mutableStateOf(false) }

                    Box(contentAlignment = Alignment.Center) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    if (windowRecord?.isFocused == true) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                    } else {
                                        MaterialTheme.colorScheme.surface.copy(alpha = 0f)
                                    }
                                )
                                .combinedClickable(
                                    onClick = { onLaunchApp(app, WindowSnapState.FLOATING) },
                                    onLongClick = { menuExpanded = true }
                                )
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            AppDrawableIcon(
                                drawable = app.icon,
                                contentDescription = app.label,
                                modifier = Modifier.size(34.dp)
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Box(
                                modifier = Modifier
                                    .width(
                                        when {
                                            windowRecord?.isFocused == true -> 18.dp
                                            windowRecord != null -> 10.dp
                                            else -> 4.dp
                                        }
                                    )
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(
                                        when {
                                            windowRecord != null -> MaterialTheme.colorScheme.primary
                                            else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                                        }
                                    )
                            )
                        }

                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Open Floating Window") },
                                onClick = {
                                    menuExpanded = false
                                    onLaunchApp(app, WindowSnapState.FLOATING)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Snap Left Half") },
                                onClick = {
                                    menuExpanded = false
                                    if (windowRecord != null) {
                                        onWindowAction(windowRecord.id, WindowSnapState.LEFT_HALF)
                                    } else {
                                        onLaunchApp(app, WindowSnapState.LEFT_HALF)
                                    }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Snap Right Half") },
                                onClick = {
                                    menuExpanded = false
                                    if (windowRecord != null) {
                                        onWindowAction(windowRecord.id, WindowSnapState.RIGHT_HALF)
                                    } else {
                                        onLaunchApp(app, WindowSnapState.RIGHT_HALF)
                                    }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Maximize") },
                                onClick = {
                                    menuExpanded = false
                                    if (windowRecord != null) {
                                        onWindowAction(windowRecord.id, WindowSnapState.MAXIMIZED)
                                    } else {
                                        onLaunchApp(app, WindowSnapState.MAXIMIZED)
                                    }
                                }
                            )
                            if (windowRecord != null) {
                                DropdownMenuItem(
                                    text = { Text("Minimize to Shelf") },
                                    onClick = {
                                        menuExpanded = false
                                        onWindowAction(windowRecord.id, WindowSnapState.MINIMIZED)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Remove Task Indicator") },
                                    onClick = {
                                        menuExpanded = false
                                        onCloseWindowRecord(windowRecord.id)
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text(if (isPinned) "Unpin from Shelf" else "Pin to Shelf") },
                                onClick = {
                                    menuExpanded = false
                                    onTogglePin(app.packageName)
                                }
                            )
                        }
                    }
                }
            }

            // Right: Magic Pointer Trigger + System Status / Quick Settings Pill
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .clickable { onActivateMagicPointer() }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "Magic Pointer",
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (isQuickSettingsOpen) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    modifier = Modifier
                        .height(42.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { onToggleQuickSettings() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (systemStatus.wifiConnected) Icons.Rounded.Wifi else Icons.Rounded.WifiOff,
                            contentDescription = "Wi-Fi",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(16.dp)
                        )
                        if (systemStatus.bluetoothEnabled) {
                            Icon(
                                imageVector = Icons.Rounded.Bluetooth,
                                contentDescription = "Bluetooth",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (systemStatus.isCharging) {
                                    Icons.Rounded.BatteryChargingFull
                                } else {
                                    Icons.Rounded.BatteryFull
                                },
                                contentDescription = "Battery",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "${systemStatus.batteryPercent}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = timeText,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = dateText,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
