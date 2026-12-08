package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Share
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.icons.Chat
import com.example.ui.icons.PictureAsPdf
import com.example.ui.icons.Print
import com.example.ui.icons.TableView
import com.example.ui.theme.CardWhite
import com.example.ui.theme.IndigoNavy
import com.example.ui.theme.SoftOutline
import com.example.util.OdfReportExporter
import com.example.util.ReportExporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

data class ReportPreviewPayload(
    val title: String,
    val subtitle: String,
    val pdfFile: File,
    val csvFile: File? = null,
    val odfFile: File? = null,
    val shareSubject: String = title,
    val shareBody: String = "Generated from Super Service Admin Portal."
)

private enum class ReportPreviewTab {
    PDF_PAGES,
    TABLE_DATA
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ReportPreviewDialog(
    payload: ReportPreviewPayload,
    onFeedbackMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var activeTab by remember(payload) { mutableStateOf(ReportPreviewTab.PDF_PAGES) }
    var zoomedView by remember { mutableStateOf(false) }
    var renderedPages by remember { mutableStateOf<List<Bitmap>>(emptyList()) }
    var isRenderingPdf by remember { mutableStateOf(true) }
    var pdfError by remember { mutableStateOf<String?>(null) }

    val csvRows = remember(payload.csvFile) {
        payload.csvFile?.let { file ->
            runCatching { ReportExporter.parseCsvRows(file.readText(), maxRows = 250) }
                .getOrDefault(emptyList())
        } ?: emptyList()
    }

    val fileSizeKb = remember(payload.pdfFile) {
        val bytes = payload.pdfFile.length().coerceAtLeast(0L)
        if (bytes < 1024L) "${bytes} B" else "${(bytes / 1024.0).toInt().coerceAtLeast(1)} KB"
    }

    LaunchedEffect(payload.pdfFile) {
        isRenderingPdf = true
        pdfError = null
        val result = withContext(Dispatchers.IO) {
            renderPdfFilePages(payload.pdfFile)
        }
        result.onSuccess { pages ->
            renderedPages.forEach { if (!it.isRecycled) it.recycle() }
            renderedPages = pages
        }.onFailure { err ->
            pdfError = err.localizedMessage ?: "Unable to render PDF preview."
        }
        isRenderingPdf = false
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
                                Text(
                                    text = payload.title,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = buildString {
                                        append(payload.subtitle)
                                        if (renderedPages.isNotEmpty()) {
                                            append(" • ${renderedPages.size} page")
                                            if (renderedPages.size != 1) append("s")
                                        }
                                        append(" • $fileSizeKb")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        },
                        navigationIcon = {
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.testTag("close_report_preview")
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Close Report Preview")
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = {
                                    ReportExporter.printPdfFile(context, payload.pdfFile, payload.title)
                                        .onFailure { onFeedbackMessage(it.localizedMessage ?: "Print failed") }
                                },
                                modifier = Modifier.testTag("preview_top_print_button")
                            ) {
                                Icon(Icons.Default.Print, contentDescription = "Print Report PDF")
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
                                    ReportExporter.shareExportedFile(
                                        context = context,
                                        file = payload.pdfFile,
                                        mimeType = "application/pdf",
                                        subject = payload.shareSubject,
                                        bodyText = payload.shareBody
                                    )
                                },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("preview_share_pdf")
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Share PDF")
                            }
                            OutlinedButton(
                                onClick = {
                                    ReportExporter.printPdfFile(context, payload.pdfFile, payload.title)
                                        .onFailure { onFeedbackMessage(it.localizedMessage ?: "Print failed") }
                                },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("preview_print_pdf")
                            ) {
                                Icon(Icons.Default.Print, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Print")
                            }
                            OutlinedButton(
                                onClick = {
                                    ReportExporter.shareFileViaWhatsApp(
                                        context = context,
                                        file = payload.pdfFile,
                                        mimeType = "application/pdf",
                                        captionText = "${payload.title} — ${payload.subtitle}"
                                    )
                                },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("preview_whatsapp_pdf")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("WhatsApp")
                            }
                            OutlinedButton(
                                onClick = {
                                    ReportExporter.shareFileViaEmail(
                                        context = context,
                                        file = payload.pdfFile,
                                        mimeType = "application/pdf",
                                        recipientEmail = "",
                                        subject = payload.shareSubject,
                                        bodyText = "${payload.title}\n${payload.subtitle}\n\n${payload.shareBody}"
                                    )
                                },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("preview_email_pdf")
                            ) {
                                Icon(Icons.Default.Email, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Email")
                            }
                            payload.csvFile?.let { csv ->
                                OutlinedButton(
                                    onClick = {
                                        ReportExporter.shareExportedFile(
                                            context = context,
                                            file = csv,
                                            mimeType = "text/csv",
                                            subject = "${payload.shareSubject} (CSV)"
                                        )
                                    },
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("preview_share_csv")
                                ) {
                                    Icon(Icons.Default.TableView, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("CSV")
                                }
                            }
                            payload.odfFile?.let { odf ->
                                OutlinedButton(
                                    onClick = {
                                        ReportExporter.shareExportedFile(
                                            context = context,
                                            file = odf,
                                            mimeType = OdfReportExporter.ODF_SPREADSHEET_MIME,
                                            subject = "${payload.shareSubject} (ODF)"
                                        )
                                    },
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("preview_share_odf")
                                ) {
                                    Icon(Icons.Default.TableView, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("ODF (.ods)")
                                }
                            }
                        }
                    }
                }
            ) { padding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                ) {
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = activeTab == ReportPreviewTab.PDF_PAGES,
                            onClick = { activeTab = ReportPreviewTab.PDF_PAGES },
                            leadingIcon = {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            },
                            label = {
                                Text(
                                    if (renderedPages.isNotEmpty()) "PDF Preview (${renderedPages.size}p)"
                                    else "PDF Preview"
                                )
                            },
                            modifier = Modifier.testTag("preview_tab_pdf")
                        )
                        if (payload.csvFile != null) {
                            FilterChip(
                                selected = activeTab == ReportPreviewTab.TABLE_DATA,
                                onClick = { activeTab = ReportPreviewTab.TABLE_DATA },
                                leadingIcon = {
                                    Icon(Icons.Default.TableView, contentDescription = null, modifier = Modifier.size(18.dp))
                                },
                                label = { Text("Table Preview (${csvRows.size} rows)") },
                                modifier = Modifier.testTag("preview_tab_table")
                            )
                        }
                        if (activeTab == ReportPreviewTab.PDF_PAGES) {
                            FilterChip(
                                selected = zoomedView,
                                onClick = { zoomedView = !zoomedView },
                                label = { Text(if (zoomedView) "Zoom: 150%" else "Fit Width") },
                                modifier = Modifier.testTag("preview_zoom_toggle")
                            )
                        }
                    }

                    if (activeTab == ReportPreviewTab.PDF_PAGES) {
                        when {
                            isRenderingPdf -> {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        CircularProgressIndicator()
                                        Text(
                                            "Rendering high-resolution PDF pages...",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            pdfError != null -> {
                                Box(
                                    modifier = Modifier.fillMaxSize().padding(24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = pdfError ?: "Unable to render PDF.",
                                        color = MaterialTheme.colorScheme.error,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                            renderedPages.isEmpty() -> {
                                Box(
                                    modifier = Modifier.fillMaxSize().padding(24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("No pages rendered.", style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                            else -> {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(14.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    itemsIndexed(renderedPages) { index, bmp ->
                                        Card(
                                            shape = RoundedCornerShape(12.dp),
                                            colors = CardDefaults.cardColors(containerColor = CardWhite),
                                            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                                            modifier = Modifier
                                                .widthIn(max = if (zoomedView) 1080.dp else 720.dp)
                                                .fillMaxWidth()
                                                .border(1.dp, SoftOutline, RoundedCornerShape(12.dp))
                                                .testTag("preview_pdf_page_${index + 1}")
                                        ) {
                                            Column {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = "Page ${index + 1} of ${renderedPages.size}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = IndigoNavy
                                                    )
                                                    Text(
                                                        text = "${bmp.width / 2} × ${bmp.height / 2} pt",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                val imgModifier = if (zoomedView) {
                                                    Modifier
                                                        .fillMaxWidth()
                                                        .horizontalScroll(rememberScrollState())
                                                        .width(840.dp)
                                                        .clip(RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp))
                                                } else {
                                                    Modifier
                                                        .fillMaxWidth()
                                                        .clip(RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp))
                                                }
                                                Image(
                                                    bitmap = bmp.asImageBitmap(),
                                                    contentDescription = "Report Page ${index + 1}",
                                                    contentScale = ContentScale.FillWidth,
                                                    modifier = imgModifier
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        // CSV / Tabular Preview Mode
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .horizontalScroll(rememberScrollState()),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (csvRows.isEmpty()) {
                                item {
                                    Text(
                                        "No tabular rows found in CSV.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            } else {
                                itemsIndexed(csvRows) { rowIdx, cols ->
                                    val isHeader = rowIdx == 0 || (cols.size >= 3 && rowIdx <= 6 && cols.none { it.toDoubleOrNull() != null })
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (rowIdx == 0) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else if (rowIdx % 2 == 0) {
                                            MaterialTheme.colorScheme.surface
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "%02d".format(Locale.US, rowIdx + 1),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.width(24.dp)
                                            )
                                            cols.forEach { value ->
                                                Text(
                                                    text = value.ifBlank { "-" },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontWeight = if (isHeader) FontWeight.Bold else FontWeight.Normal,
                                                    color = if (rowIdx == 0) {
                                                        MaterialTheme.colorScheme.onPrimaryContainer
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurface
                                                    },
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.width(136.dp)
                                                )
                                            }
                                        }
                                    }
                                    if (rowIdx == 0) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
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

private fun renderPdfFilePages(pdfFile: File): Result<List<Bitmap>> = runCatching {
    val pfd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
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
