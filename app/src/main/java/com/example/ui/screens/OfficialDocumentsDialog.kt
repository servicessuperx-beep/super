package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import com.example.ui.icons.Chat
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import com.example.ui.icons.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import com.example.ui.icons.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import com.example.ui.icons.Sms
import com.example.ui.icons.TableView
import com.example.ui.icons.ViewAgenda
import com.example.ui.icons.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.model.CompanyProfile
import com.example.data.model.OfficialDocument
import com.example.data.model.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.components.UiStateContent
import com.example.util.NotificationAlertHelper
import com.example.util.ReportExporter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun OfficialDocumentsDialog(
    documentsState: UiState<List<OfficialDocument>>,
    companyProfile: CompanyProfile,
    onCreateDocument: (OfficialDocument) -> Unit,
    onUpdateDocument: (OfficialDocument) -> Unit,
    onDeleteDocument: (String) -> Unit,
    onFeedbackMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var typeFilter by remember { mutableStateOf("all") }
    var searchQuery by remember { mutableStateOf("") }
    var monthFilter by remember { mutableStateOf("all") }
    var isRegisterView by remember { mutableStateOf(false) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var previewingDoc by remember { mutableStateOf<OfficialDocument?>(null) }
    var editingDoc by remember { mutableStateOf<OfficialDocument?>(null) }
    var deletingDoc by remember { mutableStateOf<OfficialDocument?>(null) }
    var dirPreviewPayload by remember { mutableStateOf<ReportPreviewPayload?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = { Text("Issued Docs, Notices & Quotes", fontWeight = FontWeight.Bold) },
                        navigationIcon = {
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.testTag("close_official_documents_dialog")
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Close")
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = { isRegisterView = !isRegisterView },
                                modifier = Modifier.testTag("toggle_register_view_button")
                            ) {
                                Icon(
                                    imageVector = if (isRegisterView) Icons.Default.ViewAgenda else Icons.Default.TableView,
                                    contentDescription = if (isRegisterView) "Card View" else "Directory Register View"
                                )
                            }
                        }
                    )
                },
                floatingActionButton = {
                    FloatingActionButton(
                        onClick = { showCreateDialog = true },
                        modifier = Modifier.testTag("create_official_document_fab")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Create Letter / Notice / Quotation")
                    }
                }
            ) { padding ->
                UiStateContent(documentsState) { docs ->
                    val letterCount = remember(docs) { docs.count { it.docType == "letter" } }
                    val noticeCount = remember(docs) { docs.count { it.docType == "notice" } }
                    val quotationCount = remember(docs) { docs.count { it.docType == "quotation" } }
                    val totalValue = remember(docs) { docs.sumOf { it.amountInr } }
                    val availableMonths = remember(docs) {
                        docs.mapNotNull { it.issueDate.take(7).takeIf { m -> m.length == 7 } }
                            .distinct()
                            .sortedDescending()
                    }
                    val filtered = remember(docs, typeFilter, searchQuery, monthFilter) {
                        val q = searchQuery.trim()
                        docs.filter { d ->
                            val typeOk = typeFilter == "all" || d.docType == typeFilter
                            val monthOk = monthFilter == "all" || d.issueDate.startsWith(monthFilter)
                            val queryOk = q.isEmpty() ||
                                d.docNumber.contains(q, ignoreCase = true) ||
                                d.recipientName.contains(q, ignoreCase = true) ||
                                d.subject.contains(q, ignoreCase = true) ||
                                d.recipientPhone.contains(q, ignoreCase = true)
                            typeOk && monthOk && queryOk
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding)
                    ) {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "Admin Issued Documents Directory",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Surface(
                                        color = MaterialTheme.colorScheme.primary,
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            "Total: ${docs.size}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                Text(
                                    "Letters: $letterCount  •  Notices: $noticeCount  •  Quotations: $quotationCount",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                if (totalValue > 0.0) {
                                    Text(
                                        "Total Quoted / Notice Value: ₹${"%,.2f".format(totalValue)}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                                if (filtered.isNotEmpty()) {
                                    FlowRow(
                                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Button(
                                            onClick = {
                                                val pdfRes = ReportExporter.exportIssuedDocumentsDirectoryPdf(context, filtered, companyProfile)
                                                val csvFile = ReportExporter.exportIssuedDocumentsDirectoryCsv(context, filtered).getOrNull()
                                                pdfRes.onSuccess { pdfFile ->
                                                    dirPreviewPayload = ReportPreviewPayload(
                                                        title = "Issued Documents Directory Preview",
                                                        subtitle = "${filtered.size} document(s) • $monthFilter",
                                                        pdfFile = pdfFile,
                                                        csvFile = csvFile,
                                                        shareSubject = "Super Service Issued Documents Register"
                                                    )
                                                }.onFailure { onFeedbackMessage(it.localizedMessage ?: "Preview failed") }
                                            },
                                            modifier = Modifier.height(48.dp).testTag("preview_issued_dir_button")
                                        ) {
                                            Icon(Icons.Default.Visibility, contentDescription = null)
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Preview")
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                ReportExporter.exportIssuedDocumentsDirectoryPdf(context, filtered, companyProfile)
                                                    .onSuccess { file ->
                                                        ReportExporter.shareExportedFile(
                                                            context = context,
                                                            file = file,
                                                            mimeType = "application/pdf",
                                                            subject = "Super Service Issued Documents Register"
                                                        )
                                                    }
                                                    .onFailure { onFeedbackMessage(it.localizedMessage ?: "PDF export failed") }
                                            },
                                            modifier = Modifier.height(48.dp).testTag("export_issued_dir_pdf")
                                        ) {
                                            Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Directory PDF")
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                ReportExporter.exportIssuedDocumentsDirectoryCsv(context, filtered)
                                                    .onSuccess { file ->
                                                        ReportExporter.shareExportedFile(
                                                            context = context,
                                                            file = file,
                                                            mimeType = "text/csv",
                                                            subject = "Super Service Issued Documents CSV"
                                                        )
                                                    }
                                                    .onFailure { onFeedbackMessage(it.localizedMessage ?: "CSV export failed") }
                                            },
                                            modifier = Modifier.height(48.dp).testTag("export_issued_dir_csv")
                                        ) {
                                            Icon(Icons.Default.TableView, contentDescription = null)
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Directory CSV")
                                        }
                                    }
                                }
                            }
                        }

                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search ref #, recipient, or subject...") },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Default.Close, contentDescription = "Clear")
                                    }
                                }
                            },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 2.dp)
                        )

                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                "all" to "All (${docs.size})",
                                "letter" to "Letters ($letterCount)",
                                "notice" to "Notices ($noticeCount)",
                                "quotation" to "Quotations ($quotationCount)"
                            ).forEach { (key, label) ->
                                FilterChip(
                                    selected = typeFilter == key,
                                    onClick = { typeFilter = key },
                                    label = { Text(label) }
                                )
                            }
                        }

                        if (availableMonths.isNotEmpty()) {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                item {
                                    FilterChip(
                                        selected = monthFilter == "all",
                                        onClick = { monthFilter = "all" },
                                        label = { Text("All Months") }
                                    )
                                }
                                items(availableMonths) { m ->
                                    FilterChip(
                                        selected = monthFilter == m,
                                        onClick = { monthFilter = m },
                                        label = { Text(m) }
                                    )
                                }
                            }
                        }

                        if (filtered.isEmpty()) {
                            EmptyStateCard(
                                icon = Icons.Default.Description,
                                title = "No Issued Documents Found",
                                subtitle = "Tap + to draft an official Super Service document with Company Seal, reference stamp images, SBI Bank QR, and WhatsApp/Email sharing.",
                                modifier = Modifier.padding(16.dp)
                            )
                        } else if (isRegisterView) {
                            LazyColumn(
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 84.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                items(filtered, key = { it.id }) { doc ->
                                    Card(
                                        shape = RoundedCornerShape(12.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { previewingDoc = doc }
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text("${doc.docNumber} • ${doc.issueDate}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                                StatusPill(doc.docType)
                                            }
                                            Text(doc.recipientName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(doc.subject, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                                if (doc.amountInr > 0.0) {
                                                    Text("₹${"%,.0f".format(doc.amountInr)}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                                }
                                            }
                                        }
                                    }
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                                }
                            }
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 84.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(filtered, key = { it.id }) { doc ->
                                    OfficialDocumentCard(
                                        doc = doc,
                                        onPreviewClick = { previewingDoc = doc },
                                        onPdfClick = {
                                            ReportExporter.exportOfficialDocumentPdf(context, doc, companyProfile)
                                                .onSuccess { file ->
                                                    ReportExporter.shareExportedFile(
                                                        context = context,
                                                        file = file,
                                                        mimeType = "application/pdf",
                                                        subject = "${doc.docNumber} - ${doc.subject}",
                                                        bodyText = "Please find attached official ${doc.docType} from ${companyProfile.companyName}."
                                                    )
                                                }
                                                .onFailure { onFeedbackMessage(it.localizedMessage ?: "PDF generation failed") }
                                        },
                                        onWhatsAppClick = {
                                            ReportExporter.exportOfficialDocumentPdf(context, doc, companyProfile)
                                                .onSuccess { file ->
                                                    ReportExporter.shareFileViaWhatsApp(
                                                        context = context,
                                                        file = file,
                                                        mimeType = "application/pdf",
                                                        captionText = "${companyProfile.companyName} | ${doc.docType.uppercase()} ${doc.docNumber}: ${doc.subject}"
                                                    )
                                                }
                                                .onFailure { onFeedbackMessage(it.localizedMessage ?: "PDF generation failed") }
                                        },
                                        onEmailClick = {
                                            ReportExporter.exportOfficialDocumentPdf(context, doc, companyProfile)
                                                .onSuccess { file ->
                                                    ReportExporter.shareFileViaEmail(
                                                        context = context,
                                                        file = file,
                                                        mimeType = "application/pdf",
                                                        recipientEmail = doc.recipientEmail,
                                                        subject = "${doc.docType.uppercase()} ${doc.docNumber} - ${doc.subject}",
                                                        bodyText = "Dear ${doc.recipientName},\n\nPlease find attached ${doc.docType} (${doc.docNumber}) from ${companyProfile.companyName}.\n\nRegards,\n${companyProfile.companyName}\nMob: ${companyProfile.mobile}"
                                                    )
                                                }
                                                .onFailure { onFeedbackMessage(it.localizedMessage ?: "Email export failed") }
                                        },
                                        onSmsClick = {
                                            val smsBody = "${companyProfile.companyName} ${doc.docType.uppercase()} (${doc.docNumber}) for ${doc.recipientName}: ${doc.subject}." +
                                                if (doc.amountInr > 0.0) " Amount: Rs ${doc.amountInr.toInt()}." else ""
                                            if (!NotificationAlertHelper.openSmsComposer(context, doc.recipientPhone, smsBody)) {
                                                onFeedbackMessage("No SMS app available")
                                            }
                                        },
                                        onEditClick = { editingDoc = doc },
                                        onDeleteClick = { deletingDoc = doc }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    previewingDoc?.let { doc ->
        OfficialDocumentPreviewDialog(
            doc = doc,
            companyProfile = companyProfile,
            isDraftPreview = false,
            onEditClick = {
                previewingDoc = null
                editingDoc = doc
            },
            onUpdateStampSize = { newSize ->
                val updated = doc.copy(stampSizePercent = newSize.coerceIn(50, 160))
                onUpdateDocument(updated)
                previewingDoc = updated
            },
            onFeedbackMessage = onFeedbackMessage,
            onDismiss = { previewingDoc = null }
        )
    }

    if (showCreateDialog) {
        OfficialDocumentEditorDialog(
            existingDoc = null,
            companyProfile = companyProfile,
            onFeedbackMessage = onFeedbackMessage,
            onDismiss = { showCreateDialog = false },
            onSave = { newDoc ->
                onCreateDocument(newDoc)
                showCreateDialog = false
            }
        )
    }

    editingDoc?.let { doc ->
        OfficialDocumentEditorDialog(
            existingDoc = doc,
            companyProfile = companyProfile,
            onFeedbackMessage = onFeedbackMessage,
            onDismiss = { editingDoc = null },
            onSave = { updated ->
                onUpdateDocument(updated)
                editingDoc = null
            }
        )
    }

    deletingDoc?.let { doc ->
        AdminDeleteConfirmDialog(
            title = "Move Document to Recycle Bin?",
            message = "Move ${doc.docType.uppercase()} ${doc.docNumber} (${doc.recipientName}) to the 60-day Recycle Bin?",
            confirmTag = "confirm_delete_official_doc_button",
            onDismiss = { deletingDoc = null },
            onConfirm = {
                onDeleteDocument(doc.id)
                deletingDoc = null
            }
        )
    }

    dirPreviewPayload?.let { payload ->
        ReportPreviewDialog(
            payload = payload,
            onFeedbackMessage = onFeedbackMessage,
            onDismiss = { dirPreviewPayload = null }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OfficialDocumentCard(
    doc: OfficialDocument,
    onPreviewClick: () -> Unit,
    onPdfClick: () -> Unit,
    onWhatsAppClick: () -> Unit,
    onEmailClick: () -> Unit,
    onSmsClick: () -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val refLabel = when (doc.referenceImageMode) {
        "one" -> "Proprietor Seal & Sign"
        "two" -> "Round Stamp"
        "both" -> "Proprietor Seal & Sign + Round Stamp"
        else -> if (doc.includeSeal) "Proprietor Seal & Sign" else "No Seal / Sign"
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onPreviewClick)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(doc.docNumber, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                    Text(doc.subject, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                StatusPill(doc.docType)
            }
            Text("To: ${doc.recipientName}${if (doc.recipientPhone.isNotBlank()) " • ${doc.recipientPhone}" else ""}", style = MaterialTheme.typography.bodySmall)
            Text(
                "Issued: ${doc.issueDate}${if (doc.validUntil.isNotBlank()) " • Valid Until: ${doc.validUntil}" else ""}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(doc.bodyContent.take(150), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (doc.amountInr > 0.0) {
                Text("Amount: ₹${"%,.2f".format(doc.amountInr)}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
            Text(
                "Signatory: $refLabel${if (doc.includeBankDetails) " • SBI Bank NEFT/QR" else ""}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Button(
                    onClick = onPreviewClick,
                    modifier = Modifier.height(48.dp).testTag("doc_preview_${doc.id}")
                ) {
                    Icon(Icons.Default.Visibility, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Preview")
                }
                OutlinedButton(
                    onClick = onPdfClick,
                    modifier = Modifier.height(48.dp).testTag("doc_pdf_${doc.id}")
                ) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("PDF / Share")
                }
                OutlinedButton(
                    onClick = onWhatsAppClick,
                    modifier = Modifier.height(48.dp).testTag("doc_whatsapp_${doc.id}")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("WhatsApp")
                }
                OutlinedButton(
                    onClick = onEmailClick,
                    modifier = Modifier.height(48.dp).testTag("doc_email_${doc.id}")
                ) {
                    Icon(Icons.Default.Email, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Email")
                }
                OutlinedButton(
                    onClick = onSmsClick,
                    modifier = Modifier.height(48.dp).testTag("doc_sms_${doc.id}")
                ) {
                    Icon(Icons.Default.Sms, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("SMS")
                }
                OutlinedButton(
                    onClick = onEditClick,
                    modifier = Modifier.height(48.dp).testTag("doc_edit_${doc.id}")
                ) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit")
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Edit")
                }
                IconButton(
                    onClick = onDeleteClick,
                    modifier = Modifier.size(48.dp).testTag("doc_delete_${doc.id}")
                ) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete Document", tint = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OfficialDocumentEditorDialog(
    existingDoc: OfficialDocument?,
    companyProfile: CompanyProfile,
    onFeedbackMessage: (String) -> Unit,
    onDismiss: () -> Unit,
    onSave: (OfficialDocument) -> Unit
) {
    val isEdit = existingDoc != null
    val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    var docType by remember(existingDoc) { mutableStateOf(existingDoc?.docType ?: "letter") }
    var docNumber by remember(existingDoc) {
        mutableStateOf(existingDoc?.docNumber ?: "SS-LTR-${(1000..9999).random()}")
    }
    var issueDate by remember(existingDoc) { mutableStateOf(existingDoc?.issueDate ?: today) }
    var validUntil by remember(existingDoc) { mutableStateOf(existingDoc?.validUntil ?: "") }
    var recipientName by remember(existingDoc) { mutableStateOf(existingDoc?.recipientName ?: "") }
    var recipientEmail by remember(existingDoc) { mutableStateOf(existingDoc?.recipientEmail ?: "") }
    var recipientPhone by remember(existingDoc) { mutableStateOf(existingDoc?.recipientPhone ?: "") }
    var recipientAddress by remember(existingDoc) { mutableStateOf(existingDoc?.recipientAddress ?: "") }
    var subject by remember(existingDoc) { mutableStateOf(existingDoc?.subject ?: "") }
    var bodyContent by remember(existingDoc) { mutableStateOf(existingDoc?.bodyContent ?: "") }
    var amountStr by remember(existingDoc) {
        mutableStateOf(if ((existingDoc?.amountInr ?: 0.0) > 0.0) existingDoc!!.amountInr.toInt().toString() else "")
    }
    var includeBankDetails by remember(existingDoc) { mutableStateOf(existingDoc?.includeBankDetails ?: true) }
    var includeSeal by remember(existingDoc) { mutableStateOf(existingDoc?.includeSeal ?: true) }
    var referenceImageMode by remember(existingDoc) { mutableStateOf(existingDoc?.referenceImageMode ?: "both") }
    var stampSizePercent by remember(existingDoc) {
        mutableStateOf((existingDoc?.stampSizePercent ?: 100).coerceIn(50, 160))
    }
    var errorText by remember { mutableStateOf<String?>(null) }
    var showDraftPreview by remember { mutableStateOf(false) }

    fun buildDraftDocument(): OfficialDocument = (existingDoc ?: OfficialDocument()).copy(
        docNumber = docNumber.trim().ifBlank { "DRAFT" },
        docType = docType,
        recipientName = recipientName.trim(),
        recipientEmail = recipientEmail.trim(),
        recipientPhone = recipientPhone.trim(),
        recipientAddress = recipientAddress.trim(),
        subject = subject.trim(),
        bodyContent = bodyContent.trim(),
        amountInr = amountStr.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
        includeBankDetails = includeBankDetails,
        includeSeal = includeSeal,
        referenceImageMode = referenceImageMode,
        stampSizePercent = stampSizePercent.coerceIn(50, 160),
        issueDate = issueDate.trim().ifBlank { today },
        validUntil = validUntil.trim()
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isEdit) "Edit Official Document" else "Generate Letter / Notice / Quotation",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Document Type:", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("letter" to "Letter", "notice" to "Notice", "quotation" to "Quotation").forEach { (key, label) ->
                        FilterChip(
                            selected = docType == key,
                            onClick = {
                                docType = key
                                if (!isEdit && docNumber.startsWith("SS-")) {
                                    val prefix = when (key) {
                                        "notice" -> "SS-NTC"
                                        "quotation" -> "SS-QTN"
                                        else -> "SS-LTR"
                                    }
                                    docNumber = "$prefix-${docNumber.substringAfterLast('-', "1001")}"
                                }
                            },
                            label = { Text(label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = docNumber,
                    onValueChange = { docNumber = it; errorText = null },
                    label = { Text("Reference / Document No. *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = issueDate,
                        onValueChange = { issueDate = it; errorText = null },
                        label = { Text("Issue Date *") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = validUntil,
                        onValueChange = { validUntil = it },
                        label = { Text("Valid Until") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = recipientName,
                    onValueChange = { recipientName = it; errorText = null },
                    label = { Text("Recipient / Client Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("official_doc_recipient_input")
                )
                OutlinedTextField(
                    value = recipientPhone,
                    onValueChange = { recipientPhone = it },
                    label = { Text("Recipient Phone (for WhatsApp / SMS)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = recipientEmail,
                    onValueChange = { recipientEmail = it },
                    label = { Text("Recipient Email") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = recipientAddress,
                    onValueChange = { recipientAddress = it },
                    label = { Text("Recipient Address") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it; errorText = null },
                    label = { Text("Subject *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("official_doc_subject_input")
                )
                OutlinedTextField(
                    value = bodyContent,
                    onValueChange = { bodyContent = it; errorText = null },
                    label = { Text("Letter / Notice / Quotation Body *") },
                    minLines = 4,
                    modifier = Modifier.fillMaxWidth().testTag("official_doc_body_input")
                )
                OutlinedTextField(
                    value = amountStr,
                    onValueChange = { amountStr = it },
                    label = { Text("Quoted / Notice Amount (INR, optional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Checkbox(checked = includeBankDetails, onCheckedChange = { includeBankDetails = it })
                    Text("Include SBI Bank NEFT + Bank QR Code", style = MaterialTheme.typography.bodySmall)
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Checkbox(checked = includeSeal, onCheckedChange = { includeSeal = it })
                    Text("Include Proprietor Seal & Sign at End", style = MaterialTheme.typography.bodySmall)
                }

                Text("Seal & Signature Reference Image(s):", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        "one" to "Proprietor Sign",
                        "two" to "Round Stamp",
                        "both" to "Both Stamps",
                        "none" to "Default Only"
                    ).forEach { (key, label) ->
                        FilterChip(
                            selected = referenceImageMode == key,
                            onClick = { referenceImageMode = key },
                            label = { Text(label) }
                        )
                    }
                }

                // Live Reference Stamp Resize Controls & Previews
                val previewSign = referenceImageMode == "one" ||
                    referenceImageMode == "both" ||
                    (includeSeal && referenceImageMode == "none")
                val previewRound = referenceImageMode == "two" || referenceImageMode == "both"
                if (previewSign || previewRound) {
                    val scale = stampSizePercent.coerceIn(50, 160) / 100f
                    Text(
                        text = "Bottom Stamp / Seal Size: ${stampSizePercent}%",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(
                            70 to "Small (70%)",
                            100 to "Standard (100%)",
                            130 to "Large (130%)"
                        ).forEach { (pct, label) ->
                            FilterChip(
                                selected = stampSizePercent == pct,
                                onClick = { stampSizePercent = pct },
                                label = { Text(label) },
                                modifier = Modifier.testTag("official_doc_stamp_preset_$pct")
                            )
                        }
                    }
                    Slider(
                        value = stampSizePercent.toFloat(),
                        onValueChange = { stampSizePercent = it.toInt().coerceIn(50, 150) },
                        valueRange = 50f..150f,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("official_doc_stamp_size_slider")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (previewSign) {
                            Image(
                                painter = painterResource(id = R.drawable.seal_and_sign),
                                contentDescription = "Proprietor Seal & Signature Reference",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .widthIn(min = (90f * scale).dp, max = (165f * scale).dp)
                                    .height((46f * scale).dp)
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
                                    .padding(4.dp)
                            )
                        }
                        if (previewRound) {
                            Image(
                                painter = painterResource(id = R.drawable.round_stamp),
                                contentDescription = "Company Round Stamp",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .widthIn(min = (44f * scale).dp, max = (74f * scale).dp)
                                    .height((50f * scale).dp)
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
                                    .padding(4.dp)
                            )
                        }
                    }
                }

                if (errorText != null) {
                    Text(errorText ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }

                OutlinedButton(
                    onClick = { showDraftPreview = true },
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("preview_official_document_draft_button")
                ) {
                    Icon(Icons.Default.Visibility, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Preview ${docType.replaceFirstChar { it.uppercaseChar() }} Before Saving")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val num = docNumber.trim()
                    val rec = recipientName.trim()
                    val sub = subject.trim()
                    val body = bodyContent.trim()
                    val dt = issueDate.trim()
                    when {
                        num.length < 2 -> errorText = "Enter document number."
                        rec.length < 2 -> errorText = "Enter recipient name."
                        sub.length < 3 -> errorText = "Enter document subject."
                        body.length < 5 -> errorText = "Enter document content."
                        dt.length != 10 -> errorText = "Issue date must be YYYY-MM-DD."
                        else -> onSave(buildDraftDocument())
                    }
                },
                modifier = Modifier.height(48.dp).testTag("save_official_document_button")
            ) {
                Text(if (isEdit) "Save Changes" else "Save Document")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )

    if (showDraftPreview) {
        OfficialDocumentPreviewDialog(
            doc = buildDraftDocument(),
            companyProfile = companyProfile,
            isDraftPreview = true,
            onEditClick = { showDraftPreview = false },
            onFeedbackMessage = onFeedbackMessage,
            onDismiss = { showDraftPreview = false }
        )
    }
}
