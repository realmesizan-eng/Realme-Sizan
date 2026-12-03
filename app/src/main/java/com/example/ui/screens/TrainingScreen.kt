package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.*
import com.example.ui.SystemHelper
import com.example.ui.viewmodel.TrainingViewModel
import kotlinx.serialization.json.Json

@Composable
fun TrainingScreen(
    viewModel: TrainingViewModel,
    initialTab: Int = 0
) {
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab) }
    val tabs = listOf("প্রোফাইল", "নলেজ বেস", "উদাহরণ", "AI যা শিখেছে", "মেমোরি", "প্লেগ্রাউন্ড")
    val statusMsg by viewModel.statusMsg.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(statusMsg) {
        statusMsg?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearStatus()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets(0)
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            ScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 12.dp) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = { Text(title) }
                    )
                }
            }

            when (selectedTab) {
                0 -> BusinessProfileTab(viewModel)
                1 -> KnowledgeBaseTab(viewModel)
                2 -> ExamplesTab(viewModel)
                3 -> LearnedRepliesTab(viewModel)
                4 -> ContactMemoryTab(viewModel)
                5 -> PlaygroundTab(viewModel)
            }
        }
    }
}

@Composable
private fun BusinessProfileTab(viewModel: TrainingViewModel) {
    val profile by viewModel.businessProfile.collectAsState()
    var name by remember(profile) { mutableStateOf(profile.businessName) }
    var type by remember(profile) { mutableStateOf(profile.businessType) }
    var tone by remember(profile) { mutableStateOf(profile.tone) }
    var lang by remember(profile) { mutableStateOf(profile.languageMode) }
    var emoji by remember(profile) { mutableStateOf(profile.emojiLevel) }
    var instructions by remember(profile) { mutableStateOf(profile.customInstructions) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("বিজনেস প্রোফাইল (System Prompt)", style = MaterialTheme.typography.titleLarge)
        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("ব্যবসার নাম") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = type, onValueChange = { type = it }, label = { Text("ব্যবসার ধরন") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = tone, onValueChange = { tone = it }, label = { Text("কথার ধরন (বন্ধুত্বপূর্ণ / পেশাদার / সংক্ষিপ্ত)") }, modifier = Modifier.fillMaxWidth())

        Text("ভাষা নির্বাচন", style = MaterialTheme.typography.titleMedium)
        val langOptions = listOf("বাংলা", "English", "মিক্স", "গ্রাহকের ভাষা অনুযায়ী অটো")
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            langOptions.take(2).forEach { opt ->
                FilterChip(selected = lang == opt, onClick = { lang = opt }, label = { Text(opt) })
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            langOptions.drop(2).forEach { opt ->
                FilterChip(selected = lang == opt, onClick = { lang = opt }, label = { Text(opt) })
            }
        }

        Text("ইমোজি ব্যবহার", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("কম", "মাঝারি", "বেশি").forEach { lvl ->
                FilterChip(selected = emoji == lvl, onClick = { emoji = lvl }, label = { Text(lvl) })
            }
        }

        OutlinedTextField(
            value = instructions,
            onValueChange = { instructions = it },
            label = { Text("বিশেষ নির্দেশনা") },
            minLines = 3,
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = {
                viewModel.saveProfile(
                    profile.copy(
                        businessName = name,
                        businessType = type,
                        tone = tone,
                        languageMode = lang,
                        emojiLevel = emoji,
                        customInstructions = instructions
                    )
                )
            },
            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("save_profile_btn")
        ) {
            Icon(Icons.Default.Save, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("প্রোফাইল সংরক্ষণ করুন")
        }
    }
}

@Composable
private fun KnowledgeBaseTab(viewModel: TrainingViewModel) {
    val items by viewModel.knowledgeItems.collectAsState()
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("পণ্য ও দাম") }
    var content by remember { mutableStateOf("") }

    val filePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let { viewModel.importFile(it) } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("নতুন তথ্য যোগ করুন", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("শিরোনাম (যেমন: টি-শার্ট দাম)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    val categories = listOf("পণ্য ও দাম", "ঠিকানা ও ডেলিভারি", "রিটার্ন নিয়ম", "পেমেন্ট", "FAQ")
                    ScrollableTabRow(selectedTabIndex = categories.indexOf(category).coerceAtLeast(0), edgePadding = 0.dp) {
                        categories.forEach { cat ->
                            Tab(selected = category == cat, onClick = { category = cat }, text = { Text(cat) })
                        }
                    }
                    OutlinedTextField(
                        value = content,
                        onValueChange = { content = it },
                        label = { Text("বিস্তারিত তথ্য / bKash-Nagad নম্বর / নিয়ম") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                if (title.isNotBlank() && content.isNotBlank()) {
                                    viewModel.addKnowledge(title, category, content)
                                    title = ""; content = ""
                                }
                            },
                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text("যোগ করুন")
                        }
                        OutlinedButton(
                            onClick = {
                                filePicker.launch(arrayOf("text/plain", "text/csv", "text/comma-separated-values", "application/pdf"))
                            },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Icon(Icons.Default.UploadFile, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("PDF/CSV/TXT")
                        }
                    }
                }
            }
        }

        items(items, key = { it.id }) { item ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${item.title} (${item.category})", style = MaterialTheme.typography.titleMedium)
                        Text(item.content, style = MaterialTheme.typography.bodyMedium)
                        Text("উৎস: ${item.sourceType}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = { viewModel.deleteKnowledge(item.id) }) {
                        Icon(Icons.Default.Delete, contentDescription = "মুছুন")
                    }
                }
            }
        }
    }
}

