package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.AppPreferences
import com.example.widget.AutoReplyWidgetProvider
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class AutoReplyForegroundService : Service() {

    @Inject lateinit var appPreferences: AppPreferences

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCreate() {
        super.onCreate()
        ensureChannels(this)
        val initial = buildPersistentNotification(this, isStopped = false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID_FOREGROUND,
                initial,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(NOTIFICATION_ID_FOREGROUND, initial)
        }

        serviceScope.launch {
            appPreferences.settingsFlow.collectLatest { settings ->
                val manager = getSystemService(NotificationManager::class.java)
                manager.notify(
                    NOTIFICATION_ID_FOREGROUND,
                    buildPersistentNotification(this@AutoReplyForegroundService, settings.emergencyStop)
                )
                AutoReplyWidgetProvider.requestRefresh(this@AutoReplyForegroundService)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val CHANNEL_SERVICE = "autoreply_service_channel"
        const val CHANNEL_ALERTS = "autoreply_alerts_channel"
        const val NOTIFICATION_ID_FOREGROUND = 1001

        fun start(context: Context) {
            val intent = Intent(context, AutoReplyForegroundService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun ensureChannels(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val nm = context.getSystemService(NotificationManager::class.java)
                if (nm.getNotificationChannel(CHANNEL_SERVICE) == null) {
                    nm.createNotificationChannel(
                        NotificationChannel(
                            CHANNEL_SERVICE,
                            "AutoReply AI স্ট্যাটাস",
                            NotificationManager.IMPORTANCE_LOW
                        ).apply {
                            description = "অটো রিপ্লাই সার্ভিস চালু রাখার স্থায়ী নোটিফিকেশন"
                        }
                    )
                }
                if (nm.getNotificationChannel(CHANNEL_ALERTS) == null) {
                    nm.createNotificationChannel(
                        NotificationChannel(
                            CHANNEL_ALERTS,
                            "জরুরি সতর্কতা ও অর্ডার",
                            NotificationManager.IMPORTANCE_HIGH
                        ).apply {
                            description = "হ্যান্ডওভার, নতুন অর্ডার ও অজানা প্রশ্নের নোটিফিকেশন"
                        }
                    )
                }
            }
        }

        fun buildPersistentNotification(context: Context, isStopped: Boolean): Notification {
            val openAppIntent = PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val toggleIntent = PendingIntent.getBroadcast(
                context,
                1,
                Intent(context, EmergencyStopReceiver::class.java).apply {
                    action = EmergencyStopReceiver.ACTION_TOGGLE
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val title = if (isStopped) {
                "AutoReply AI (জরুরি স্টপ চালু)"
            } else {
                "AutoReply AI সক্রিয় আছে"
            }
            val text = if (isStopped) {
                "সব অটো রিপ্লাই সাময়িকভাবে বন্ধ আছে। চালু করতে ট্যাপ করুন।"
            } else {
                "WhatsApp ও TikTok মেসেজ পর্যবেক্ষণ করছে"
            }
            val actionLabel = if (isStopped) "পুনরায় চালু করুন" else "জরুরি স্টপ"

            return NotificationCompat.Builder(context, CHANNEL_SERVICE)
                .setSmallIcon(R.mipmap.ic_launcher_round)
                .setContentTitle(title)
                .setContentText(text)
                .setContentIntent(openAppIntent)
                .setOngoing(true)
                .addAction(0, actionLabel, toggleIntent)
                .build()
        }

        fun postAlertNotification(
            context: Context,
            notificationId: Int,
            title: String,
            body: String
        ) {
            ensureChannels(context)
            val openAppIntent = PendingIntent.getActivity(
                context,
                notificationId,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val nm = context.getSystemService(NotificationManager::class.java)
            val notification = NotificationCompat.Builder(context, CHANNEL_ALERTS)
                .setSmallIcon(R.mipmap.ic_launcher_round)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(openAppIntent)
                .build()
            nm.notify(notificationId, notification)
        }
    }
}
