package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.MessageStatus
import com.example.ui.viewmodel.MainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnalyticsScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val recentUsage by viewModel.recentTokenUsage.collectAsState()
    val messages by viewModel.chatMessages.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val todayUsage by viewModel.todayUsage.collectAsState()

    val avgResponseSec = remember(messages) {
        val valid = messages.filter { it.responseTimeMs > 0L }
        if (valid.isEmpty()) 0.0 else valid.map { it.responseTimeMs }.average() / 1000.0
    }

    val topQuestions = remember(messages) {
        messages.filter { it.incomingText.isNotBlank() }
            .groupBy { it.incomingText.trim().take(40) }
            .entries
            .sortedByDescending { it.value.size }
            .take(5)
    }

    val totalReplied = messages.count { it.status == MessageStatus.REPLIED.name }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("অ্যানালিটিক্স ও রিপোর্ট") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "পেছনে")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Card(modifier = Modifier.weight(1f)) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("গড় রেসপন্স সময়", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            String.format("%.1f সেকেন্ড", avgResponseSec),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Card(modifier = Modifier.weight(1f)) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("মোট সফল রিপ্লাই", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            totalReplied.toString(),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Daily Token Limit progress
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("দৈনিক টোকেন ব্যবহার", style = MaterialTheme.typography.titleMedium)
                    val ratio = (todayUsage.tokensUsed.toFloat() / settings.dailyTokenLimit.coerceAtLeast(1)).coerceIn(0f, 1f)
                    LinearProgressIndicator(progress = { ratio }, modifier = Modifier.fillMaxWidth().height(8.dp))
                    Text("${todayUsage.tokensUsed} / ${settings.dailyTokenLimit} টোকেন")
                }
            }

            // Weekly Bar Chart using Compose Canvas
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("সাম্প্রতিক সাপ্তাহিক রিপ্লাই", style = MaterialTheme.typography.titleMedium)
                    val chartData = recentUsage.take(7).reversed()
                    val barColor = MaterialTheme.colorScheme.primary
                    val bgColor = MaterialTheme.colorScheme.surfaceVariant
                    if (chartData.isEmpty()) {
                        Text("এখনো পর্যাপ্ত ডাটা নেই।", style = MaterialTheme.typography.bodyMedium)
                    } else {
                        Canvas(modifier = Modifier.fillMaxWidth().height(150.dp)) {
                            val maxVal = (chartData.maxOfOrNull { it.repliesSent } ?: 1).coerceAtLeast(1)
                            val count = chartData.size
                            val slotWidth = size.width / count
                            val barWidth = slotWidth * 0.55f
                            chartData.forEachIndexed { idx, day ->
                                val x = idx * slotWidth + (slotWidth - barWidth) / 2f
                                drawRoundRect(
                                    color = bgColor,
                                    topLeft = Offset(x, 0f),
                                    size = Size(barWidth, size.height),
                                    cornerRadius = CornerRadius(10f, 10f)
                                )
                                val barHeight = (day.repliesSent.toFloat() / maxVal) * size.height
                                drawRoundRect(
                                    color = barColor,
                                    topLeft = Offset(x, size.height - barHeight),
                                    size = Size(barWidth, barHeight),
                                    cornerRadius = CornerRadius(10f, 10f)
                                )
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            chartData.forEach { d ->
                                Text(d.dateKey.takeLast(5), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }

            // Popular Questions
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("জনপ্রিয় প্রশ্নসমূহ", style = MaterialTheme.typography.titleMedium)
                    if (topQuestions.isEmpty()) {
                        Text("এখনো কোনো প্রশ্ন রেকর্ড হয়নি।", style = MaterialTheme.typography.bodyMedium)
                    } else {
                        topQuestions.forEach { (question, list) ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(question, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                Text("${list.size} বার", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            }
                            HorizontalDivider()
                        }
                    }
                }
            }
        }
    }
}
