package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.*
import com.example.service.AutoReplyForegroundService
import com.example.ui.SystemHelper
import com.example.ui.theme.DangerRed
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import com.example.ui.viewmodel.MainViewModel

@Composable
fun DashboardScreen(
    viewModel: MainViewModel,
    onOpenAnalytics: () -> Unit,
    onOpenTrainingPlayground: () -> Unit
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsState()
    val todayUsage by viewModel.todayUsage.collectAsState()
    val pending by viewModel.pendingApprovals.collectAsState()
    val orders by viewModel.orders.collectAsState()
    val leads by viewModel.leads.collectAsState()
    val appModes by viewModel.appModes.collectAsState()
    val apiKeys by viewModel.apiKeys.collectAsState()

    val notifConnected = remember { SystemHelper.isNotificationAccessEnabled(context) }

    LaunchedEffect(Unit) {
        AutoReplyForegroundService.start(context)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Hero Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(145.dp)
                    .clip(RoundedCornerShape(22.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_hero_dashboard_1796320203097),
                    contentDescription = "ড্যাশবোর্ড ব্যানার",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xCC061814), Color(0x55061814))
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "AutoReply AI",
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White
                        )
                        Surface(
                            color = if (settings.emergencyStop) DangerRed else SuccessGreen,
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                if (settings.emergencyStop) "স্টপ চালু" else "সক্রিয়",
                                color = Color.White,
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Text(
                        if (!notifConnected) "নোটিফিকেশন অ্যাক্সেস বন্ধ — চালু করতে ট্যাপ করুন"
                        else if (apiKeys.isEmpty()) "API Key যোগ করা হয়নি — সেটিংস থেকে যোগ করুন"
                        else "WhatsApp ও TikTok-এ স্বয়ংক্রিয়ভাবে কাজ করছে",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFD5F7EA)
                    )
                }
            }
        }

        // Emergency Stop & Quick Actions
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { viewModel.toggleEmergencyStop() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (settings.emergencyStop) SuccessGreen else DangerRed
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 52.dp)
                        .testTag("emergency_stop_btn")
                ) {
                    Icon(
                        if (settings.emergencyStop) Icons.Default.PlayArrow else Icons.Default.StopCircle,
                        contentDescription = null
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(if (settings.emergencyStop) "পুনরায় চালু করুন" else "জরুরি স্টপ")
                }

                FilledTonalButton(
                    onClick = onOpenAnalytics,
                    modifier = Modifier.defaultMinSize(minHeight = 52.dp).testTag("open_analytics_btn")
                ) {
                    Icon(Icons.Default.BarChart, contentDescription = "অ্যানালিটিক্স")
                    Spacer(Modifier.width(6.dp))
                    Text("রিপোর্ট")
                }
            }
        }

        // Warnings if missing permission or API key
        if (!notifConnected) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            "Notification Access বন্ধ আছে। ('App was denied access' দেখালে App Info > উপরে ডানদিকের ⋮ > Allow restricted settings চালু করুন)",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { SystemHelper.openNotificationListenerSettings(context) },
                                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text("Access চালু করুন")
                            }
                            OutlinedButton(
                                onClick = { SystemHelper.openAppDetailsSettings(context) },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text("App Info (⋮)")
                            }
                        }
                    }
                }
            }
        }

        // Today's Stats Grid
        item {
            Text("আজকের সারসংক্ষেপ", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard("মোট মেসেজ", todayUsage.messagesReceived.toString(), Icons.Default.MarkChatUnread, Modifier.weight(1f))
                StatCard("অটো রিপ্লাই", todayUsage.repliesSent.toString(), Icons.Default.AutoAwesome, Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard("মোট অর্ডার", orders.size.toString(), Icons.Default.ShoppingBag, Modifier.weight(1f))
                StatCard("মোট Lead", leads.size.toString(), Icons.Default.PersonAdd, Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard("পেন্ডিং অনুমোদন", pending.size.toString(), Icons.Default.PendingActions, Modifier.weight(1f))
                StatCard("আজকের টোকেন", todayUsage.tokensUsed.toString(), Icons.Default.Bolt, Modifier.weight(1f))
            }
        }

        // Per-App Modes
        item {
            Text("অ্যাপ অনুযায়ী মোড", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(8.dp))
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val modes = if (appModes.isNotEmpty()) appModes else listOf(
                        AppModeConfigEntity(SupportedApps.WHATSAPP, "WhatsApp", AppMode.AUTO.name),
                        AppModeConfigEntity(SupportedApps.WHATSAPP_BUSINESS, "WhatsApp Business", AppMode.AUTO.name),
                        AppModeConfigEntity(SupportedApps.TIKTOK, "TikTok", AppMode.AUTO.name)
                    )
                    modes.forEach { cfg ->
                        val currentMode = runCatching { AppMode.valueOf(cfg.mode) }.getOrDefault(AppMode.AUTO)
                        Column {
                            Text(cfg.displayName, style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(4.dp))
                            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                AppMode.entries.forEachIndexed { idx, mode ->
                                    SegmentedButton(
                                        selected = currentMode == mode,
                                        onClick = { viewModel.setAppMode(cfg.packageName, mode) },
                                        shape = SegmentedButtonDefaults.itemShape(idx, AppMode.entries.size)
                                    ) {
                                        Text(mode.labelBn, maxLines = 1, style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Test Playground quick shortcut
        item {
            OutlinedCard(
                onClick = onOpenTrainingPlayground,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Science, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("টেস্ট প্লেগ্রাউন্ডে AI যাচাই করুন", style = MaterialTheme.typography.titleMedium)
                        Text("নিজে গ্রাহক সেজে মেসেজ দিয়ে উত্তর দেখুন", style = MaterialTheme.typography.bodyMedium)
                    }
                    Icon(Icons.Default.ChevronRight, contentDescription = null)
                }
            }
        }

        // Pending Approval List
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("অনুমোদনের অপেক্ষায় (${pending.size})", style = MaterialTheme.typography.titleLarge)
            }
        }

        if (pending.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "কোনো পেন্ডিং রিপ্লাই নেই। 'অনুমোদন সাপেক্ষে' মোড চালু থাকলে এখানে দেখা যাবে।",
                        modifier = Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        } else {
            items(pending, key = { it.id }) { msg ->
                PendingApprovalCard(
                    message = msg,
                    onApprove = { edited -> viewModel.approvePending(msg.id, edited) },
                    onReject = { viewModel.rejectPending(msg.id) }
                )
            }
        }
    }
}

@Composable
private fun StatCard(title: String, value: String, icon: ImageVector, modifier: Modifier = Modifier) {
    ElevatedCard(modifier = modifier) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
                Text(title, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(6.dp))
            Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun PendingApprovalCard(
    message: ChatMessageEntity,
    onApprove: (String) -> Unit,
    onReject: () -> Unit
) {
    var draft by remember(message.id) { mutableStateOf(message.replyText) }
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "${message.senderName} • ${SupportedApps.displayName(message.packageName)}",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    "এডিট করলে AI শিখবে",
                    style = MaterialTheme.typography.labelSmall,
                    color = WarningAmber
                )
            }
            Text("গ্রাহক: ${message.incomingText}", style = MaterialTheme.typography.bodyMedium)
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                label = { Text("প্রস্তাবিত উত্তর (সম্পাদনাযোগ্য)") },
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { onApprove(draft) },
                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("পাঠান")
                }
                OutlinedButton(
                    onClick = onReject,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("বাতিল")
                }
            }
        }
    }
}
