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
import com.example.ui.icons.AccountBalance
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import com.example.ui.icons.Payment
import com.example.ui.icons.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import com.example.ui.icons.Sms
import com.example.ui.icons.TableView
import com.example.ui.icons.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import com.example.data.model.CompanyProfile
import com.example.data.model.Invoice
import com.example.data.model.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.components.UiStateContent
import com.example.util.NotificationAlertHelper
import com.example.util.ReportExporter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OutstandingBillsTab(
    invoicesState: UiState<List<Invoice>>,
    isAdmin: Boolean,
    isPrivileged: Boolean,
    companyProfile: CompanyProfile,
    onPayClick: (Invoice) -> Unit,
    onExportPdfClick: (Invoice) -> Unit,
    onEditClick: (Invoice) -> Unit,
    onDeleteClick: (Invoice) -> Unit,
    onFeedbackMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    var filterMode by remember { mutableStateOf("all") }
    var searchQuery by remember { mutableStateOf("") }
    var previewPayload by remember { mutableStateOf<ReportPreviewPayload?>(null) }

    UiStateContent(invoicesState) { invoices ->
        val outstandingAll = remember(invoices) {
            invoices.filter { inv ->
                val balance = (inv.totalAmount - inv.paidAmount).coerceAtLeast(0.0)
                inv.status != "paid" && balance > 0.01
            }.sortedBy { it.dueDate }
        }

        val overdueInvoices = remember(outstandingAll, today) {
            outstandingAll.filter { computeOverdueDays(it.dueDate, today) > 0 }
        }
        val totalOutstandingAmt = remember(outstandingAll) {
            outstandingAll.sumOf { (it.totalAmount - it.paidAmount).coerceAtLeast(0.0) }
        }
        val overdueAmt = remember(overdueInvoices) {
            overdueInvoices.sumOf { (it.totalAmount - it.paidAmount).coerceAtLeast(0.0) }
        }
        val partialCount = remember(outstandingAll) {
            outstandingAll.count { it.paidAmount > 0.0 }
        }

        val filtered = remember(outstandingAll, filterMode, searchQuery, today) {
            val q = searchQuery.trim()
            outstandingAll.filter { inv ->
                val overdueDays = computeOverdueDays(inv.dueDate, today)
                val modeOk = when (filterMode) {
                    "overdue" -> overdueDays > 0
                    "partial" -> inv.paidAmount > 0.0
                    "unpaid" -> inv.paidAmount <= 0.0
                    else -> true
                }
                val queryOk = q.isEmpty() ||
                    inv.invoiceNumber.contains(q, ignoreCase = true) ||
                    inv.clientName.contains(q, ignoreCase = true) ||
                    inv.clientEmail.contains(q, ignoreCase = true) ||
                    inv.serviceTitle.contains(q, ignoreCase = true)
                modeOk && queryOk
            }
        }

        Column(modifier = Modifier.fillMaxSize()) {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Outstanding Receivables",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                "₹${"%,.2f".format(totalOutstandingAmt)}",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.End
                            ) {
                                Text(
                                    "OVERDUE (${overdueInvoices.size})",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Text(
                                    "₹${"%,.0f".format(overdueAmt)}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }
                    Text(
                        "Open Bills: ${outstandingAll.size}  •  Partial Paid: $partialCount  •  Unpaid: ${outstandingAll.size - partialCount}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.AccountBalance,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            "Collect via ${companyProfile.bankName} A/c ${companyProfile.accountNumber} (${companyProfile.ifscCode}) NEFT / QR",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search bill #, client name, or service...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            )

            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "all" to "All Due (${outstandingAll.size})",
                    "overdue" to "Overdue (${overdueInvoices.size})",
                    "partial" to "Partial ($partialCount)",
                    "unpaid" to "Unpaid (${outstandingAll.size - partialCount})"
                ).forEach { (key, label) ->
                    FilterChip(
                        selected = filterMode == key,
                        onClick = { filterMode = key },
                        label = { Text(label) },
                        modifier = Modifier.testTag("outstanding_filter_$key")
                    )
                }
            }

            if (isPrivileged && filtered.isNotEmpty()) {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (isAdmin) {
                        Button(
                            onClick = {
                                val pdfRes = ReportExporter.exportOutstandingBillsPdf(context, filtered, companyProfile)
                                val csvFile = ReportExporter.exportOutstandingBillsCsv(context, filtered, companyProfile).getOrNull()
                                pdfRes.onSuccess { pdfFile ->
                                    previewPayload = ReportPreviewPayload(
                                        title = "Outstanding Receivables Preview",
                                        subtitle = "${filtered.size} open bill(s) • ₹${"%,.0f".format(Locale.US, filtered.sumOf { (it.totalAmount - it.paidAmount).coerceAtLeast(0.0) })}",
                                        pdfFile = pdfFile,
                                        csvFile = csvFile,
                                        shareSubject = "Super Service Outstanding Bills Statement"
                                    )
                                }.onFailure { onFeedbackMessage(it.localizedMessage ?: "Preview failed") }
                            },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("preview_outstanding_report_button")
                        ) {
                            Icon(Icons.Default.Visibility, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Preview")
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            ReportExporter.exportOutstandingBillsPdf(context, filtered, companyProfile)
                                .onSuccess { file ->
                                    ReportExporter.shareExportedFile(
                                        context = context,
                                        file = file,
                                        mimeType = "application/pdf",
                                        subject = "Super Service Outstanding Bills Statement"
                                    )
                                }
                                .onFailure { onFeedbackMessage(it.localizedMessage ?: "PDF export failed") }
                        },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("export_outstanding_pdf_button")
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Statement PDF")
                    }
                    OutlinedButton(
                        onClick = {
                            ReportExporter.exportOutstandingBillsCsv(context, filtered, companyProfile)
                                .onSuccess { file ->
                                    ReportExporter.shareExportedFile(
                                        context = context,
                                        file = file,
                                        mimeType = "text/csv",
                                        subject = "Super Service Outstanding Bills CSV"
                                    )
                                }
                                .onFailure { onFeedbackMessage(it.localizedMessage ?: "CSV export failed") }
                        },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("export_outstanding_csv_button")
                    ) {
                        Icon(Icons.Default.TableView, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Statement CSV")
                    }
                }
            }

            if (filtered.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Default.CheckCircle,
                    title = if (outstandingAll.isEmpty()) "All Bills Settled" else "No Matching Outstanding Bills",
                    subtitle = if (outstandingAll.isEmpty()) {
                        "Every GST invoice has been paid in full."
                    } else {
                        "Try adjusting your search query or due filter."
                    },
                    modifier = Modifier.padding(16.dp)
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 84.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(filtered, key = { it.id }) { inv ->
                        val balance = (inv.totalAmount - inv.paidAmount).coerceAtLeast(0.0)
                        val overdueDays = computeOverdueDays(inv.dueDate, today)
                        OutstandingBillCard(
                            invoice = inv,
                            balance = balance,
                            overdueDays = overdueDays,
                            isAdmin = isAdmin,
                            onPayClick = { onPayClick(inv) },
                            onSmsReminderClick = {
                                val reminderText = "Super Service Payment Reminder: Invoice ${inv.invoiceNumber} " +
                                    "(${inv.serviceTitle}) has Balance Due Rs ${"%.2f".format(Locale.US, balance)} " +
                                    "(Due: ${inv.dueDate}). Pay via ${companyProfile.bankName} NEFT A/c " +
                                    "${companyProfile.accountNumber}, IFSC ${companyProfile.ifscCode} or QR."
                                if (!NotificationAlertHelper.openSmsComposer(context, "", reminderText)) {
                                    onFeedbackMessage("No SMS app available")
                                }
                            },
                            onExportPdfClick = { onExportPdfClick(inv) },
                            onPreviewPdfClick = {
                                ReportExporter.exportInvoicePdf(context, inv, companyProfile)
                                    .onSuccess { pdfFile ->
                                        previewPayload = ReportPreviewPayload(
                                            title = "Invoice Preview: ${inv.invoiceNumber}",
                                            subtitle = "${inv.clientName} • ₹${"%,.2f".format(Locale.US, inv.totalAmount)}",
                                            pdfFile = pdfFile,
                                            shareSubject = "Invoice ${inv.invoiceNumber} - ${inv.serviceTitle}"
                                        )
                                    }
                                    .onFailure { onFeedbackMessage(it.localizedMessage ?: "Invoice preview failed") }
                            },
                            onEditClick = { onEditClick(inv) },
                            onDeleteClick = { onDeleteClick(inv) }
                        )
                    }
                }
            }
        }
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
private fun OutstandingBillCard(
    invoice: Invoice,
    balance: Double,
    overdueDays: Int,
    isAdmin: Boolean,
    onPayClick: () -> Unit,
    onSmsReminderClick: () -> Unit,
    onExportPdfClick: () -> Unit,
    onPreviewPdfClick: () -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("outstanding_bill_card_${invoice.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(invoice.invoiceNumber, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                    Text(invoice.serviceTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (overdueDays > 0) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "OVERDUE ${overdueDays}d",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    StatusPill(invoice.status)
                }
            }

            Text(
                "Client: ${invoice.clientName}${if (invoice.clientEmail.isNotBlank()) " (${invoice.clientEmail})" else ""}",
                style = MaterialTheme.typography.bodySmall
            )
            Text(
                "Due Date: ${invoice.dueDate}  •  Total: ₹${"%,.2f".format(invoice.totalAmount)}  •  Paid: ₹${"%,.2f".format(invoice.paidAmount)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Surface(
                color = if (overdueDays > 0) {
                    MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
                } else {
                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Balance Outstanding", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        "₹${"%,.2f".format(balance)}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (overdueDays > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    )
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onPayClick,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("outstanding_pay_${invoice.id}")
                ) {
                    Icon(Icons.Default.Payment, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Collect / Pay QR")
                }
                OutlinedButton(
                    onClick = onSmsReminderClick,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("outstanding_sms_${invoice.id}")
                ) {
                    Icon(Icons.Default.Sms, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("SMS Reminder")
                }
                OutlinedButton(
                    onClick = onExportPdfClick,
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("PDF Bill")
                }
                if (isAdmin) {
                    OutlinedButton(
                        onClick = onPreviewPdfClick,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("outstanding_preview_${invoice.id}")
                    ) {
                        Icon(Icons.Default.Visibility, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Preview")
                    }
                    OutlinedButton(
                        onClick = onEditClick,
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit Bill")
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Edit")
                    }
                    OutlinedButton(
                        onClick = onDeleteClick,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete Bill")
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Delete")
                    }
                }
            }
        }
    }
}

private fun computeOverdueDays(dueDate: String, today: String): Int {
    if (dueDate.trim().length != 10 || dueDate >= today) return 0
    return runCatching {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val dueMs = fmt.parse(dueDate.trim())?.time ?: return 0
        val todayMs = fmt.parse(today)?.time ?: return 0
        ((todayMs - dueMs) / 86_400_000L).toInt().coerceAtLeast(1)
    }.getOrDefault(0)
}
