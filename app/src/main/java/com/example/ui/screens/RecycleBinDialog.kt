package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import com.example.ui.icons.DeleteForever
import com.example.ui.icons.RestoreFromTrash
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.RecycleBinItem
import com.example.data.model.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.components.UiStateContent
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ceil

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RecycleBinDialog(
    recycleBinState: UiState<List<RecycleBinItem>>,
    onRestoreItem: (RecycleBinItem) -> Unit,
    onDeleteForever: (String) -> Unit,
    onPurgeExpired: () -> Unit,
    onDismiss: () -> Unit
) {
    var categoryFilter by remember { mutableStateOf("all") }
    var itemToPurge by remember { mutableStateOf<RecycleBinItem?>(null) }
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = { Text("Data Recovery & Recycle Bin", fontWeight = FontWeight.Bold) },
                        navigationIcon = {
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.testTag("close_recycle_bin_dialog")
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Close")
                            }
                        }
                    )
                }
            ) { padding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                ) {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "60-Day Admin Vault (${com.example.data.model.CompanyInfo.ADMIN_EMAIL})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    "Deleted records stay recoverable by Admin only for a maximum of 60 days before automatic permanent deletion.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            OutlinedButton(
                                onClick = onPurgeExpired,
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text("Purge Expired")
                            }
                        }
                    }

                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(
                            "all" to "All",
                            "service" to "Services",
                            "service_subcategory" to "Sub-Catalogues",
                            "service_request" to "Requests",
                            "staff_member" to "Staff",
                            "staff_salary" to "Salaries",
                            "client" to "Clients",
                            "task" to "Tasks",
                            "task_follow_up" to "Follow-Ups",
                            "admin_calendar_note" to "Notebook",
                            "official_document" to "Docs",
                            "department" to "Depts",
                            "booking" to "Bookings",
                            "invoice" to "Invoices",
                            "debt_case" to "Debt",
                            "contract" to "Contracts",
                            "attendance_log" to "GPS Logs",
                            "attendance_remark" to "Att. Remarks",
                            "client_message" to "Messages",
                            "client_feedback" to "Reviews",
                            "internal_message" to "Chats",
                            "expenditure" to "Expenses",
                            "stock_item" to "Stock Items",
                            "service_suggestion" to "Suggestions",
                            "broadcast_notification" to "Broadcasts"
                        ).forEach { (key, label) ->
                            FilterChip(
                                selected = categoryFilter == key,
                                onClick = { categoryFilter = key },
                                label = { Text(label) }
                            )
                        }
                    }

                    UiStateContent(recycleBinState) { items ->
                        val nowMs = System.currentTimeMillis()
                        val filtered = items.filter {
                            val capExpiresMs = if (it.deletedAtMs > 0L) {
                                val sixtyDayCap = it.deletedAtMs + com.example.data.model.CompanyInfo.RECYCLE_BIN_RETENTION_MS
                                if (it.expiresAtMs > 0L) minOf(it.expiresAtMs, sixtyDayCap) else sixtyDayCap
                            } else {
                                it.expiresAtMs
                            }
                            (capExpiresMs == 0L || capExpiresMs > nowMs) &&
                                (categoryFilter == "all" || it.entityType == categoryFilter)
                        }
                        if (filtered.isEmpty()) {
                            EmptyStateCard(
                                icon = Icons.Default.RestoreFromTrash,
                                title = "Recycle Bin Is Empty",
                                subtitle = "Records deleted by Admin appear here for up to 60 days before automatic permanent removal.",
                                modifier = Modifier.padding(16.dp)
                            )
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(filtered, key = { it.id }) { item ->
                                    val effectiveExpiresMs = if (item.deletedAtMs > 0L) {
                                        val cap = item.deletedAtMs + com.example.data.model.CompanyInfo.RECYCLE_BIN_RETENTION_MS
                                        if (item.expiresAtMs > 0L) minOf(item.expiresAtMs, cap) else cap
                                    } else {
                                        item.expiresAtMs
                                    }
                                    val remainingMs = (effectiveExpiresMs - nowMs).coerceAtLeast(0L)
                                    val daysLeft = ceil(remainingMs / 86_400_000.0).toInt().coerceAtLeast(0)
                                    Card(
                                        shape = RoundedCornerShape(16.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(14.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(item.displayTitle, style = MaterialTheme.typography.titleMedium)
                                                    if (item.displaySubtitle.isNotBlank()) {
                                                        Text(
                                                            item.displaySubtitle,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.secondary
                                                        )
                                                    }
                                                }
                                                StatusPill(item.entityType.replace("_", " "))
                                            }
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                "Deleted: ${dateFmt.format(Date(item.deletedAtMs))} • Auto-deletes in $daysLeft day(s)",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (daysLeft <= 5) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Spacer(modifier = Modifier.height(10.dp))
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Button(
                                                    onClick = { onRestoreItem(item) },
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(48.dp)
                                                        .testTag("restore_bin_${item.id}")
                                                ) {
                                                    Icon(Icons.Default.RestoreFromTrash, contentDescription = null)
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text("Recover / Restore")
                                                }
                                                OutlinedButton(
                                                    onClick = { itemToPurge = item },
                                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                                    modifier = Modifier
                                                        .height(48.dp)
                                                        .testTag("purge_bin_${item.id}")
                                                ) {
                                                    Icon(Icons.Default.DeleteForever, contentDescription = "Delete Permanently")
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
    }

    itemToPurge?.let { target ->
        AdminDeleteConfirmDialog(
            title = "Delete Forever?",
            message = "Permanently destroy '${target.displayTitle}'? This cannot be recovered after deletion.",
            confirmTag = "confirm_purge_forever_button",
            onDismiss = { itemToPurge = null },
            onConfirm = {
                onDeleteForever(target.id)
                itemToPurge = null
            }
        )
    }
}
