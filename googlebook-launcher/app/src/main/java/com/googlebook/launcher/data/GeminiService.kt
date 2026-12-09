package com.googlebook.launcher.data

import android.graphics.Bitmap
import android.util.Base64
import com.googlebook.launcher.BuildConfig
import com.googlebook.launcher.model.GenerativeWidgetKind
import com.googlebook.launcher.model.GenerativeWidgetMetric
import com.googlebook.launcher.model.GenerativeWidgetSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

class GeminiService {

    companion object {
        private const val MODEL = "gemini-2.5-flash"
        private const val ENDPOINT =
            "https://generativelanguage.googleapis.com/v1beta/models/$MODEL:generateContent"
    }

    val isApiKeyConfigured: Boolean
        get() = BuildConfig.GEMINI_API_KEY.isNotBlank() &&
            !BuildConfig.GEMINI_API_KEY.contains("your_gemini_api_key", ignoreCase = true)

    suspend fun generateWidgetSpec(prompt: String): GenerativeWidgetSpec = withContext(Dispatchers.IO) {
        if (!isApiKeyConfigured) {
            return@withContext localFallbackWidgetSpec(prompt)
        }

        val systemInstruction = """
            You design Material 3 Expressive desktop home screen widgets for Googlebook OS.
            Return ONLY valid JSON matching this schema:
            {
              "title": "string (short widget title)",
              "subtitle": "string (concise context line)",
              "kind": "COUNTDOWN | SCOREBOARD | FOCUS_CHECKLIST | METRIC_TRACKER | TRIP_PLANNER | QUOTE_NOTE",
              "accentHex": "#A8C7FA or #D6B4FC or #81C995 or #FDD663 or #F28B82",
              "primaryBadge": "string (short 1-2 word pill badge, e.g. LIVE, 12 DAYS, FOCUS)",
              "targetDateIso": "YYYY-MM-DD or empty string",
              "items": ["array of 2-5 actionable checklist or itinerary lines"],
              "metrics": [{"label": "string", "value": "string", "progress": 0.0_to_1.0_or_null}]
            }
        """.trimIndent()

        val body = JSONObject().apply {
            put("systemInstruction", JSONObject().apply {
                put("parts", JSONArray().put(JSONObject().put("text", systemInstruction)))
            })
            put("contents", JSONArray().put(JSONObject().apply {
                put("role", "user")
                put("parts", JSONArray().put(JSONObject().put("text", "Create a widget for: $prompt")))
            }))
            put("generationConfig", JSONObject().apply {
                put("responseMimeType", "application/json")
                put("temperature", 0.4)
            })
        }

        val responseText = executeGeminiRequest(body)
        if (responseText != null) {
            runCatching {
                val parsed = JSONObject(responseText)
                return@withContext GenerativeWidgetSpec.fromJson(parsed).copy(promptOrigin = prompt)
            }
        }
        localFallbackWidgetSpec(prompt)
    }

    suspend fun analyzeMagicPointer(
        prompt: String,
        regionSummary: String,
        regionBitmap: Bitmap? = null
    ): String = withContext(Dispatchers.IO) {
        if (!isApiKeyConfigured) {
            return@withContext buildString {
                appendLine("Magic Pointer inspected $regionSummary.")
                appendLine()
                appendLine("Prompt: \"$prompt\"")
                append("Add GEMINI_API_KEY in local.properties to enable live Gemini 2.5 Flash multimodal reasoning over screen captures.")
            }
        }

        val parts = JSONArray().apply {
            put(
                JSONObject().put(
                    "text",
                    "You are Googlebook OS Magic Pointer. Selected region context: $regionSummary. User request: $prompt. Provide a concise, actionable desktop answer."
                )
            )
            if (regionBitmap != null) {
                val stream = ByteArrayOutputStream()
                regionBitmap.compress(Bitmap.CompressFormat.PNG, 85, stream)
                val b64 = Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)
                put(
                    JSONObject().put(
                        "inlineData",
                        JSONObject().apply {
                            put("mimeType", "image/png")
                            put("data", b64)
                        }
                    )
                )
            }
        }

        val body = JSONObject().apply {
            put("contents", JSONArray().put(JSONObject().apply {
                put("role", "user")
                put("parts", parts)
            }))
            put("generationConfig", JSONObject().put("temperature", 0.35))
        }

