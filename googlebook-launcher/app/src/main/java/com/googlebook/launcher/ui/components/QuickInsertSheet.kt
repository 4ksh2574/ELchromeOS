package com.googlebook.launcher.ui.components

import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.googlebook.launcher.model.ClipboardEntry
import com.googlebook.launcher.model.InstalledAppInfo
import com.googlebook.launcher.model.QuickInsertTab
import com.googlebook.launcher.model.RecentMediaItem
import com.googlebook.launcher.model.WindowSnapState
import com.googlebook.launcher.ui.theme.GbMotion
import java.util.Locale

private val quickEmojis = listOf(
    "✨", "🚀", "🔥", "✅", "📌", "💡", "🎯", "📅",
    "📊", "📝", "🤝", "👏", "🙌", "❤️", "⚡", "🌈",
    "✈️", "🇯🇵", "☕", "🎧", "💻", "📱", "🧠", "🛠️"
)

@Composable
fun QuickInsertSheet(
    visible: Boolean,
    activeTab: QuickInsertTab,
    query: String,
    installedApps: List<InstalledAppInfo>,
    clipboardEntries: List<ClipboardEntry>,
    recentMedia: List<RecentMediaItem>,
    ramblerCleanedText: String,
    isRamblerProcessing: Boolean,
    hasAudioPermission: Boolean,
    onSelectTab: (QuickInsertTab) -> Unit,
    onQueryChange: (String) -> Unit,
    onLaunchApp: (InstalledAppInfo, WindowSnapState) -> Unit,
    onCopyText: (String) -> Unit,
    onOpenMedia: (RecentMediaItem) -> Unit,
    onRequestMediaPermission: () -> Unit,
    onRequestAudioPermission: () -> Unit,
    onRunRamblerCleanup: (String, String) -> Unit,
    onOpenCreateWidget: () -> Unit,
    onActivateMagicPointer: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var rawSpeechText by remember { mutableStateOf("") }
    var ramblerStyle by remember { mutableStateOf("Prose") }
    var isListening by remember { mutableStateOf(false) }

    val speechRecognizer = remember(context) {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            SpeechRecognizer.createSpeechRecognizer(context)
        } else null
    }

    DisposableEffect(speechRecognizer) {
        speechRecognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { isListening = true }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { isListening = false }
            override fun onError(error: Int) { isListening = false }
            override fun onResults(results: Bundle?) {
                isListening = false
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!text.isNullOrBlank()) {
                    rawSpeechText = if (rawSpeechText.isBlank()) text else "$rawSpeechText $text"
                    onRunRamblerCleanup(rawSpeechText, ramblerStyle)
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!partial.isNullOrBlank()) {
                    rawSpeechText = partial
                }
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        onDispose {
            speechRecognizer?.destroy()
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(GbMotion.expressiveEffects()) +
            slideInVertically(GbMotion.expressiveSpatial()) { it / 5 },
        exit = fadeOut(GbMotion.expressiveEffects()) +
            slideOutVertically(GbMotion.expressiveSpatial()) { it / 5 },
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background.copy(alpha = 0.42f))
                .clickable { onDismiss() }
                .padding(start = 24.dp, end = 24.dp, bottom = 84.dp),
            contentAlignment = Alignment.BottomStart
        ) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.97f),
                tonalElevation = 14.dp,
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth(0.92f)
                    .heightIn(max = 470.dp)
                    .fillMaxHeight(0.92f)
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant,
                        shape = RoundedCornerShape(28.dp)
                    )
                    .clickable(enabled = false) {}
            ) {
                Column(modifier = Modifier.fillMaxSize().padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = query,
                            onValueChange = onQueryChange,
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            placeholder = { Text("Quick Insert • Apps, clipboard, emoji, files, Rambler...") },
                            singleLine = true,
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close Quick Insert")
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    PrimaryTabRow(selectedTabIndex = activeTab.ordinal) {
                        QuickInsertTab.entries.forEach { tab ->
                            Tab(
                                selected = activeTab == tab,
                                onClick = { onSelectTab(tab) },
                                text = { Text(tab.title) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    when (activeTab) {
                        QuickInsertTab.SEARCH -> {
                            val matches = remember(installedApps, query) {
                                installedApps.filter {
                                    query.isBlank() || it.label.contains(query, ignoreCase = true)
                                }.take(12)
                            }
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                item {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(onClick = {
                                            onDismiss()
                                            onOpenCreateWidget()
                                        }) {
                                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Create My Widget")
                                        }
                                        OutlinedButton(onClick = {
                                            onDismiss()
                                            onActivateMagicPointer()
                                        }) {
                                            Text("Launch Magic Pointer")
                                        }
                                        OutlinedButton(onClick = { onSelectTab(QuickInsertTab.RAMBLER) }) {
                                            Icon(Icons.Rounded.GraphicEq, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Voice Rambler")
                                        }
                                    }
                                }
                                items(matches, key = { "${it.packageName}/${it.activityName}" }) { app ->
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onLaunchApp(app, WindowSnapState.FLOATING) }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            AppDrawableIcon(
                                                drawable = app.icon,
                                                contentDescription = app.label,
                                                modifier = Modifier.size(28.dp)
                                            )
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Text(
                                                text = app.label,
                                                style = MaterialTheme.typography.titleMedium,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                text = "Floating Window",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        QuickInsertTab.CLIPBOARD -> {
                            val filteredClips = clipboardEntries.filter {
                                query.isBlank() || it.text.contains(query, ignoreCase = true)
                            }
                            if (filteredClips.isEmpty()) {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "Clipboard history is empty. Copy any text to see it here.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            } else {
                                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(filteredClips, key = { it.id }) { clip ->
                                        Surface(
                                            shape = RoundedCornerShape(16.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { onCopyText(clip.text) }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(12.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = clip.text,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Icon(
                                                    imageVector = Icons.Rounded.ContentCopy,
                                                    contentDescription = "Copy",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        QuickInsertTab.EMOJI -> {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(8),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(quickEmojis) { emoji ->
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        modifier = Modifier
                                            .height(48.dp)
                                            .clickable { onCopyText(emoji) }
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(text = emoji, fontSize = 22.sp)
                                        }
                                    }
                                }
                            }
                        }

                        QuickInsertTab.FILES -> {
                            if (recentMedia.isEmpty()) {
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "No recent media loaded yet.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Button(onClick = onRequestMediaPermission) {
                                        Text("Grant Media Access")
                                    }
                                }
                            } else {
                                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(recentMedia, key = { it.id }) { item ->
                                        Surface(
                                            shape = RoundedCornerShape(16.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { onOpenMedia(item) }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(12.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(Icons.Rounded.Image, contentDescription = null)
                                                Spacer(modifier = Modifier.width(10.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = item.displayName,
                                                        style = MaterialTheme.typography.titleMedium,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = item.mimeType,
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

                        QuickInsertTab.RAMBLER -> {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf("Prose", "Bullets", "Email").forEach { style ->
                                            FilterChip(
                                                selected = ramblerStyle == style,
                                                onClick = { ramblerStyle = style },
                                                label = { Text(style) }
                                            )
                                        }
                                    }

                                    Button(
                                        onClick = {
                                            if (!hasAudioPermission) {
                                                onRequestAudioPermission()
                                            } else if (isListening) {
                                                speechRecognizer?.stopListening()
                                                isListening = false
                                            } else if (speechRecognizer != null) {
                                                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                                    putExtra(
                                                        RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                                        RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                                                    )
                                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                                                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                                                }
                                                speechRecognizer.startListening(intent)
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            when {
                                                !hasAudioPermission -> "Allow Mic"
                                                isListening -> "Stop"
                                                else -> "Speak"
                                            }
                                        )
                                    }
                                }

                                OutlinedTextField(
                                    value = rawSpeechText,
                                    onValueChange = { rawSpeechText = it },
                                    label = { Text("Raw spoken thoughts (or type to test cleanup)") },
                                    maxLines = 3,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Button(
                                        enabled = rawSpeechText.isNotBlank() && !isRamblerProcessing,
                                        onClick = { onRunRamblerCleanup(rawSpeechText, ramblerStyle) }
                                    ) {
                                        if (isRamblerProcessing) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(16.dp),
                                                strokeWidth = 2.dp
                                            )
                                        } else {
                                            Text("Clean & Structure")
                                        }
                                    }

                                    if (ramblerCleanedText.isNotBlank()) {
                                        OutlinedButton(onClick = { onCopyText(ramblerCleanedText) }) {
                                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Copy Result")
                                        }
                                    }
                                }

                                if (ramblerCleanedText.isNotBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp)) {
                                            Text(
                                                text = "Rambler Output",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = ramblerCleanedText,
                                                style = MaterialTheme.typography.bodyMedium
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
