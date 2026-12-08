package com.example.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ClientProfile
import com.example.data.model.CompanyProfile
import com.example.data.model.ContractRecord
import com.example.data.model.Invoice
import com.example.data.model.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.components.UiStateContent
import com.example.ui.icons.AssignmentTurnedIn
import com.example.ui.icons.Business
import com.example.ui.icons.CalendarToday
import com.example.ui.icons.NotificationsActive
import com.example.ui.icons.Payment
import com.example.ui.icons.ReceiptLong
import com.example.ui.icons.RestoreFromTrash
import com.example.ui.icons.Visibility
import com.example.util.ContractBillingSummary
import com.example.util.IstTimeHelper
import com.example.util.OdfReportExporter
import com.example.util.OperationsHelpers
import com.example.util.ReportExporter
import java.util.Calendar
import java.util.GregorianCalendar
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ContractsScreen(
    contractsState: UiState<List<ContractRecord>>,
    invoicesState: UiState<List<Invoice>>,
    clientsState: UiState<List<ClientProfile>>,
    isAdmin: Boolean,
    companyProfile: CompanyProfile = CompanyProfile(),
    onCreateContract: (ContractRecord) -> Unit,
    onUpdateContract: (ContractRecord) -> Unit,
    onDeleteContract: (String) -> Unit,
    onOpenBilling: () -> Unit,
    onOpenRecycleBin: () -> Unit,
    onFeedbackMessage: (String) -> Unit
) {
    if (!isAdmin) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.Center
        ) {
            EmptyStateCard(
                icon = Icons.Default.AssignmentTurnedIn,
                title = "Admin-Only Contract Track",
                subtitle = "Contract records, buyer agreements, 1-month expiry reminders, and linked outstanding billing are restricted to Super Service Admin."
            )
        }
        return
    }

    val context = LocalContext.current
    val todayIst = remember { IstTimeHelper.formatDateKeyIst() }
    val allInvoices = (invoicesState as? UiState.Success)?.data ?: emptyList()
    val allClients = (clientsState as? UiState.Success)?.data ?: emptyList()

    var filterMode by remember { mutableStateOf("all") }
    var searchQuery by remember { mutableStateOf("") }
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingContract by remember { mutableStateOf<ContractRecord?>(null) }
    var deletingContract by remember { mutableStateOf<ContractRecord?>(null) }
    var previewPayload by remember { mutableStateOf<ReportPreviewPayload?>(null) }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                modifier = Modifier.testTag("contracts_fab_add")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Contract")
            }
        }
    ) { innerPadding ->
        UiStateContent(contractsState) { contracts ->
            val summaries = remember(contracts, allInvoices, todayIst) {
                contracts.map { contract ->
                    OperationsHelpers.computeContractSummary(
                        contract = contract,
                        invoices = allInvoices,
                        todayIso = todayIst
                    )
                }.sortedWith(
                    compareByDescending<ContractBillingSummary> { it.isExpiringWithinOneMonth }
                        .thenByDescending { it.outstandingInr > 0.01 }
                        .thenBy { it.contract.endDate }
                )
            }

            val expiringOneMonthList = remember(summaries) {
                summaries.filter { it.isExpiringWithinOneMonth }
            }
            val outstandingContractList = remember(summaries) {
                summaries.filter { it.outstandingInr > 0.01 }
            }

            val totalContractValue = remember(summaries) {
                summaries.sumOf { it.contract.contractValueInr.coerceAtLeast(0.0) }
            }
            val totalBilled = remember(summaries) { summaries.sumOf { it.totalBilledInr } }
            val totalPaid = remember(summaries) { summaries.sumOf { it.totalPaidInr } }
            val totalOutstanding = remember(summaries) { summaries.sumOf { it.outstandingInr } }

            val filtered = remember(summaries, filterMode, searchQuery) {
                val q = searchQuery.trim()
                summaries.filter { s ->
                    val c = s.contract
                    val statusMatch = when (filterMode) {
                        "expiring_1m" -> s.isExpiringWithinOneMonth
                        "with_outstanding" -> s.outstandingInr > 0.01
                        "active" -> c.status == "active" && !s.isExpired
                        "renewed" -> c.status == "renewed" && !s.isExpired
                        "expired" -> c.status == "expired" || s.isExpired
                        "terminated" -> c.status == "terminated"
                        else -> true
                    }
                    val queryMatch = q.isEmpty() ||
                        c.contractNumber.contains(q, ignoreCase = true) ||
                        c.title.contains(q, ignoreCase = true) ||
                        c.buyerName.contains(q, ignoreCase = true) ||
                        c.buyerContactPerson.contains(q, ignoreCase = true) ||
                        c.buyerPhone.contains(q, ignoreCase = true) ||
                        c.buyerGstin.contains(q, ignoreCase = true) ||
                        c.description.contains(q, ignoreCase = true)
                    statusMatch && queryMatch
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Admin Contract Track",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Text(
                                        text = "${summaries.size} Contract(s) • 01-Month End Reminder Active • Live Invoice & Outstanding Sync",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                    )
                                }
                                if (expiringOneMonthList.isNotEmpty()) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.errorContainer,
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text(
                                            text = "${expiringOneMonthList.size} DUE <= 1 MO",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }

                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.15f)
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(
                                        "Contract Value",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                    )
                                    Text(
                                        "₹${"%,.0f".format(Locale.US, totalContractValue)}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        "Billed / Paid",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                    )
                                    Text(
                                        "₹${"%,.0f".format(Locale.US, totalBilled)} / ₹${"%,.0f".format(Locale.US, totalPaid)}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        "Outstanding Due",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                    )
                                    Text(
                                        "₹${"%,.0f".format(Locale.US, totalOutstanding)}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (totalOutstanding > 0.01) {
                                            MaterialTheme.colorScheme.error
                                        } else {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                if (expiringOneMonthList.isNotEmpty()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("contracts_expiry_alert_banner")
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        Icons.Default.NotificationsActive,
                                        contentDescription = "Contract End Reminder",
                                        tint = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                    Text(
                                        text = "01-Month Contract End Reminders (${expiringOneMonthList.size})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                                expiringOneMonthList.take(4).forEach { s ->
                                    val c = s.contract
                                    val daysMsg = if (s.daysUntilEnd == 0L) "Ends TODAY" else "${s.daysUntilEnd}d left"
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${c.contractNumber} • ${c.buyerName} ($daysMsg)",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onErrorContainer
                                            )
                                            Text(
                                                text = "Ends ${c.endDate} (Alert from ${s.reminderStartDateKey}) • Due: ₹${"%,.0f".format(Locale.US, s.outstandingInr)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f)
                                            )
                                        }
                                        TextButton(
                                            onClick = { editingContract = prepareRenewalDraft(c) },
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Text("Renew")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { showCreateDialog = true },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("add_contract_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Add Contract")
                        }
                        OutlinedButton(
                            onClick = {
                                val listToExport = filtered.map { it.contract }
                                val pdfRes = ReportExporter.exportContractsPdf(context, listToExport, allInvoices, companyProfile)
                                val csvFile = ReportExporter.exportContractsCsv(context, listToExport, allInvoices).getOrNull()
                                val odfFile = OdfReportExporter.exportContractsOdf(context, listToExport, allInvoices).getOrNull()
                                pdfRes.onSuccess { pdfFile ->
                                    previewPayload = ReportPreviewPayload(
                                        title = "Contract Track Report",
                                        subtitle = "${listToExport.size} contract(s) • Outstanding ₹${"%,.0f".format(Locale.US, filtered.sumOf { it.outstandingInr })}",
                                        pdfFile = pdfFile,
                                        csvFile = csvFile,
                                        odfFile = odfFile,
                                        shareSubject = "Super Service Contract Track Report"
                                    )
                                }.onFailure { err ->
                                    onFeedbackMessage(err.localizedMessage ?: "Failed to generate contract report")
                                }
                            },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("preview_contracts_report_button")
                        ) {
                            Icon(Icons.Default.Visibility, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Preview Report")
                        }
                        OutlinedButton(
                            onClick = onOpenRecycleBin,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("contracts_open_recycle_bin_button")
                        ) {
                            Icon(Icons.Default.RestoreFromTrash, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Restore Deleted")
                        }
                        OutlinedButton(
                            onClick = onOpenBilling,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("contracts_open_billing_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Invoices & Outstanding")
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search contract #, title, buyer, phone, GSTIN...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear Search")
                                }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("contracts_search_input")
                    )
                }

                item {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(
                            "all" to "All (${summaries.size})",
                            "expiring_1m" to "Expiring <= 1 Mo (${expiringOneMonthList.size})",
                            "with_outstanding" to "Outstanding (${outstandingContractList.size})",
                            "active" to "Active",
                            "renewed" to "Renewed",
                            "expired" to "Expired",
                            "terminated" to "Terminated"
                        ).forEach { (key, label) ->
                            FilterChip(
                                selected = filterMode == key,
                                onClick = { filterMode = key },
                                label = { Text(label) },
                                modifier = Modifier.testTag("contracts_filter_$key")
                            )
                        }
                    }
                }

                if (filtered.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Default.AssignmentTurnedIn,
                            title = "No Matching Contracts",
                            subtitle = "Tap + Add Contract to track buyer details, contract period, 1-month expiry alert, and live invoice/outstanding billing."
                        )
                    }
                } else {
                    items(filtered, key = { it.contract.id }) { summary ->
                        ContractCard(
                            summary = summary,
                            onEdit = { editingContract = summary.contract },
                            onRenew = { editingContract = prepareRenewalDraft(summary.contract) },
                            onDelete = { deletingContract = summary.contract },
                            onOpenBilling = onOpenBilling
                        )
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        ContractEditorDialog(
            existing = null,
            clients = allClients,
            invoices = allInvoices,
            onDismiss = { showCreateDialog = false },
            onSave = { newContract ->
                onCreateContract(newContract)
                showCreateDialog = false
            }
        )
    }

    editingContract?.let { target ->
        ContractEditorDialog(
            existing = target,
            clients = allClients,
            invoices = allInvoices,
            onDismiss = { editingContract = null },
            onSave = { updated ->
                if (target.id.isBlank()) {
                    onCreateContract(updated)
                } else {
                    onUpdateContract(updated)
                }
                editingContract = null
            }
        )
    }

    deletingContract?.let { target ->
        AdminDeleteConfirmDialog(
            title = "Move Contract to Recycle Bin?",
            message = "Move '${target.contractNumber} • ${target.buyerName}' to Admin Recycle Bin? Recoverable for 60 days before permanent deletion.",
            confirmTag = "confirm_delete_contract_button",
            onDismiss = { deletingContract = null },
            onConfirm = {
                onDeleteContract(target.id)
                deletingContract = null
            }
        )
    }

    previewPayload?.let { payload ->
        ReportPreviewDialog(
            payload = payload,
            onFeedbackMessage = onFeedbackMessage,
            onDismiss = { previewPayload = null }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ContractCard(
    summary: ContractBillingSummary,
    onEdit: () -> Unit,
    onRenew: () -> Unit,
    onDelete: () -> Unit,
    onOpenBilling: () -> Unit
) {
    val context = LocalContext.current
    val c = summary.contract

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("contract_card_${c.id}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = c.contractNumber.ifBlank { "CONTRACT" },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = c.title.ifBlank { "Service Agreement" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    StatusPill(if (summary.isExpired && c.status != "expired") "expired" else c.status)
                    if (summary.isExpiringWithinOneMonth) {
                        StatusPill("expiring soon")
                    }
                }
            }

            if (summary.isExpiringWithinOneMonth) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Default.Warning,
                            contentDescription = "Contract Expiry Warning",
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (summary.daysUntilEnd == 0L) {
                                "01-Month Reminder: Contract ends TODAY (${c.endDate})!"
                            } else {
                                "01-Month Reminder: Ends in ${summary.daysUntilEnd} day(s) on ${c.endDate} (Alert started ${summary.reminderStartDateKey})"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }

            // Buyer Details Block
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                Icons.Default.Business,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Buyer: ${c.buyerName}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (c.buyerPhone.isNotBlank()) {
                            IconButton(
                                onClick = {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Intent.ACTION_DIAL, Uri.parse("tel:${c.buyerPhone.trim()}"))
                                        )
                                    }
                                },
                                modifier = Modifier.testTag("call_buyer_${c.id}")
                            ) {
                                Icon(Icons.Default.Call, contentDescription = "Call Buyer")
                            }
                        }
                    }
                    if (c.buyerContactPerson.isNotBlank() || c.buyerPhone.isNotBlank()) {
                        Text(
                            text = "Contact: ${c.buyerContactPerson.ifBlank { "-" }}  •  Ph: ${c.buyerPhone.ifBlank { "-" }}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    if (c.buyerEmail.isNotBlank() || c.buyerGstin.isNotBlank()) {
                        Text(
                            text = "Email: ${c.buyerEmail.ifBlank { "-" }}  •  GSTIN: ${c.buyerGstin.ifBlank { "-" }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (c.buyerAddress.isNotBlank()) {
                        Text(
                            text = "Address: ${c.buyerAddress}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Contract Period & Scope Details
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    Icons.Default.CalendarToday,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(16.dp)
                )
                val countdownLabel = when {
                    summary.daysUntilEnd > 0 -> "${summary.daysUntilEnd} days left"
                    summary.daysUntilEnd == 0L -> "Ends today"
                    else -> "Ended ${-summary.daysUntilEnd}d ago"
                }
                Text(
                    text = "Period: ${c.startDate} to ${c.endDate} ($countdownLabel)",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium
                )
            }
            Text(
                text = buildString {
                    append("Scope: ${c.serviceScope.replace("_", " ").uppercase(Locale.US)}")
                    append("  •  1-Mo Alert: ")
                    if (c.reminderEnabled) append("From ${summary.reminderStartDateKey}") else append("Paused")
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (c.description.isNotBlank()) {
                Text(
                    text = c.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Contract Value & Live Billing / Outstanding Sync Section
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Default.Payment,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Contract Value & Live Billing Sync",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        TextButton(
                            onClick = onOpenBilling,
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("Open Billing")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Value (${c.billingCycle})", style = MaterialTheme.typography.labelSmall)
                            Text(
                                "₹${"%,.0f".format(Locale.US, c.contractValueInr)}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Billed / Paid", style = MaterialTheme.typography.labelSmall)
                            Text(
                                "₹${"%,.0f".format(Locale.US, summary.totalBilledInr)} / ₹${"%,.0f".format(Locale.US, summary.totalPaidInr)}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Outstanding Due", style = MaterialTheme.typography.labelSmall)
                            Text(
                                "₹${"%,.0f".format(Locale.US, summary.outstandingInr)}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (summary.outstandingInr > 0.01) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.tertiary
                                }
                            )
                        }
                    }

                    Text(
                        text = buildString {
                            append("Matched Invoices: ${summary.matchedInvoices.size}")
                            if (summary.openOutstandingCount > 0) {
                                append(" (${summary.openOutstandingCount} unpaid")
                                if (summary.overdueInvoiceCount > 0) {
                                    append(", ${summary.overdueInvoiceCount} overdue")
                                }
                                append(")")
                            }
                            append("  •  Unbilled: ₹${"%,.0f".format(Locale.US, summary.unbilledContractValueInr)}")
                            if (c.securityDepositInr > 0.0) {
                                append("  •  Deposit: ₹${"%,.0f".format(Locale.US, c.securityDepositInr)}")
                            }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (summary.matchedInvoices.isNotEmpty()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        summary.matchedInvoices.take(3).forEach { inv ->
                            val bal = (inv.totalAmount - inv.paidAmount).coerceAtLeast(0.0)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${inv.invoiceNumber} • ${inv.serviceTitle}",
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = if (bal > 0.01) {
                                        "Due ₹${"%,.0f".format(Locale.US, bal)} (${inv.dueDate})"
                                    } else {
                                        "Paid ₹${"%,.0f".format(Locale.US, inv.totalAmount)}"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (bal > 0.01) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary
                                )
                            }
                        }
                        if (summary.matchedInvoices.size > 3) {
                            Text(
                                text = "+${summary.matchedInvoices.size - 3} more linked invoice(s) in Billing section",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    } else {
                        Text(
                            text = "No matching GST invoices found yet for buyer '${c.buyerName}'. Link invoices or create one in Billing.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (c.billingNotes.isNotBlank()) {
                        Text(
                            text = "Billing Note: ${c.billingNotes}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = onEdit,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("edit_contract_${c.id}")
                ) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit Contract")
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Edit")
                }
                OutlinedButton(
                    onClick = onRenew,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("renew_contract_${c.id}")
                ) {
                    Text("Renew +1 Yr")
                }
                OutlinedButton(
                    onClick = onDelete,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("delete_contract_${c.id}")
                ) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete Contract")
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Delete")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ContractEditorDialog(
    existing: ContractRecord?,
    clients: List<ClientProfile>,
    invoices: List<Invoice>,
    onDismiss: () -> Unit,
    onSave: (ContractRecord) -> Unit
) {
    val today = remember { IstTimeHelper.formatDateKeyIst() }
    val defaultEnd = remember(today) { addMonthsToDateKey(today, 12) }

    var contractNumber by remember(existing) {
        mutableStateOf(
            existing?.contractNumber?.ifBlank { null }
                ?: "SS-CON-${today.take(4)}-${(100..999).random()}"
        )
    }
    var title by remember(existing) { mutableStateOf(existing?.title.orEmpty()) }
    var serviceScope by remember(existing) { mutableStateOf(existing?.serviceScope?.ifBlank { "both" } ?: "both") }
    var status by remember(existing) { mutableStateOf(existing?.status?.ifBlank { "active" } ?: "active") }
    var description by remember(existing) { mutableStateOf(existing?.description.orEmpty()) }

    var linkedClientUid by remember(existing) { mutableStateOf(existing?.linkedClientUid.orEmpty()) }
    var buyerName by remember(existing) { mutableStateOf(existing?.buyerName.orEmpty()) }
    var buyerContactPerson by remember(existing) { mutableStateOf(existing?.buyerContactPerson.orEmpty()) }
    var buyerPhone by remember(existing) { mutableStateOf(existing?.buyerPhone.orEmpty()) }
    var buyerEmail by remember(existing) { mutableStateOf(existing?.buyerEmail.orEmpty()) }
    var buyerGstin by remember(existing) { mutableStateOf(existing?.buyerGstin.orEmpty()) }
    var buyerAddress by remember(existing) { mutableStateOf(existing?.buyerAddress.orEmpty()) }

    var startDate by remember(existing) { mutableStateOf(existing?.startDate?.ifBlank { today } ?: today) }
    var endDate by remember(existing) { mutableStateOf(existing?.endDate?.ifBlank { defaultEnd } ?: defaultEnd) }
    var reminderEnabled by remember(existing) { mutableStateOf(existing?.reminderEnabled ?: true) }

    var contractValueStr by remember(existing) {
        mutableStateOf(
            if (existing != null && existing.contractValueInr > 0.0) {
                existing.contractValueInr.toInt().toString()
            } else {
                ""
            }
        )
    }
    var billingCycle by remember(existing) {
        mutableStateOf(existing?.billingCycle?.ifBlank { "monthly" } ?: "monthly")
    }
    var securityDepositStr by remember(existing) {
        mutableStateOf(
            if (existing != null && existing.securityDepositInr > 0.0) {
                existing.securityDepositInr.toInt().toString()
            } else {
                "0"
            }
        )
    }
    var billingNotes by remember(existing) { mutableStateOf(existing?.billingNotes.orEmpty()) }
    var selectedInvoiceIds by remember(existing) {
        mutableStateOf(existing?.linkedInvoiceIds?.filter { it.isNotBlank() }?.toSet() ?: emptySet())
    }
    var errorText by remember { mutableStateOf<String?>(null) }

    val computedReminderDate = remember(endDate) {
        OperationsHelpers.computeOneMonthBeforeDateKey(endDate)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (existing?.id?.isNotBlank() == true) "Edit Contract" else "New Admin Contract",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (clients.isNotEmpty()) {
                    Text(
                        text = "Quick-Fill Buyer from Managed Clients:",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        clients.take(8).forEach { cl ->
                            FilterChip(
                                selected = linkedClientUid == cl.id || buyerName.equals(cl.clientName, ignoreCase = true),
                                onClick = {
                                    linkedClientUid = cl.id
                                    buyerName = cl.clientName
                                    if (cl.contactPerson.isNotBlank()) buyerContactPerson = cl.contactPerson
                                    if (cl.phone.isNotBlank()) buyerPhone = cl.phone
                                    if (cl.email.isNotBlank()) buyerEmail = cl.email
                                    if (cl.gstin.isNotBlank()) buyerGstin = cl.gstin
                                    if (cl.address.isNotBlank()) buyerAddress = cl.address
                                    if (cl.serviceScope.isNotBlank()) serviceScope = cl.serviceScope
                                },
                                label = { Text(cl.clientName) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = contractNumber,
                    onValueChange = { contractNumber = it; errorText = null },
                    label = { Text("Contract Number *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("contract_number_input")
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; errorText = null },
                    label = { Text("Contract Title / Scope Summary *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("contract_title_input")
                )
                Text("Service Scope:", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("both", "debt_management", "facility_management", "general").forEach { sc ->
                        FilterChip(
                            selected = serviceScope == sc,
                            onClick = { serviceScope = sc },
                            label = { Text(sc.replace("_", " ")) }
                        )
                    }
                }
                Text("Status:", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("active", "renewed", "expired", "terminated").forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(st.replaceFirstChar { it.uppercase() }) }
                        )
                    }
                }
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Contract Details / Deliverables") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )

                HorizontalDivider()
                Text("Buyer Details", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = buyerName,
                    onValueChange = { buyerName = it; errorText = null },
                    label = { Text("Buyer / Organization Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("contract_buyer_name_input")
                )
                OutlinedTextField(
                    value = buyerContactPerson,
                    onValueChange = { buyerContactPerson = it },
                    label = { Text("Buyer Contact Person") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = buyerPhone,
                    onValueChange = { buyerPhone = it },
                    label = { Text("Buyer Phone") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = buyerEmail,
                    onValueChange = { buyerEmail = it },
                    label = { Text("Buyer Email") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = buyerGstin,
                    onValueChange = { buyerGstin = it.uppercase() },
                    label = { Text("Buyer GSTIN") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = buyerAddress,
                    onValueChange = { buyerAddress = it },
                    label = { Text("Buyer Address") },
                    modifier = Modifier.fillMaxWidth()
                )

                HorizontalDivider()
                Text("Contract Period & 01-Month Reminder", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = startDate,
                    onValueChange = { startDate = it; errorText = null },
                    label = { Text("Start Date (YYYY-MM-DD) *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("contract_start_date_input")
                )
                OutlinedTextField(
                    value = endDate,
                    onValueChange = { endDate = it; errorText = null },
                    label = { Text("End Date (YYYY-MM-DD) *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("contract_end_date_input")
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(6 to "6 Months", 12 to "1 Year", 24 to "2 Years").forEach { (months, label) ->
                        FilterChip(
                            selected = false,
                            onClick = {
                                val base = if (startDate.trim().length == 10) startDate.trim() else today
                                endDate = addMonthsToDateKey(base, months)
                                errorText = null
                            },
                            label = { Text(label) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("01-Month End Reminder Alert", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text(
                            text = if (computedReminderDate.isNotBlank()) {
                                "Triggers from $computedReminderDate (1 month before end)"
                            } else {
                                "Enter valid YYYY-MM-DD end date"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = reminderEnabled,
                        onCheckedChange = { reminderEnabled = it }
                    )
                }

                HorizontalDivider()
                Text("Contract Value & Billing Link", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = contractValueStr,
                    onValueChange = { contractValueStr = it; errorText = null },
                    label = { Text("Contract Value (INR) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("contract_value_input")
                )
                Text("Billing Cycle:", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("monthly", "quarterly", "annual", "milestone", "one_time").forEach { cycle ->
                        FilterChip(
                            selected = billingCycle == cycle,
                            onClick = { billingCycle = cycle },
                            label = { Text(cycle.replace("_", " ").replaceFirstChar { it.uppercase() }) }
                        )
                    }
                }
                OutlinedTextField(
                    value = securityDepositStr,
                    onValueChange = { securityDepositStr = it },
                    label = { Text("Security Deposit (INR)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = billingNotes,
                    onValueChange = { billingNotes = it },
                    label = { Text("Billing Terms / Payment Notes") },
                    modifier = Modifier.fillMaxWidth()
                )

                if (invoices.isNotEmpty()) {
                    Text(
                        text = "Link Specific Invoices (auto-matches by Buyer Name too):",
                        style = MaterialTheme.typography.labelMedium
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        invoices.take(10).forEach { inv ->
                            val bal = (inv.totalAmount - inv.paidAmount).coerceAtLeast(0.0)
                            val isSelected = inv.id in selectedInvoiceIds
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    selectedInvoiceIds = if (isSelected) {
                                        selectedInvoiceIds - inv.id
                                    } else {
                                        selectedInvoiceIds + inv.id
                                    }
                                },
                                label = {
                                    Text("${inv.invoiceNumber} (${inv.clientName.take(12)}) • Due ₹${bal.toInt()}")
                                }
                            )
                        }
                    }
                }

                if (!errorText.isNullOrBlank()) {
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
                    val cleanNo = contractNumber.trim()
                    val cleanTitle = title.trim()
                    val cleanBuyer = buyerName.trim()
                    val cleanStart = startDate.trim()
                    val cleanEnd = endDate.trim()
                    val valueInr = contractValueStr.toDoubleOrNull() ?: -1.0
                    val depositInr = securityDepositStr.toDoubleOrNull() ?: 0.0
                    val dateRegex = Regex("""^\d{4}-\d{2}-\d{2}$""")

                    when {
                        cleanNo.isBlank() -> errorText = "Contract number is required."
                        cleanTitle.length < 2 -> errorText = "Contract title must be at least 2 characters."
                        cleanBuyer.length < 2 -> errorText = "Buyer name is required."
                        !dateRegex.matches(cleanStart) || !dateRegex.matches(cleanEnd) ->
                            errorText = "Use YYYY-MM-DD format for start and end dates."
                        cleanEnd < cleanStart ->
                            errorText = "End date cannot be earlier than start date."
                        valueInr < 0.0 ->
                            errorText = "Enter a valid contract value (0 or more)."
                        else -> {
                            onSave(
                                (existing ?: ContractRecord()).copy(
                                    contractNumber = cleanNo,
                                    title = cleanTitle,
                                    serviceScope = serviceScope,
                                    description = description.trim(),
                                    status = status,
                                    linkedClientUid = linkedClientUid.trim(),
                                    buyerName = cleanBuyer,
                                    buyerContactPerson = buyerContactPerson.trim(),
                                    buyerPhone = buyerPhone.trim(),
                                    buyerEmail = buyerEmail.trim(),
                                    buyerGstin = buyerGstin.trim().uppercase(),
                                    buyerAddress = buyerAddress.trim(),
                                    startDate = cleanStart,
                                    endDate = cleanEnd,
                                    reminderDaysBefore = 30,
                                    reminderEnabled = reminderEnabled,
                                    lastReminderSentDateKey = if (existing?.endDate != cleanEnd) "" else existing.lastReminderSentDateKey,
                                    contractValueInr = valueInr,
                                    billingCycle = billingCycle,
                                    securityDepositInr = depositInr.coerceAtLeast(0.0),
                                    billingNotes = billingNotes.trim(),
                                    linkedInvoiceIds = selectedInvoiceIds.toList()
                                )
                            )
                        }
                    }
                },
                modifier = Modifier
                    .height(48.dp)
                    .testTag("save_contract_button")
            ) {
                Text(if (existing?.id?.isNotBlank() == true) "Save Contract" else "Create Contract")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

private fun prepareRenewalDraft(c: ContractRecord): ContractRecord {
    val today = IstTimeHelper.formatDateKeyIst()
    val newStart = if (c.endDate.trim().length == 10 && c.endDate >= today) c.endDate.trim() else today
    val newEnd = addMonthsToDateKey(newStart, 12)
    return c.copy(
        startDate = newStart,
        endDate = newEnd,
        status = "renewed",
        reminderEnabled = true,
        lastReminderSentDateKey = ""
    )
}

private fun addMonthsToDateKey(dateKey: String, monthsToAdd: Int): String {
    val parts = dateKey.trim().split("-")
    if (parts.size != 3) return dateKey
    val year = parts[0].toIntOrNull() ?: return dateKey
    val month = parts[1].toIntOrNull()?.takeIf { it in 1..12 } ?: return dateKey
    val day = parts[2].toIntOrNull()?.takeIf { it in 1..31 } ?: return dateKey
    val cal = GregorianCalendar(year, month - 1, 1).apply {
        add(Calendar.MONTH, monthsToAdd)
    }
    val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    cal.set(Calendar.DAY_OF_MONTH, day.coerceAtMost(maxDay))
    return "%04d-%02d-%02d".format(
        Locale.US,
        cal.get(Calendar.YEAR),
        cal.get(Calendar.MONTH) + 1,
        cal.get(Calendar.DAY_OF_MONTH)
    )
}
