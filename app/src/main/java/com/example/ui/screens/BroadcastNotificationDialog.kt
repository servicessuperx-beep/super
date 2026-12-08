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
import androidx.compose.material.icons.automirrored.filled.Send
import com.example.ui.icons.Campaign
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import com.example.data.model.BroadcastNotification
import com.example.data.model.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.components.UiStateContent
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val BROADCAST_AUDIENCES = listOf(
    "all" to "All Users (Staff & Guest Users)",
    "staff" to "Staff Only",
    "client" to "Guest Users (Account Hub)",
    "guest" to "Guest Users (Requests)"
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BroadcastNotificationDialog(
    broadcastsState: UiState<List<BroadcastNotification>>,
    onSendBroadcast: (title: String, body: String, targetAudience: String) -> Unit,
    onDeleteBroadcast: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var targetAudience by remember { mutableStateOf("all") }
    var errorText by remember { mutableStateOf<String?>(null) }
    var deletingBroadcast by remember { mutableStateOf<BroadcastNotification?>(null) }
    val dateFmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.US) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = { Text("Broadcast Notification Center", fontWeight = FontWeight.Bold) },
                        navigationIcon = {
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.testTag("close_broadcast_dialog")
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Close")
                            }
                        }
                    )
                }
            ) { padding ->
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item(key = "broadcast_composer") {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Default.Campaign,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column {
                                        Text(
                                            "Compose Admin Broadcast",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            "Deliver real-time pop-up alerts with sound to Staff, Guest Users, or All Users.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Text("Select Target Audience *", style = MaterialTheme.typography.labelMedium)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    BROADCAST_AUDIENCES.forEach { (key, label) ->
                                        FilterChip(
                                            selected = targetAudience == key,
                                            onClick = { targetAudience = key },
                                            label = { Text(label) },
                                            modifier = Modifier.testTag("broadcast_audience_$key")
                                        )
                                    }
                                }

                                OutlinedTextField(
                                    value = title,
                                    onValueChange = { title = it; errorText = null },
                                    label = { Text("Notification Title *") },
                                    placeholder = { Text("e.g. Office Schedule / Service Advisory") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("broadcast_title_input")
                                )

                                OutlinedTextField(
                                    value = body,
                                    onValueChange = { body = it; errorText = null },
                                    label = { Text("Broadcast Message *") },
                                    minLines = 3,
                                    maxLines = 5,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("broadcast_body_input")
                                )

                                if (errorText != null) {
                                    Text(
                                        errorText ?: "",
                                        color = MaterialTheme.colorScheme.error,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }

                                Button(
                                    onClick = {
                                        val cleanTitle = title.trim()
                                        val cleanBody = body.trim()
                                        when {
                                            cleanTitle.length !in 2..120 ->
                                                errorText = "Title must be 2 to 120 characters."
                                            cleanBody.length !in 2..400 ->
                                                errorText = "Message must be 2 to 400 characters."
                                            else -> {
                                                onSendBroadcast(cleanTitle, cleanBody, targetAudience)
                                                title = ""
                                                body = ""
                                            }
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("send_broadcast_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Send Broadcast Notification")
                                }
                            }
                        }
                    }

                    item(key = "broadcast_history_header") {
                        Text(
                            "Sent Broadcasts",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    item(key = "broadcast_history_state") {
                        UiStateContent(broadcastsState) { list ->
                            if (list.isEmpty()) {
                                EmptyStateCard(
                                    icon = Icons.Default.Campaign,
                                    title = "No Broadcasts Sent Yet",
                                    subtitle = "Select Staff, Guest Users, or All Users above to publish a company-wide alert."
                                )
                            }
                        }
                    }

                    val sentList = (broadcastsState as? UiState.Success)?.data ?: emptyList()
                    items(sentList, key = { it.id }) { item ->
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sent_broadcast_${item.id}")
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        item.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    StatusPill(
                                        when (item.targetAudience) {
                                            "all" -> "ALL THREE"
                                            else -> item.targetAudience.uppercase(Locale.US)
                                        }
                                    )
                                }
                                Text(item.body, style = MaterialTheme.typography.bodySmall)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val stamp = item.createdAt?.toDate()?.let { dateFmt.format(it) } ?: "Just now"
                                    Text(
                                        "Sent $stamp",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    IconButton(
                                        onClick = { deletingBroadcast = item },
                                        modifier = Modifier.testTag("delete_broadcast_${item.id}")
                                    ) {
                                        Icon(
                                            Icons.Default.Delete,
                                            contentDescription = "Delete Broadcast",
                                            tint = MaterialTheme.colorScheme.error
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

    deletingBroadcast?.let { target ->
        AdminDeleteConfirmDialog(
            title = "Move Broadcast to Recycle Bin?",
            message = "Remove broadcast '${target.title}' for all users and store in the 60-day Recycle Bin?",
            confirmTag = "confirm_delete_broadcast_button",
            onDismiss = { deletingBroadcast = null },
            onConfirm = {
                onDeleteBroadcast(target.id)
                deletingBroadcast = null
            }
        )
    }
}
