package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import com.example.data.model.ClientProfile
import com.example.data.model.Department
import com.example.data.model.StaffMember
import com.example.data.model.StaffPermission

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StaffOversightEditorDialog(
    staff: StaffMember,
    departments: List<Department> = emptyList(),
    onDismiss: () -> Unit,
    onSave: (StaffMember) -> Unit
) {
    var fullName by remember(staff) { mutableStateOf(staff.fullName) }
    var phone by remember(staff) { mutableStateOf(staff.phone) }
    var email by remember(staff) { mutableStateOf(staff.email) }
    var status by remember(staff) {
        mutableStateOf(if (staff.status == "pending") "approved" else staff.status)
    }
    var roleTitle by remember(staff) { mutableStateOf(staff.roleTitle) }
    var department by remember(staff) { mutableStateOf(staff.department) }
    val deptOptions = remember(departments, staff.department) {
        val base = departments.filter { it.isActive }.map { it.name }
            .ifEmpty { listOf("Debt Management", "Facility Management", "Operations & Billing") }
        (base + listOfNotNull(staff.department.takeIf { it.isNotBlank() })).distinct()
    }
    var selectedPerms by remember(staff) {
        mutableStateOf(
            if (staff.status == "pending" && staff.permissions.isEmpty()) {
                setOf(
                    StaffPermission.MANAGE_BOOKINGS,
                    StaffPermission.MANAGE_REQUESTS,
                    StaffPermission.MANAGE_TASKS
                )
            } else {
                staff.permissions.toSet()
            }
        )
    }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Edit Staff & Oversight",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it; errorText = null },
                    label = { Text("Full Name *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("staff_edit_name_input")
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it; errorText = null },
                    label = { Text("Phone *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("staff_edit_phone_input")
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it; errorText = null },
                    label = { Text("Email *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("staff_edit_email_input")
                )
                OutlinedTextField(
                    value = roleTitle,
                    onValueChange = { roleTitle = it; errorText = null },
                    label = { Text("Assigned Role *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("staff_edit_role_input")
                )
                Text("Account Status:", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("approved", "pending", "suspended").forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(st.uppercase()) }
                        )
                    }
                }
                Text("Department:", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    deptOptions.forEach { dept ->
                        FilterChip(
                            selected = department == dept,
                            onClick = { department = dept },
                            label = { Text(dept) }
                        )
                    }
                }
                Text("Granular Permissions:", style = MaterialTheme.typography.labelMedium)
                StaffPermission.ALL.forEach { (key, label) ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Checkbox(
                            checked = key in selectedPerms,
                            onCheckedChange = { checked ->
                                selectedPerms = if (checked) selectedPerms + key else selectedPerms - key
                            }
                        )
                        Text(label, style = MaterialTheme.typography.bodySmall)
                    }
                }
                if (errorText != null) {
                    Text(
                        text = errorText ?: "",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val n = fullName.trim()
                    val p = phone.trim()
                    val e = email.trim()
                    val r = roleTitle.trim()
                    when {
                        n.length !in 2..80 -> errorText = "Name must be 2 to 80 characters."
                        p.length !in 7..20 -> errorText = "Phone must be 7 to 20 characters."
                        e.length !in 5..120 -> errorText = "Enter a valid email address."
                        r.length !in 2..80 -> errorText = "Role title must be 2 to 80 characters."
                        else -> onSave(
                            staff.copy(
                                fullName = n,
                                phone = p,
                                email = e,
                                roleTitle = r,
                                department = department,
                                status = status,
                                permissions = selectedPerms.toList()
                            )
                        )
                    }
                },
                modifier = Modifier
                    .height(48.dp)
                    .testTag("save_staff_permissions_button")
            ) {
                Text("Save Staff")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ClientEditorDialog(
    existingClient: ClientProfile?,
    onDismiss: () -> Unit,
    onSave: (ClientProfile) -> Unit
) {
    val isEdit = existingClient != null
    var clientName by remember(existingClient) { mutableStateOf(existingClient?.clientName ?: "") }
    var contactPerson by remember(existingClient) { mutableStateOf(existingClient?.contactPerson ?: "") }
    var phone by remember(existingClient) { mutableStateOf(existingClient?.phone ?: "") }
    var email by remember(existingClient) { mutableStateOf(existingClient?.email ?: "") }
    var gstin by remember(existingClient) { mutableStateOf(existingClient?.gstin ?: "") }
    var address by remember(existingClient) { mutableStateOf(existingClient?.address ?: "") }
    var serviceScope by remember(existingClient) { mutableStateOf(existingClient?.serviceScope ?: "both") }
    var status by remember(existingClient) { mutableStateOf(existingClient?.status ?: "active") }
    var notes by remember(existingClient) { mutableStateOf(existingClient?.notes ?: "") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isEdit) "Edit Client Details" else "Add Client",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = clientName,
                    onValueChange = { clientName = it; errorText = null },
                    label = { Text("Client / Company Name *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("client_name_input")
                )
                OutlinedTextField(
                    value = contactPerson,
                    onValueChange = { contactPerson = it },
                    label = { Text("Primary Contact Person") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it; errorText = null },
                    label = { Text("Phone *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("client_phone_input")
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = gstin,
                    onValueChange = { gstin = it },
                    label = { Text("Client GSTIN (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it; errorText = null },
                    label = { Text("Office / Site Address *") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("client_address_input")
                )
                Text("Service Scope:", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        "debt_management" to "Debt",
                        "facility_management" to "Facility",
                        "both" to "Both"
                    ).forEach { (key, label) ->
                        FilterChip(
                            selected = serviceScope == key,
                            onClick = { serviceScope = key },
                            label = { Text(label) }
                        )
                    }
                }
                Text("Account Status:", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("active", "onboarding", "inactive").forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(st.uppercase()) }
                        )
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Management Notes") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                if (errorText != null) {
                    Text(
                        text = errorText ?: "",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val n = clientName.trim()
                    val p = phone.trim()
                    val addr = address.trim()
                    when {
                        n.length !in 2..100 -> errorText = "Client name must be 2 to 100 characters."
                        p.length !in 7..20 -> errorText = "Phone must be 7 to 20 characters."
                        addr.length !in 3..300 -> errorText = "Address must be 3 to 300 characters."
                        else -> onSave(
                            (existingClient ?: ClientProfile()).copy(
                                clientName = n,
                                contactPerson = contactPerson.trim(),
                                email = email.trim(),
                                phone = p,
                                gstin = gstin.trim(),
                                address = addr,
                                serviceScope = serviceScope,
                                status = status,
                                notes = notes.trim()
                            )
                        )
                    }
                },
                modifier = Modifier
                    .height(48.dp)
                    .testTag("save_client_button")
            ) {
                Text(if (isEdit) "Save Changes" else "Add Client")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun AdminDeleteConfirmDialog(
    title: String,
    message: String,
    confirmTag: String = "confirm_admin_delete_button",
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = { Text(message) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                modifier = Modifier
                    .height(48.dp)
                    .testTag(confirmTag)
            ) {
                Text("Delete")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun DepartmentEditorDialog(
    existingDepartment: Department?,
    onDismiss: () -> Unit,
    onSave: (Department) -> Unit
) {
    val isEdit = existingDepartment != null
    var name by remember(existingDepartment) { mutableStateOf(existingDepartment?.name ?: "") }
    var code by remember(existingDepartment) { mutableStateOf(existingDepartment?.code ?: "") }
    var headName by remember(existingDepartment) { mutableStateOf(existingDepartment?.headName ?: "") }
    var description by remember(existingDepartment) { mutableStateOf(existingDepartment?.description ?: "") }
    var isActive by remember(existingDepartment) { mutableStateOf(existingDepartment?.isActive ?: true) }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isEdit) "Edit Department" else "Add Department",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; errorText = null },
                    label = { Text("Department Name *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("department_name_input")
                )
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it.uppercase(); errorText = null },
                    label = { Text("Short Code * (e.g. DEBT, FAC)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("department_code_input")
                )
                OutlinedTextField(
                    value = headName,
                    onValueChange = { headName = it },
                    label = { Text("Department Head / Lead") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("department_head_input")
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Responsibilities / Description") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Department Active", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = isActive, onCheckedChange = { isActive = it })
                }
                if (errorText != null) {
                    Text(
                        text = errorText ?: "",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val n = name.trim()
                    val c = code.trim().uppercase()
                    when {
                        n.length !in 2..60 -> errorText = "Department name must be 2 to 60 characters."
                        c.length !in 2..16 -> errorText = "Department code must be 2 to 16 characters."
                        else -> onSave(
                            (existingDepartment ?: Department()).copy(
                                name = n,
                                code = c,
                                headName = headName.trim(),
                                description = description.trim(),
                                isActive = isActive
                            )
                        )
                    }
                },
                modifier = Modifier
                    .height(48.dp)
                    .testTag("save_department_button")
            ) {
                Text(if (isEdit) "Save Changes" else "Create Dept")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

