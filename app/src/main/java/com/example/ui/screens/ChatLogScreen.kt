package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.ChatMessageEntity
import com.example.data.local.MessageStatus
import com.example.data.local.SupportedApps
import com.example.ui.SystemHelper
import com.example.ui.viewmodel.MainViewModel

@Composable
fun ChatLogScreen(viewModel: MainViewModel) {
    val allMessages by viewModel.chatMessages.collectAsState()
    var searchQuery by remember { mutableStateOf("") }
    var selectedPkg by remember { mutableStateOf("ALL") }
    var selectedStatus by remember { mutableStateOf("ALL") }
    var replyTarget by remember { mutableStateOf<ChatMessageEntity?>(null) }

    val filtered = remember(allMessages, searchQuery, selectedPkg, selectedStatus) {
        allMessages.filter { msg ->
            val matchesSearch = searchQuery.isBlank() ||
                msg.senderName.contains(searchQuery, ignoreCase = true) ||
                msg.incomingText.contains(searchQuery, ignoreCase = true) ||
                msg.replyText.contains(searchQuery, ignoreCase = true)
            val matchesPkg = selectedPkg == "ALL" || msg.packageName == selectedPkg
            val matchesStatus = selectedStatus == "ALL" || msg.status == selectedStatus
            matchesSearch && matchesPkg && matchesStatus
        }
    }

    replyTarget?.let { target ->
        var manualText by remember(target.id) { mutableStateOf(target.replyText) }
        AlertDialog(
            onDismissRequest = { replyTarget = null },
            title = { Text("${target.senderName}-কে উত্তর দিন") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("গ্রাহক: ${target.incomingText}", style = MaterialTheme.typography.bodyMedium)
                    OutlinedTextField(
                        value = manualText,
                        onValueChange = { manualText = it },
                        label = { Text("আপনার উত্তর (AI এটি শিখে রাখবে)") },
                        minLines = 3
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (manualText.isNotBlank()) {
                        viewModel.sendManualReply(target, manualText)
                    }
                    replyTarget = null
                }) { Text("পাঠান ও শেখান") }
            },
            dismissButton = {
                TextButton(onClick = { replyTarget = null }) { Text("বাতিল") }
            }
        )
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            label = { Text("নাম বা মেসেজ খুঁজুন...") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("chat_search_input")
        )

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val appFilters = listOf(
                "ALL" to "সব অ্যাপ",
                SupportedApps.WHATSAPP to "WhatsApp",
                SupportedApps.WHATSAPP_BUSINESS to "WA Business",
                SupportedApps.TIKTOK to "TikTok"
            )
            items(appFilters) { (pkg, label) ->
                FilterChip(
                    selected = selectedPkg == pkg,
                    onClick = { selectedPkg = pkg },
                    label = { Text(label) }
                )
            }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val statusFilters = listOf("ALL" to "সব স্ট্যাটাস") + MessageStatus.entries.map { it.name to it.labelBn }
            items(statusFilters) { (st, label) ->
                FilterChip(
                    selected = selectedStatus == st,
                    onClick = { selectedStatus = st },
                    label = { Text(label) }
                )
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (filtered.isEmpty()) {
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Text("কোনো কথোপকথন পাওয়া যায়নি।", modifier = Modifier.padding(16.dp))
                    }
                }
            } else {
                items(filtered, key = { it.id }) { msg ->
                    val statusEnum = runCatching { MessageStatus.valueOf(msg.status) }.getOrDefault(MessageStatus.REPLIED)
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "${msg.senderName} • ${SupportedApps.displayName(msg.packageName)}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                AssistChip(onClick = {}, label = { Text(statusEnum.labelBn) })
                            }
                            Text("গ্রাহক: ${msg.incomingText}", style = MaterialTheme.typography.bodyMedium)
                            if (msg.replyText.isNotBlank()) {
                                Text(
                                    "উত্তর: ${msg.replyText}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    SystemHelper.formatTimestamp(msg.timestamp),
                                    style = MaterialTheme.typography.labelSmall
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (statusEnum == MessageStatus.HANDOVER) {
                                        TextButton(onClick = { viewModel.resumeHandover(msg.chatId) }) {
                                            Text("AI চালু করুন")
                                        }
                                    }
                                    TextButton(onClick = { replyTarget = msg }) {
                                        Text("নিজে উত্তর দিন")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
