package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.*
import com.example.ui.SystemHelper
import com.example.ui.viewmodel.MainViewModel

@Composable
fun OrdersLeadsScreen(viewModel: MainViewModel) {
    var tabIndex by remember { mutableIntStateOf(0) }
    val orders by viewModel.orders.collectAsState()
    val leads by viewModel.leads.collectAsState()

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = tabIndex) {
            Tab(selected = tabIndex == 0, onClick = { tabIndex = 0 }, text = { Text("অর্ডার (${orders.size})") })
            Tab(selected = tabIndex == 1, onClick = { tabIndex = 1 }, text = { Text("Lead (${leads.size})") })
        }

        if (tabIndex == 0) {
            Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = { viewModel.exportOrdersCsv() },
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("export_orders_csv")
                ) {
                    Icon(Icons.Default.FileDownload, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("অর্ডার CSV/Excel এক্সপোর্ট করুন")
                }

                LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (orders.isEmpty()) {
                        item {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Text("এখনো কোনো অর্ডার আসেনি। AI অর্ডার কনফার্ম করলে এখানে সংরক্ষিত হবে।", modifier = Modifier.padding(16.dp))
                            }
                        }
                    } else {
                        items(orders, key = { it.id }) { order ->
                            val currentStatus = runCatching { OrderStatus.valueOf(order.status) }.getOrDefault(OrderStatus.NEW)
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("${order.customerName} (${order.phone})", fontWeight = FontWeight.Bold)
                                        IconButton(onClick = { viewModel.deleteOrder(order.id) }) {
                                            Icon(Icons.Default.Delete, contentDescription = "মুছুন")
                                        }
                                    }
                                    Text("পণ্য: ${order.product} • পরিমাণ: ${order.quantity}")
                                    Text("ঠিকানা: ${order.address}", style = MaterialTheme.typography.bodyMedium)
                                    if (order.note.isNotBlank()) {
                                        Text("নোট: ${order.note}", style = MaterialTheme.typography.bodyMedium)
                                    }
                                    Text(SystemHelper.formatTimestamp(order.createdAt), style = MaterialTheme.typography.labelSmall)
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        items(OrderStatus.entries) { st ->
                                            FilterChip(
                                                selected = currentStatus == st,
                                                onClick = { viewModel.updateOrderStatus(order, st) },
                                                label = { Text(st.labelBn) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = { viewModel.exportLeadsCsv() },
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("export_leads_csv")
                ) {
                    Icon(Icons.Default.FileDownload, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Lead CSV/Excel এক্সপোর্ট করুন")
                }

                LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (leads.isEmpty()) {
                        item {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Text("এখনো কোনো Lead সংরক্ষিত হয়নি।", modifier = Modifier.padding(16.dp))
                            }
                        }
                    } else {
                        items(leads, key = { it.id }) { lead ->
                            val currentStatus = runCatching { LeadStatus.valueOf(lead.status) }.getOrDefault(LeadStatus.NEW)
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("${lead.customerName} • ${SupportedApps.displayName(lead.packageName)}", fontWeight = FontWeight.Bold)
                                        IconButton(onClick = { viewModel.deleteLead(lead.id) }) {
                                            Icon(Icons.Default.Delete, contentDescription = "মুছুন")
                                        }
                                    }
                                    Text("আগ্রহ: ${lead.interestSummary}")
                                    if (lead.phone.isNotBlank()) Text("ফোন: ${lead.phone}")
                                    Text(SystemHelper.formatTimestamp(lead.createdAt), style = MaterialTheme.typography.labelSmall)
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        items(LeadStatus.entries) { st ->
                                            FilterChip(
                                                selected = currentStatus == st,
                                                onClick = { viewModel.updateLeadStatus(lead, st) },
                                                label = { Text(st.labelBn) }
                                            )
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
}
