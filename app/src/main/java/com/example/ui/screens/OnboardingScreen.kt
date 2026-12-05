package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.local.BusinessProfileEntity
import com.example.ui.SystemHelper
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.TrainingViewModel

@Composable
fun OnboardingScreen(
    mainViewModel: MainViewModel,
    trainingViewModel: TrainingViewModel,
    onFinished: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val apiKeys by mainViewModel.apiKeys.collectAsState()
    val profile by trainingViewModel.businessProfile.collectAsState()

    var currentStep by remember { mutableIntStateOf(0) }
    var notifEnabled by remember { mutableStateOf(SystemHelper.isNotificationAccessEnabled(context)) }
    var batteryIgnored by remember { mutableStateOf(SystemHelper.isBatteryOptimizationIgnored(context)) }

    var keyLabel by remember { mutableStateOf("মূল Key") }
    var keyValue by remember { mutableStateOf("") }

    var bizName by remember(profile) { mutableStateOf(profile.businessName) }
    var bizType by remember(profile) { mutableStateOf(profile.businessType) }
    var tone by remember(profile) { mutableStateOf(profile.tone) }
    var langMode by remember(profile) { mutableStateOf(profile.languageMode) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notifEnabled = SystemHelper.isNotificationAccessEnabled(context)
                batteryIgnored = SystemHelper.isBatteryOptimizationIgnored(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .clip(RoundedCornerShape(20.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_hero_dashboard_1796320203097),
                    contentDescription = "AutoReply AI ব্যানার",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(16.dp)
                ) {
                    Text(
                        "AutoReply AI সেটআপ",
                        style = MaterialTheme.typography.headlineMedium,
                        color = androidx.compose.ui.graphics.Color.White
                    )
                    Text(
                        "ধাপ ${currentStep + 1} / ৪ — সহজ সেটআপ",
                        style = MaterialTheme.typography.bodyMedium,
                        color = androidx.compose.ui.graphics.Color(0xFFBDF5DF)
                    )
                }
            }

            LinearProgressIndicator(
                progress = { (currentStep + 1) / 4f },
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
            )

            when (currentStep) {
                0 -> {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text("১. Gemini API Key যোগ করুন", style = MaterialTheme.typography.titleLarge)
                            Text(
                                "আপনার Google AI Studio থেকে পাওয়া Gemini API Key দিন। এটি EncryptedSharedPreferences-এ নিরাপদ থাকবে।",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            OutlinedTextField(
                                value = keyLabel,
                                onValueChange = { keyLabel = it },
                                label = { Text("Key-এর নাম (যেমন: মূল Key)") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = keyValue,
                                onValueChange = { keyValue = it },
                                label = { Text("Gemini API Key (AIza...)") },
                                modifier = Modifier.fillMaxWidth().testTag("onboarding_api_key_input")
                            )
                            Button(
                                onClick = {
                                    if (keyValue.isNotBlank()) {
                                        mainViewModel.addApiKey(keyLabel, keyValue)
                                        keyValue = ""
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                                    .testTag("onboarding_save_key_button")
                            ) {
                                Icon(Icons.Default.Key, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("API Key সংরক্ষণ করুন")
                            }
                            if (apiKeys.isNotEmpty()) {
                                Text(
                                    "সংরক্ষিত Key: ${apiKeys.size}টি (${apiKeys.joinToString { it.label }})",
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
                1 -> {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text("২. নোটিফিকেশন অ্যাক্সেস", style = MaterialTheme.typography.titleLarge)
                            Text(
                                "WhatsApp ও TikTok মেসেজ পড়ে উত্তর দেওয়ার জন্য Notification Access চালু করা প্রয়োজন।",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            AssistChip(
                                onClick = {},
                                label = {
                                    Text(if (notifEnabled) "স্ট্যাটাস: চালু আছে ✓" else "স্ট্যাটাস: বন্ধ আছে")
                                },
                                leadingIcon = {
                                    Icon(
                                        if (notifEnabled) Icons.Default.CheckCircle else Icons.Default.Warning,
                                        contentDescription = null
                                    )
                                }
                            )
                            Button(
                                onClick = { SystemHelper.openNotificationListenerSettings(context) },
                                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                                    .testTag("onboarding_notif_access_btn")
                            ) {
                                Icon(Icons.Default.NotificationsActive, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Notification Access চালু করুন")
                            }
                            if (!notifEnabled) {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            "যদি 'App was denied access' বা 'Restricted setting' দেখায়:",
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Text(
                                            "১) নিচের 'App Info খুলুন' বাটনে চাপুন\n২) উপরে ডানদিকের ৩ ডট (⋮) মেনুতে চাপুন\n৩) 'Allow restricted settings' চালু করে পিন/ফিঙ্গারপ্রিন্ট দিন\n৪) এরপর আবার Notification Access চালু করুন।",
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                        OutlinedButton(
                                            onClick = { SystemHelper.openAppDetailsSettings(context) },
                                            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                                                .testTag("onboarding_restricted_settings_btn")
                                        ) {
                                            Icon(Icons.Default.Security, contentDescription = null)
                                            Spacer(Modifier.width(8.dp))
                                            Text("App Info খুলুন (Restricted Settings)")
                                        }
                                    }
                                }
                            }
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                OutlinedButton(
                                    onClick = {
                                        notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    },
                                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                                ) {
                                    Text("জরুরি অ্যালার্ট নোটিফিকেশন অনুমতি দিন")
                                }
                            }
                        }
                    }
                }
                2 -> {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text("৩. ব্যাটারি অপটিমাইজেশন বন্ধ করুন", style = MaterialTheme.typography.titleLarge)
                            Text(
                                "ফোন লক থাকলেও ব্যাকগ্রাউন্ডে অটো রিপ্লাই চালু রাখতে ব্যাটারি অপটিমাইজেশন বন্ধ করুন।",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            AssistChip(
                                onClick = {},
                                label = {
                                    Text(if (batteryIgnored) "অপটিমাইজেশন: বন্ধ আছে ✓" else "অপটিমাইজেশন: চালু আছে")
                                }
                            )
                            Button(
                                onClick = { SystemHelper.requestIgnoreBatteryOptimization(context) },
                                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                                    .testTag("onboarding_battery_btn")
                            ) {
                                Icon(Icons.Default.BatterySaver, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Battery Optimization বন্ধ করুন")
                            }
                            OutlinedButton(
                                onClick = { SystemHelper.openOemAutostartSettings(context) },
                                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                            ) {
                                Icon(Icons.Default.SettingsApplications, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Autostart সেটিংস খুলুন (Xiaomi/Oppo/Vivo)")
                            }
                        }
                    }
                }
                3 -> {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text("৪. আপনার ব্যবসার তথ্য", style = MaterialTheme.typography.titleLarge)
                            OutlinedTextField(
                                value = bizName,
                                onValueChange = { bizName = it },
                                label = { Text("ব্যবসা বা পেজের নাম") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = bizType,
                                onValueChange = { bizType = it },
                                label = { Text("ব্যবসার ধরন (যেমন: ক্লথিং, গ্যাজেট)") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = tone,
                                onValueChange = { tone = it },
                                label = { Text("কথা বলার ধরন") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = langMode,
                                onValueChange = { langMode = it },
                                label = { Text("ভাষা (বাংলা / English / মিক্স / অটো)") },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (currentStep > 0) {
                    OutlinedButton(
                        onClick = { currentStep-- },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("পেছনে")
                    }
                } else {
                    TextButton(
                        onClick = {
                            mainViewModel.completeOnboarding()
                            onFinished()
                        },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("পরে করব")
                    }
                }

                Button(
                    onClick = {
                        if (currentStep < 3) {
                            currentStep++
                        } else {
                            trainingViewModel.saveProfile(
                                profile.copy(
                                    businessName = bizName,
                                    businessType = bizType,
                                    tone = tone,
                                    languageMode = langMode
                                )
                            )
                            mainViewModel.completeOnboarding()
                            onFinished()
                        }
                    },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("onboarding_next_btn")
                ) {
                    Text(if (currentStep < 3) "পরবর্তী ধাপ" else "শুরু করুন")
                }
            }
        }
    }
}
