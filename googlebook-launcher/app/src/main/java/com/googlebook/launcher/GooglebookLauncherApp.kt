package com.googlebook.launcher

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.content.Context
import android.os.Build

class GooglebookLauncherApp : Application() {

    companion object {
        const val APP_WIDGET_HOST_ID = 1042
        const val MAGIC_POINTER_CHANNEL_ID = "googlebook_magic_pointer_overlay"
        const val WINDOW_CHROME_CHANNEL_ID = "googlebook_window_chrome_overlay"
    }

    lateinit var appWidgetHost: AppWidgetHost
        private set
    lateinit var appWidgetManager: AppWidgetManager
        private set

    override fun onCreate() {
        super.onCreate()
        appWidgetManager = AppWidgetManager.getInstance(this)
        appWidgetHost = AppWidgetHost(this, APP_WIDGET_HOST_ID)
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(
                NotificationChannel(
                    MAGIC_POINTER_CHANNEL_ID,
                    getString(R.string.magic_pointer_channel_name),
                    NotificationManager.IMPORTANCE_LOW
                )
            )
            nm.createNotificationChannel(
                NotificationChannel(
                    WINDOW_CHROME_CHANNEL_ID,
                    getString(R.string.window_chrome_channel_name),
                    NotificationManager.IMPORTANCE_LOW
                )
            )
        }
    }
}
