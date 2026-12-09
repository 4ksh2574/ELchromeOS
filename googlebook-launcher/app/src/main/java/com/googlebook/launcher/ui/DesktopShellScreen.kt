package com.googlebook.launcher.ui

import android.appwidget.AppWidgetProviderInfo
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.googlebook.launcher.GooglebookLauncherApp
import com.googlebook.launcher.model.QuickInsertTab
import com.googlebook.launcher.ui.components.AppDrawerOverlay
import com.googlebook.launcher.ui.components.BottomShelf
import com.googlebook.launcher.ui.components.CreateWidgetDialog
import com.googlebook.launcher.ui.components.DesktopWidgetCanvas
import com.googlebook.launcher.ui.components.GlowbarTopAccent
import com.googlebook.launcher.ui.components.MagicPointerInAppOverlay
import com.googlebook.launcher.ui.components.NativeAppWidgetPickerDialog
import com.googlebook.launcher.ui.components.QuickInsertSheet
import com.googlebook.launcher.ui.components.QuickSettingsPanel
import com.googlebook.launcher.ui.components.SetupDiagnosticsDialog
import com.googlebook.launcher.viewmodel.DesktopViewModel
import kotlin.math.abs

@Composable
fun DesktopShellScreen(
    viewModel: DesktopViewModel,
    app: GooglebookLauncherApp,
    onRequestBindAppWidget: (AppWidgetProviderInfo) -> Unit,
    onRequestMediaPermission: () -> Unit,
    onRequestAudioPermission: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showSetupDialog by remember { mutableStateOf(false) }

    // Rapid cursor wiggle detector state for Magic Pointer
    var lastMoveX by remember { mutableStateOf<Float?>(null) }
    var lastDir by remember { mutableIntStateOf(0) }
    var reversals by remember { mutableIntStateOf(0) }
    var windowStartMs by remember { mutableLongStateOf(0L) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            // Subtle vignette over live Android system wallpaper for M3 contrast
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0x330A0D14),
                        Color(0x1A0A0D14),
                        Color(0x550A0D14)
                    )
                )
            )
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown) {
                    when {
                        event.isAltPressed && event.key == Key.I -> {
                            viewModel.toggleQuickInsert(open = true)
                            true
                        }
                        (event.isMetaPressed || event.isAltPressed) && event.key == Key.G -> {
                            viewModel.activateMagicPointer()
                            true
                        }
                        event.isAltPressed && event.key == Key.Q -> {
                            viewModel.toggleQuickSettings()
                            true
                        }
                        event.key == Key.Escape -> {
                            viewModel.toggleAppDrawer(false)
                            viewModel.toggleQuickInsert(false)
                            viewModel.toggleQuickSettings(false)
                            viewModel.dismissMagicPointer()
                            true
                        }
                        else -> false
                    }
                } else {
                    false
                }
            }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        if (event.type == PointerEventType.Move) {
                            val x = event.changes.firstOrNull()?.position?.x ?: continue
                            val prev = lastMoveX
                            if (prev != null) {
                                val dx = x - prev
                                if (abs(dx) > 14f) {
                                    val dir = if (dx > 0f) 1 else -1
                                    val now = System.currentTimeMillis()
                                    if (now - windowStartMs > 650L) {
                                        windowStartMs = now
                                        reversals = 0
                                    }
                                    if (lastDir != 0 && dir != lastDir) {
                                        reversals++
                                        if (reversals >= 4) {
                                            reversals = 0
                                            viewModel.activateMagicPointer(useSystemOverlayIfPermitted = false)
                                        }
                                    }
                                    lastDir = dir
                                }
                            }
                            lastMoveX = x
                        }
                    }
                }
            }
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Desktop Workspace Grid (Widgets & Shortcuts)
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                DesktopWidgetCanvas(
                    gridCols = state.gridCols,
                    gridRows = state.gridRows,
                    gridItems = state.gridItems,
                    installedApps = state.installedApps,
                    isEditMode = state.isWidgetEditMode,
                    appWidgetHost = app.appWidgetHost,
                    appWidgetManager = app.appWidgetManager,
                    onMoveItem = viewModel::moveGridItem,
                    onResizeItem = viewModel::resizeGridItem,
                    onRemoveItem = viewModel::removeGridItem,
                    onToggleChecklistItem = viewModel::toggleGenerativeChecklistItem,
                    onLaunchShortcut = { appInfo -> viewModel.launchApp(appInfo) },
                    onOpenCreateWidget = viewModel::openCreateWidgetStudio,
                    onOpenNativeWidgetPicker = { viewModel.setWidgetPickerOpen(true) },
                    onToggleEditMode = viewModel::toggleWidgetEditMode
                )
            }

            // Googlebook OS Bottom Shelf / Taskbar
            BottomShelf(
                installedApps = state.installedApps,
                pinnedPackages = state.pinnedPackages,
                runningWindows = state.runningWindows,
                systemStatus = state.systemStatus,
                isAppDrawerOpen = state.isAppDrawerOpen,
                isQuickInsertOpen = state.isQuickInsertOpen,
                isQuickSettingsOpen = state.isQuickSettingsOpen,
                onToggleAppDrawer = { viewModel.toggleAppDrawer() },
                onToggleQuickInsert = { viewModel.toggleQuickInsert() },
                onToggleQuickSettings = { viewModel.toggleQuickSettings() },
                onActivateMagicPointer = { viewModel.activateMagicPointer() },
                onLaunchApp = viewModel::launchApp,
                onWindowAction = viewModel::focusOrSnapWindow,
                onCloseWindowRecord = viewModel::closeWindowRecord,
                onTogglePin = viewModel::togglePinPackage
            )
        }

        // Signature top-edge Glowbar light accent during Gemini activity
        GlowbarTopAccent(
            isActive = state.isGlowbarAmbientActive ||
                state.isGeneratingWidget ||
                state.magicPointerAnalyzing ||
                state.isRamblerProcessing,
            modifier = Modifier.align(Alignment.TopCenter)
        )

        // Diagnostic toast / freeform notice pill
        state.bannerMessage?.let { message ->
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                tonalElevation = 8.dp,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 18.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = message,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    TextButton(onClick = {
                        viewModel.dismissBanner()
                        showSetupDialog = true
                    }) {
                        Text("Setup")
                    }
                    TextButton(onClick = viewModel::dismissBanner) {
                        Text("Dismiss")
                    }
                }
            }
        }

        // Categorized App Drawer + Continue On Handoff Bar
        AppDrawerOverlay(
            visible = state.isAppDrawerOpen,
            installedApps = state.installedApps,
            continueOnApps = state.continueOnApps,
            recentMedia = state.recentMedia,
            selectedCategory = state.selectedAppCategory,
            query = state.appDrawerQuery,
            pinnedPackages = state.pinnedPackages,
            hasUsageStatsPermission = state.systemStatus.hasUsageStatsPermission,
            onQueryChange = viewModel::setAppDrawerQuery,
            onCategoryChange = viewModel::setAppCategory,
            onLaunchApp = viewModel::launchApp,
            onPinToShelf = viewModel::togglePinPackage,
            onPinToDesktop = viewModel::pinAppShortcutToDesktop,
            onOpenAppInfo = viewModel::openAppInfo,
            onOpenMediaItem = viewModel::openMediaItem,
            onRequestUsagePermission = { viewModel.systemStatusRepository.openUsageAccessSettings() },
            onDismiss = { viewModel.toggleAppDrawer(false) }
        )

        // Quick Insert Universal Search, Clipboard, Emoji, Files & Rambler
        QuickInsertSheet(
            visible = state.isQuickInsertOpen,
            activeTab = state.quickInsertTab,
            query = state.quickInsertQuery,
            installedApps = state.installedApps,
            clipboardEntries = state.clipboardEntries,
            recentMedia = state.recentMedia,
            ramblerCleanedText = state.ramblerCleanedText,
            isRamblerProcessing = state.isRamblerProcessing,
            hasAudioPermission = state.systemStatus.hasAudioPermission,
            onSelectTab = viewModel::setQuickInsertTab,
            onQueryChange = viewModel::setQuickInsertQuery,
            onLaunchApp = viewModel::launchApp,
            onCopyText = viewModel::copyToClipboard,
            onOpenMedia = viewModel::openMediaItem,
            onRequestMediaPermission = onRequestMediaPermission,
            onRequestAudioPermission = onRequestAudioPermission,
            onRunRamblerCleanup = viewModel::processRamblerText,
            onOpenCreateWidget = viewModel::openCreateWidgetStudio,
            onActivateMagicPointer = { viewModel.activateMagicPointer() },
            onDismiss = { viewModel.toggleQuickInsert(false) }
        )

        // Quick Settings Panel
        QuickSettingsPanel(
            visible = state.isQuickSettingsOpen,
            systemStatus = state.systemStatus,
            onVolumeChange = { viewModel.systemStatusRepository.setVolumeFraction(it) },
            onBrightnessChange = { viewModel.systemStatusRepository.setBrightnessFraction(it) },
            onOpenWifi = { viewModel.systemStatusRepository.openWifiSettings() },
            onOpenBluetooth = { viewModel.systemStatusRepository.openBluetoothSettings() },
            onOpenFreeformSetup = {
                viewModel.toggleQuickSettings(false)
                showSetupDialog = true
            },
            onOpenOverlayPermission = { viewModel.systemStatusRepository.openOverlayPermissionSettings() },
            onActivateMagicPointer = { viewModel.activateMagicPointer() },
            onOpenSystemSettings = { viewModel.systemStatusRepository.openSystemSettings() },
            onDismiss = { viewModel.toggleQuickSettings(false) }
        )

        // Create My Widget Generative Studio
        if (state.isCreateWidgetOpen) {
            CreateWidgetDialog(
                isGenerating = state.isGeneratingWidget,
                previewSpec = state.widgetPreviewSpec,
                onGenerate = viewModel::generateWidgetPreview,
                onAddToDesktop = viewModel::pinGeneratedWidget,
                onDismiss = viewModel::closeCreateWidgetStudio
            )
        }

        // Native AppWidgetHost Browser
        if (state.showWidgetPickerSheet) {
            NativeAppWidgetPickerDialog(
                providers = state.availableAppWidgets,
                onSelectProvider = onRequestBindAppWidget,
                onDismiss = { viewModel.setWidgetPickerOpen(false) }
            )
        }

        // In-Launcher Magic Pointer Overlay
        MagicPointerInAppOverlay(
            visible = state.isMagicPointerActive,
            isAnalyzing = state.magicPointerAnalyzing,
            answer = state.magicPointerAnswer,
            hasSystemOverlayPermission = state.systemStatus.hasOverlayPermission,
            onAnalyzeRegion = viewModel::runMagicPointerPrompt,
            onPromoteToSystemOverlay = {
                viewModel.dismissMagicPointer()
                viewModel.systemStatusRepository.openOverlayPermissionSettings()
            },
            onDismiss = viewModel::dismissMagicPointer
        )

        // Freeform & Permissions Setup Dialog
        if (showSetupDialog) {
            SetupDiagnosticsDialog(
                freeformEnv = state.freeformEnv,
                systemStatus = state.systemStatus,
                adbCommands = viewModel.freeformWindowManager.getAdbEnableCommands(),
                onCopyAdbCommands = viewModel::copyToClipboard,
                onOpenDeveloperOptions = { viewModel.freeformWindowManager.openDeveloperOptions() },
                onOpenOverlaySettings = { viewModel.systemStatusRepository.openOverlayPermissionSettings() },
                onOpenUsageAccess = { viewModel.systemStatusRepository.openUsageAccessSettings() },
                onDismiss = { showSetupDialog = false }
            )
        }
    }
}
