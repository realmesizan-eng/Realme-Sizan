package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.example.data.local.AppPreferences
import com.example.ui.navigation.AutoReplyNavHost
import com.example.ui.theme.AutoReplyAITheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var appPreferences: AppPreferences

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val settings by appPreferences.settingsFlow.collectAsState(initial = null)
            settings?.let { loaded ->
                AutoReplyAITheme(darkTheme = loaded.darkMode) {
                    AutoReplyNavHost(initialOnboardingDone = loaded.onboardingDone)
                }
            }
        }
    }
}
