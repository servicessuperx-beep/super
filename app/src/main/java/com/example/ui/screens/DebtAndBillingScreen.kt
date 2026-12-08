package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import com.example.ui.icons.ReceiptLong
import com.example.ui.icons.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import com.example.ui.icons.Payment
import com.example.ui.icons.PictureAsPdf
import com.example.ui.icons.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.CompanyInfo
import com.example.data.model.CompanyProfile
import com.example.data.model.DebtCase
import com.example.data.model.Invoice
import com.example.data.model.StaffMember
import com.example.data.model.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.components.UiStateContent
import com.example.util.QrCodeGenerator
import com.example.util.ReportExporter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DebtAndBillingScreen(
    debtCasesState: UiState<List<DebtCase>>,
    invoicesState: UiState<List<Invoice>>,
    staffList: List<StaffMember>,
    isAdmin: Boolean,
    isPrivileged: Boolean,
    currentUserUid: String,
    currentUserName: String,
    currentUserEmail: String,
    onCreateDebtCase: (DebtCase) -> Unit,
    onUpdateDebtCase: (DebtCase, Double, String, String) -> Unit,
    onUpdateDebtCaseDetails: (DebtCase) -> Unit,
    onDeleteDebtCase: (String) -> Unit,
    onCreateInvoice: (Invoice) -> Unit,
    onPayInvoice: (Invoice, Double, String, String) -> Unit,
    onUpdateInvoiceDetails: (Invoice) -> Unit,
    onDeleteInvoice: (String) -> Unit,
    onFeedbackMessage: (String) -> Unit,
    companyProfile: CompanyProfile = CompanyProfile(),
    onOpenContracts: (() -> Unit)? = null
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var showCreateDebtDialog by remember { mutableStateOf(false) }
    var debtToUpdate by remember { mutableStateOf<DebtCase?>(null) }
    var editingDebtCase by remember { mutableStateOf<DebtCase?>(null) }
    var deletingDebtCase by remember { mutableStateOf<DebtCase?>(null) }
    var showCreateInvoiceDialog by remember { mutableStateOf(false) }
    var invoiceToPay by remember { mutableStateOf<Invoice?>(null) }
    var editingInvoice by remember { mutableStateOf<Invoice?>(null) }
    var deletingInvoice by remember { mutableStateOf<Invoice?>(null) }
    var invoicePreviewPayload by remember { mutableStateOf<ReportPreviewPayload?>(null) }

    val outstandingCount = remember(invoicesState) {
        ((invoicesState as? UiState.Success)?.data ?: emptyList()).count { inv ->
            inv.status != "paid" && (inv.totalAmount - inv.paidAmount) > 0.01
        }
    }

    Scaffold(
        floatingActionButton = {
            if (isPrivileged) {
                FloatingActionButton(
                    onClick = {
                        if (selectedTab == 0) showCreateDebtDialog = true
                        else showCreateInvoiceDialog = true
                    },
                    modifier = Modifier.testTag("debt_billing_fab")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Create Record")
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Debt Cases") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Invoices") })
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("Outstanding ($outstandingCount)") },
                    modifier = Modifier.testTag("tab_outstanding_bills")
                )
            }

            if (isAdmin && onOpenContracts != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Invoices & Outstanding feed live into Admin Contract Track",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    OutlinedButton(
                        onClick = onOpenContracts,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("billing_open_contracts_button")
                    ) {
                        Text("Contract Track")
                    }
                }
            }

            if (selectedTab == 0) {
                UiStateContent(debtCasesState) { cases ->
                    if (cases.isEmpty()) {
                        EmptyStateCard(
                            icon = Icons.Default.AccountBalanceWallet,
                            title = "No Debt Cases Recorded",
                            subtitle = if (isPrivileged) "Tap + to open a debt recovery file." else "Your assigned debt recovery cases appear here.",
                            modifier = Modifier.padding(16.dp)
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 84.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(cases, key = { it.id }) { c ->
                                val progress = if (c.principalAmount > 0.0) {
                                    (c.recoveredAmount / c.principalAmount).toFloat().coerceIn(0f, 1f)
                                } else 0f
                                Card(
                                    shape = RoundedCornerShape(18.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(16.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text("${c.caseNumber} • ${c.debtorName}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                            StatusPill(c.stage)
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text("Client: ${c.clientName} | Debtor Ph: ${c.debtorPhone}", style = MaterialTheme.typography.bodySmall)
                                        Text("Address: ${c.debtorAddress}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        if (c.assignedStaffName.isNotBlank()) {
                                            Text(
                                                "Assigned: ${c.assignedStaffName} • Due: ${c.dueDate}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text("Recovered: ₹${"%,.0f".format(c.recoveredAmount)}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.tertiary)
                                            Text("Principal: ₹${"%,.0f".format(c.principalAmount)}", style = MaterialTheme.typography.labelLarge)
                                        }
                                        Spacer(modifier = Modifier.height(6.dp))
                                        LinearProgressIndicator(
                                            progress = { progress },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        if (c.lastFollowUpNote.isNotBlank()) {
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text("Latest Note: ${c.lastFollowUpNote}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                                        }
                                        if (isPrivileged && c.stage != "closed") {
                                            Spacer(modifier = Modifier.height(10.dp))
                                            OutlinedButton(
                                                onClick = { debtToUpdate = c },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(48.dp)
                                            ) {
                                                Text("Log Recovery / Update Stage")
                                            }
                                        }
                                        if (isAdmin) {
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                OutlinedButton(
                                                    onClick = { editingDebtCase = c },
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(48.dp)
                                                        .testTag("edit_debt_${c.id}")
                                                ) {
                                                    Icon(Icons.Default.Edit, contentDescription = "Edit Debt Case")
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text("Edit Case")
                                                }
                                                OutlinedButton(
                                                    onClick = { deletingDebtCase = c },
                                                    colors = ButtonDefaults.outlinedButtonColors(
                                                        contentColor = MaterialTheme.colorScheme.error
                                                    ),
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(48.dp)
                                                        .testTag("delete_debt_${c.id}")
                                                ) {
                                                    Icon(Icons.Default.Delete, contentDescription = "Delete Debt Case")
                                                    Spacer(modifier = Modifier.width(6.dp))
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
            } else if (selectedTab == 1) {
                UiStateContent(invoicesState) { invoices ->
                    if (invoices.isEmpty()) {
                        EmptyStateCard(
                            icon = Icons.AutoMirrored.Filled.ReceiptLong,
                            title = "No GST Invoices Yet",
                            subtitle = if (isPrivileged) "Tap + to generate an invoice under GSTIN ${CompanyInfo.GSTIN}." else "Invoices issued to your account appear here for payment & PDF download.",
                            modifier = Modifier.padding(16.dp)
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 84.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(invoices, key = { it.id }) { inv ->
                                InvoiceCard(
                                    invoice = inv,
                                    isAdmin = isAdmin,
                                    onPayClick = { invoiceToPay = inv },
                                    onExportPdfClick = {
                                        ReportExporter.exportInvoicePdf(context, inv, companyProfile)
                                            .onSuccess { file ->
                                                ReportExporter.shareExportedFile(context, file, "application/pdf")
                                            }
                                            .onFailure {
                                                onFeedbackMessage(it.localizedMessage ?: "PDF export failed")
                                            }
                                    },
                                    onPreviewPdfClick = {
                                        ReportExporter.exportInvoicePdf(context, inv, companyProfile)
                                            .onSuccess { file ->
                                                invoicePreviewPayload = ReportPreviewPayload(
                                                    title = "Invoice Preview: ${inv.invoiceNumber}",
                                                    subtitle = "${inv.clientName} • ₹${"%,.2f".format(Locale.US, inv.totalAmount)}",
                                                    pdfFile = file,
                                                    shareSubject = "Invoice ${inv.invoiceNumber} - ${inv.serviceTitle}"
                                                )
                                            }
                                            .onFailure {
                                                onFeedbackMessage(it.localizedMessage ?: "Invoice preview failed")
                                            }
                                    },
                                    onEditClick = { editingInvoice = inv },
                                    onDeleteClick = { deletingInvoice = inv }
                                )
                            }
                        }
                    }
                }
            } else {
                OutstandingBillsTab(
                    invoicesState = invoicesState,
                    isAdmin = isAdmin,
                    isPrivileged = isPrivileged,
                    companyProfile = companyProfile,
                    onPayClick = { invoiceToPay = it },
                    onExportPdfClick = { inv ->
                        ReportExporter.exportInvoicePdf(context, inv, companyProfile)
                            .onSuccess { file ->
                                ReportExporter.shareExportedFile(context, file, "application/pdf")
                            }
                            .onFailure {
                                onFeedbackMessage(it.localizedMessage ?: "PDF export failed")
                            }
                    },
                    onEditClick = { editingInvoice = it },
                    onDeleteClick = { deletingInvoice = it },
                    onFeedbackMessage = onFeedbackMessage
                )
            }
        }
    }

    if (showCreateDebtDialog) {
        CreateDebtCaseDialog(
            currentUserUid = currentUserUid,
            currentUserName = currentUserName,
            staffList = staffList.filter { it.status == "approved" },
            onDismiss = { showCreateDebtDialog = false },
            onCreate = { dc ->
                onCreateDebtCase(dc)
                showCreateDebtDialog = false
            }
        )
    }

    debtToUpdate?.let { dc ->
        UpdateDebtCaseDialog(
            debtCase = dc,
            onDismiss = { debtToUpdate = null },
            onSave = { rec, stage, note ->
                onUpdateDebtCase(dc, rec, stage, note)
                debtToUpdate = null
            }
        )
    }

    editingDebtCase?.let { dc ->
        EditDebtCaseDialog(
            debtCase = dc,
            staffList = staffList.filter { it.status == "approved" },
            onDismiss = { editingDebtCase = null },
            onSave = { updated ->
                onUpdateDebtCaseDetails(updated)
                editingDebtCase = null
            }
        )
    }

    deletingDebtCase?.let { dc ->
        AdminDeleteConfirmDialog(
            title = "Move Debt Case to Recycle Bin?",
            message = "Move debt case ${dc.caseNumber} (${dc.debtorName}) to Recycle Bin? Recoverable by Admin for 60 days before automatic permanent deletion.",
            confirmTag = "confirm_delete_debt_button",
            onDismiss = { deletingDebtCase = null },
            onConfirm = {
                onDeleteDebtCase(dc.id)
                deletingDebtCase = null
            }
        )
    }

    if (showCreateInvoiceDialog) {
        CreateInvoiceDialog(
            defaultClientUid = currentUserUid,
            defaultClientName = currentUserName.ifBlank { "Client" },
            defaultClientEmail = currentUserEmail,
            onDismiss = { showCreateInvoiceDialog = false },
            onCreate = { inv ->
                onCreateInvoice(inv)
                showCreateInvoiceDialog = false
            }
        )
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

    editingInvoice?.let { inv ->
        EditInvoiceDialog(
            invoice = inv,
            onDismiss = { editingInvoice = null },
            onSave = { updated ->
                onUpdateInvoiceDetails(updated)
                editingInvoice = null
            }
        )
    }

    deletingInvoice?.let { inv ->
        AdminDeleteConfirmDialog(
            title = "Move Invoice to Recycle Bin?",
            message = "Move invoice ${inv.invoiceNumber} (${inv.clientName}) to Recycle Bin? Recoverable by Admin for 60 days before automatic permanent deletion.",
            confirmTag = "confirm_delete_invoice_button",
            onDismiss = { deletingInvoice = null },
            onConfirm = {
                onDeleteInvoice(inv.id)
                deletingInvoice = null
            }
        )
    }

    invoicePreviewPayload?.let { payload ->
        ReportPreviewDialog(
            payload = payload,
            onFeedbackMessage = onFeedbackMessage,
            onDismiss = { invoicePreviewPayload = null }
        )
    }
}

@Composable
fun InvoiceCard(
    invoice: Invoice,
    isAdmin: Boolean = false,
    onPayClick: () -> Unit,
    onExportPdfClick: () -> Unit,
    onPreviewPdfClick: () -> Unit = {},
    onEditClick: () -> Unit = {},
    onDeleteClick: () -> Unit = {}
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(invoice.invoiceNumber, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                    Text(invoice.serviceTitle, style = MaterialTheme.typography.titleMedium)
                }
                StatusPill(invoice.status)
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text("Billed To: ${invoice.clientName} • Due: ${invoice.dueDate}", style = MaterialTheme.typography.bodySmall)
            Text("Company GSTIN: ${invoice.companyGstin}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Subtotal: ₹${"%,.2f".format(invoice.subtotal)} + GST (${invoice.gstRate.toInt()}%)", style = MaterialTheme.typography.bodySmall)
                Text("Total: ₹${"%,.2f".format(invoice.totalAmount)}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            if (invoice.paidAmount > 0.0) {
                Text(
                    "Paid: ₹${"%,.2f".format(invoice.paidAmount)} (${invoice.paymentMethod} • Ref: ${invoice.transactionRef})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (invoice.status != "paid") {
                    Button(
                        onClick = onPayClick,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("pay_invoice_${invoice.id}")
                    ) {
                        Icon(Icons.Default.Payment, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Pay Now")
                    }
                }
                OutlinedButton(
                    onClick = onExportPdfClick,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("PDF Receipt")
                }
            }
            if (isAdmin) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onPreviewPdfClick,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("preview_invoice_${invoice.id}")
                    ) {
                        Icon(Icons.Default.Visibility, contentDescription = "Preview Invoice PDF")
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Preview")
                    }
                    OutlinedButton(
                        onClick = onEditClick,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("edit_invoice_${invoice.id}")
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit Invoice")
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Edit")
                    }
                    OutlinedButton(
                        onClick = onDeleteClick,
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("delete_invoice_${invoice.id}")
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete Invoice")
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Delete")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateDebtCaseDialog(
    currentUserUid: String,
    currentUserName: String,
    staffList: List<StaffMember>,
    onDismiss: () -> Unit,
    onCreate: (DebtCase) -> Unit
) {
    val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    var caseNum by remember { mutableStateOf("SS-DEBT-${(100..999).random()}") }
    var clientName by remember { mutableStateOf(currentUserName.ifBlank { "Corporate Client" }) }
    var debtorName by remember { mutableStateOf("") }
    var debtorPhone by remember { mutableStateOf("") }
    var debtorAddress by remember { mutableStateOf("") }
    var principal by remember { mutableStateOf("50000") }
    var dueDate by remember { mutableStateOf(today) }
    var selectedStaff by remember { mutableStateOf(staffList.firstOrNull()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Debt Case") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = caseNum, onValueChange = { caseNum = it }, label = { Text("Case Number") })
                OutlinedTextField(value = clientName, onValueChange = { clientName = it }, label = { Text("Client Name") })
                OutlinedTextField(value = debtorName, onValueChange = { debtorName = it }, label = { Text("Debtor Name") })
                OutlinedTextField(
                    value = debtorPhone,
                    onValueChange = { debtorPhone = it },
                    label = { Text("Debtor Phone") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone)
                )
                OutlinedTextField(value = debtorAddress, onValueChange = { debtorAddress = it }, label = { Text("Debtor Address") })
                OutlinedTextField(
                    value = principal,
                    onValueChange = { principal = it },
                    label = { Text("Principal Amount (INR)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                OutlinedTextField(value = dueDate, onValueChange = { dueDate = it }, label = { Text("Due Date (YYYY-MM-DD)") })
                if (staffList.isNotEmpty()) {
                    Text("Assign Officer:", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        staffList.forEach { s ->
                            FilterChip(
                                selected = selectedStaff?.uid == s.uid,
                                onClick = { selectedStaff = s },
                                label = { Text(s.fullName) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val pAmt = principal.toDoubleOrNull() ?: 0.0
                if (debtorName.trim().length >= 2 && debtorPhone.trim().length >= 7 && debtorAddress.trim().length >= 3 && pAmt > 0) {
                    onCreate(
                        DebtCase(
                            caseNumber = caseNum,
                            clientUid = currentUserUid,
                            clientName = clientName,
                            debtorName = debtorName,
                            debtorPhone = debtorPhone,
                            debtorAddress = debtorAddress,
                            principalAmount = pAmt,
                            recoveredAmount = 0.0,
                            stage = "assigned",
                            dueDate = dueDate,
                            assignedStaffUid = selectedStaff?.uid ?: "",
                            assignedStaffName = selectedStaff?.fullName ?: "Recovery Desk",
                            lastFollowUpNote = "Case registered"
                        )
                    )
                }
            }) { Text("Create Case") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UpdateDebtCaseDialog(
    debtCase: DebtCase,
    onDismiss: () -> Unit,
    onSave: (recovered: Double, stage: String, note: String) -> Unit
) {
    var recovered by remember { mutableStateOf(debtCase.recoveredAmount.toInt().toString()) }
    var stage by remember { mutableStateOf(debtCase.stage) }
    var note by remember { mutableStateOf(debtCase.lastFollowUpNote) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Update ${debtCase.caseNumber}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = recovered,
                    onValueChange = { recovered = it },
                    label = { Text("Total Recovered Amount (INR)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                Text("Stage:", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("assigned", "field_visit", "negotiation", "legal_notice", "settled", "closed").forEach { st ->
                        FilterChip(selected = stage == st, onClick = { stage = st }, label = { Text(st.replace("_", " ")) })
                    }
                }
                OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Follow-up Remark") })
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(recovered.toDoubleOrNull() ?: debtCase.recoveredAmount, stage, note)
            }) { Text("Update Case") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun CreateInvoiceDialog(
    defaultClientUid: String,
    defaultClientName: String,
    defaultClientEmail: String,
    onDismiss: () -> Unit,
    onCreate: (Invoice) -> Unit
) {
    val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    var invNum by remember { mutableStateOf("SS-INV-${(1000..9999).random()}") }
    var clientName by remember { mutableStateOf(defaultClientName) }
    var clientEmail by remember { mutableStateOf(defaultClientEmail) }
    var clientGstin by remember { mutableStateOf("") }
    var serviceTitle by remember { mutableStateOf("Facility & Debt Retainer") }
    var subtotal by remember { mutableStateOf("10000") }
    var dueDate by remember { mutableStateOf(today) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Generate GST Invoice") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = invNum, onValueChange = { invNum = it }, label = { Text("Invoice Number") })
                OutlinedTextField(value = clientName, onValueChange = { clientName = it }, label = { Text("Client Name") })
                OutlinedTextField(value = clientEmail, onValueChange = { clientEmail = it }, label = { Text("Client Email") })
                OutlinedTextField(value = clientGstin, onValueChange = { clientGstin = it }, label = { Text("Client GSTIN (optional)") })
                OutlinedTextField(value = serviceTitle, onValueChange = { serviceTitle = it }, label = { Text("Service Description") })
                OutlinedTextField(
                    value = subtotal,
                    onValueChange = { subtotal = it },
                    label = { Text("Subtotal (INR, +18% GST)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                OutlinedTextField(value = dueDate, onValueChange = { dueDate = it }, label = { Text("Due Date (YYYY-MM-DD)") })
            }
        },
        confirmButton = {
            Button(onClick = {
                val sub = subtotal.toDoubleOrNull() ?: 0.0
                if (sub > 0 && clientName.trim().length >= 2 && serviceTitle.trim().length >= 2) {
                    onCreate(
                        Invoice(
                            invoiceNumber = invNum,
                            clientUid = defaultClientUid,
                            clientName = clientName,
                            clientEmail = clientEmail,
                            clientGstin = clientGstin,
                            serviceTitle = serviceTitle,
                            subtotal = sub,
                            gstRate = 18.0,
                            dueDate = dueDate
                        )
                    )
                }
            }) { Text("Issue Invoice") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProcessPaymentDialog(
    invoice: Invoice,
    companyProfile: CompanyProfile = CompanyProfile(),
    onDismiss: () -> Unit,
    onPay: (amount: Double, method: String, reference: String) -> Unit
) {
    val balance = (invoice.totalAmount - invoice.paidAmount).coerceAtLeast(0.0)
    var amountStr by remember { mutableStateOf("%.2f".format(Locale.US, balance)) }
    var method by remember { mutableStateOf("Bank QR / UPI") }
    var ref by remember { mutableStateOf("TXN${System.currentTimeMillis().toString().takeLast(8)}") }
    val payAmtForQr = amountStr.toDoubleOrNull()?.takeIf { it > 0.0 } ?: balance.takeIf { it > 0.0 }
    val bankQrBitmap = remember(companyProfile, payAmtForQr, invoice.invoiceNumber) {
        QrCodeGenerator.generateBankQrBitmap(
            profile = companyProfile,
            amountInr = payAmtForQr,
            note = "Invoice ${invoice.invoiceNumber}",
            sizePx = 360
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pay ${invoice.invoiceNumber}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Balance Due: ₹${"%,.2f".format(balance)}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            "Bank: ${companyProfile.bankName} | A/c: ${companyProfile.accountNumber}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "IFSC: ${companyProfile.ifscCode} (${companyProfile.paymentModesNote})",
                            style = MaterialTheme.typography.labelSmall
                        )
                        if (bankQrBitmap != null) {
                            Box(
                                modifier = Modifier
                                    .padding(top = 4.dp)
                                    .background(Color.White, RoundedCornerShape(10.dp))
                                    .padding(8.dp)
                            ) {
                                Image(
                                    bitmap = bankQrBitmap.asImageBitmap(),
                                    contentDescription = "SBI Bank Payment QR Code",
                                    modifier = Modifier.size(136.dp)
                                )
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = amountStr,
                    onValueChange = { amountStr = it },
                    label = { Text("Payment Amount (INR)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Payment Method:", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Bank QR / UPI", "NEFT/RTGS", "Card", "Cheque/Cash").forEach { m ->
                        FilterChip(selected = method == m, onClick = { method = m }, label = { Text(m) })
                    }
                }
                OutlinedTextField(
                    value = ref,
                    onValueChange = { ref = it },
                    label = { Text("Transaction / UTR Reference") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val payNow = amountStr.toDoubleOrNull() ?: 0.0
                    if (payNow > 0 && ref.trim().isNotEmpty()) {
                        onPay((invoice.paidAmount + payNow).coerceAtMost(invoice.totalAmount), method, ref)
                    }
                },
                modifier = Modifier.height(48.dp).testTag("confirm_payment_button")
            ) { Text("Process Payment") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
