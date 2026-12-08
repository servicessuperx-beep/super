package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import com.example.ui.icons.Chat
import androidx.compose.material.icons.filled.Close
import com.example.ui.icons.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import com.example.ui.icons.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import com.example.ui.icons.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.model.CompanyProfile
import com.example.data.model.OfficialDocument
import com.example.ui.theme.CardWhite
import com.example.ui.theme.IndigoContainer
import com.example.ui.theme.IndigoNavy
import com.example.ui.theme.LotusBlue
import com.example.ui.theme.LotusSkyContainer
import com.example.ui.theme.SlateInk
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.SoftOutline
import com.example.util.NotificationAlertHelper
import com.example.util.QrCodeGenerator
import com.example.util.ReportExporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

private enum class DocumentPreviewMode {
    SHEET,
    PDF_PAGES
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun OfficialDocumentPreviewDialog(
    doc: OfficialDocument,
    companyProfile: CompanyProfile,
    isDraftPreview: Boolean = false,
    onEditClick: (() -> Unit)? = null,
    onUpdateStampSize: ((Int) -> Unit)? = null,
    onFeedbackMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var previewMode by remember { mutableStateOf(DocumentPreviewMode.SHEET) }
    var activeStampSize by remember(doc.id, doc.stampSizePercent) {
        mutableStateOf(doc.stampSizePercent.coerceIn(50, 160))
    }
    val effectiveDoc = remember(doc, activeStampSize) {
        doc.copy(stampSizePercent = activeStampSize)
    }
    var renderedPages by remember { mutableStateOf<List<Bitmap>>(emptyList()) }
    var isRenderingPdf by remember { mutableStateOf(false) }
    var pdfRenderError by remember { mutableStateOf<String?>(null) }

    val docHeading = remember(effectiveDoc.docType) {
        when (effectiveDoc.docType) {
            "notice" -> "OFFICIAL NOTICE"
            "quotation" -> "COMMERCIAL QUOTATION"
            else -> "OFFICIAL LETTER"
        }
    }
    val topBarTitle = remember(effectiveDoc.docType) {
        when (effectiveDoc.docType) {
            "notice" -> "Notice Preview"
            "quotation" -> "Quotation Preview"
            else -> "Letter Preview"
        }
    }

    LaunchedEffect(effectiveDoc, companyProfile, previewMode) {
        if (previewMode == DocumentPreviewMode.PDF_PAGES) {
            isRenderingPdf = true
            pdfRenderError = null
            val result = withContext(Dispatchers.IO) {
                renderOfficialPdfPages(context, effectiveDoc, companyProfile)
            }
            result.onSuccess { pages ->
                renderedPages.forEach { if (!it.isRecycled) it.recycle() }
                renderedPages = pages
            }.onFailure { err ->
                pdfRenderError = err.localizedMessage ?: "Unable to render PDF pages."
            }
            isRenderingPdf = false
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            renderedPages.forEach { if (!it.isRecycled) it.recycle() }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.surfaceVariant
        ) {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                topBar = {
                    TopAppBar(
                        title = {
                            Column {
                                Text(topBarTitle, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "${doc.docNumber.ifBlank { "Draft" }} • ${if (isDraftPreview) "Unsaved Draft" else doc.issueDate}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        navigationIcon = {
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.testTag("close_official_doc_preview")
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Close Preview")
                            }
                        },
                        actions = {
                            if (!isDraftPreview && onEditClick != null) {
                                IconButton(
                                    onClick = onEditClick,
                                    modifier = Modifier.testTag("preview_edit_doc_button")
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit Document")
                                }
                            }
                        }
                    )
                },
                bottomBar = {
                    Surface(
                        tonalElevation = 4.dp,
                        shadowElevation = 6.dp,
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    ReportExporter.exportOfficialDocumentPdf(context, effectiveDoc, companyProfile)
                                        .onSuccess { file ->
                                            ReportExporter.shareExportedFile(
                                                context = context,
                                                file = file,
                                                mimeType = "application/pdf",
                                                subject = "${effectiveDoc.docNumber} - ${effectiveDoc.subject}",
                                                bodyText = "Please find attached official ${effectiveDoc.docType} from ${companyProfile.companyName}."
                                            )
                                        }
                                        .onFailure { onFeedbackMessage(it.localizedMessage ?: "PDF export failed") }
                                },
                                modifier = Modifier.height(48.dp).testTag("preview_share_pdf_button")
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Share PDF")
                            }
                            OutlinedButton(
                                onClick = {
                                    ReportExporter.exportOfficialDocumentPdf(context, effectiveDoc, companyProfile)
                                        .onSuccess { file ->
                                            ReportExporter.shareFileViaWhatsApp(
                                                context = context,
                                                file = file,
                                                mimeType = "application/pdf",
                                                captionText = "${companyProfile.companyName} | ${effectiveDoc.docType.uppercase(Locale.US)} ${effectiveDoc.docNumber}: ${effectiveDoc.subject}"
                                            )
                                        }
                                        .onFailure { onFeedbackMessage(it.localizedMessage ?: "WhatsApp export failed") }
                                },
                                modifier = Modifier.height(48.dp).testTag("preview_whatsapp_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("WhatsApp")
                            }
                            OutlinedButton(
                                onClick = {
                                    ReportExporter.exportOfficialDocumentPdf(context, effectiveDoc, companyProfile)
                                        .onSuccess { file ->
                                            ReportExporter.shareFileViaEmail(
                                                context = context,
                                                file = file,
                                                mimeType = "application/pdf",
                                                recipientEmail = effectiveDoc.recipientEmail,
                                                subject = "${effectiveDoc.docType.uppercase(Locale.US)} ${effectiveDoc.docNumber} - ${effectiveDoc.subject}",
                                                bodyText = "Dear ${effectiveDoc.recipientName},\n\nPlease find attached ${effectiveDoc.docType} (${effectiveDoc.docNumber}) from ${companyProfile.companyName}.\n\nRegards,\n${companyProfile.companyName}\nMob: ${companyProfile.mobile}"
                                            )
                                        }
                                        .onFailure { onFeedbackMessage(it.localizedMessage ?: "Email export failed") }
                                },
                                modifier = Modifier.height(48.dp).testTag("preview_email_button")
                            ) {
                                Icon(Icons.Default.Email, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Email")
                            }
                            OutlinedButton(
                                onClick = {
                                    val smsBody = "${companyProfile.companyName} ${doc.docType.uppercase(Locale.US)} (${doc.docNumber}) for ${doc.recipientName}: ${doc.subject}." +
                                        if (doc.amountInr > 0.0) " Amount: Rs ${doc.amountInr.toInt()}." else ""
                                    if (!NotificationAlertHelper.openSmsComposer(context, doc.recipientPhone, smsBody)) {
                                        onFeedbackMessage("No SMS app available")
                                    }
                                },
                                modifier = Modifier.height(48.dp).testTag("preview_sms_button")
                            ) {
                                Icon(Icons.Default.Sms, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("SMS")
                            }
                        }
                    }
                }
            ) { padding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = previewMode == DocumentPreviewMode.SHEET,
                            onClick = { previewMode = DocumentPreviewMode.SHEET },
                            leadingIcon = {
                                Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                            },
                            label = { Text("Formatted Sheet") },
                            modifier = Modifier.testTag("preview_mode_sheet")
                        )
                        FilterChip(
                            selected = previewMode == DocumentPreviewMode.PDF_PAGES,
                            onClick = { previewMode = DocumentPreviewMode.PDF_PAGES },
                            leadingIcon = {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            },
                            label = { Text("Exact PDF Pages") },
                            modifier = Modifier.testTag("preview_mode_pdf")
                        )
                    }

                    if (isDraftPreview) {
                        Surface(
                            color = LotusSkyContainer,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()
                        ) {
                            Text(
                                text = "Draft Preview: Verify letterhead, bank QR, and seal alignment. Close preview and tap Save to store this document.",
                                color = IndigoNavy,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }

                    val hasBottomStamp = effectiveDoc.includeSeal || effectiveDoc.referenceImageMode != "none"
                    if (hasBottomStamp) {
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Bottom Stamp / Seal Size: ${activeStampSize}%",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (!isDraftPreview && activeStampSize != doc.stampSizePercent && onUpdateStampSize != null) {
                                        Button(
                                            onClick = { onUpdateStampSize(activeStampSize) },
                                            modifier = Modifier.height(36.dp).testTag("preview_save_stamp_size_button")
                                        ) {
                                            Text("Save Size", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(70 to "Small", 100 to "Standard", 130 to "Large").forEach { (pct, label) ->
                                        FilterChip(
                                            selected = activeStampSize == pct,
                                            onClick = { activeStampSize = pct },
                                            label = { Text("$label ($pct%)") }
                                        )
                                    }
                                }
                                Slider(
                                    value = activeStampSize.toFloat(),
                                    onValueChange = { activeStampSize = it.toInt().coerceIn(50, 150) },
                                    valueRange = 50f..150f,
                                    modifier = Modifier.fillMaxWidth().testTag("preview_stamp_size_slider")
                                )
                            }
                        }
                    }

                    when (previewMode) {
                        DocumentPreviewMode.SHEET -> {
                            FormattedOfficialDocumentSheet(
                                doc = effectiveDoc,
                                docHeading = docHeading,
                                companyProfile = companyProfile,
                                modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()
                            )
                        }
                        DocumentPreviewMode.PDF_PAGES -> {
                            when {
                                isRenderingPdf -> {
                                    Card(
                                        shape = RoundedCornerShape(12.dp),
                                        colors = CardDefaults.cardColors(containerColor = CardWhite),
                                        modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.fillMaxWidth().padding(36.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            CircularProgressIndicator(color = IndigoNavy)
                                            Text("Generating A4 PDF Preview…", color = SlateMuted)
                                        }
                                    }
                                }
                                pdfRenderError != null -> {
                                    Card(
                                        shape = RoundedCornerShape(12.dp),
                                        colors = CardDefaults.cardColors(containerColor = CardWhite),
                                        modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()
                                    ) {
                                        Text(
                                            text = pdfRenderError ?: "Failed to render PDF.",
                                            color = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.padding(20.dp)
                                        )
                                    }
                                }
                                renderedPages.isEmpty() -> {
                                    Card(
                                        shape = RoundedCornerShape(12.dp),
                                        colors = CardDefaults.cardColors(containerColor = CardWhite),
                                        modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "No PDF pages generated.",
                                            color = SlateMuted,
                                            modifier = Modifier.padding(20.dp)
                                        )
                                    }
                                }
                                else -> {
                                    renderedPages.forEachIndexed { index, bitmap ->
                                        Column(
                                            modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = "Page ${index + 1} of ${renderedPages.size}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Card(
                                                shape = RoundedCornerShape(8.dp),
                                                colors = CardDefaults.cardColors(containerColor = CardWhite),
                                                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .border(1.dp, SoftOutline, RoundedCornerShape(8.dp))
                                            ) {
                                                Image(
                                                    bitmap = bitmap.asImageBitmap(),
                                                    contentDescription = "PDF Page ${index + 1}",
                                                    contentScale = ContentScale.FillWidth,
                                                    modifier = Modifier.fillMaxWidth()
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
        }
    }
}

@Composable
private fun FormattedOfficialDocumentSheet(
    doc: OfficialDocument,
    docHeading: String,
    companyProfile: CompanyProfile,
    modifier: Modifier = Modifier
) {
    val qrBitmap = remember(
        companyProfile.accountNumber,
        companyProfile.ifscCode,
        companyProfile.accountHolderName,
        doc.amountInr,
        doc.docNumber,
        doc.includeBankDetails
    ) {
        if (doc.includeBankDetails) {
            QrCodeGenerator.generateBankQrBitmap(
                profile = companyProfile,
                amountInr = doc.amountInr.takeIf { it > 0.0 },
                note = doc.docNumber.ifBlank { "Super Service" },
                sizePx = 280
            )
        } else null
    }

    Card(
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = CardWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        modifier = modifier
            .border(1.dp, SoftOutline, RoundedCornerShape(10.dp))
            .testTag("formatted_document_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Letterhead
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    painter = painterResource(id = R.drawable.logo_super_service),
                    contentDescription = "Super Service Logo",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(width = 76.dp, height = 52.dp)
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = companyProfile.companyName.uppercase(Locale.US),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = IndigoNavy
                    )
                    Text(
                        text = companyProfile.tagline,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = LotusBlue
                    )
                    Text(
                        text = "${companyProfile.registeredOffice} | Mob: ${companyProfile.mobile}",
                        fontSize = 10.sp,
                        color = SlateMuted
                    )
                    Text(
                        text = "GSTIN: ${companyProfile.gstin} | Email: ${companyProfile.email}",
                        fontSize = 10.sp,
                        color = SlateMuted
                    )
                }
            }

            HorizontalDivider(thickness = 1.5.dp, color = IndigoNavy)

            // Document Type & Metadata Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Surface(
                    color = IndigoContainer,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = docHeading,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = IndigoNavy,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Ref No: ${doc.docNumber.ifBlank { "Draft" }}",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = SlateInk
                    )
                    Text(
                        text = "Issue Date: ${doc.issueDate.ifBlank { "-" }}",
                        fontSize = 10.5.sp,
                        color = SlateMuted
                    )
                    if (doc.validUntil.isNotBlank()) {
                        Text(
                            text = "Valid Until: ${doc.validUntil}",
                            fontSize = 10.5.sp,
                            color = SlateMuted
                        )
                    }
                }
            }

            // Recipient Details
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("To,", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = SlateMuted)
                Text(
                    text = doc.recipientName.ifBlank { "(Recipient / Client Name)" },
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = SlateInk
                )
                if (doc.recipientAddress.isNotBlank()) {
                    Text(doc.recipientAddress, fontSize = 11.5.sp, color = SlateInk)
                }
                val contactSummary = listOfNotNull(
                    doc.recipientPhone.takeIf { it.isNotBlank() }?.let { "Ph: $it" },
                    doc.recipientEmail.takeIf { it.isNotBlank() }?.let { "Email: $it" }
                ).joinToString("  |  ")
                if (contactSummary.isNotBlank()) {
                    Text(contactSummary, fontSize = 10.5.sp, color = SlateMuted)
                }
            }

            HorizontalDivider(thickness = 1.dp, color = SoftOutline)

            // Subject Line
            Surface(
                color = LotusSkyContainer,
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Subject: ${doc.subject.ifBlank { "(Document Subject)" }}",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = IndigoNavy,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                )
            }

            // Document Body
            Text(
                text = doc.bodyContent.ifBlank { "(Letter, notice, or quotation body will appear here.)" },
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = SlateInk
            )

            // Quoted / Payable Amount
            if (doc.amountInr > 0.0) {
                Surface(
                    color = IndigoContainer,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Quoted / Payable Amount",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = IndigoNavy
                        )
                        Text(
                            text = "₹${"%,.2f".format(Locale.US, doc.amountInr)}",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = IndigoNavy
                        )
                    }
                }
            }

