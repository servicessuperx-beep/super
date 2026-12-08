package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import com.example.ui.icons.Forum
import androidx.compose.material.icons.filled.Search
import com.example.ui.icons.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.CompanyInfo
import com.example.data.model.CompanyProfile
import com.example.data.model.InternalMessage
import com.example.data.model.UiState
import com.example.data.model.WorkContact
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.components.UiStateContent
import com.example.util.NotificationAlertHelper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InternalCommsDialog(
    contactsState: UiState<List<WorkContact>>,
    messagesState: UiState<List<InternalMessage>>,
    currentUserUid: String,
    isPrivileged: Boolean,
    isAdmin: Boolean = false,
    isGuestPortal: Boolean = false,
    companyProfile: CompanyProfile = CompanyProfile(),
    initialRecipientUid: String? = null,
    onSendMessage: (recipient: WorkContact, body: String, messageType: String) -> Unit,
    onMarkMessageRead: (String) -> Unit,
    onDeleteMessage: (String) -> Unit = {},
    onFeedbackMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var roleFilter by remember { mutableStateOf(if (isGuestPortal) "admin" else "all") }
    var activeContact by remember { mutableStateOf<WorkContact?>(null) }
    var draftMessage by remember { mutableStateOf("") }

    val contacts = (contactsState as? UiState.Success)?.data ?: emptyList()
    val allMessages = (messagesState as? UiState.Success)?.data ?: emptyList()

    LaunchedEffect(initialRecipientUid, contacts, isGuestPortal) {
        if (!initialRecipientUid.isNullOrBlank() && activeContact == null) {
            activeContact = contacts.firstOrNull {
                it.uid == initialRecipientUid && (!isGuestPortal || it.role == "admin")
            }
        }
    }

    LaunchedEffect(activeContact, allMessages) {
        val partner = activeContact ?: return@LaunchedEffect
        allMessages
            .filter { it.recipientUid == currentUserUid && it.senderUid == partner.uid && !it.isRead }
            .forEach { onMarkMessageRead(it.id) }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            val selected = activeContact
            if (selected == null) {
                Scaffold(
                    topBar = {
                        TopAppBar(
                            title = {
                                Text(
                                    if (isGuestPortal) "Call & Message Admin" else "Internal Call & Message Hub",
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            navigationIcon = {
                                IconButton(
                                    onClick = onDismiss,
                                    modifier = Modifier.testTag("close_internal_comms_dialog")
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
                        if (isGuestPortal) {
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = "Guest User Portal: Calls, SMS, and direct messages are routed exclusively to Super Service Admin.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        } else {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = { Text("Search Admin, Staff, or Clients...") },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp)
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val roleOptions = if (isPrivileged) {
                                    listOf("all" to "All", "admin" to "Admin", "staff" to "Staff", "client" to "Clients")
                                } else {
                                    listOf("all" to "All", "admin" to "Admin")
                                }
                                roleOptions.forEach { (key, label) ->
                                    FilterChip(
                                        selected = roleFilter == key,
                                        onClick = { roleFilter = key },
                                        label = { Text(label) }
                                    )
                                }
                            }
                        }

                        UiStateContent(contactsState) { list ->
                            val filtered = list.filter { c ->
                                c.uid != currentUserUid &&
                                    (!isGuestPortal || c.role == "admin") &&
                                    (roleFilter == "all" || c.role == roleFilter) &&
                                    (isGuestPortal || searchQuery.isBlank() ||
                                        c.displayName.contains(searchQuery, ignoreCase = true) ||
                                        c.department.contains(searchQuery, ignoreCase = true) ||
                                        c.phone.contains(searchQuery, ignoreCase = true))
                            }
                            if (filtered.isEmpty()) {
                                if (isGuestPortal) {
                                    val adminPhone = companyProfile.mobile.ifBlank { CompanyInfo.MOBILE }
                                    val adminEmail = companyProfile.email.ifBlank { CompanyInfo.ADMIN_EMAIL }
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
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
                                                        Text("${CompanyInfo.NAME} Admin", style = MaterialTheme.typography.titleMedium)
                                                        Text(
                                                            "System Admin • Administration",
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.secondary
                                                        )
                                                    }
                                                    StatusPill("admin")
                                                }
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text(
                                                    "Ph: $adminPhone  $adminEmail",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Spacer(modifier = Modifier.height(10.dp))
                                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    Button(
                                                        onClick = {
                                                            if (!NotificationAlertHelper.openDialer(context, adminPhone)) {
                                                                onFeedbackMessage("No dialer app available for $adminPhone")
                                                            }
                                                        },
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .height(48.dp)
                                                            .testTag("fallback_call_admin_button")
                                                    ) {
                                                        Icon(Icons.Default.Call, contentDescription = null)
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Text("Call Admin")
                                                    }
                                                    OutlinedButton(
                                                        onClick = {
                                                            if (!NotificationAlertHelper.openSmsComposer(context, adminPhone, "Hi ${CompanyInfo.NAME} Admin, ")) {
                                                                onFeedbackMessage("No SMS app available")
                                                            }
                                                        },
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .height(48.dp)
                                                            .testTag("fallback_sms_admin_button")
                                                    ) {
                                                        Icon(Icons.Default.Sms, contentDescription = null)
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Text("SMS Admin")
                                                    }
                                                }
                                            }
                                        }
                                        EmptyStateCard(
                                            icon = Icons.Default.Forum,
                                            title = "Admin Live Chat Syncing",
                                            subtitle = "In-app chat thread appears automatically once Admin activates the Admin Portal. You can also message Admin from Guest Hub -> Messages."
                                        )
                                    }
                                } else {
                                    EmptyStateCard(
                                        icon = Icons.Default.Forum,
                                        title = "No Internal Contacts Found",
                                        subtitle = "Admin, approved Staff, and signed-in Clients appear here once they open the portal.",
                                        modifier = Modifier.padding(16.dp)
                                    )
                                }
                            } else {
                                LazyColumn(
                                    contentPadding = PaddingValues(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    items(filtered, key = { it.uid }) { contact ->
                                        val unreadCount = allMessages.count {
                                            it.senderUid == contact.uid && it.recipientUid == currentUserUid && !it.isRead
                                        }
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
                                                        Text(contact.displayName, style = MaterialTheme.typography.titleMedium)
                                                        Text(
                                                            "${contact.roleTitle.ifBlank { contact.role.uppercase() }} • ${contact.department}",
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.secondary
                                                        )
                                                    }
                                                    StatusPill(contact.role)
                                                }
                                                if (contact.phone.isNotBlank() || contact.email.isNotBlank()) {
                                                    Spacer(modifier = Modifier.height(4.dp))
                                                    Text(
                                                        "${if (contact.phone.isNotBlank()) "Ph: ${contact.phone}  " else ""}${contact.email}",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                Spacer(modifier = Modifier.height(10.dp))
                                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    OutlinedButton(
                                                        onClick = {
                                                            if (contact.phone.isNotBlank()) {
                                                                val launched = NotificationAlertHelper.openDialer(context, contact.phone)
                                                                if (launched) {
                                                                    onSendMessage(contact, "Initiated phone call to ${contact.phone}", "call_log")
                                                                } else {
                                                                    onFeedbackMessage("No dialer app available for ${contact.phone}")
                                                                }
                                                            } else {
                                                                onFeedbackMessage("Phone number not available for ${contact.displayName}")
                                                            }
                                                        },
                                                        enabled = contact.phone.isNotBlank(),
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .height(48.dp)
                                                            .testTag("call_contact_${contact.uid}")
                                                    ) {
                                                        Icon(Icons.Default.Call, contentDescription = null)
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Text("Call")
                                                    }
                                                    OutlinedButton(
                                                        onClick = {
                                                            if (!NotificationAlertHelper.openSmsComposer(context, contact.phone, "Hi ${contact.displayName}, update from Super Service: ")) {
                                                                onFeedbackMessage("No SMS app available")
                                                            }
                                                        },
                                                        modifier = Modifier
                                                            .height(48.dp)
                                                            .testTag("sms_contact_${contact.uid}")
                                                    ) {
                                                        Icon(Icons.Default.Sms, contentDescription = "Send Phone SMS")
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Text("SMS")
                                                    }
                                                    Button(
                                                        onClick = { activeContact = contact },
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .height(48.dp)
                                                            .testTag("message_contact_${contact.uid}")
                                                    ) {
                                                        Icon(Icons.Default.Forum, contentDescription = null)
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Text(if (unreadCount > 0) "Chat ($unreadCount)" else "Message")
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
            } else {
                val threadMessages = allMessages.filter {
                    (it.senderUid == currentUserUid && it.recipientUid == selected.uid) ||
                        (it.senderUid == selected.uid && it.recipientUid == currentUserUid)
                }

                Scaffold(
                    topBar = {
                        TopAppBar(
                            title = {
                                Column {
                                    Text(selected.displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(
                                        "${selected.role.uppercase()} • ${selected.department}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            },
                            navigationIcon = {
                                IconButton(onClick = { activeContact = null }) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Contacts")
                                }
                            },
                            actions = {
                                IconButton(
                                    onClick = {
                                        val smsText = draftMessage.trim().ifBlank { "Super Service update for ${selected.displayName}" }
                                        if (!NotificationAlertHelper.openSmsComposer(context, selected.phone, smsText)) {
                                            onFeedbackMessage("No SMS app available")
                                        }
                                    },
                                    modifier = Modifier.testTag("thread_sms_button")
                                ) {
                                    Icon(Icons.Default.Sms, contentDescription = "Send Phone SMS to ${selected.displayName}")
                                }
                                if (selected.phone.isNotBlank()) {
                                    IconButton(
                                        onClick = {
                                            if (NotificationAlertHelper.openDialer(context, selected.phone)) {
                                                onSendMessage(selected, "Placed mobile call to ${selected.phone}", "call_log")
                                            } else {
                                                onFeedbackMessage("Unable to open dialer")
                                            }
                                        },
                                        modifier = Modifier.testTag("thread_call_button")
                                    ) {
                                        Icon(Icons.Default.Call, contentDescription = "Call ${selected.displayName}")
                                    }
                                }
                            }
                        )
                    }
                ) { padding ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding)
                            .padding(12.dp)
                    ) {
                        if (threadMessages.isEmpty()) {
                            EmptyStateCard(
                                icon = Icons.Default.Forum,
                                title = "Start Conversation",
                                subtitle = "Send a direct internal message or place a quick call to ${selected.displayName}.",
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(threadMessages, key = { it.id }) { msg ->
                                    val isMine = msg.senderUid == currentUserUid
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start
                                    ) {
                                        Card(
                                            shape = RoundedCornerShape(14.dp),
                                            colors = CardDefaults.cardColors(
                                                containerColor = when {
                                                    msg.messageType == "call_log" -> MaterialTheme.colorScheme.tertiaryContainer
                                                    isMine -> MaterialTheme.colorScheme.primaryContainer
                                                    else -> MaterialTheme.colorScheme.surface
                                                }
                                            ),
                                            modifier = Modifier.fillMaxWidth(0.82f)
                                        ) {
                                            Column(modifier = Modifier.padding(12.dp)) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = if (msg.messageType == "call_log") {
                                                            "${msg.senderName} • CALL LOG"
                                                        } else {
                                                            "${msg.senderName} (${msg.senderRole.uppercase()})"
                                                        },
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    if (isAdmin) {
                                                        IconButton(
                                                            onClick = { onDeleteMessage(msg.id) },
                                                            modifier = Modifier.testTag("delete_internal_msg_${msg.id}")
                                                        ) {
                                                            Icon(
                                                                Icons.Default.Delete,
                                                                contentDescription = "Move Message to Recycle Bin",
                                                                tint = MaterialTheme.colorScheme.error
                                                            )
                                                        }
                                                    }
                                                }
                                                Spacer(modifier = Modifier.height(2.dp))
                                                Text(msg.body, style = MaterialTheme.typography.bodyMedium)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = draftMessage,
                                onValueChange = { draftMessage = it },
                                placeholder = { Text("Write message to ${selected.displayName}...") },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("internal_message_input")
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    if (draftMessage.trim().isNotEmpty()) {
                                        val body = draftMessage.trim()
                                        onSendMessage(selected, body, "text")
                                        if (NotificationAlertHelper.prefsFlow.value.autoSmsPromptForTasksAndMessages) {
                                            NotificationAlertHelper.openSmsComposer(context, selected.phone, body)
                                        }
                                        draftMessage = ""
                                    }
                                },
                                modifier = Modifier
                                    .height(52.dp)
                                    .testTag("send_internal_message_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send")
                            }
                        }
                    }
                }
            }
        }
    }
}