        executeGeminiRequest(body)
            ?: "Unable to reach Gemini right now. Selected region: $regionSummary."
    }

    suspend fun cleanRamblerTranscript(rawSpeech: String, formatStyle: String): String =
        withContext(Dispatchers.IO) {
            val trimmed = rawSpeech.trim()
            if (trimmed.isEmpty()) return@withContext ""
            if (!isApiKeyConfigured) {
                return@withContext deterministicCleanup(trimmed, formatStyle)
            }

            val instruction = when (formatStyle) {
                "Bullets" -> "Clean up this spoken thought. Remove filler words, stutters, and false starts. Format as crisp bullet points."
                "Email" -> "Clean up this spoken thought into a polite, concise email draft without filler words or false starts."
                else -> "Clean up this spoken thought into clear, well-punctuated prose without filler words (um, uh, like, you know) or false starts."
            }

            val body = JSONObject().apply {
                put("contents", JSONArray().put(JSONObject().apply {
                    put("role", "user")
                    put("parts", JSONArray().put(JSONObject().put("text", "$instruction\n\nSpoken input:\n$trimmed")))
                }))
                put("generationConfig", JSONObject().put("temperature", 0.2))
            }

            executeGeminiRequest(body) ?: deterministicCleanup(trimmed, formatStyle)
        }

    private fun executeGeminiRequest(requestBody: JSONObject): String? {
        return runCatching {
            val url = URL("$ENDPOINT?key=${BuildConfig.GEMINI_API_KEY}")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 12_000
                readTimeout = 20_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            }
            conn.outputStream.use { os ->
                os.write(requestBody.toString().toByteArray(Charsets.UTF_8))
            }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val raw = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            conn.disconnect()

            if (code !in 200..299) return null
            val root = JSONObject(raw)
            val candidates = root.optJSONArray("candidates") ?: return null
            val first = candidates.optJSONObject(0) ?: return null
            val content = first.optJSONObject("content") ?: return null
            val parts = content.optJSONArray("parts") ?: return null
            parts.optJSONObject(0)?.optString("text")
        }.getOrNull()
    }

    private fun localFallbackWidgetSpec(prompt: String): GenerativeWidgetSpec {
        val lower = prompt.lowercase()
        return when {
            lower.contains("countdown") || lower.contains("trip") || lower.contains("vacation") ->
                GenerativeWidgetSpec(
                    title = prompt.take(32).replaceFirstChar { it.uppercase() },
                    subtitle = "Generated layout • Local preview",
                    kind = GenerativeWidgetKind.COUNTDOWN,
                    accentHex = "#D6B4FC",
                    primaryBadge = "14 DAYS",
                    items = listOf("Confirm itinerary", "Pack travel adapter", "Download offline maps"),
                    metrics = listOf(
                        GenerativeWidgetMetric("Readiness", "68%", 0.68f),
                        GenerativeWidgetMetric("Status", "On Track", null)
                    ),
                    promptOrigin = prompt
                )
            lower.contains("score") || lower.contains("game") || lower.contains("soccer") || lower.contains("nba") ->
                GenerativeWidgetSpec(
                    title = "Live Match Tracker",
                    subtitle = prompt.take(44),
                    kind = GenerativeWidgetKind.SCOREBOARD,
                    accentHex = "#81C995",
                    primaryBadge = "LIVE",
                    metrics = listOf(
                        GenerativeWidgetMetric("Home", "2", 0.65f),
                        GenerativeWidgetMetric("Away", "1", 0.35f)
                    ),
                    items = listOf("67' — Possession 58%", "Next fixture: Saturday 19:30"),
                    promptOrigin = prompt
                )
            lower.contains("todo") || lower.contains("checklist") || lower.contains("focus") || lower.contains("plan") ->
                GenerativeWidgetSpec(
                    title = "Focus Checklist",
                    subtitle = prompt.take(44),
                    kind = GenerativeWidgetKind.FOCUS_CHECKLIST,
                    accentHex = "#A8C7FA",
                    primaryBadge = "TASKS",
                    items = listOf("Draft key milestones", "Sync notes across devices", "Review action items"),
                    metrics = listOf(GenerativeWidgetMetric("Done", "0 / 3", 0f)),
                    promptOrigin = prompt
                )
            else ->
                GenerativeWidgetSpec(
                    title = prompt.take(30).replaceFirstChar { it.uppercase() },
                    subtitle = "Custom Googlebook Widget",
                    kind = GenerativeWidgetKind.METRIC_TRACKER,
                    accentHex = "#C2E7FF",
                    primaryBadge = "ACTIVE",
                    items = listOf("Tap edit to refine prompt", "Drag corner handle to resize"),
                    metrics = listOf(
                        GenerativeWidgetMetric("Progress", "72%", 0.72f),
                        GenerativeWidgetMetric("State", "Synced", null)
                    ),
                    promptOrigin = prompt
                )
        }
    }

    private fun deterministicCleanup(raw: String, formatStyle: String): String {
        val cleaned = raw
            .replace(Regex("\\b(um+|uh+|er+|ah+|like,|you know,|i mean,)\\b", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\s+"), " ")
            .trim()
            .replaceFirstChar { it.uppercase() }

        return when (formatStyle) {
            "Bullets" -> cleaned
                .split(Regex("[,.;]+"))
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .joinToString("\n") { "• ${it.replaceFirstChar { c -> c.uppercase() }}" }
            "Email" -> "Hi,\n\n$cleaned.\n\nBest regards,"
            else -> if (cleaned.endsWith(".") || cleaned.endsWith("!") || cleaned.endsWith("?")) cleaned else "$cleaned."
        }
    }
}
