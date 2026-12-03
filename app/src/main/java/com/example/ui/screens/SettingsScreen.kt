package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.RuleType
import com.example.ui.SystemHelper
import com.example.ui.theme.DangerRed
import com.example.ui.viewmodel.MainViewModel

@Composable
fun SettingsScreen(
    viewModel: MainViewModel,
    onOpenAnalytics: () -> Unit,
    onReopenOnboarding: () -> Unit
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsState()
    val apiKeys by viewModel.apiKeys.collectAsState()
    val templates by viewModel.quickTemplates.collectAsState()
    val rules by viewModel.contactRules.collectAsState()
    val profile by viewModel.businessProfile.collectAsState()
    val crashLogs by viewModel.crashLogs.collectAsState()

    var newKeyLabel by remember { mutableStateOf("") }
    var newKeyValue by remember { mutableStateOf("") }

    var tplKeywords by remember { mutableStateOf("") }
    var tplReply by remember { mutableStateOf("") }

    var greetingText by remember(profile) { mutableStateOf(profile.greetingMessage) }
    var awayText by remember(profile) { mutableStateOf(profile.awayMessage) }

    var scheduleEnabled by remember(settings) { mutableStateOf(settings.scheduleEnabled) }
    var startHour by remember(settings) { mutableStateOf(settings.scheduleStartHour.toString()) }
    var endHour by remember(settings) { mutableStateOf(settings.scheduleEndHour.toString()) }
    var awayOutside by remember(settings) { mutableStateOf(settings.sendAwayOutsideSchedule) }

    var hourlyLimit by remember(settings) { mutableStateOf(settings.hourlyReplyLimit.toString()) }
    var dailyLimit by remember(settings) { mutableStateOf(settings.dailyReplyLimit.toString()) }
    var tokenLimit by remember(settings) { mutableStateOf(settings.dailyTokenLimit.toString()) }

    var newRuleName by remember { mutableStateOf("") }
    var newRuleType by remember { mutableStateOf(RuleType.BLACKLIST) }

    var showClearConfirm by remember { mutableStateOf(false) }
    var showCrashDialog by remember { mutableStateOf(false) }
    var showOemGuide by remember { mutableStateOf(false) }

    val restorePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let { viewModel.restoreBackupFromUri(it) } }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("সব ডাটা মুছবেন?") },
            text = { Text("সব কথোপকথন, অর্ডার, নলেজ বেস ও API Key স্থায়ীভাবে মুছে যাবে।") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed),
                    onClick = {
                        viewModel.clearAllData()
                        showClearConfirm = false
                    }
                ) { Text("হ্যাঁ, মুছে ফেলুন") }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text("বাতিল") }
            }
        )
    }

    if (showCrashDialog) {
        AlertDialog(
            onDismissRequest = { showCrashDialog = false },
            title = { Text("ক্র্যাশ লগ (${crashLogs.size})") },
            text = {
                if (crashLogs.isEmpty()) {
                    Text("কোনো ক্র্যাশ লগ নেই। অ্যাপ স্থিতিশীলভাবে চলছে।")
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 300.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(crashLogs) { log ->
                            Card {
                                Column(modifier = Modifier.padding(8.dp)) {
                                    Text(log.message, fontWeight = FontWeight.Bold)
                                    Text(SystemHelper.formatTimestamp(log.timestamp), style = MaterialTheme.typography.labelSmall)
                                    Text(log.stackTrace.take(300), style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                if (crashLogs.isNotEmpty()) {
                    TextButton(onClick = { viewModel.clearCrashLogs() }) { Text("সব মুছুন") }
                }
                Button(onClick = { showCrashDialog = false }) { Text("বন্ধ") }
            }
        )
    }

    if (showOemGuide) {
        AlertDialog(
            onDismissRequest = { showOemGuide = false },
            title = { Text("ফোন অনুযায়ী ব্যাটারি ও Autostart গাইড") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("• Xiaomi / Redmi / Poco: Settings > Apps > Manage Apps > AutoReply AI > Autostart চালু + Battery Saver = No restrictions।")
                    Text("• Oppo / Realme: App Info > Battery Usage > Allow background activity + Allow auto-launch চালু করুন।")
                    Text("• Vivo: iManager > App Manager > Autostart Manager > AutoReply AI চালু + High background power consumption অনুমতি দিন।")
                    Text("• Samsung: Device Care > Battery > Background usage limits > Never sleeping apps-এ AutoReply AI যোগ করুন।")
                }
            },
            confirmButton = {
                Button(onClick = { SystemHelper.openOemAutostartSettings(context) }) { Text("সেটিংস খুলুন") }
            },
            dismissButton = {
                TextButton(onClick = { showOemGuide = false }) { Text("বন্ধ") }
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Appearance & General
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("সাধারণ ও থিম", style = MaterialTheme.typography.titleLarge)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("ডার্ক মোড")
                        Switch(checked = settings.darkMode, onCheckedChange = { viewModel.setDarkMode(it) })
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("২৪ ঘণ্টা পর অটো ফলো-আপ")
                        Switch(checked = settings.followUpEnabled, onCheckedChange = { viewModel.setFollowUpEnabled(it) })
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("প্রথম মেসেজে স্বাগত বার্তা")
                        Switch(checked = settings.greetingEnabled, onCheckedChange = { viewModel.setGreetingEnabled(it) })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = settings.appLanguage == "bn",
                            onClick = { viewModel.setAppLanguage("bn") },
                            label = { Text("বাংলা UI") }
                        )
                        FilterChip(
                            selected = settings.appLanguage == "en",
                            onClick = { viewModel.setAppLanguage("en") },
                            label = { Text("English Fallback") }
                        )
                    }
                }
            }
        }

        // Multi API Keys
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Gemini API Keys (স্বয়ংক্রিয় ব্যাকআপ)", style = MaterialTheme.typography.titleLarge)
                    Text("একাধিক Key যোগ করুন — একটির লিমিট শেষ হলে পরের Key ব্যবহার হবে।", style = MaterialTheme.typography.bodyMedium)
                    OutlinedTextField(value = newKeyLabel, onValueChange = { newKeyLabel = it }, label = { Text("Key নাম") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = newKeyValue, onValueChange = { newKeyValue = it }, label = { Text("API Key") }, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = {
                            if (newKeyValue.isNotBlank()) {
                                viewModel.addApiKey(newKeyLabel, newKeyValue)
                                newKeyLabel = ""; newKeyValue = ""
                            }
                        },
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                    ) { Text("Key যোগ করুন") }

                    apiKeys.forEach { key ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(key.label, fontWeight = FontWeight.SemiBold)
                                Text("••••${key.apiKey.takeLast(6)}", style = MaterialTheme.typography.labelSmall)
                                if (key.lastError.isNotBlank()) {
                                    Text(key.lastError, style = MaterialTheme.typography.labelSmall, color = DangerRed)
                                }
                            }
                            Switch(checked = key.isEnabled, onCheckedChange = { viewModel.toggleApiKey(key.id, it) })
                            IconButton(onClick = { viewModel.removeApiKey(key.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "মুছুন")
                            }
                        }
                    }
                }
            }
        }

        // Quick Reply Templates
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("কুইক রিপ্লাই টেমপ্লেট (খরচ কমাতে)", style = MaterialTheme.typography.titleLarge)
                    OutlinedTextField(value = tplKeywords, onValueChange = { tplKeywords = it }, label = { Text("কিওয়ার্ড (কমা দিয়ে: দাম,price)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = tplReply, onValueChange = { tplReply = it }, label = { Text("রেডি উত্তর") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = {
                            if (tplKeywords.isNotBlank() && tplReply.isNotBlank()) {
                                viewModel.addTemplate(tplKeywords, tplReply)
                                tplKeywords = ""; tplReply = ""
                            }
                        },
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                    ) { Text("টেমপ্লেট যোগ করুন") }

                    templates.forEach { tpl ->
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("কিওয়ার্ড: ${tpl.keywords}", fontWeight = FontWeight.SemiBold)
                                Text(tpl.replyText, style = MaterialTheme.typography.bodyMedium)
                            }
                            Switch(checked = tpl.isEnabled, onCheckedChange = { viewModel.toggleTemplate(tpl) })
                            IconButton(onClick = { viewModel.deleteTemplate(tpl.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "মুছুন")
                            }
                        }
                    }
                }
            }
        }

        // Greeting & Away Message
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("স্বাগত ও অ্যাওয়ে মেসেজ", style = MaterialTheme.typography.titleLarge)
                    OutlinedTextField(value = greetingText, onValueChange = { greetingText = it }, label = { Text("প্রথম মেসেজের স্বাগত বার্তা") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = awayText, onValueChange = { awayText = it }, label = { Text("অফিস সময়ের বাইরের বার্তা") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = { viewModel.saveGreetingAndAway(greetingText, awayText) },
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                    ) { Text("বার্তা সংরক্ষণ করুন") }
                }
            }
        }

        // Schedule & Rate Limits
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("সময়সূচি ও লিমিট", style = MaterialTheme.typography.titleLarge)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("নির্দিষ্ট সময়সূচি চালু")
                        Switch(checked = scheduleEnabled, onCheckedChange = { scheduleEnabled = it })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = startHour, onValueChange = { startHour = it }, label = { Text("শুরু (০-২৩)") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = endHour, onValueChange = { endHour = it }, label = { Text("শেষ (০-২৩)") }, modifier = Modifier.weight(1f))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("সময়ের বাইরে অ্যাওয়ে মেসেজ")
                        Switch(checked = awayOutside, onCheckedChange = { awayOutside = it })
                    }
                    Button(
                        onClick = {
                            viewModel.updateSchedule(
                                scheduleEnabled,
                                startHour.toIntOrNull()?.coerceIn(0, 23) ?: 9,
                                endHour.toIntOrNull()?.coerceIn(0, 23) ?: 22,
                                awayOutside
                            )
                        },
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                    ) { Text("সময়সূচি সেভ করুন") }

                    HorizontalDivider()
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = hourlyLimit, onValueChange = { hourlyLimit = it }, label = { Text("ঘণ্টায় লিমিট") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = dailyLimit, onValueChange = { dailyLimit = it }, label = { Text("দিনে লিমিট") }, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = tokenLimit, onValueChange = { tokenLimit = it }, label = { Text("দৈনিক টোকেন লিমিট") }, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = {
                            viewModel.updateLimits(
                                hourlyLimit.toIntOrNull() ?: 30,
                                dailyLimit.toIntOrNull() ?: 250,
                                tokenLimit.toIntOrNull() ?: 100_000
                            )
                        },
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                    ) { Text("লিমিট সেভ করুন") }
                }
            }
        }

        // Blacklist / Whitelist
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Blacklist ও Whitelist কন্টাক্ট", style = MaterialTheme.typography.titleLarge)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("শুধু Whitelist কন্টাক্টে রিপ্লাই দিন")
                        Switch(checked = settings.useWhitelistOnly, onCheckedChange = { viewModel.setWhitelistOnly(it) })
                    }
                    OutlinedTextField(value = newRuleName, onValueChange = { newRuleName = it }, label = { Text("গ্রাহকের নাম বা নম্বর") }, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        RuleType.entries.forEach { rt ->
                            FilterChip(selected = newRuleType == rt, onClick = { newRuleType = rt }, label = { Text(rt.labelBn) })
                        }
                    }
                    Button(
                        onClick = {
                            if (newRuleName.isNotBlank()) {
                                viewModel.addContactRule(newRuleName, newRuleType)
                                newRuleName = ""
                            }
                        },
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                    ) { Text("তালিকায় যোগ করুন") }

                    rules.forEach { rule ->
                        val rt = runCatching { RuleType.valueOf(rule.ruleType) }.getOrDefault(RuleType.BLACKLIST)
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${rule.nameOrId} (${rt.labelBn})")
                            IconButton(onClick = { viewModel.deleteContactRule(rule.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "মুছুন")
                            }
                        }
                    }
                }
            }
        }

        // Backup, OEM Battery Guide, Analytics, Crash Log & Reset
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("ব্যাকআপ, গাইড ও রক্ষণাবেক্ষণ", style = MaterialTheme.typography.titleLarge)
                    OutlinedButton(
                        onClick = { viewModel.exportBackup() },
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("backup_export_btn")
                    ) {
                        Icon(Icons.Default.CloudUpload, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("ব্যাকআপ এক্সপোর্ট (ফাইল / Google Drive)")
                    }
                    OutlinedButton(
                        onClick = { restorePicker.launch(arrayOf("application/json", "*/*")) },
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(Icons.Default.Restore, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("ব্যাকআপ রিস্টোর করুন")
                    }
                    OutlinedButton(
                        onClick = { showOemGuide = true },
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(Icons.Default.BatteryChargingFull, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Xiaomi / Oppo / Vivo / Samsung গাইড")
                    }
                    OutlinedButton(
                        onClick = onOpenAnalytics,
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(Icons.Default.BarChart, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("অ্যানালিটিক্স রিপোর্ট দেখুন")
                    }
                    OutlinedButton(
                        onClick = { showCrashDialog = true },
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(Icons.Default.BugReport, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("ক্র্যাশ লগ দেখুন (${crashLogs.size})")
                    }
                    OutlinedButton(
                        onClick = onReopenOnboarding,
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("সেটআপ উইজার্ড আবার দেখুন")
                    }
                    Button(
                        onClick = { showClearConfirm = true },
                        colors = ButtonDefaults.buttonColors(containerColor = DangerRed),
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(Icons.Default.DeleteForever, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("সব ডাটা মুছে ফেলুন")
                    }
                }
            }
        }
    }
}
