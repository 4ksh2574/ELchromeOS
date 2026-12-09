package com.googlebook.launcher.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.googlebook.launcher.ui.theme.GlowbarSpectrum
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun MagicPointerInAppOverlay(
    visible: Boolean,
    isAnalyzing: Boolean,
    answer: String?,
    hasSystemOverlayPermission: Boolean,
    onAnalyzeRegion: (String, String) -> Unit,
    onPromoteToSystemOverlay: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        var dragStart by remember { mutableStateOf<Offset?>(null) }
        var dragEnd by remember { mutableStateOf<Offset?>(null) }
        var prompt by remember { mutableStateOf("") }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0x6B070A12))
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { offset ->
                            dragStart = offset
                            dragEnd = offset
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            dragEnd = change.position
                        }
                    )
                }
        ) {
            val start = dragStart
            val end = dragEnd

            if (start != null && end != null) {
                val left = min(start.x, end.x)
                val top = min(start.y, end.y)
                val width = abs(end.x - start.x).coerceAtLeast(32f)
                val height = abs(end.y - start.y).coerceAtLeast(32f)

                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRoundRect(
                        brush = Brush.linearGradient(GlowbarSpectrum),
                        topLeft = Offset(left, top),
                        size = Size(width, height),
                        cornerRadius = CornerRadius(24f, 24f),
                        style = Stroke(width = 6f)
                    )
                }

                val maxSheetX = (constraints.maxWidth - 460).coerceAtLeast(24)
                val maxSheetY = (constraints.maxHeight - 260).coerceAtLeast(48)

                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    tonalElevation = 12.dp,
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = (left + 12f).roundToInt().coerceIn(24, maxSheetX),
                                y = (top + height + 16f).roundToInt().coerceIn(48, maxSheetY)
                            )
                        }
                        .widthIn(max = 420.dp)
                        .fillMaxWidth(0.85f)
                        .border(
                            width = 1.5.dp,
                            brush = Brush.linearGradient(GlowbarSpectrum),
                            shape = RoundedCornerShape(24.dp)
                        )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Magic Pointer • Gemini Sheet",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }

                        OutlinedTextField(
                            value = prompt,
                            onValueChange = { prompt = it },
                            placeholder = { Text("Ask about this widget or screen region...") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(onClick = onDismiss) {
                                Text("Close")
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                enabled = prompt.isNotBlank() && !isAnalyzing,
                                onClick = {
                                    onAnalyzeRegion(
                                        prompt,
                                        "Desktop region (${left.toInt()}, ${top.toInt()}, ${width.toInt()}x${height.toInt()})"
                                    )
                                }
                            ) {
                                if (isAnalyzing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Text("Ask Gemini")
                                }
                            }
                        }

                        if (!answer.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh
                            ) {
                                Text(
                                    text = answer,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 24.dp)
                        .border(
                            width = 1.dp,
                            brush = Brush.linearGradient(GlowbarSpectrum),
                            shape = RoundedCornerShape(999.dp)
                        )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Magic Pointer Active — Drag across any area to analyze",
                            style = MaterialTheme.typography.labelLarge
                        )
                        if (!hasSystemOverlayPermission) {
                            OutlinedButton(onClick = onPromoteToSystemOverlay) {
                                Text("Enable Cross-App Overlay")
                            }
                        }
                        TextButton(onClick = onDismiss) {
                            Text("Exit")
                        }
                    }
                }
            }
        }
    }
}
