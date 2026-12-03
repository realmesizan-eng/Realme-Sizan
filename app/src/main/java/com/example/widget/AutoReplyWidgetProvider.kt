package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.local.AppPreferences
import com.example.data.local.DailyTokenUsageDao
import com.example.service.EmergencyStopReceiver
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

@AndroidEntryPoint
class AutoReplyWidgetProvider : AppWidgetProvider() {

    @Inject lateinit var appPreferences: AppPreferences
    @Inject lateinit var dailyTokenUsageDao: DailyTokenUsageDao

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                updateAllWidgets(context, appWidgetManager, appWidgetIds)
            } finally {
                pending.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, AutoReplyWidgetProvider::class.java))
            if (ids.isNotEmpty()) {
                val pending = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        updateAllWidgets(context, manager, ids)
                    } finally {
                        pending.finish()
                    }
                }
            }
        }
    }

    private suspend fun updateAllWidgets(
        context: Context,
        manager: AppWidgetManager,
        ids: IntArray
    ) {
        val settings = appPreferences.getSnapshot()
        val today = LocalDate.now().toString()
        val usage = dailyTokenUsageDao.getForDate(today)
        val repliesCount = usage?.repliesSent ?: 0

        val openAppIntent = PendingIntent.getActivity(
            context,
            20,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val toggleIntent = PendingIntent.getBroadcast(
            context,
            21,
            Intent(context, EmergencyStopReceiver::class.java).apply {
                action = EmergencyStopReceiver.ACTION_TOGGLE
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        ids.forEach { widgetId ->
            val views = RemoteViews(context.packageName, R.layout.widget_autoreply)
            val statusText = if (settings.emergencyStop) {
                "জরুরি স্টপ চালু • আজ ${repliesCount}টি রিপ্লাই"
            } else {
                "সক্রিয় আছে • আজ ${repliesCount}টি রিপ্লাই"
            }
            views.setTextViewText(R.id.widget_status, statusText)
            views.setTextViewText(
                R.id.widget_toggle_btn,
                if (settings.emergencyStop) "চালু করুন" else "বন্ধ করুন"
            )
            views.setInt(
                R.id.widget_toggle_btn,
                "setBackgroundColor",
                if (settings.emergencyStop) Color.parseColor("#10B981") else Color.parseColor("#EF4444")
            )
            views.setOnClickPendingIntent(R.id.widget_root, openAppIntent)
            views.setOnClickPendingIntent(R.id.widget_toggle_btn, toggleIntent)
            manager.updateAppWidget(widgetId, views)
        }
    }

    companion object {
        const val ACTION_REFRESH = "com.example.ACTION_WIDGET_REFRESH"

        fun requestRefresh(context: Context) {
            val intent = Intent(context, AutoReplyWidgetProvider::class.java).apply {
                action = ACTION_REFRESH
            }
            context.sendBroadcast(intent)
        }
    }
}
