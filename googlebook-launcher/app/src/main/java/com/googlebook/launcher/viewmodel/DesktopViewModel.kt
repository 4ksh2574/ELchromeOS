package com.googlebook.launcher.viewmodel

import android.app.Application
import android.appwidget.AppWidgetProviderInfo
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.googlebook.launcher.GooglebookLauncherApp
import com.googlebook.launcher.data.AppRepository
import com.googlebook.launcher.data.ClipboardHistoryManager
import com.googlebook.launcher.data.GeminiService
import com.googlebook.launcher.data.MediaFileRepository
import com.googlebook.launcher.data.PersistedDesktopState
import com.googlebook.launcher.data.SystemStatusRepository
import com.googlebook.launcher.data.WidgetRepository
import com.googlebook.launcher.model.AppCategory
import com.googlebook.launcher.model.ClipboardEntry
import com.googlebook.launcher.model.DesktopGridItem
import com.googlebook.launcher.model.DesktopWindowRecord
import com.googlebook.launcher.model.GenerativeWidgetSpec
import com.googlebook.launcher.model.GridCellPosition
import com.googlebook.launcher.model.InstalledAppInfo
import com.googlebook.launcher.model.QuickInsertTab
import com.googlebook.launcher.model.RecentMediaItem
import com.googlebook.launcher.model.SystemStatusState
import com.googlebook.launcher.model.WindowSnapState
import com.googlebook.launcher.overlay.MagicPointerOverlayService
import com.googlebook.launcher.overlay.WindowChromeOverlayService
import com.googlebook.launcher.windowing.FreeformEnvironmentStatus
import com.googlebook.launcher.windowing.FreeformWindowManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class DesktopUiState(
    val gridCols: Int = 8,
    val gridRows: Int = 4,
    val installedApps: List<InstalledAppInfo> = emptyList(),
    val continueOnApps: List<InstalledAppInfo> = emptyList(),
    val recentMedia: List<RecentMediaItem> = emptyList(),
    val gridItems: List<DesktopGridItem> = emptyList(),
    val pinnedPackages: List<String> = emptyList(),
    val runningWindows: List<DesktopWindowRecord> = emptyList(),
    val isAppDrawerOpen: Boolean = false,
    val selectedAppCategory: AppCategory = AppCategory.ALL,
    val appDrawerQuery: String = "",
    val isQuickInsertOpen: Boolean = false,
    val quickInsertTab: QuickInsertTab = QuickInsertTab.SEARCH,
    val quickInsertQuery: String = "",
    val isQuickSettingsOpen: Boolean = false,
    val isCreateWidgetOpen: Boolean = false,
    val isWidgetEditMode: Boolean = false,
    val isGeneratingWidget: Boolean = false,
    val widgetPreviewSpec: GenerativeWidgetSpec? = null,
    val isMagicPointerActive: Boolean = false,
    val magicPointerAnalyzing: Boolean = false,
    val magicPointerAnswer: String? = null,
    val ramblerCleanedText: String = "",
    val isRamblerProcessing: Boolean = false,
    val systemStatus: SystemStatusState = SystemStatusState(),
    val freeformEnv: FreeformEnvironmentStatus = FreeformEnvironmentStatus(
        hasFreeformFeature = false,
        enableFreeformSupportFlag = false,
        forceResizableActivitiesFlag = false,
        desktopModeSupported = false
    ),
    val bannerMessage: String? = null,
    val clipboardEntries: List<ClipboardEntry> = emptyList(),
    val showWidgetPickerSheet: Boolean = false,
    val availableAppWidgets: List<AppWidgetProviderInfo> = emptyList(),
    val isGlowbarAmbientActive: Boolean = false
)

class DesktopViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    val freeformWindowManager = FreeformWindowManager(appContext)
    private val appRepository = AppRepository(appContext)
    private val widgetRepository = WidgetRepository(appContext)
    private val mediaFileRepository = MediaFileRepository(appContext)
    val systemStatusRepository = SystemStatusRepository(appContext, freeformWindowManager)
    val clipboardHistoryManager = ClipboardHistoryManager(appContext)
    private val geminiService = GeminiService()

    private val _uiState = MutableStateFlow(DesktopUiState())
    val uiState: StateFlow<DesktopUiState> = _uiState.asStateFlow()

    init {
        observeFlows()
        loadAllData()
    }

    private fun observeFlows() {
        viewModelScope.launch {
            systemStatusRepository.status.collect { status ->
                _uiState.update { it.copy(systemStatus = status) }
            }
        }
        viewModelScope.launch {
            clipboardHistoryManager.entries.collect { clips ->
                _uiState.update { it.copy(clipboardEntries = clips) }
            }
        }
    }

    fun startMonitoring() {
        systemStatusRepository.startObserving()
        clipboardHistoryManager.startObserving()
        refreshSystemAndMedia()
    }

    fun stopMonitoring() {
        systemStatusRepository.stopObserving()
        clipboardHistoryManager.stopObserving()
    }

    fun refreshSystemAndMedia() {
        systemStatusRepository.refreshAll()
        val env = freeformWindowManager.inspectEnvironment()
        _uiState.update { it.copy(freeformEnv = env) }
        viewModelScope.launch {
            val media = mediaFileRepository.loadRecentMedia(12)
            _uiState.update { it.copy(recentMedia = media) }
        }
    }

    fun loadAllData() {
        viewModelScope.launch {
            val apps = appRepository.loadInstalledApps()
            val persisted = widgetRepository.loadState()
            val defaultPinned = if (persisted.pinnedPackages.isEmpty()) {
                apps.take(5).map { it.packageName }
            } else {
                persisted.pinnedPackages
            }
            val continueApps = apps
                .sortedByDescending { it.lastUsedTimestamp }
                .take(6)

            val appWidgets = (appContext as GooglebookLauncherApp)
                .appWidgetManager
                .installedProviders
                .sortedBy { it.loadLabel(appContext.packageManager) }

            val media = mediaFileRepository.loadRecentMedia(12)

            _uiState.update {
                it.copy(
                    installedApps = apps,
                    continueOnApps = continueApps,
                    gridItems = persisted.gridItems,
                    pinnedPackages = defaultPinned,
                    availableAppWidgets = appWidgets,
                    recentMedia = media,
                    freeformEnv = freeformWindowManager.inspectEnvironment()
                )
            }
        }
    }

    fun launchApp(
        app: InstalledAppInfo,
        snapState: WindowSnapState = WindowSnapState.FLOATING
    ) {
        val result = freeformWindowManager.launchAppInFreeform(app, snapState)
        if (result.success && result.windowRecord != null) {
            _uiState.update { state ->
                val updatedWindows = state.runningWindows
                    .filterNot { it.packageName == app.packageName }
                    .map { it.copy(isFocused = false) } + result.windowRecord

                // Update Continue On recents
                val updatedContinue = (listOf(app.copy(lastUsedTimestamp = System.currentTimeMillis())) +
                    state.continueOnApps.filterNot { it.packageName == app.packageName }).take(6)

                state.copy(
                    runningWindows = updatedWindows,
                    continueOnApps = updatedContinue,
                    isAppDrawerOpen = false,
                    isQuickInsertOpen = false,
                    bannerMessage = result.diagnosticMessage
                )
            }
            if (_uiState.value.systemStatus.hasOverlayPermission) {
                WindowChromeOverlayService.startOrUpdate(
                    context = appContext,
                    activeWindow = result.windowRecord,
                    allWindows = _uiState.value.runningWindows
                )
            }
        } else {
            _uiState.update {
                it.copy(bannerMessage = result.diagnosticMessage ?: "Could not launch ${app.label}")
            }
        }
    }

    fun focusOrSnapWindow(windowId: String, targetSnap: WindowSnapState) {
        val current = _uiState.value.runningWindows.firstOrNull { it.id == windowId } ?: return
        val app = _uiState.value.installedApps.firstOrNull { it.packageName == current.packageName }
        val updated = freeformWindowManager.repositionExistingWindow(current, app, targetSnap) ?: return
        _uiState.update { state ->
            state.copy(
                runningWindows = state.runningWindows.map {
                    if (it.id == windowId) updated else it.copy(isFocused = false)
                }
            )
        }
        if (targetSnap == WindowSnapState.MINIMIZED) {
            freeformWindowManager.bringHomeToFront()
        }
    }

    fun closeWindowRecord(windowId: String) {
        _uiState.update { state ->
            val remaining = state.runningWindows.filterNot { it.id == windowId }
            state.copy(runningWindows = remaining)
        }
        if (_uiState.value.runningWindows.isEmpty()) {
            appContext.stopService(Intent(appContext, WindowChromeOverlayService::class.java))
        }
    }

    fun togglePinPackage(packageName: String) {
        _uiState.update { state ->
            val updated = if (packageName in state.pinnedPackages) {
                state.pinnedPackages - packageName
            } else {
                (state.pinnedPackages + packageName).take(10)
            }
            state.copy(pinnedPackages = updated)
        }
        persistDesktop()
    }

    fun toggleAppDrawer(open: Boolean? = null) {
        _uiState.update {
            val target = open ?: !it.isAppDrawerOpen
            it.copy(
                isAppDrawerOpen = target,
                isQuickInsertOpen = if (target) false else it.isQuickInsertOpen,
                isQuickSettingsOpen = if (target) false else it.isQuickSettingsOpen
            )
        }
    }

    fun setAppCategory(category: AppCategory) {
        _uiState.update { it.copy(selectedAppCategory = category) }
    }

    fun setAppDrawerQuery(query: String) {
        _uiState.update { it.copy(appDrawerQuery = query) }
    }

    fun toggleQuickInsert(open: Boolean? = null, initialTab: QuickInsertTab? = null) {
        _uiState.update {
            val target = open ?: !it.isQuickInsertOpen
            it.copy(
                isQuickInsertOpen = target,
                quickInsertTab = initialTab ?: it.quickInsertTab,
                isAppDrawerOpen = if (target) false else it.isAppDrawerOpen,
                isQuickSettingsOpen = if (target) false else it.isQuickSettingsOpen
            )
        }
    }

    fun setQuickInsertTab(tab: QuickInsertTab) {
        _uiState.update { it.copy(quickInsertTab = tab) }
    }

    fun setQuickInsertQuery(query: String) {
        _uiState.update { it.copy(quickInsertQuery = query) }
    }

    fun toggleQuickSettings(open: Boolean? = null) {
        _uiState.update {
            val target = open ?: !it.isQuickSettingsOpen
            if (target) systemStatusRepository.refreshAll()
            it.copy(
                isQuickSettingsOpen = target,
                isAppDrawerOpen = if (target) false else it.isAppDrawerOpen,
                isQuickInsertOpen = if (target) false else it.isQuickInsertOpen
            )
        }
    }

    fun toggleWidgetEditMode() {
        _uiState.update { it.copy(isWidgetEditMode = !it.isWidgetEditMode) }
    }

    fun openCreateWidgetStudio() {
        _uiState.update {
            it.copy(
                isCreateWidgetOpen = true,
                isAppDrawerOpen = false,
                isQuickInsertOpen = false,
                widgetPreviewSpec = null
            )
        }
    }

    fun closeCreateWidgetStudio() {
        _uiState.update {
            it.copy(isCreateWidgetOpen = false, isGeneratingWidget = false, widgetPreviewSpec = null)
        }
    }

    fun generateWidgetPreview(prompt: String) {
        if (prompt.isBlank()) return
        _uiState.update { it.copy(isGeneratingWidget = true, isGlowbarAmbientActive = true) }
        viewModelScope.launch {
            val spec = geminiService.generateWidgetSpec(prompt)
            _uiState.update {
                it.copy(
                    isGeneratingWidget = false,
                    isGlowbarAmbientActive = false,
                    widgetPreviewSpec = spec
                )
            }
        }
    }

    fun pinGeneratedWidget(spec: GenerativeWidgetSpec) {
        val targetCell = findNextOpenCell(colSpan = 3, rowSpan = 2)
        val item = DesktopGridItem.GenerativeWidget(
            id = "gen_${UUID.randomUUID()}",
            spec = spec,
            cell = targetCell
        )
        _uiState.update {
            it.copy(
                gridItems = it.gridItems + item,
                isCreateWidgetOpen = false,
                widgetPreviewSpec = null
            )
        }
        persistDesktop()
    }

    fun addNativeAppWidget(appWidgetId: Int, info: AppWidgetProviderInfo) {
        val colSpan = ((info.minWidth / 120).coerceIn(2, 4))
        val rowSpan = ((info.minHeight / 120).coerceIn(1, 3))
        val targetCell = findNextOpenCell(colSpan = colSpan, rowSpan = rowSpan)
        val item = DesktopGridItem.NativeAppWidget(
            id = "native_${appWidgetId}",
            appWidgetId = appWidgetId,
            providerPackage = info.provider.packageName,
            providerClass = info.provider.className,
            label = info.loadLabel(appContext.packageManager),
            cell = targetCell
        )
        _uiState.update {
            it.copy(
                gridItems = it.gridItems + item,
                showWidgetPickerSheet = false
            )
        }
        persistDesktop()
    }

    fun pinAppShortcutToDesktop(app: InstalledAppInfo) {
        val targetCell = findNextOpenCell(colSpan = 1, rowSpan = 1)
        val item = DesktopGridItem.AppShortcut(
            id = "shortcut_${UUID.randomUUID()}",
            packageName = app.packageName,
            activityName = app.activityName,
            label = app.label,
            cell = targetCell
        )
        _uiState.update { it.copy(gridItems = it.gridItems + item, isAppDrawerOpen = false) }
        persistDesktop()
    }

    fun moveGridItem(itemId: String, newCol: Int, newRow: Int) {
        _uiState.update { state ->
            val maxCols = state.gridCols
            val maxRows = state.gridRows
            val updated = state.gridItems.map { item ->
                if (item.id == itemId) {
                    val c = newCol.coerceIn(0, (maxCols - item.cell.colSpan).coerceAtLeast(0))
                    val r = newRow.coerceIn(0, (maxRows - item.cell.rowSpan).coerceAtLeast(0))
                    updateItemCell(item, item.cell.copy(col = c, row = r))
                } else item
            }
            state.copy(gridItems = updated)
        }
        persistDesktop()
    }

    fun resizeGridItem(itemId: String, newColSpan: Int, newRowSpan: Int) {
        _uiState.update { state ->
            val maxCols = state.gridCols
            val maxRows = state.gridRows
            val updated = state.gridItems.map { item ->
                if (item.id == itemId) {
                    val minSpan = if (item is DesktopGridItem.AppShortcut) 1 else 2
                    val maxC = (maxCols - item.cell.col).coerceAtLeast(1)
                    val maxR = (maxRows - item.cell.row).coerceAtLeast(1)
                    val cs = newColSpan.coerceIn(minSpan.coerceAtMost(maxC), maxC)
                    val rs = newRowSpan.coerceIn(1, maxR)
                    updateItemCell(item, item.cell.copy(colSpan = cs, rowSpan = rs))
                } else item
            }
            state.copy(gridItems = updated)
        }
        persistDesktop()
    }

    fun toggleGenerativeChecklistItem(widgetId: String, index: Int) {
        _uiState.update { state ->
            val updated = state.gridItems.map { item ->
                if (item.id == widgetId && item is DesktopGridItem.GenerativeWidget) {
                    val nextChecked = if (index in item.spec.checkedIndices) {
                        item.spec.checkedIndices - index
                    } else {
                        item.spec.checkedIndices + index
                    }
                    item.copy(spec = item.spec.copy(checkedIndices = nextChecked))
                } else item
            }
            state.copy(gridItems = updated)
        }
        persistDesktop()
    }

    fun removeGridItem(itemId: String) {
        val target = _uiState.value.gridItems.firstOrNull { it.id == itemId }
        if (target is DesktopGridItem.NativeAppWidget) {
            runCatching {
                (appContext as GooglebookLauncherApp).appWidgetHost.deleteAppWidgetId(target.appWidgetId)
            }
        }
        _uiState.update { state ->
            state.copy(gridItems = state.gridItems.filterNot { it.id == itemId })
        }
        persistDesktop()
    }

    fun setWidgetPickerOpen(open: Boolean) {
        _uiState.update { it.copy(showWidgetPickerSheet = open) }
    }

    fun activateMagicPointer(useSystemOverlayIfPermitted: Boolean = true) {
        if (useSystemOverlayIfPermitted && _uiState.value.systemStatus.hasOverlayPermission) {
            MagicPointerOverlayService.startOverlay(appContext)
        } else {
            _uiState.update {
                it.copy(
                    isMagicPointerActive = true,
                    isGlowbarAmbientActive = true,
                    magicPointerAnswer = null
                )
            }
        }
    }

    fun dismissMagicPointer() {
        _uiState.update {
            it.copy(
                isMagicPointerActive = false,
                isGlowbarAmbientActive = false,
                magicPointerAnalyzing = false,
                magicPointerAnswer = null
            )
        }
    }

    fun runMagicPointerPrompt(prompt: String, regionSummary: String) {
        _uiState.update { it.copy(magicPointerAnalyzing = true, isGlowbarAmbientActive = true) }
        viewModelScope.launch {
            val answer = geminiService.analyzeMagicPointer(prompt, regionSummary, null)
            _uiState.update {
                it.copy(
                    magicPointerAnalyzing = false,
                    isGlowbarAmbientActive = false,
                    magicPointerAnswer = answer
                )
            }
        }
    }

    fun processRamblerText(rawSpeech: String, formatStyle: String) {
        _uiState.update { it.copy(isRamblerProcessing = true, isGlowbarAmbientActive = true) }
        viewModelScope.launch {
            val cleaned = geminiService.cleanRamblerTranscript(rawSpeech, formatStyle)
            _uiState.update {
                it.copy(
                    isRamblerProcessing = false,
                    isGlowbarAmbientActive = false,
                    ramblerCleanedText = cleaned
                )
            }
        }
    }

    fun copyToClipboard(text: String) {
        clipboardHistoryManager.copyToClipboard(text)
        _uiState.update { it.copy(bannerMessage = "Copied to Quick Insert clipboard") }
    }

    fun openMediaItem(item: RecentMediaItem) {
        mediaFileRepository.openMediaItem(item)
    }

    fun openAppInfo(packageName: String) {
        appRepository.openAppInfo(packageName)
    }

    fun dismissBanner() {
        _uiState.update { it.copy(bannerMessage = null) }
    }

    private fun updateItemCell(item: DesktopGridItem, cell: GridCellPosition): DesktopGridItem {
        return when (item) {
            is DesktopGridItem.NativeAppWidget -> item.copy(cell = cell)
            is DesktopGridItem.GenerativeWidget -> item.copy(cell = cell)
            is DesktopGridItem.AppShortcut -> item.copy(cell = cell)
        }
    }

    private fun findNextOpenCell(colSpan: Int, rowSpan: Int): GridCellPosition {
        val cols = _uiState.value.gridCols
        val rows = _uiState.value.gridRows
        val occupied = _uiState.value.gridItems.map { it.cell }

        for (r in 0..(rows - rowSpan).coerceAtLeast(0)) {
            for (c in 0..(cols - colSpan).coerceAtLeast(0)) {
                val candidate = GridCellPosition(c, r, colSpan, rowSpan)
                val overlaps = occupied.any { o ->
                    candidate.col < o.col + o.colSpan &&
                        candidate.col + candidate.colSpan > o.col &&
                        candidate.row < o.row + o.rowSpan &&
                        candidate.row + candidate.rowSpan > o.row
                }
                if (!overlaps) return candidate
            }
        }
        return GridCellPosition(0, 0, colSpan.coerceAtMost(cols), rowSpan.coerceAtMost(rows))
    }

    private fun persistDesktop() {
        val current = _uiState.value
        viewModelScope.launch {
            widgetRepository.saveState(
                PersistedDesktopState(
                    gridItems = current.gridItems,
                    pinnedPackages = current.pinnedPackages
                )
            )
        }
    }
}
