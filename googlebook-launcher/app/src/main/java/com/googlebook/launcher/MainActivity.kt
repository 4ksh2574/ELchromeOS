package com.googlebook.launcher

import android.Manifest
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Intent
import android.content.pm.ActivityInfo
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.googlebook.launcher.model.WindowSnapState
import com.googlebook.launcher.ui.DesktopShellScreen
import com.googlebook.launcher.ui.theme.GooglebookTheme
import com.googlebook.launcher.viewmodel.DesktopViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: DesktopViewModel by viewModels()
    private val app: GooglebookLauncherApp
        get() = application as GooglebookLauncherApp

    private var pendingWidgetId: Int = -1
    private var pendingProviderInfo: AppWidgetProviderInfo? = null

    private lateinit var bindWidgetLauncher: ActivityResultLauncher<Intent>
    private lateinit var configureWidgetLauncher: ActivityResultLauncher<Intent>
    private lateinit var permissionLauncher: ActivityResultLauncher<Array<String>>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Lock orientation to landscape for desktop shell consistency
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE

        // Edge-to-edge desktop mode hiding system navigation bars in favor of Googlebook Shelf
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val insetsController = WindowCompat.getInsetsController(window, window.decorView)
        insetsController.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        insetsController.hide(WindowInsetsCompat.Type.systemBars())

        registerActivityLaunchers()

        // Home launcher back button closes open overlays instead of exiting the launcher
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                viewModel.toggleAppDrawer(false)
                viewModel.toggleQuickInsert(false)
                viewModel.toggleQuickSettings(false)
                viewModel.dismissMagicPointer()
            }
        })

        handleWindowChromeIntent(intent)

        setContent {
            GooglebookTheme(useDynamicWallpaperColors = true) {
                DesktopShellScreen(
                    viewModel = viewModel,
                    app = app,
                    onRequestBindAppWidget = ::beginBindAppWidget,
                    onRequestMediaPermission = ::requestMediaPermission,
                    onRequestAudioPermission = ::requestAudioPermission
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleWindowChromeIntent(intent)
    }

    override fun onStart() {
        super.onStart()
        runCatching { app.appWidgetHost.startListening() }
        viewModel.startMonitoring()
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshSystemAndMedia()
    }

    override fun onStop() {
        super.onStop()
        viewModel.stopMonitoring()
        runCatching { app.appWidgetHost.stopListening() }
    }

    private fun registerActivityLaunchers() {
        bindWidgetLauncher = registerForActivityResult(
            ActivityResultContracts.StartActivityForResult()
        ) { result ->
            val info = pendingProviderInfo
            if (result.resultCode == RESULT_OK && pendingWidgetId != -1 && info != null) {
                configureOrPlaceAppWidget(pendingWidgetId, info)
            } else {
                cleanupPendingWidget()
            }
        }

        configureWidgetLauncher = registerForActivityResult(
            ActivityResultContracts.StartActivityForResult()
        ) { result ->
            val info = pendingProviderInfo
            if (result.resultCode == RESULT_OK && pendingWidgetId != -1 && info != null) {
                viewModel.addNativeAppWidget(pendingWidgetId, info)
                pendingWidgetId = -1
                pendingProviderInfo = null
            } else {
                cleanupPendingWidget()
            }
        }

        permissionLauncher = registerForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) {
            viewModel.refreshSystemAndMedia()
        }
    }

    private fun beginBindAppWidget(info: AppWidgetProviderInfo) {
        val widgetId = app.appWidgetHost.allocateAppWidgetId()
        pendingWidgetId = widgetId
        pendingProviderInfo = info

        val allowed = app.appWidgetManager.bindAppWidgetIdIfAllowed(widgetId, info.provider)
        if (allowed) {
            configureOrPlaceAppWidget(widgetId, info)
        } else {
            val bindIntent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, info.profile)
            }
            bindWidgetLauncher.launch(bindIntent)
        }
    }

    private fun configureOrPlaceAppWidget(widgetId: Int, info: AppWidgetProviderInfo) {
        val configureComponent = info.configure
        if (configureComponent != null) {
            val configIntent = Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).apply {
                component = configureComponent
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
            }
            runCatching {
                configureWidgetLauncher.launch(configIntent)
            }.onFailure {
                // Fallback if widget configure activity is exported=false or restricted
                viewModel.addNativeAppWidget(widgetId, info)
                pendingWidgetId = -1
                pendingProviderInfo = null
            }
        } else {
            viewModel.addNativeAppWidget(widgetId, info)
            pendingWidgetId = -1
            pendingProviderInfo = null
        }
    }

    private fun cleanupPendingWidget() {
        if (pendingWidgetId != -1) {
            runCatching { app.appWidgetHost.deleteAppWidgetId(pendingWidgetId) }
        }
        pendingWidgetId = -1
        pendingProviderInfo = null
    }

    private fun requestMediaPermission() {
        val perms = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(Manifest.permission.READ_MEDIA_IMAGES)
        } else {
            arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
        permissionLauncher.launch(perms)
    }

    private fun requestAudioPermission() {
        permissionLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
    }

    private fun handleWindowChromeIntent(intent: Intent?) {
        val action = intent?.getStringExtra("extra_window_action") ?: return
        val pkg = intent.getStringExtra("extra_target_package") ?: return
        val record = viewModel.uiState.value.runningWindows.firstOrNull { it.packageName == pkg } ?: return
        when (action) {
            "SNAP_LEFT" -> viewModel.focusOrSnapWindow(record.id, WindowSnapState.LEFT_HALF)
            "SNAP_RIGHT" -> viewModel.focusOrSnapWindow(record.id, WindowSnapState.RIGHT_HALF)
            "MAXIMIZE" -> viewModel.focusOrSnapWindow(record.id, WindowSnapState.MAXIMIZED)
        }
    }
}
