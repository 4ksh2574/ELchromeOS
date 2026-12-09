package com.googlebook.launcher.model

import org.json.JSONArray
import org.json.JSONObject

enum class GenerativeWidgetKind {
    COUNTDOWN,
    SCOREBOARD,
    FOCUS_CHECKLIST,
    METRIC_TRACKER,
    TRIP_PLANNER,
    QUOTE_NOTE
}

data class GenerativeWidgetMetric(
    val label: String,
    val value: String,
    val progress: Float? = null
)

data class GenerativeWidgetSpec(
    val title: String,
    val subtitle: String,
    val kind: GenerativeWidgetKind,
    val accentHex: String,
    val primaryBadge: String,
    val targetDateIso: String? = null,
    val items: List<String> = emptyList(),
    val checkedIndices: Set<Int> = emptySet(),
    val metrics: List<GenerativeWidgetMetric> = emptyList(),
    val promptOrigin: String = ""
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("title", title)
        put("subtitle", subtitle)
        put("kind", kind.name)
        put("accentHex", accentHex)
        put("primaryBadge", primaryBadge)
        put("targetDateIso", targetDateIso ?: "")
        put("promptOrigin", promptOrigin)
        put("items", JSONArray(items))
        put("checkedIndices", JSONArray(checkedIndices.toList()))
        put("metrics", JSONArray().apply {
            metrics.forEach { m ->
                put(JSONObject().apply {
                    put("label", m.label)
                    put("value", m.value)
                    if (m.progress != null) put("progress", m.progress.toDouble())
                })
            }
        })
    }

    companion object {
        fun fromJson(obj: JSONObject): GenerativeWidgetSpec {
            val kindName = obj.optString("kind", GenerativeWidgetKind.METRIC_TRACKER.name)
            val parsedKind = GenerativeWidgetKind.entries.firstOrNull {
                it.name.equals(kindName, ignoreCase = true)
            } ?: GenerativeWidgetKind.METRIC_TRACKER

            val itemsList = buildList {
                val arr = obj.optJSONArray("items") ?: JSONArray()
                for (i in 0 until arr.length()) {
                    add(arr.optString(i))
                }
            }

            val checked = buildSet {
                val arr = obj.optJSONArray("checkedIndices") ?: JSONArray()
                for (i in 0 until arr.length()) {
                    add(arr.optInt(i))
                }
            }

            val metricsList = buildList {
                val arr = obj.optJSONArray("metrics") ?: JSONArray()
                for (i in 0 until arr.length()) {
                    val m = arr.optJSONObject(i) ?: continue
                    val hasProgress = m.has("progress") && !m.isNull("progress")
                    add(
                        GenerativeWidgetMetric(
                            label = m.optString("label", "Stat"),
                            value = m.optString("value", "--"),
                            progress = if (hasProgress) m.optDouble("progress").toFloat().coerceIn(0f, 1f) else null
                        )
                    )
                }
            }

            return GenerativeWidgetSpec(
                title = obj.optString("title", "Custom Widget"),
                subtitle = obj.optString("subtitle", "Generated for Googlebook OS"),
                kind = parsedKind,
                accentHex = obj.optString("accentHex", "#A8C7FA"),
                primaryBadge = obj.optString("primaryBadge", "LIVE"),
                targetDateIso = obj.optString("targetDateIso").ifBlank { null },
                items = itemsList,
                checkedIndices = checked,
                metrics = metricsList,
                promptOrigin = obj.optString("promptOrigin", "")
            )
        }
    }
}
