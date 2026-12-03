package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.local.AppPreferences
import com.example.widget.AutoReplyWidgetProvider
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class EmergencyStopReceiver : BroadcastReceiver() {

    @Inject lateinit var appPreferences: AppPreferences

    override fun onReceive(context: Context, intent: Intent?) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (intent?.action) {
                    ACTION_STOP -> appPreferences.setEmergencyStop(true)
                    ACTION_TOGGLE -> appPreferences.toggleEmergencyStop()
                    else -> appPreferences.toggleEmergencyStop()
                }
                AutoReplyWidgetProvider.requestRefresh(context)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_TOGGLE = "com.example.ACTION_TOGGLE_EMERGENCY_STOP"
        const val ACTION_STOP = "com.example.ACTION_EMERGENCY_STOP"
    }
}
