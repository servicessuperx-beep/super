package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import com.example.ui.icons.SupportAgent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.ServiceRequest
import com.example.data.model.StaffMember
import com.example.data.model.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.components.UiStateContent

@Composable
fun ServiceRequestsScreen(
    requestsState: UiState<List<ServiceRequest>>,
    staffList: List<StaffMember>,
    isAdmin: Boolean,
    isPrivileged: Boolean,
    isGuestMode: Boolean,
    currentUserUid: String,
    currentUserName: String,
    currentUserEmail: String,
    onSubmitRequest: (ServiceRequest) -> Unit,
    onUpdateRequest: (ServiceRequest, String, String?, String?, String?) -> Unit,
    onUpdateRequestDetails: (ServiceRequest) -> Unit,
    onDeleteRequest: (String) -> Unit,
    highlightedRequestId: String? = null,
    onClearHighlight: () -> Unit = {}
) {
    val requestListState = rememberLazyListState()
    var showCreateDialog by remember { mutableStateOf(isGuestMode) }
    var targetToHandle by remember { mutableStateOf<ServiceRequest?>(null) }
    var editingRequest by remember { mutableStateOf<ServiceRequest?>(null) }
    var deletingRequest by remember { mutableStateOf<ServiceRequest?>(null) }

    val allRequests = (requestsState as? UiState.Success)?.data ?: emptyList()
    LaunchedEffect(highlightedRequestId, allRequests) {
        val targetId = highlightedRequestId?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        val idx = allRequests.indexOfFirst { it.id == targetId }
        if (idx >= 0) {
            requestListState.animateScrollToItem(idx)
        }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                modifier = Modifier.testTag("new_service_request_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Post Service Request")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = if (isPrivileged) "Incoming Guest & Client Service Requests" else "Service Requests",
                style = MaterialTheme.typography.headlineSmall
            )
            Text(
                text = if (isPrivileged) {
                    "Guest and client requests sync here in real time for triage and staff dispatch."
                } else {
                    "Post a request as a Guest or Client — reflected immediately in Super Service Admin & Staff portals."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))

            UiStateContent(requestsState) { list ->
                if (list.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Default.SupportAgent,
                        title = "No Service Requests Yet",
                        subtitle = "Tap + to post a Debt Recovery, Facility Maintenance, Emergency Repair, or Consultation request."
                    )
                } else {
                    LazyColumn(
                        state = requestListState,
                        contentPadding = PaddingValues(bottom = 84.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(list, key = { it.id }) { req ->
                            val isHighlighted = !highlightedRequestId.isNullOrBlank() && req.id == highlightedRequestId
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                border = if (isHighlighted) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isHighlighted) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                                    } else {
                                        MaterialTheme.colorScheme.surface
                                    }
                                ),
                                elevation = CardDefaults.cardElevation(defaultElevation = if (isHighlighted) 5.dp else 2.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("request_card_${req.id}")
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    if (isHighlighted) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(bottom = 6.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.primary,
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Text(
                                                    "Opened from Notification",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                            TextButton(onClick = onClearHighlight) {
                                                Text("Dismiss")
                                            }
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${req.requesterRole.uppercase()} • ${req.requestType.replace("_", " ").uppercase()}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.secondary,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            StatusPill(req.priority)
                                            StatusPill(req.status)
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(req.subject, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        req.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "From: ${req.requesterName} (${req.requesterPhone}) • ${req.location}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    if (!req.assignedStaffName.isNullOrBlank()) {
                                        Text(
                                            text = "Assigned: ${req.assignedStaffName}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    if (!req.staffRemarks.isNullOrBlank()) {
                                        Text(
                                            text = "Staff Note: ${req.staffRemarks}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }

                                    if (isPrivileged && req.status != "resolved") {
                                        Spacer(modifier = Modifier.height(10.dp))
                                        OutlinedButton(
                                            onClick = { targetToHandle = req },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                        ) {
                                            Text("Acknowledge / Assign / Resolve")
                                        }
                                    }

                                    if (isAdmin) {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            OutlinedButton(
                                                onClick = { editingRequest = req },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(48.dp)
                                                    .testTag("edit_request_${req.id}")
                                            ) {
                                                Icon(
                                                    Icons.Default.Edit,
                                                    contentDescription = "Edit Service Request"
                                                )
                                                Spacer(modifier = Modifier.padding(horizontal = 3.dp))
                                                Text("Edit")
                                            }
                                            OutlinedButton(
                                                onClick = { deletingRequest = req },
                                                colors = ButtonDefaults.outlinedButtonColors(
                                                    contentColor = MaterialTheme.colorScheme.error
                                                ),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(48.dp)
                                                    .testTag("delete_request_${req.id}")
                                            ) {
                                                Icon(
                                                    Icons.Default.Delete,
                                                    contentDescription = "Delete Service Request"
                                                )
                                                Spacer(modifier = Modifier.padding(horizontal = 3.dp))
                                                Text("Delete")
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

    if (showCreateDialog) {
        CreateServiceRequestDialog(
            defaultName = currentUserName,
            defaultEmail = currentUserEmail,
            requesterRole = if (isGuestMode) "guest" else "client",
            onDismiss = { showCreateDialog = false },
            onSubmit = { name, phone, type, subject, desc, loc, priority ->
                onSubmitRequest(
                    ServiceRequest(
                        requesterUid = currentUserUid,
                        requesterName = name,
                        requesterPhone = phone,
                        requesterEmail = currentUserEmail,
                        requesterRole = if (isGuestMode) "guest" else "client",
                        requestType = type,
                        subject = subject,
                        description = desc,
                        location = loc,
                        priority = priority
                    )
                )
                showCreateDialog = false
            }
        )
    }

    targetToHandle?.let { req ->
        HandleServiceRequestDialog(
            req = req,
            approvedStaff = staffList.filter { it.status == "approved" },
            onDismiss = { targetToHandle = null },
            onSave = { status, sUid, sName, remarks ->
                onUpdateRequest(req, status, sUid, sName, remarks)
                targetToHandle = null
            }
        )
    }

    editingRequest?.let { req ->
        EditServiceRequestDialog(
            req = req,
            approvedStaff = staffList.filter { it.status == "approved" },
            onDismiss = { editingRequest = null },
            onSave = { updated ->
                onUpdateRequestDetails(updated)
                editingRequest = null
            }
        )
    }

    deletingRequest?.let { req ->
        AdminDeleteConfirmDialog(
            title = "Move Request to Recycle Bin?",
            message = "Move request \"${req.subject}\" from ${req.requesterName} to Recycle Bin? Recoverable by Admin for 60 days before automatic permanent deletion.",
            confirmTag = "confirm_delete_request_button",
            onDismiss = { deletingRequest = null },
            onConfirm = {
                onDeleteRequest(req.id)
                deletingRequest = null
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateServiceRequestDialog(
    defaultName: String,
    defaultEmail: String,
    requesterRole: String,
    onDismiss: () -> Unit,
    onSubmit: (String, String, String, String, String, String, String) -> Unit
) {
    var name by remember { mutableStateOf(defaultName.ifBlank { defaultEmail.substringBefore("@") }) }
    var phone by remember { mutableStateOf("") }
    var requestType by remember { mutableStateOf("facility_maintenance") }
    var subject by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    var priority by remember { mutableStateOf("normal") }
    var error by remember { mutableStateOf<String?>(null) }

    val types = listOf(
        "debt_recovery" to "Debt Recovery",
        "facility_maintenance" to "Facility Maint.",
        "emergency_repair" to "Emergency Repair",
        "consultation" to "Consultation"
    )
    val priorities = listOf("normal", "high", "urgent")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Post ${requesterRole.replaceFirstChar { it.uppercase() }} Service Request") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Your Name") }, singleLine = true)
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Phone Number") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true
                )
                Text("Request Type:", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    types.forEach { (key, label) ->
                        FilterChip(
                            selected = requestType == key,
                            onClick = { requestType = key },
                            label = { Text(label) }
                        )
                    }
                }
                OutlinedTextField(value = subject, onValueChange = { subject = it }, label = { Text("Subject") }, singleLine = true)
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Details / Scope") })
                OutlinedTextField(value = location, onValueChange = { location = it }, label = { Text("Site Location / Address") })
                Text("Priority:", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    priorities.forEach { p ->
                        FilterChip(
                            selected = priority == p,
                            onClick = { priority = p },
                            label = { Text(p.uppercase()) }
                        )
                    }
                }
                if (error != null) {
                    Text(error ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.trim().length < 2 || phone.trim().length < 7 || subject.trim().length < 3 || description.trim().length < 5 || location.trim().length < 3) {
                        error = "Please complete all required fields."
                    } else {
                        onSubmit(name, phone, requestType, subject, description, location, priority)
                    }
                },
                modifier = Modifier.testTag("submit_service_request_button")
            ) { Text("Submit Request") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HandleServiceRequestDialog(
    req: ServiceRequest,
    approvedStaff: List<StaffMember>,
    onDismiss: () -> Unit,
    onSave: (status: String, staffUid: String?, staffName: String?, remarks: String?) -> Unit
) {
    var status by remember { mutableStateOf(if (req.status == "new") "acknowledged" else req.status) }
    var selectedStaff by remember { mutableStateOf(approvedStaff.firstOrNull { it.uid == req.assignedStaffUid } ?: approvedStaff.firstOrNull()) }
    var remarks by remember { mutableStateOf(req.staffRemarks ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Manage Request") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(req.subject, style = MaterialTheme.typography.titleSmall)
                Text("Update Status:", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("acknowledged", "assigned", "resolved").forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(st.uppercase()) }
                        )
                    }
                }
                if (approvedStaff.isNotEmpty()) {
                    Text("Assign Staff:", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        approvedStaff.forEach { member ->
                            FilterChip(
                                selected = selectedStaff?.uid == member.uid,
                                onClick = { selectedStaff = member },
                                label = { Text(member.fullName) }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = remarks,
                    onValueChange = { remarks = it },
                    label = { Text("Staff Remarks / Action Taken") }
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(status, selectedStaff?.uid, selectedStaff?.fullName, remarks)
            }) { Text("Save Update") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditServiceRequestDialog(
    req: ServiceRequest,
    approvedStaff: List<StaffMember>,
    onDismiss: () -> Unit,
    onSave: (ServiceRequest) -> Unit
) {
    var requesterName by remember(req) { mutableStateOf(req.requesterName) }
    var requesterPhone by remember(req) { mutableStateOf(req.requesterPhone) }
    var requesterEmail by remember(req) { mutableStateOf(req.requesterEmail) }
    var requestType by remember(req) { mutableStateOf(req.requestType) }
    var subject by remember(req) { mutableStateOf(req.subject) }
    var description by remember(req) { mutableStateOf(req.description) }
    var location by remember(req) { mutableStateOf(req.location) }
    var priority by remember(req) { mutableStateOf(req.priority) }
    var status by remember(req) { mutableStateOf(req.status) }
    var selectedStaffUid by remember(req) { mutableStateOf(req.assignedStaffUid ?: "") }
    var selectedStaffName by remember(req) { mutableStateOf(req.assignedStaffName ?: "") }
    var staffRemarks by remember(req) { mutableStateOf(req.staffRemarks ?: "") }
    var errorText by remember { mutableStateOf<String?>(null) }

    val types = listOf(
        "debt_recovery" to "Debt Recovery",
        "facility_maintenance" to "Facility Maint.",
        "emergency_repair" to "Emergency Repair",
        "consultation" to "Consultation"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Service Request", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = requesterName,
                    onValueChange = { requesterName = it; errorText = null },
                    label = { Text("Requester Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = requesterPhone,
                    onValueChange = { requesterPhone = it; errorText = null },
                    label = { Text("Requester Phone *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = requesterEmail,
                    onValueChange = { requesterEmail = it },
                    label = { Text("Requester Email") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Request Type:", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    types.forEach { (key, label) ->
                        FilterChip(
                            selected = requestType == key,
                            onClick = { requestType = key },
                            label = { Text(label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it; errorText = null },
                    label = { Text("Subject *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it; errorText = null },
                    label = { Text("Description *") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it; errorText = null },
                    label = { Text("Location / Address *") },
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Priority:", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("normal", "high", "urgent").forEach { p ->
                        FilterChip(
                            selected = priority == p,
                            onClick = { priority = p },
                            label = { Text(p.uppercase()) }
                        )
                    }
                }
                Text("Status:", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("new", "acknowledged", "assigned", "resolved").forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(st.uppercase()) }
                        )
                    }
                }
                if (approvedStaff.isNotEmpty()) {
                    Text("Assigned Staff:", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = selectedStaffUid.isBlank(),
                            onClick = {
                                selectedStaffUid = ""
                                selectedStaffName = ""
                            },
                            label = { Text("Unassigned") }
                        )
                        approvedStaff.forEach { member ->
                            FilterChip(
                                selected = selectedStaffUid == member.uid,
                                onClick = {
                                    selectedStaffUid = member.uid
                                    selectedStaffName = member.fullName
                                },
                                label = { Text(member.fullName) }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = staffRemarks,
                    onValueChange = { staffRemarks = it },
                    label = { Text("Staff Remarks") },
                    modifier = Modifier.fillMaxWidth()
                )
                if (errorText != null) {
                    Text(errorText ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val rName = requesterName.trim()
                    val rPhone = requesterPhone.trim()
                    val subj = subject.trim()
                    val desc = description.trim()
                    val loc = location.trim()
                    when {
                        rName.length !in 2..80 -> errorText = "Requester name must be 2 to 80 characters."
                        rPhone.length !in 7..20 -> errorText = "Phone must be 7 to 20 characters."
                        subj.length !in 3..120 -> errorText = "Subject must be 3 to 120 characters."
                        desc.length !in 5..800 -> errorText = "Description must be 5 to 800 characters."
                        loc.length !in 3..300 -> errorText = "Location must be 3 to 300 characters."
                        else -> onSave(
                            req.copy(
                                requesterName = rName,
                                requesterPhone = rPhone,
                                requesterEmail = requesterEmail.trim(),
                                requestType = requestType,
                                subject = subj,
                                description = desc,
                                location = loc,
                                priority = priority,
                                status = status,
                                assignedStaffUid = selectedStaffUid.ifBlank { null },
                                assignedStaffName = selectedStaffName.ifBlank { null },
                                staffRemarks = staffRemarks.trim().ifBlank { null }
                            )
                        )
                    }
                },
                modifier = Modifier
                    .height(48.dp)
                    .testTag("save_request_edit_button")
            ) {
                Text("Save Changes")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
