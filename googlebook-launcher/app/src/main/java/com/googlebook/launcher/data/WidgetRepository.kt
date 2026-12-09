package com.googlebook.launcher.data

import android.content.Context
import com.googlebook.launcher.model.DesktopGridItem
import com.googlebook.launcher.model.GenerativeWidgetKind
import com.googlebook.launcher.model.GenerativeWidgetMetric
import com.googlebook.launcher.model.GenerativeWidgetSpec
import com.googlebook.launcher.model.GridCellPosition
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class PersistedDesktopState(
    val gridItems: List<DesktopGridItem>,
    val pinnedPackages: List<String>
)

class WidgetRepository(private val context: Context) {

    private val stateFile: File
        get() = File(context.filesDir, "desktop_layout.json")

    suspend fun loadState(): PersistedDesktopState = withContext(Dispatchers.IO) {
        if (!stateFile.exists()) {
            return@withContext createDefaultState()
        }
        runCatching {
            val root = JSONObject(stateFile.readText())
            val pinned = buildList {
                val arr = root.optJSONArray("pinnedPackages") ?: JSONArray()
                for (i in 0 until arr.length()) add(arr.optString(i))
            }
            val items = buildList {
                val arr = root.optJSONArray("gridItems") ?: JSONArray()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    decodeGridItem(obj)?.let(::add)
                }
            }
            PersistedDesktopState(items, pinned)
        }.getOrElse {
            createDefaultState()
        }
    }

    suspend fun saveState(state: PersistedDesktopState) = withContext(Dispatchers.IO) {
        val root = JSONObject().apply {
            put("pinnedPackages", JSONArray(state.pinnedPackages))
            put("gridItems", JSONArray().apply {
                state.gridItems.forEach { put(encodeGridItem(it)) }
            })
        }
        stateFile.writeText(root.toString(2))
    }

    private fun encodeGridItem(item: DesktopGridItem): JSONObject {
        val obj = JSONObject().apply {
            put("id", item.id)
            put("col", item.cell.col)
            put("row", item.cell.row)
            put("colSpan", item.cell.colSpan)
            put("rowSpan", item.cell.rowSpan)
        }
        when (item) {
            is DesktopGridItem.NativeAppWidget -> {
                obj.put("type", "native_widget")
                obj.put("appWidgetId", item.appWidgetId)
                obj.put("providerPackage", item.providerPackage)
                obj.put("providerClass", item.providerClass)
                obj.put("label", item.label)
            }
            is DesktopGridItem.GenerativeWidget -> {
                obj.put("type", "generative_widget")
                obj.put("spec", item.spec.toJson())
            }
            is DesktopGridItem.AppShortcut -> {
                obj.put("type", "app_shortcut")
                obj.put("packageName", item.packageName)
                obj.put("activityName", item.activityName)
                obj.put("label", item.label)
            }
        }
        return obj
    }

    private fun decodeGridItem(obj: JSONObject): DesktopGridItem? {
        val id = obj.optString("id").ifBlank { return null }
        val cell = GridCellPosition(
            col = obj.optInt("col", 0),
            row = obj.optInt("row", 0),
            colSpan = obj.optInt("colSpan", 2),
            rowSpan = obj.optInt("rowSpan", 2)
        )
        return when (obj.optString("type")) {
            "native_widget" -> DesktopGridItem.NativeAppWidget(
                id = id,
                appWidgetId = obj.optInt("appWidgetId", -1),
                providerPackage = obj.optString("providerPackage"),
                providerClass = obj.optString("providerClass"),
                label = obj.optString("label", "Widget"),
                cell = cell
            )
            "generative_widget" -> {
                val specJson = obj.optJSONObject("spec") ?: return null
                DesktopGridItem.GenerativeWidget(
                    id = id,
                    spec = GenerativeWidgetSpec.fromJson(specJson),
                    cell = cell
                )
            }
            "app_shortcut" -> DesktopGridItem.AppShortcut(
                id = id,
                packageName = obj.optString("packageName"),
                activityName = obj.optString("activityName"),
                label = obj.optString("label", "App"),
                cell = cell
            )
            else -> null
        }
    }

    private fun createDefaultState(): PersistedDesktopState {
        val defaultWidgets = listOf(
            DesktopGridItem.GenerativeWidget(
                id = "seed_focus",
                cell = GridCellPosition(col = 0, row = 0, colSpan = 3, rowSpan = 2),
                spec = GenerativeWidgetSpec(
                    title = "Daily Workspace Focus",
                    subtitle = "Tap items to check off • Drag corners to resize",
                    kind = GenerativeWidgetKind.FOCUS_CHECKLIST,
                    accentHex = "#A8C7FA",
                    primaryBadge = "TODAY",
                    items = listOf(
                        "Review architecture spec in split window",
                        "Use Magic Pointer (wiggle cursor) on notes",
                        "Test Create My Widget with Gemini prompt"
                    ),
                    checkedIndices = emptySet(),
                    metrics = listOf(
                        GenerativeWidgetMetric("Mode", "Desktop", null),
                        GenerativeWidgetMetric("Progress", "0 / 3", 0f)
                    ),
                    promptOrigin = "Starter Workspace Focus checklist"
                )
            ),
            DesktopGridItem.GenerativeWidget(
                id = "seed_countdown",
                cell = GridCellPosition(col = 0, row = 2, colSpan = 3, rowSpan = 2),
                spec = GenerativeWidgetSpec(
                    title = "Tokyo Design Sprint",
                    subtitle = "Flight & hotel itinerary ready",
                    kind = GenerativeWidgetKind.COUNTDOWN,
                    accentHex = "#D6B4FC",
                    primaryBadge = "14 DAYS",
                    targetDateIso = "2026-12-23",
                    metrics = listOf(
                        GenerativeWidgetMetric("Prep", "75%", 0.75f),
                        GenerativeWidgetMetric("Weather", "11°C Clear", null)
                    ),
                    promptOrigin = "Countdown to my Tokyo trip"
                )
            )
        )
        return PersistedDesktopState(
            gridItems = defaultWidgets,
            pinnedPackages = emptyList()
        )
    }
}
