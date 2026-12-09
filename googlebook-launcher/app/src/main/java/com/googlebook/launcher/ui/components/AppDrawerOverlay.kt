package com.googlebook.launcher.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.googlebook.launcher.model.AppCategory
import com.googlebook.launcher.model.InstalledAppInfo
import com.googlebook.launcher.model.RecentMediaItem
import com.googlebook.launcher.model.WindowSnapState
import com.googlebook.launcher.ui.theme.GbMotion

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppDrawerOverlay(
    visible: Boolean,
    installedApps: List<InstalledAppInfo>,
    continueOnApps: List<InstalledAppInfo>,
    recentMedia: List<RecentMediaItem>,
    selectedCategory: AppCategory,
    query: String,
    pinnedPackages: List<String>,
    hasUsageStatsPermission: Boolean,
    onQueryChange: (String) -> Unit,
    onCategoryChange: (AppCategory) -> Unit,
    onLaunchApp: (InstalledAppInfo, WindowSnapState) -> Unit,
    onPinToShelf: (String) -> Unit,
    onPinToDesktop: (InstalledAppInfo) -> Unit,
    onOpenAppInfo: (String) -> Unit,
    onOpenMediaItem: (RecentMediaItem) -> Unit,
    onRequestUsagePermission: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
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
                .background(MaterialTheme.colorScheme.background.copy(alpha = 0.45f))
                .clickable { onDismiss() }
                .padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 84.dp),
            contentAlignment = Alignment.BottomStart
        ) {
            Surface(
                shape = RoundedCornerShape(32.dp),
                color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.96f),
                tonalElevation = 14.dp,
                modifier = Modifier
                    .widthIn(max = 860.dp)
                    .fillMaxWidth(0.94f)
                    .heightIn(max = 540.dp)
                    .fillMaxHeight(0.92f)
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant,
                        shape = RoundedCornerShape(32.dp)
                    )
                    .clickable(enabled = false) {}
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp)
                ) {
                    // Search header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = query,
                            onValueChange = onQueryChange,
                            leadingIcon = {
                                Icon(Icons.Rounded.Search, contentDescription = null)
                            },
                            placeholder = { Text("Search installed apps, tools, and packages...") },
                            singleLine = true,
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close App Drawer")
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // "Continue on" Handoff & Recent App Bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Devices,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Continue on • Recent & Handoff",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (!hasUsageStatsPermission) {
                            TextButton(onClick = onRequestUsagePermission) {
                                Text("Enable Usage Access")
                            }
                        }
                    }

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(vertical = 6.dp)
                    ) {
                        items(continueOnApps, key = { "cont_${it.packageName}_${it.activityName}" }) { app ->
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier
                                    .width(172.dp)
                                    .clickable { onLaunchApp(app, WindowSnapState.FLOATING) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AppDrawableIcon(
                                        drawable = app.icon,
                                        contentDescription = app.label,
                                        modifier = Modifier.size(30.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column {
                                        Text(
                                            text = app.label,
                                            style = MaterialTheme.typography.labelLarge,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "Resume window",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Quick Media / File Strip (when available)
                    if (recentMedia.isNotEmpty()) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(bottom = 8.dp)
                        ) {
                            items(recentMedia.take(6), key = { it.id }) { media ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    modifier = Modifier.clickable { onOpenMediaItem(media) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Image,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = media.displayName,
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.width(110.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Category filter chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AppCategory.entries.forEach { category ->
                            FilterChip(
                                selected = selectedCategory == category,
                                onClick = { onCategoryChange(category) },
                                label = { Text(category.label) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    val filteredApps = remember(installedApps, selectedCategory, query) {
                        installedApps.filter { app ->
                            val catMatch = selectedCategory == AppCategory.ALL || app.category == selectedCategory
                            val queryMatch = query.isBlank() ||
                                app.label.contains(query, ignoreCase = true) ||
                                app.packageName.contains(query, ignoreCase = true)
                            catMatch && queryMatch
                        }
                    }

                    LazyVerticalGrid(
                        columns = GridCells.Fixed(6),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(filteredApps, key = { "${it.packageName}/${it.activityName}" }) { app ->
                            var menuOpen by remember { mutableStateOf(false) }
                            val isPinned = app.packageName in pinnedPackages

                            Box(contentAlignment = Alignment.Center) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(18.dp))
                                        .combinedClickable(
                                            onClick = { onLaunchApp(app, WindowSnapState.FLOATING) },
                                            onLongClick = { menuOpen = true }
                                        )
                                        .padding(vertical = 8.dp, horizontal = 4.dp)
                                ) {
                                    AppDrawableIcon(
                                        drawable = app.icon,
                                        contentDescription = app.label,
                                        modifier = Modifier.size(44.dp)
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = app.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center
                                    )
                                }

                                DropdownMenu(
                                    expanded = menuOpen,
                                    onDismissRequest = { menuOpen = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Launch Freeform Window") },
                                        onClick = {
                                            menuOpen = false
                                            onLaunchApp(app, WindowSnapState.FLOATING)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Snap Left Half") },
                                        onClick = {
                                            menuOpen = false
                                            onLaunchApp(app, WindowSnapState.LEFT_HALF)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Snap Right Half") },
                                        onClick = {
                                            menuOpen = false
                                            onLaunchApp(app, WindowSnapState.RIGHT_HALF)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(if (isPinned) "Unpin from Shelf" else "Pin to Shelf") },
                                        onClick = {
                                            menuOpen = false
                                            onPinToShelf(app.packageName)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Add Shortcut to Desktop") },
                                        onClick = {
                                            menuOpen = false
                                            onPinToDesktop(app)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("App Info") },
                                        onClick = {
                                            menuOpen = false
                                            onOpenAppInfo(app.packageName)
                                        }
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