            // SBI Bank Details & QR Code
            if (doc.includeBankDetails) {
                HorizontalDivider(thickness = 1.dp, color = SoftOutline)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(LotusSkyContainer.copy(alpha = 0.45f))
                        .border(1.dp, SoftOutline, RoundedCornerShape(8.dp))
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = "BANK DETAILS FOR NEFT / QR PAYMENT",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = LotusBlue
                        )
                        Text(
                            text = "Bank: ${companyProfile.bankName} | A/c: ${companyProfile.accountHolderName}",
                            fontSize = 11.sp,
                            color = SlateInk
                        )
                        Text(
                            text = "A/c No: ${companyProfile.accountNumber} | IFSC: ${companyProfile.ifscCode}",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = IndigoNavy
                        )
                        Text(
                            text = "Accepted: ${companyProfile.paymentModesNote}",
                            fontSize = 10.sp,
                            color = SlateMuted
                        )
                    }
                    if (qrBitmap != null) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Image(
                                bitmap = qrBitmap.asImageBitmap(),
                                contentDescription = "SBI Bank Payment QR Code",
                                modifier = Modifier
                                    .size(78.dp)
                                    .background(CardWhite, RoundedCornerShape(6.dp))
                                    .border(1.dp, SoftOutline, RoundedCornerShape(6.dp))
                                    .padding(4.dp)
                            )
                            Text("Bank QR", fontSize = 9.sp, color = SlateMuted)
                        }
                    }
                }
            }

            // Authorized Signatory (Proprietor Seal & Sign reference image) and Company Round Stamp
            val showSign = doc.referenceImageMode == "one" ||
                doc.referenceImageMode == "both" ||
                (doc.includeSeal && doc.referenceImageMode == "none")
            val showRound = doc.referenceImageMode == "two" || doc.referenceImageMode == "both"
            if (showSign || showRound) {
                HorizontalDivider(thickness = 1.dp, color = SoftOutline)

                val sectionHeading = when {
                    showSign && showRound -> "AUTHORIZED SIGNATORY & COMPANY SEAL"
                    showSign -> "AUTHORIZED SIGNATORY (PROPRIETOR SEAL & SIGN)"
                    else -> "COMPANY SEAL"
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = sectionHeading,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = IndigoNavy
                    )
                    val stampScale = doc.stampSizePercent.coerceIn(50, 160) / 100f
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy((14f * stampScale).dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (showSign) {
                            Image(
                                painter = painterResource(id = R.drawable.seal_and_sign),
                                contentDescription = "Proprietor Seal and Signature",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .widthIn(min = (90f * stampScale).dp, max = (165f * stampScale).dp)
                                    .height((46f * stampScale).dp)
                                    .background(CardWhite)
                            )
                        }
                        if (showRound) {
                            Image(
                                painter = painterResource(id = R.drawable.round_stamp),
                                contentDescription = "Company Round Stamp",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .widthIn(min = (44f * stampScale).dp, max = (74f * stampScale).dp)
                                    .height((50f * stampScale).dp)
                                    .background(CardWhite)
                            )
                        }
                    }
                    Text(
                        text = "Issued under official authority of ${companyProfile.companyName} • Reg. Off: ${companyProfile.registeredOffice}",
                        fontSize = 10.sp,
                        color = SlateMuted
                    )
                }
            }
        }
    }
}

private fun renderOfficialPdfPages(
    context: android.content.Context,
    doc: OfficialDocument,
    companyProfile: CompanyProfile
): Result<List<Bitmap>> = runCatching {
    val file = ReportExporter.exportOfficialDocumentPdf(context, doc, companyProfile).getOrThrow()
    val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    val pages = mutableListOf<Bitmap>()
    pfd.use { descriptor ->
        PdfRenderer(descriptor).use { renderer ->
            for (i in 0 until renderer.pageCount) {
                renderer.openPage(i).use { page ->
                    val width = (page.width * 2).coerceAtLeast(1)
                    val height = (page.height * 2).coerceAtLeast(1)
                    val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                    val canvas = android.graphics.Canvas(bmp)
                    canvas.drawColor(android.graphics.Color.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    pages.add(bmp)
                }
            }
        }
    }
    pages
}
