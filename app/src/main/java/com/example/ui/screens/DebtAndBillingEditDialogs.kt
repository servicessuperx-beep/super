package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.DebtCase
import com.example.data.model.Invoice
import com.example.data.model.StaffMember

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditDebtCaseDialog(
    debtCase: DebtCase,
    staffList: List<StaffMember>,
    onDismiss: () -> Unit,
    onSave: (DebtCase) -> Unit
) {
    var caseNumber by remember(debtCase) { mutableStateOf(debtCase.caseNumber) }
    var clientName by remember(debtCase) { mutableStateOf(debtCase.clientName) }
    var debtorName by remember(debtCase) { mutableStateOf(debtCase.debtorName) }
    var debtorPhone by remember(debtCase) { mutableStateOf(debtCase.debtorPhone) }
    var debtorAddress by remember(debtCase) { mutableStateOf(debtCase.debtorAddress) }
    var principal by remember(debtCase) { mutableStateOf(debtCase.principalAmount.toInt().toString()) }
    var recovered by remember(debtCase) { mutableStateOf(debtCase.recoveredAmount.toInt().toString()) }
    var stage by remember(debtCase) { mutableStateOf(debtCase.stage) }
    var dueDate by remember(debtCase) { mutableStateOf(debtCase.dueDate) }
    var assignedStaffUid by remember(debtCase) { mutableStateOf(debtCase.assignedStaffUid) }
    var assignedStaffName by remember(debtCase) { mutableStateOf(debtCase.assignedStaffName) }
    var followUpNote by remember(debtCase) { mutableStateOf(debtCase.lastFollowUpNote) }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Debt Case", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = caseNumber,
                    onValueChange = { caseNumber = it; errorText = null },
                    label = { Text("Case Number *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = clientName,
                    onValueChange = { clientName = it; errorText = null },
                    label = { Text("Client Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = debtorName,
                    onValueChange = { debtorName = it; errorText = null },
                    label = { Text("Debtor Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = debtorPhone,
                    onValueChange = { debtorPhone = it; errorText = null },
                    label = { Text("Debtor Phone *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = debtorAddress,
                    onValueChange = { debtorAddress = it; errorText = null },
                    label = { Text("Debtor Address *") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = principal,
                    onValueChange = { principal = it; errorText = null },
                    label = { Text("Principal Amount (INR) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = recovered,
                    onValueChange = { recovered = it; errorText = null },
                    label = { Text("Recovered Amount (INR)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = dueDate,
                    onValueChange = { dueDate = it; errorText = null },
                    label = { Text("Due Date (YYYY-MM-DD) *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Recovery Stage:", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("assigned", "field_visit", "negotiation", "legal_notice", "settled", "closed").forEach { st ->
                        FilterChip(
                            selected = stage == st,
                            onClick = { stage = st },
                            label = { Text(st.replace("_", " ").uppercase()) }
                        )
                    }
                }
                if (staffList.isNotEmpty()) {
                    Text("Assign Officer:", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = assignedStaffUid.isBlank(),
                            onClick = {
                                assignedStaffUid = ""
                                assignedStaffName = "Recovery Desk"
                            },
                            label = { Text("Recovery Desk") }
                        )
                        staffList.forEach { member ->
                            FilterChip(
                                selected = assignedStaffUid == member.uid,
                                onClick = {
                                    assignedStaffUid = member.uid
                                    assignedStaffName = member.fullName
                                },
                                label = { Text(member.fullName) }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = followUpNote,
                    onValueChange = { followUpNote = it },
                    label = { Text("Follow-up Note") },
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
                    val cNum = caseNumber.trim()
                    val cName = clientName.trim()
                    val dName = debtorName.trim()
                    val dPhone = debtorPhone.trim()
                    val dAddr = debtorAddress.trim()
                    val dDate = dueDate.trim()
                    val pAmt = principal.toDoubleOrNull() ?: 0.0
                    val rAmt = recovered.toDoubleOrNull() ?: -1.0
                    when {
                        cNum.length !in 3..40 -> errorText = "Case number must be 3 to 40 characters."
                        cName.length !in 2..80 -> errorText = "Client name must be 2 to 80 characters."
                        dName.length !in 2..80 -> errorText = "Debtor name must be 2 to 80 characters."
                        dPhone.length !in 7..20 -> errorText = "Debtor phone must be 7 to 20 characters."
                        dAddr.length !in 3..250 -> errorText = "Debtor address must be 3 to 250 characters."
                        pAmt <= 0.0 -> errorText = "Principal amount must be greater than 0."
                        rAmt < 0.0 -> errorText = "Recovered amount must be 0 or higher."
                        dDate.length != 10 -> errorText = "Due date must follow YYYY-MM-DD."
                        else -> onSave(
                            debtCase.copy(
                                caseNumber = cNum,
                                clientName = cName,
                                debtorName = dName,
                                debtorPhone = dPhone,
                                debtorAddress = dAddr,
                                principalAmount = pAmt,
                                recoveredAmount = rAmt,
                                stage = stage,
                                dueDate = dDate,
                                assignedStaffUid = assignedStaffUid,
                                assignedStaffName = assignedStaffName.ifBlank { "Recovery Desk" },
                                lastFollowUpNote = followUpNote.trim()
                            )
                        )
                    }
                },
                modifier = Modifier
                    .height(48.dp)
                    .testTag("save_debt_case_edit_button")
            ) {
                Text("Save Changes")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditInvoiceDialog(
    invoice: Invoice,
    onDismiss: () -> Unit,
    onSave: (Invoice) -> Unit
) {
    var invoiceNumber by remember(invoice) { mutableStateOf(invoice.invoiceNumber) }
    var clientName by remember(invoice) { mutableStateOf(invoice.clientName) }
    var clientEmail by remember(invoice) { mutableStateOf(invoice.clientEmail) }
    var clientGstin by remember(invoice) { mutableStateOf(invoice.clientGstin) }
    var serviceTitle by remember(invoice) { mutableStateOf(invoice.serviceTitle) }
    var subtotal by remember(invoice) { mutableStateOf(invoice.subtotal.toInt().toString()) }
    var dueDate by remember(invoice) { mutableStateOf(invoice.dueDate) }
    var status by remember(invoice) { mutableStateOf(invoice.status) }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit GST Invoice", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = invoiceNumber,
                    onValueChange = { invoiceNumber = it; errorText = null },
                    label = { Text("Invoice Number *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = clientName,
                    onValueChange = { clientName = it; errorText = null },
                    label = { Text("Client Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = clientEmail,
                    onValueChange = { clientEmail = it },
                    label = { Text("Client Email") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = clientGstin,
                    onValueChange = { clientGstin = it },
                    label = { Text("Client GSTIN (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = serviceTitle,
                    onValueChange = { serviceTitle = it; errorText = null },
                    label = { Text("Service Title *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = subtotal,
                    onValueChange = { subtotal = it; errorText = null },
                    label = { Text("Subtotal (INR, +${invoice.gstRate.toInt()}% GST) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = dueDate,
                    onValueChange = { dueDate = it; errorText = null },
                    label = { Text("Due Date (YYYY-MM-DD) *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Invoice Status:", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("unpaid", "partial", "paid", "overdue").forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(st.uppercase()) }
                        )
                    }
                }
                if (errorText != null) {
                    Text(errorText ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val iNum = invoiceNumber.trim()
                    val cName = clientName.trim()
                    val sTitle = serviceTitle.trim()
                    val sub = subtotal.toDoubleOrNull() ?: 0.0
                    val dDate = dueDate.trim()
                    when {
                        iNum.length !in 3..40 -> errorText = "Invoice number must be 3 to 40 characters."
                        cName.length !in 2..80 -> errorText = "Client name must be 2 to 80 characters."
                        sTitle.length !in 2..120 -> errorText = "Service title must be 2 to 120 characters."
                        sub <= 0.0 -> errorText = "Subtotal must be greater than 0."
                        dDate.length != 10 -> errorText = "Due date must follow YYYY-MM-DD."
                        else -> onSave(
                            invoice.copy(
                                invoiceNumber = iNum,
                                clientName = cName,
                                clientEmail = clientEmail.trim(),
                                clientGstin = clientGstin.trim(),
                                serviceTitle = sTitle,
                                subtotal = sub,
                                dueDate = dDate,
                                status = status
                            )
                        )
                    }
                },
                modifier = Modifier
                    .height(48.dp)
                    .testTag("save_invoice_edit_button")
            ) {
                Text("Save Changes")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
