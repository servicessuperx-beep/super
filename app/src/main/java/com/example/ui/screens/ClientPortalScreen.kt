package com.example.ui.screens

import androidx.compose.foundation.clickable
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
import com.example.ui.icons.ReceiptLong
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Delete
import com.example.ui.icons.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import com.example.ui.icons.MusicNote
import com.example.ui.icons.NotificationsActive
import com.example.ui.icons.Sms
import androidx.compose.material.icons.filled.Star
import com.example.ui.icons.WorkOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AppNotification
import com.example.data.model.Booking
import com.example.data.model.ClientMessage
import com.example.data.model.CompanyProfile
import com.example.data.model.DebtCase
import com.example.data.model.Invoice
import com.example.data.model.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.components.UiStateContent
import com.example.util.NotificationAlertHelper
import com.example.util.ReportExporter

@Composable
fun ClientPortalScreen(
    bookingsState: UiState<List<Booking>>,
    debtCasesState: UiState<List<DebtCase>>,
    invoicesState: UiState<List<Invoice>>,
    messagesState: UiState<List<ClientMessage>>,
    notificationsState: UiState<List<AppNotification>>,
    isPrivileged: Boolean,
    currentUserUid: String,
    currentUserName: String,
    onPayInvoice: (Invoice, Double, String, String) -> Unit,
    onSendMessage: (clientUid: String, clientName: String, senderRole: String, subject: String, body: String, projectRef: String) -> Unit,
    onMarkNotificationRead: (String) -> Unit,
    onMarkAllNotificationsRead: () -> Unit = {},
    onRemoveNotification: (AppNotification) -> Unit = {},
    onClearReadNotifications: () -> Unit = {},
    onSubmitFeedback: (serviceTitle: String, department: String, rating: Int, comment: String) -> Unit,
    onOpenInternalComms: () -> Unit,
    onOpenAlertTunes: () -> Unit,
    onFeedbackMessage: (String) -> Unit,
    companyProfile: CompanyProfile = CompanyProfile(),
    isAdmin: Boolean = false,
    onUpdateClientMessage: (ClientMessage) -> Unit = {},
    onDeleteClientMessage: (String) -> Unit = {}
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var invoiceToPay by remember { mutableStateOf<Invoice?>(null) }
    var showRateDialog by remember { mutableStateOf(false) }
    var editingClientMsg by remember { mutableStateOf<ClientMessage?>(null) }
    var deletingClientMsg by remember { mutableStateOf<ClientMessage?>(null) }

    var msgSubject by remember { mutableStateOf("") }
    var msgBody by remember { mutableStateOf("") }
    var msgProjectRef by remember { mutableStateOf("") }

    val unreadAlertsCount = ((notificationsState as? UiState.Success)?.data ?: emptyList()).count { !it.isRead }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Projects") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Invoices") })
            Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Messages") })
            Tab(
                selected = selectedTab == 3,
                onClick = { selectedTab = 3 },
                text = { Text(if (unreadAlertsCount > 0) "Alerts ($unreadAlertsCount)" else "Alerts") }
            )
        }

        when (selectedTab) {
            0 -> {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Ongoing Projects & Recovery Status", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            OutlinedButton(onClick = { showRateDialog = true }) {
                                Icon(Icons.Default.Star, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Rate Us")
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onOpenInternalComms,
                                modifier = Modifier.weight(1f).height(48.dp).testTag("client_open_comms_button")
                            ) {
                                Icon(Icons.Default.Call, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Call / Msg Admin")
                            }
                            OutlinedButton(
                                onClick = onOpenAlertTunes,
                                modifier = Modifier.weight(1f).height(48.dp).testTag("client_open_tunes_button")
                            ) {
                                Icon(Icons.Default.MusicNote, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Alert Tunes")
                            }
                        }
                    }

                    item {
                        UiStateContent(bookingsState) { bookings ->
                            if (bookings.isEmpty()) {
                                EmptyStateCard(
                                    icon = Icons.Default.WorkOutline,
                                    title = "No Active Service Projects",
                                    subtitle = "Schedule a service in the Catalog tab to monitor progress in real time."
                                )
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    bookings.forEach { bk ->
                                        Card(
                                            shape = RoundedCornerShape(16.dp),
                                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(modifier = Modifier.padding(14.dp)) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Text(bk.serviceTitle, style = MaterialTheme.typography.titleSmall)
                                                    StatusPill(bk.status)
                                                }
                                                Text(
                                                    "Scheduled: ${bk.scheduledDate} (${bk.scheduledSlot}) • ${bk.address}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                if (!bk.assignedStaffName.isNullOrBlank()) {
                                                    Text(
                                                        "Lead Staff: ${bk.assignedStaffName}",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = MaterialTheme.colorScheme.secondary
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        UiStateContent(debtCasesState) { cases ->
                            if (cases.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text("Debt Recovery Portfolio", style = MaterialTheme.typography.titleMedium)
                                    cases.forEach { dc ->
                                        Card(
                                            shape = RoundedCornerShape(16.dp),
                                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(modifier = Modifier.padding(14.dp)) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Text("${dc.caseNumber} • ${dc.debtorName}", style = MaterialTheme.typography.titleSmall)
                                                    StatusPill(dc.stage)
                                                }
                                                Text(
                                                    "Recovered ₹${"%,.0f".format(dc.recoveredAmount)} / ₹${"%,.0f".format(dc.principalAmount)}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                if (dc.lastFollowUpNote.isNotBlank()) {
                                                    Text("Update: ${dc.lastFollowUpNote}", style = MaterialTheme.typography.bodySmall)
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

            1 -> {
                UiStateContent(invoicesState) { invoices ->
                    if (invoices.isEmpty()) {
                        EmptyStateCard(
                            icon = Icons.AutoMirrored.Filled.ReceiptLong,
                            title = "No Invoices Yet",
                            subtitle = "Current and past GST invoices issued by Super Service appear here.",
                            modifier = Modifier.padding(16.dp)
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(invoices, key = { it.id }) { inv ->
                                InvoiceCard(
                                    invoice = inv,
                                    onPayClick = { invoiceToPay = inv },
                                    onExportPdfClick = {
                                        ReportExporter.exportInvoicePdf(context, inv, companyProfile)
                                            .onSuccess { ReportExporter.shareExportedFile(context, it, "application/pdf") }
                                            .onFailure { onFeedbackMessage(it.localizedMessage ?: "PDF failed") }
                                    }
                                )
                            }
                        }
                    }
                }
            }

            2 -> {
                Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    if (isPrivileged) "Client Outreach & Project Status Update" else "Direct Message to Super Service Admin",
                                    style = MaterialTheme.typography.titleSmall,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedButton(
                                    onClick = {
                                        val adminPhone = companyProfile.mobile.ifBlank { com.example.data.model.CompanyInfo.MOBILE }
                                        if (!NotificationAlertHelper.openDialer(context, adminPhone)) {
                                            onFeedbackMessage("No dialer app available")
                                        }
                                    },
                                    modifier = Modifier.height(48.dp).testTag("client_call_admin_button")
                                ) {
                                    Icon(Icons.Default.Call, contentDescription = "Call Admin")
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Call Admin")
                                }
                            }
                            OutlinedTextField(
                                value = msgSubject,
                                onValueChange = { msgSubject = it },
                                label = { Text("Subject") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = msgProjectRef,
                                onValueChange = { msgProjectRef = it },
                                label = { Text("Project / Invoice Ref (optional)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = msgBody,
                                    onValueChange = { msgBody = it },
                                    label = { Text("Message") },
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                IconButton(
                                    onClick = {
                                        if (msgSubject.trim().length >= 2 && msgBody.trim().isNotEmpty()) {
                                            val role = if (isPrivileged) "staff" else "client"
                                            onSendMessage(
                                                currentUserUid,
                                                currentUserName.ifBlank { "Client" },
                                                role,
                                                msgSubject,
                                                msgBody,
                                                msgProjectRef
                                            )
                                            if (NotificationAlertHelper.prefsFlow.value.autoSmsPromptForTasksAndMessages) {
                                                val adminPhone = companyProfile.mobile.ifBlank { com.example.data.model.CompanyInfo.MOBILE }
                                                NotificationAlertHelper.openSmsComposer(
                                                    context = context,
                                                    phone = adminPhone,
                                                    messageBody = "Super Service ($msgSubject): $msgBody"
                                                )
                                            }
                                            msgSubject = ""
                                            msgBody = ""
                                            msgProjectRef = ""
                                        }
                                    },
                                    modifier = Modifier.testTag("send_client_message_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send Message", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    UiStateContent(messagesState) { msgs ->
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(msgs, key = { it.id }) { m ->
                                Card(
                                    shape = RoundedCornerShape(14.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (m.senderRole == "client") {
                                            MaterialTheme.colorScheme.surface
                                        } else {
                                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                                        }
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text("${m.senderName} (${m.senderRole.uppercase()})", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                            if (m.projectRef.isNotBlank()) {
                                                Text(m.projectRef, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                                            }
                                        }
                                        Text(m.subject, style = MaterialTheme.typography.titleSmall)
                                        Text(m.message, style = MaterialTheme.typography.bodySmall)
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            OutlinedButton(
                                                onClick = {
                                                    if (!NotificationAlertHelper.openSmsComposer(context, companyProfile.mobile, "${m.subject}: ${m.message}")) {
                                                        onFeedbackMessage("No SMS app available")
                                                    }
                                                },
                                                modifier = Modifier.height(48.dp)
                                            ) {
                                                Icon(Icons.Default.Sms, contentDescription = null)
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("SMS")
                                            }
                                            if (isAdmin) {
                                                OutlinedButton(
                                                    onClick = { editingClientMsg = m },
                                                    modifier = Modifier.height(48.dp)
                                                ) {
                                                    Icon(Icons.Default.Edit, contentDescription = null)
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text("Edit")
                                                }
                                                IconButton(onClick = { deletingClientMsg = m }) {
                                                    Icon(Icons.Default.Delete, contentDescription = "Delete Message", tint = MaterialTheme.colorScheme.error)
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

            3 -> {
                UiStateContent(notificationsState) { alerts ->
                    if (alerts.isEmpty()) {
                        EmptyStateCard(
                            icon = Icons.Default.NotificationsActive,
                            title = "No Notifications Yet",
                            subtitle = "Only personal notifications made for you and official Admin broadcasts appear here. Mark a notification as read to remove it.",
                            modifier = Modifier.padding(16.dp)
                        )
                    } else {
                        val unreadCount = alerts.count { !it.isRead }
                        val readCount = alerts.count { it.isRead }
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (unreadCount > 0 || readCount > 0) {
                                item {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = if (unreadCount > 0) "$unreadCount unread • ${alerts.size} total" else "${alerts.size} read alert(s)",
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            if (unreadCount > 0) {
                                                TextButton(
                                                    onClick = {
                                                        alerts.filter { !it.isRead }.forEach {
                                                            NotificationAlertHelper.cancelNotificationForRecord(context, it)
                                                        }
                                                        onMarkAllNotificationsRead()
                                                    },
                                                    modifier = Modifier.testTag("client_mark_all_read_button")
                                                ) {
                                                    Text("Mark All Read")
                                                }
                                            }
                                            if (readCount > 0) {
                                                TextButton(
                                                    onClick = {
                                                        alerts.filter { it.isRead }.forEach {
                                                            NotificationAlertHelper.cancelNotificationForRecord(context, it)
                                                        }
                                                        onClearReadNotifications()
                                                    },
                                                    modifier = Modifier.testTag("client_clear_read_notifications")
                                                ) {
                                                    Text("Clear Read", color = MaterialTheme.colorScheme.error)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            items(alerts, key = { it.id }) { alert ->
                                Card(
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (!alert.isRead) {
                                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                        } else {
                                            MaterialTheme.colorScheme.surface
                                        }
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            if (!alert.isRead) {
                                                NotificationAlertHelper.cancelNotificationForRecord(context, alert)
                                                onMarkNotificationRead(alert.id)
                                            }
                                            selectedTab = when (alert.type) {
                                                "invoice" -> 1
                                                "message", "internal_message" -> 2
                                                else -> 0
                                            }
                                        }
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        if (alert.isBroadcast) {
                                            Text(
                                                text = "BROADCAST • ${alert.targetAudience.uppercase()}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.secondary,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(alert.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                            if (!alert.isRead) {
                                                TextButton(
                                                    onClick = {
                                                        NotificationAlertHelper.cancelNotificationForRecord(context, alert)
                                                        onMarkNotificationRead(alert.id)
                                                    },
                                                    modifier = Modifier.height(48.dp).testTag("client_mark_read_${alert.id}")
                                                ) {
                                                    Text("Mark Read")
                                                }
                                            } else {
                                                TextButton(
                                                    onClick = {
                                                        NotificationAlertHelper.cancelNotificationForRecord(context, alert)
                                                        onRemoveNotification(alert)
                                                    },
                                                    modifier = Modifier.height(48.dp).testTag("client_remove_notification_${alert.id}")
                                                ) {
                                                    Icon(
                                                        Icons.Default.DeleteOutline,
                                                        contentDescription = "Remove notification",
                                                        tint = MaterialTheme.colorScheme.error
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text("Remove", color = MaterialTheme.colorScheme.error)
                                                }
                                            }
                                        }
                                        Text(alert.body, style = MaterialTheme.typography.bodySmall)
                                        Text(
                                            text = when {
                                                alert.isRead -> "Read — tap Remove to dismiss"
                                                alert.isBroadcast -> "Unread broadcast — tap card or 'Mark Read' before removing"
                                                else -> "Tap to open →"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (alert.isRead) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(top = 4.dp)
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

    invoiceToPay?.let { inv ->
        ProcessPaymentDialog(
            invoice = inv,
            companyProfile = companyProfile,
            onDismiss = { invoiceToPay = null },
            onPay = { amt, method, ref ->
                onPayInvoice(inv, amt, method, ref)
                invoiceToPay = null
            }
        )
    }

    if (showRateDialog) {
        SubmitFeedbackDialog(
            onDismiss = { showRateDialog = false },
            onSubmit = { svc, dept, rating, comment ->
                onSubmitFeedback(svc, dept, rating, comment)
                showRateDialog = false
            }
        )
    }

    editingClientMsg?.let { msg ->
        var editSub by remember(msg) { mutableStateOf(msg.subject) }
        var editRef by remember(msg) { mutableStateOf(msg.projectRef) }
        var editBody by remember(msg) { mutableStateOf(msg.message) }
        AlertDialog(
            onDismissRequest = { editingClientMsg = null },
            title = { Text("Edit Message", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = editSub, onValueChange = { editSub = it }, label = { Text("Subject") }, singleLine = true)
                    OutlinedTextField(value = editRef, onValueChange = { editRef = it }, label = { Text("Project Ref") }, singleLine = true)
                    OutlinedTextField(value = editBody, onValueChange = { editBody = it }, label = { Text("Message") }, minLines = 3)
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (editSub.trim().length >= 2 && editBody.trim().isNotEmpty()) {
                        onUpdateClientMessage(msg.copy(subject = editSub.trim(), projectRef = editRef.trim(), message = editBody.trim()))
                        editingClientMsg = null
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editingClientMsg = null }) { Text("Cancel") } }
        )
    }

    deletingClientMsg?.let { msg ->
        AdminDeleteConfirmDialog(
            title = "Move Message to Recycle Bin?",
            message = "Move '${msg.subject}' to the 60-day Recycle Bin?",
            onDismiss = { deletingClientMsg = null },
            onConfirm = {
                onDeleteClientMessage(msg.id)
                deletingClientMsg = null
            }
        )
    }
}

@Composable
private fun SubmitFeedbackDialog(
    onDismiss: () -> Unit,
    onSubmit: (serviceTitle: String, department: String, rating: Int, comment: String) -> Unit
) {
    var serviceTitle by remember { mutableStateOf("Commercial Debt Recovery") }
    var department by remember { mutableStateOf("Debt Management") }
    var rating by remember { mutableIntStateOf(5) }
    var comment by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rate Super Service") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = serviceTitle, onValueChange = { serviceTitle = it }, label = { Text("Service Name") })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Debt Management", "Facility Management").forEach { d ->
                        FilterChip(selected = department == d, onClick = { department = d }, label = { Text(d) })
                    }
                }
                Text("Satisfaction Rating (1–5):", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (1..5).forEach { r ->
                        FilterChip(selected = rating == r, onClick = { rating = r }, label = { Text("$r ★") })
                    }
                }
                OutlinedTextField(value = comment, onValueChange = { comment = it }, label = { Text("Review Comment") })
            }
        },
        confirmButton = {
            Button(onClick = { onSubmit(serviceTitle, department, rating, comment) }) {
                Text("Submit Rating")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