@Composable
private fun ExamplesTab(viewModel: TrainingViewModel) {
    val examples by viewModel.exampleReplies.collectAsState()
    var question by remember { mutableStateOf("") }
    var reply by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("উদাহরণ উত্তর (Few-Shot)", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(value = question, onValueChange = { question = it }, label = { Text("গ্রাহকের প্রশ্ন") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = reply, onValueChange = { reply = it }, label = { Text("আদর্শ উত্তর") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = {
                            if (question.isNotBlank() && reply.isNotBlank()) {
                                viewModel.addExample(question, reply)
                                question = ""; reply = ""
                            }
                        },
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("জোড়া যোগ করুন")
                    }
                }
            }
        }

        items(examples, key = { it.id }) { ex ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("প্রশ্ন: ${ex.customerQuestion}", fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(4.dp))
                        Text("উত্তর: ${ex.idealReply}", style = MaterialTheme.typography.bodyMedium)
                    }
                    IconButton(onClick = { viewModel.deleteExample(ex.id) }) {
                        Icon(Icons.Default.Delete, contentDescription = "মুছুন")
                    }
                }
            }
        }
    }
}

@Composable
private fun LearnedRepliesTab(viewModel: TrainingViewModel) {
    val learned by viewModel.learnedReplies.collectAsState()
    var editingItem by remember { mutableStateOf<LearnedReplyEntity?>(null) }

    editingItem?.let { item ->
        var editedText by remember(item.id) { mutableStateOf(item.ownerEditedReply) }
        AlertDialog(
            onDismissRequest = { editingItem = null },
            title = { Text("শেখা উত্তর সম্পাদনা") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("প্রশ্ন: ${item.customerQuery}", style = MaterialTheme.typography.bodyMedium)
                    OutlinedTextField(value = editedText, onValueChange = { editedText = it }, minLines = 3)
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.updateLearned(item.copy(ownerEditedReply = editedText))
                    editingItem = null
                }) { Text("সংরক্ষণ") }
            },
            dismissButton = {
                TextButton(onClick = { editingItem = null }) { Text("বাতিল") }
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (learned.isEmpty()) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "আপনি যখন AI-এর উত্তর এডিট করে পাঠাবেন বা নিজে উত্তর দেবেন, AI স্বয়ংক্রিয়ভাবে তা এখানে শিখে রাখবে।",
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(learned, key = { it.id }) { item ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("প্রশ্ন: ${item.customerQuery}", fontWeight = FontWeight.SemiBold)
                        if (item.aiOriginalReply.isNotBlank()) {
                            Text("আগের AI উত্তর: ${item.aiOriginalReply}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("সঠিক উত্তর: ${item.ownerEditedReply}", color = MaterialTheme.colorScheme.primary)
                        Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                            IconButton(onClick = { editingItem = item }) {
                                Icon(Icons.Default.Edit, contentDescription = "এডিট")
                            }
                            IconButton(onClick = { viewModel.deleteLearned(item.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "মুছুন")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ContactMemoryTab(viewModel: TrainingViewModel) {
    val memories by viewModel.contactMemories.collectAsState()
    val json = remember { Json { ignoreUnknownKeys = true } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (memories.isEmpty()) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Text("এখনো কোনো গ্রাহকের মেমোরি সংরক্ষিত হয়নি।", modifier = Modifier.padding(16.dp))
                }
            }
        } else {
            items(memories, key = { it.chatId }) { mem ->
                val count = runCatching { json.decodeFromString<List<MemoryTurn>>(mem.recentMessagesJson).size }.getOrDefault(0)
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${mem.senderName} (${SupportedApps.displayName(mem.packageName)})", style = MaterialTheme.typography.titleMedium)
                            Text("সংরক্ষিত মেসেজ: ${count}টি (সর্বোচ্চ ২০)", style = MaterialTheme.typography.bodyMedium)
                            if (mem.lastInterest.isNotBlank()) {
                                Text("আগ্রহ: ${mem.lastInterest}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                            }
                            Text("শেষ মেসেজ: ${SystemHelper.formatTimestamp(mem.lastMessageAt)}", style = MaterialTheme.typography.labelSmall)
                        }
                        IconButton(onClick = { viewModel.clearMemory(mem.chatId) }) {
                            Icon(Icons.Default.DeleteSweep, contentDescription = "মেমোরি মুছুন")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaygroundTab(viewModel: TrainingViewModel) {
    val messages by viewModel.playgroundMessages.collectAsState()
    val loading by viewModel.playgroundLoading.collectAsState()
    var senderName by remember { mutableStateOf("টেস্ট গ্রাহক") }
    var input by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = senderName,
                onValueChange = { senderName = it },
                label = { Text("গ্রাহকের নাম") },
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(onClick = { viewModel.resetPlayground() }, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                Text("নতুন চ্যাট")
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (messages.isEmpty()) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                        Text(
                            "নিচে গ্রাহক হিসেবে মেসেজ লিখে পাঠান (যেমন: 'টি-শার্টের দাম কত?' অথবা 'আমি অর্ডার করতে চাই') — আপনার ট্রেনিং অনুযায়ী AI কেমন উত্তর দেয় দেখুন।",
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            }
            items(messages) { msg ->
                val align = if (msg.isCustomer) Alignment.CenterEnd else Alignment.CenterStart
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = align) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (msg.isCustomer) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                        ),
                        modifier = Modifier.widthIn(max = 300.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(msg.text)
                            if (msg.tag.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text("ধরন: ${msg.tag}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
            if (loading) {
                item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                label = { Text("টেস্ট মেসেজ লিখুন...") },
                modifier = Modifier.weight(1f).testTag("playground_input")
            )
            IconButton(
                onClick = {
                    val txt = input
                    input = ""
                    viewModel.sendPlaygroundMessage(senderName, txt)
                },
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp).testTag("playground_send_btn")
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "পাঠান")
            }
        }
    }
}
