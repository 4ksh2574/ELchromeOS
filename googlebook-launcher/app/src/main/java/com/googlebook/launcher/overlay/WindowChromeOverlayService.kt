package com.googlebook.launcher.overlay

import android.app.Notification
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CropSquare
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Minimize
import androidx.compose.material.icons.rounded.ViewSidebar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.googlebook.launcher.GooglebookLauncherApp
import com.googlebook.launcher.MainActivity
import com.googlebook.launcher.model.DesktopWindowRecord
import com.googlebook.launcher.ui.theme.GooglebookTheme
import kotlin.math.roundToInt

class WindowChromeOverlayService : LifecycleService(), SavedStateRegistryOwner {

    companion object {
        private const val NOTIFICATION_ID = 4102
        private const val EXTRA_ACTIVE_LABEL = "extra_active_label"
        private const val EXTRA_ACTIVE_PACKAGE = "extra_active_package"
        private const val EXTRA_WINDOW_COUNT = "extra_window_count"

        fun startOrUpdate(
            context: Context,
            activeWindow: DesktopWindowRecord,
            allWindows: List<DesktopWindowRecord>
        ) {
            if (!Settings.canDrawOverlays(context)) return
            val intent = Intent(context, WindowChromeOverlayService::class.java).apply {
                putExtra(EXTRA_ACTIVE_LABEL, activeWindow.label)
                putExtra(EXTRA_ACTIVE_PACKAGE, activeWindow.packageName)
                putExtra(EXTRA_WINDOW_COUNT, allWindows.size)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }

    private val savedStateController = SavedStateRegistryController.create(this)
    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateController.savedStateRegistry

    private lateinit var windowManager: WindowManager
    private var chromeView: ComposeView? = null
    private lateinit var layoutParams: WindowManager.LayoutParams

    private var activeAppLabel by mutableStateOf("Desktop App")
    private var activePackage by mutableStateOf("")
    private var openWindowCount by mutableStateOf(1)

    override fun onCreate() {
        super.onCreate()
        savedStateController.performRestore(null)
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager

        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        attachFloatingChrome()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        intent?.let {
            activeAppLabel = it.getStringExtra(EXTRA_ACTIVE_LABEL) ?: activeAppLabel
            activePackage = it.getStringExtra(EXTRA_ACTIVE_PACKAGE) ?: activePackage
            openWindowCount = it.getIntExtra(EXTRA_WINDOW_COUNT, openWindowCount)
        }
        return START_STICKY
    }

    override fun onDestroy() {
        chromeView?.let { runCatching { windowManager.removeView(it) } }
        chromeView = null
        super.onDestroy()
    }

    private fun attachFloatingChrome() {
        if (chromeView != null) return

        layoutParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            x = 0
            y = 14
        }

        val view = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@WindowChromeOverlayService)
            setViewTreeSavedStateRegistryOwner(this@WindowChromeOverlayService)
            setContent {
                GooglebookTheme {
                    FloatingWindowChromePill(
                        appLabel = activeAppLabel,
                        windowCount = openWindowCount,
                        onDragDelta = { dx, dy ->
                            layoutParams.x += dx.roundToInt()
                            layoutParams.y += dy.roundToInt()
                            runCatching { windowManager.updateViewLayout(this, layoutParams) }
                        },
                        onSnapLeft = { sendWindowAction("SNAP_LEFT") },
                        onSnapRight = { sendWindowAction("SNAP_RIGHT") },
                        onMaximize = { sendWindowAction("MAXIMIZE") },
                        onHomeDesktop = {
                            val home = Intent(this@WindowChromeOverlayService, MainActivity::class.java).apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                            }
                            startActivity(home)
                        },
                        onMagicPointer = { MagicPointerOverlayService.startOverlay(this@WindowChromeOverlayService) },
                        onDismiss = { stopSelf() }
                    )
                }
            }
        }

        chromeView = view
        windowManager.addView(view, layoutParams)
    }

    private fun sendWindowAction(action: String) {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
            putExtra("extra_window_action", action)
            putExtra("extra_target_package", activePackage)
        }
        startActivity(intent)
    }

    private fun buildNotification(): Notification {
        return NotificationCompat.Builder(this, GooglebookLauncherApp.WINDOW_CHROME_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_gallery)
            .setContentTitle("Desktop Window Chrome")
            .setContentText("Floating controls active for $activeAppLabel")
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }
}

@Composable
private fun FloatingWindowChromePill(
    appLabel: String,
    windowCount: Int,
    onDragDelta: (Float, Float) -> Unit,
    onSnapLeft: () -> Unit,
    onSnapRight: () -> Unit,
    onMaximize: () -> Unit,
    onHomeDesktop: () -> Unit,
    onMagicPointer: () -> Unit,
    onDismiss: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = Color(0xEE181D27),
        tonalElevation = 10.dp,
        modifier = Modifier
            .border(1.dp, Color(0x55A8C7FA), RoundedCornerShape(999.dp))
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    onDragDelta(dragAmount.x, dragAmount.y)
                }
            }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = "$appLabel • $windowCount open",
                color = Color(0xFFE3E7F0),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 6.dp, end = 6.dp)
            )
            IconButton(onClick = onMagicPointer, modifier = Modifier.size(30.dp)) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = "Magic Pointer",
                    tint = Color(0xFFA8C7FA),
                    modifier = Modifier.size(16.dp)
                )
            }
            IconButton(onClick = onSnapLeft, modifier = Modifier.size(30.dp)) {
                Icon(
                    imageVector = Icons.Rounded.ViewSidebar,
                    contentDescription = "Snap Left",
                    tint = Color(0xFFC2E7FF),
                    modifier = Modifier.size(16.dp)
                )
            }
            IconButton(onClick = onMaximize, modifier = Modifier.size(30.dp)) {
                Icon(
                    imageVector = Icons.Rounded.CropSquare,
                    contentDescription = "Maximize",
                    tint = Color(0xFFE3E7F0),
                    modifier = Modifier.size(15.dp)
                )
            }
            IconButton(onClick = onSnapRight, modifier = Modifier.size(30.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Minimize,
                    contentDescription = "Snap Right",
                    tint = Color(0xFFC2E7FF),
                    modifier = Modifier.size(16.dp)
                )
            }
            IconButton(onClick = onHomeDesktop, modifier = Modifier.size(30.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Home,
                    contentDescription = "Return to Desktop",
                    tint = Color(0xFF81C995),
                    modifier = Modifier.size(16.dp)
                )
            }
            Spacer(modifier = Modifier.width(2.dp))
            IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Hide Chrome",
                    tint = Color(0xFFF2B8B5),
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}
