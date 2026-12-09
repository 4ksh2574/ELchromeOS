package com.googlebook.launcher.ui.components

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.os.Bundle
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.googlebook.launcher.model.DesktopGridItem
import com.googlebook.launcher.model.InstalledAppInfo
import com.googlebook.launcher.ui.theme.GbMotion
import kotlin.math.roundToInt

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DesktopWidgetCanvas(
    gridCols: Int,
    gridRows: Int,
    gridItems: List<DesktopGridItem>,
    installedApps: List<InstalledAppInfo>,
    isEditMode: Boolean,
    appWidgetHost: AppWidgetHost,
    appWidgetManager: AppWidgetManager,
    onMoveItem: (String, Int, Int) -> Unit,
    onResizeItem: (String, Int, Int) -> Unit,
    onRemoveItem: (String) -> Unit,
    onToggleChecklistItem: (String, Int) -> Unit,
    onLaunchShortcut: (InstalledAppInfo) -> Unit,
    onOpenCreateWidget: () -> Unit,
    onOpenNativeWidgetPicker: () -> Unit,
    onToggleEditMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    var desktopContextMenuOpen by remember { mutableStateOf(false) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .combinedClickable(
                onClick = {},
                onLongClick = { desktopContextMenuOpen = true }
            )
            .padding(horizontal = 24.dp, vertical = 20.dp)
    ) {
        val density = LocalDensity.current
        val totalWidthPx = with(density) { maxWidth.toPx() }
        val totalHeightPx = with(density) { maxHeight.toPx() }
        val gapPx = with(density) { 14.dp.toPx() }

        val cellW = ((totalWidthPx - gapPx * (gridCols - 1)) / gridCols).coerceAtLeast(80f)
        val cellH = ((totalHeightPx - gapPx * (gridRows - 1)) / gridRows).coerceAtLeast(80f)

        // Subtle grid guide dots visible while editing/repositioning
        if (isEditMode) {
            for (r in 0 until gridRows) {
                for (c in 0 until gridCols) {
                    val xPx = c * (cellW + gapPx)
                    val yPx = r * (cellH + gapPx)
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(xPx.roundToInt(), yPx.roundToInt()) }
                            .size(
                                width = with(density) { cellW.toDp() },
                                height = with(density) { cellH.toDp() }
                            )
                            .border(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(22.dp)
                            )
                    )
                }
            }
        }

        // Render each widget / shortcut on the grid
        gridItems.forEach { item ->
            var dragDeltaX by remember(item.id) { mutableFloatStateOf(0f) }
            var dragDeltaY by remember(item.id) { mutableFloatStateOf(0f) }
            var resizeDeltaX by remember(item.id) { mutableFloatStateOf(0f) }
            var resizeDeltaY by remember(item.id) { mutableFloatStateOf(0f) }

            val baseX = item.cell.col * (cellW + gapPx)
            val baseY = item.cell.row * (cellH + gapPx)
            val baseW = item.cell.colSpan * cellW + (item.cell.colSpan - 1) * gapPx
            val baseH = item.cell.rowSpan * cellH + (item.cell.rowSpan - 1) * gapPx

            val animatedElevation by animateDpAsState(
                targetValue = if (isEditMode) 8.dp else 2.dp,
                animationSpec = GbMotion.expressiveSpatial(),
                label = "widget_elev"
            )

            val renderW = (baseW + resizeDeltaX).coerceAtLeast(cellW)
            val renderH = (baseH + resizeDeltaY).coerceAtLeast(cellH)

            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (baseX + dragDeltaX).roundToInt(),
                            (baseY + dragDeltaY).roundToInt()
                        )
                    }
                    .size(
                        width = with(density) { renderW.toDp() },
                        height = with(density) { renderH.toDp() }
                    )
            ) {
                when (item) {
                    is DesktopGridItem.AppShortcut -> {
                        val appInfo = installedApps.firstOrNull { it.packageName == item.packageName }
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.78f),
                            tonalElevation = animatedElevation,
                            modifier = Modifier
                                .fillMaxSize()
                                .combinedClickable(
                                    onClick = { if (appInfo != null) onLaunchShortcut(appInfo) },
                                    onLongClick = { onToggleEditMode() }
                                )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                if (appInfo != null) {
                                    AppDrawableIcon(
                                        drawable = appInfo.icon,
                                        contentDescription = item.label,
                                        modifier = Modifier.size(44.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = item.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }

                    is DesktopGridItem.GenerativeWidget -> {
                        Surface(
                            shape = RoundedCornerShape(26.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.88f),
                            tonalElevation = animatedElevation,
                            modifier = Modifier
                                .fillMaxSize()
                                .border(
                                    width = if (isEditMode) 1.5.dp else 1.dp,
                                    color = if (isEditMode) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                                    },
                                    shape = RoundedCornerShape(26.dp)
                                )
                                .combinedClickable(
                                    onClick = {},
                                    onLongClick = { onToggleEditMode() }
                                )
                        ) {
                            GenerativeWidgetRenderer(
                                spec = item.spec,
                                onToggleCheckItem = { idx -> onToggleChecklistItem(item.id, idx) }
                            )
                        }
                    }

                    is DesktopGridItem.NativeAppWidget -> {
                        val widthDp = with(density) { renderW.toDp().value.toInt() }
                        val heightDp = with(density) { renderH.toDp().value.toInt() }
                        val providerInfo = remember(item.appWidgetId) {
                            appWidgetManager.getAppWidgetInfo(item.appWidgetId)
                        }

                        Surface(
                            shape = RoundedCornerShape(26.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.84f),
                            tonalElevation = animatedElevation,
                            modifier = Modifier
                                .fillMaxSize()
                                .border(
                                    width = if (isEditMode) 1.5.dp else 1.dp,
                                    color = if (isEditMode) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                    },
                                    shape = RoundedCornerShape(26.dp)
                                )
                        ) {
                            if (providerInfo != null) {
                                AndroidView(
                                    factory = { ctx ->
                                        appWidgetHost.createView(ctx, item.appWidgetId, providerInfo).apply {
                                            setAppWidget(item.appWidgetId, providerInfo)
                                            updateAppWidgetSize(
                                                Bundle(),
                                                widthDp,
                                                heightDp,
                                                widthDp,
                                                heightDp
                                            )
                                        }
                                    },
                                    update = { hostView ->
                                        hostView.updateAppWidgetSize(
                                            Bundle(),
                                            widthDp,
                                            heightDp,
                                            widthDp,
                                            heightDp
                                        )
                                    },
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(26.dp))
                                )
                            } else {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${item.label} (Unavailable)",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                // Edit mode drag overlay, delete pill, and corner resize handle
                if (isEditMode) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(item.id, cellW, cellH) {
                                detectDragGestures(
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        dragDeltaX += dragAmount.x
                                        dragDeltaY += dragAmount.y
                                    },
                                    onDragEnd = {
                                        val colShift = (dragDeltaX / (cellW + gapPx)).roundToInt()
                                        val rowShift = (dragDeltaY / (cellH + gapPx)).roundToInt()
                                        dragDeltaX = 0f
                                        dragDeltaY = 0f
                                        if (colShift != 0 || rowShift != 0) {
                                            onMoveItem(
                                                item.id,
                                                item.cell.col + colShift,
                                                item.cell.row + rowShift
                                            )
                                        }
                                    },
                                    onDragCancel = {
                                        dragDeltaX = 0f
                                        dragDeltaY = 0f
                                    }
                                )
                            }
                    )

                    // Top-right remove button
                    IconButton(
                        onClick = { onRemoveItem(item.id) },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.errorContainer)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Remove widget",
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    // Bottom-right corner resize drag handle
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(6.dp)
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .pointerInput(item.id, cellW, cellH) {
                                detectDragGestures(
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        resizeDeltaX += dragAmount.x
                                        resizeDeltaY += dragAmount.y
                                    },
                                    onDragEnd = {
                                        val spanDeltaC = (resizeDeltaX / (cellW + gapPx)).roundToInt()
                                        val spanDeltaR = (resizeDeltaY / (cellH + gapPx)).roundToInt()
                                        resizeDeltaX = 0f
                                        resizeDeltaY = 0f
                                        if (spanDeltaC != 0 || spanDeltaR != 0) {
                                            onResizeItem(
                                                item.id,
                                                item.cell.colSpan + spanDeltaC,
                                                item.cell.rowSpan + spanDeltaR
                                            )
                                        }
                                    },
                                    onDragCancel = {
                                        resizeDeltaX = 0f
                                        resizeDeltaY = 0f
                                    }
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.OpenInFull,
                            contentDescription = "Resize widget",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // Top-right floating Desktop Actions pill
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f),
            tonalElevation = 4.dp,
            modifier = Modifier.align(Alignment.TopEnd)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(onClick = onOpenCreateWidget, modifier = Modifier.size(34.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = "Create My Widget",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = onOpenNativeWidgetPicker, modifier = Modifier.size(34.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Widgets,
                        contentDescription = "Browse Android Widgets",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = onToggleEditMode, modifier = Modifier.size(34.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = if (isEditMode) "Done Editing Grid" else "Edit Widget Grid",
                        tint = if (isEditMode) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // Long-press desktop menu
        DropdownMenu(
            expanded = desktopContextMenuOpen,
            onDismissRequest = { desktopContextMenuOpen = false }
        ) {
            DropdownMenuItem(
                text = { Text("Create My Widget (Gemini)") },
                leadingIcon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null) },
                onClick = {
                    desktopContextMenuOpen = false
                    onOpenCreateWidget()
                }
            )
            DropdownMenuItem(
                text = { Text("Browse Android Widgets") },
                leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                onClick = {
                    desktopContextMenuOpen = false
                    onOpenNativeWidgetPicker()
                }
            )
            DropdownMenuItem(
                text = { Text(if (isEditMode) "Finish Grid Edit" else "Edit & Resize Widgets") },
                leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                onClick = {
                    desktopContextMenuOpen = false
                    onToggleEditMode()
                }
            )
        }
    }
}
