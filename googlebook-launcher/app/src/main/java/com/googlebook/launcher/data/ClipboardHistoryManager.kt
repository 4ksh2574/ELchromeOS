package com.googlebook.launcher.data

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import com.googlebook.launcher.model.ClipboardEntry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

class ClipboardHistoryManager(context: Context) {

    private val clipboardManager =
        context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager

    private val _entries = MutableStateFlow<List<ClipboardEntry>>(emptyList())
    val entries: StateFlow<List<ClipboardEntry>> = _entries.asStateFlow()

    private val listener = ClipboardManager.OnPrimaryClipChangedListener {
        captureCurrentClip()
    }

    fun startObserving() {
        captureCurrentClip()
        clipboardManager.addPrimaryClipChangedListener(listener)
    }

    fun stopObserving() {
        clipboardManager.removePrimaryClipChangedListener(listener)
    }

    fun copyToClipboard(text: String) {
        val clip = ClipData.newPlainText("Googlebook Quick Insert", text)
        clipboardManager.setPrimaryClip(clip)
        prependEntry(text)
    }

    private fun captureCurrentClip() {
        val clip = runCatching { clipboardManager.primaryClip }.getOrNull() ?: return
        if (clip.itemCount <= 0) return
        val text = clip.getItemAt(0)?.text?.toString()?.trim().orEmpty()
        if (text.isNotEmpty()) {
            prependEntry(text)
        }
    }

    private fun prependEntry(text: String) {
        val current = _entries.value
        if (current.firstOrNull()?.text == text) return
        val updated = listOf(
            ClipboardEntry(
                id = UUID.randomUUID().toString(),
                text = text,
                timestamp = System.currentTimeMillis()
            )
        ) + current.filterNot { it.text == text }
        _entries.value = updated.take(15)
    }
}
