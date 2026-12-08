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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import com.example.ui.icons.Folder
import com.example.ui.icons.PictureAsPdf
import com.example.ui.icons.ReceiptLong
import androidx.compose.material.icons.filled.Search
import com.example.ui.icons.TableView
import com.example.ui.icons.ViewAgenda
import com.example.ui.icons.Visibility
import com.example.ui.icons.Workspaces
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.CompanyProfile
import com.example.data.model.ExpenditureEntry
import com.example.data.model.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.components.UiStateContent
import com.example.util.ReportExporter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val DEFAULT_EXPENSE_HEADS = listOf(
    "Field Conveyance",
    "Office & Admin",
    "Staff & Salary",
    "Utilities & Rent",
    "Printing & Stationery",
    "Repairs & Maintenance",
    "Legal & Recovery"
)

private val EXPENSE_CATEGORIES = listOf(
    "Operations", "Travel", "Staff & Salary", "Utilities", "Office", "Misc"
)

private val PAYMENT_MODES = listOf("Cash", "UPI", "NEFT", "Card")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ExpenditureBookDialog(
    expendituresState: UiState<List<ExpenditureEntry>>,
    companyProfile: CompanyProfile,
    isAdmin: Boolean = true,
    ownerDisplayName: String = "",
    onCreateExpenditure: (ExpenditureEntry) -> Unit,
    onUpdateExpenditure: (ExpenditureEntry) -> Unit,
    onDeleteExpenditure: (String) -> Unit,
    onFeedbackMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val bookOwnerLabel = remember(isAdmin, ownerDisplayName) {
        if (isAdmin) "Admin Expenditure Book"
        else "Staff Expenditure Book${ownerDisplayName.trim().takeIf { it.isNotBlank() }?.let { " - $it" } ?: ""}"
    }
    val currentMonthKey = remember { SimpleDateFormat("yyyy-MM", Locale.US).format(Date()) }
    var selectedMonth by remember { mutableStateOf(currentMonthKey) }
    var selectedHead by remember { mutableStateOf("ALL") }
    var groupByHead by remember { mutableStateOf(true) }
    var searchQuery by remember { mutableStateOf("") }
    var reportPreview by remember { mutableStateOf<ReportPreviewPayload?>(null) }
    var addDialogPresetHead by remember { mutableStateOf<String?>(null) }
    var editingEntry by remember { mutableStateOf<ExpenditureEntry?>(null) }
    var deletingEntry by remember { mutableStateOf<ExpenditureEntry?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = {
                            Text(
                                if (isAdmin) "Admin Expenditure Book" else "Staff Expenditure Book",
                                fontWeight = FontWeight.Bold
                            )
                        },
                        navigationIcon = {
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.testTag("close_expenditure_book_dialog")
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Close")
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = { groupByHead = !groupByHead },
                                modifier = Modifier.testTag("toggle_expenditure_group_by_head")
                            ) {
                                Icon(
                                    imageVector = if (groupByHead) Icons.Default.ViewAgenda else Icons.Default.Workspaces,
                                    contentDescription = if (groupByHead) "Switch to Date List" else "Group by Head / Subject / Title"
                                )
                            }
                        }
                    )
                },
                floatingActionButton = {
                    FloatingActionButton(
                        onClick = {
                            addDialogPresetHead = if (selectedHead == "ALL") "" else selectedHead
                        },
                        modifier = Modifier.testTag("add_expenditure_fab")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Record Expense")
                    }
                }
            ) { padding ->
                UiStateContent(expendituresState) { allEntries ->
                    val availableMonths = remember(allEntries, currentMonthKey) {
                        (listOf(currentMonthKey) + allEntries.map { it.monthKey.ifBlank { it.expenseDate.take(7) } })
                            .filter { it.length == 7 }
                            .distinct()
                            .sortedDescending()
                    }
                    val allKnownHeads = remember(allEntries) {
                        (allEntries.map { it.resolvedHead() } + DEFAULT_EXPENSE_HEADS)
                            .map { it.trim() }
                            .filter { it.isNotBlank() }
                            .distinct()
                    }
                    val monthScopedEntries = remember(allEntries, selectedMonth) {
                        allEntries.filter { entry ->
                            val entryMonth = entry.monthKey.ifBlank { entry.expenseDate.take(7) }
                            selectedMonth == "ALL" || entryMonth == selectedMonth
                        }
                    }
                    val availableHeadsInPeriod = remember(monthScopedEntries) {
                        monthScopedEntries.map { it.resolvedHead() }.distinct().sorted()
                    }
                    val filteredEntries = remember(monthScopedEntries, selectedHead, searchQuery) {
                        val q = searchQuery.trim()
                        monthScopedEntries.filter { entry ->
                            val head = entry.resolvedHead()
                            val matchesHead = selectedHead == "ALL" || head.equals(selectedHead, ignoreCase = true)
                            val matchesQuery = q.isEmpty() ||
                                head.contains(q, ignoreCase = true) ||
                                entry.purpose.contains(q, ignoreCase = true) ||
                                entry.category.contains(q, ignoreCase = true) ||
                                entry.notes.contains(q, ignoreCase = true) ||
                                entry.expenseDate.contains(q, ignoreCase = true)
                            matchesHead && matchesQuery
                        }
                    }
                    val monthTotal = filteredEntries.sumOf { it.amountInr }
                    val headGroups = remember(filteredEntries) {
                        filteredEntries.groupBy { it.resolvedHead() }
                            .toList()
                            .sortedByDescending { (_, items) -> items.sumOf { it.amountInr } }
                    }
                    val monthLabel = if (selectedMonth == "ALL") "All Months" else selectedMonth

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 88.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item(key = "monthly_summary_card") {
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                "Expenditure ($monthLabel)" +
                                                    if (selectedHead != "ALL") " • $selectedHead" else "",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                            Text(
                                                "₹${"%,.2f".format(Locale.US, monthTotal)}",
                                                style = MaterialTheme.typography.headlineMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                            Text(
                                                if (isAdmin) {
                                                    "${headGroups.size} head(s) • ${filteredEntries.size} record(s) • Admin Only (Recycle Bin Restore)"
                                                } else {
                                                    "${headGroups.size} head(s) • ${filteredEntries.size} record(s) • My Staff Book"
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                            )
                                        }
                                        Button(
                                            onClick = {
                                                addDialogPresetHead = if (selectedHead == "ALL") "" else selectedHead
                                            },
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag("add_expenditure_header_btn")
                                        ) {
                                            Icon(Icons.Default.Add, contentDescription = null)
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Add")
                                        }
                                    }

                                    if (headGroups.isNotEmpty()) {
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            headGroups.take(6).forEach { (head, list) ->
                                                val headAmt = list.sumOf { it.amountInr }
                                                Surface(
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
                                                ) {
                                                    Text(
                                                        "$head: ₹${"%,.0f".format(Locale.US, headAmt)}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.SemiBold,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    FlowRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        if (isAdmin) {
                                            OutlinedButton(
                                                onClick = {
                                                    val pdfRes = ReportExporter.exportExpenditureMonthlyPdf(
                                                        context = context,
                                                        entries = filteredEntries,
                                                        monthLabel = monthLabel,
                                                        companyProfile = companyProfile,
                                                        bookOwnerLabel = bookOwnerLabel
                                                    )
                                                    val csvFile = ReportExporter.exportExpenditureMonthlyCsv(
                                                        context = context,
                                                        entries = filteredEntries,
                                                        monthLabel = monthLabel,
                                                        companyProfile = companyProfile,
                                                        bookOwnerLabel = bookOwnerLabel
                                                    ).getOrNull()
                                                    pdfRes.onSuccess { pdfFile ->
                                                        reportPreview = ReportPreviewPayload(
                                                            title = "Expenditure Report Preview",
                                                            subtitle = "$bookOwnerLabel • $monthLabel (${filteredEntries.size} items)",
                                                            pdfFile = pdfFile,
                                                            csvFile = csvFile,
                                                            shareSubject = "$bookOwnerLabel Monthly Report ($monthLabel)"
                                                        )
                                                    }.onFailure {
                                                        onFeedbackMessage(it.localizedMessage ?: "Failed to preview report")
                                                    }
                                                },
                                                enabled = filteredEntries.isNotEmpty(),
                                                modifier = Modifier
                                                    .height(48.dp)
                                                    .testTag("preview_expenditure_monthly_pdf")
                                            ) {
                                                Icon(Icons.Default.Visibility, contentDescription = null)
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Preview")
                                            }
                                        }
                                        Button(
                                            onClick = {
                                                ReportExporter.exportExpenditureMonthlyPdf(
                                                    context = context,
                                                    entries = filteredEntries,
                                                    monthLabel = monthLabel,
                                                    companyProfile = companyProfile,
                                                    bookOwnerLabel = bookOwnerLabel
                                                ).onSuccess { file ->
                                                    ReportExporter.shareExportedFile(
                                                        context = context,
                                                        file = file,
                                                        mimeType = "application/pdf",
                                                        subject = "$bookOwnerLabel Monthly Report ($monthLabel)"
                                                    )
                                                }.onFailure {
                                                    onFeedbackMessage(it.localizedMessage ?: "Failed to generate monthly PDF")
                                                }
                                            },
                                            enabled = filteredEntries.isNotEmpty(),
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag("export_expenditure_monthly_pdf")
                                        ) {
                                            Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Monthly PDF")
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                ReportExporter.exportExpenditureMonthlyCsv(
                                                    context = context,
                                                    entries = filteredEntries,
                                                    monthLabel = monthLabel,
                                                    companyProfile = companyProfile,
                                                    bookOwnerLabel = bookOwnerLabel
                                                ).onSuccess { file ->
                                                    ReportExporter.shareExportedFile(
                                                        context = context,
                                                        file = file,
                                                        mimeType = "text/csv",
                                                        subject = "$bookOwnerLabel CSV ($monthLabel)"
                                                    )
                                                }.onFailure {
                                                    onFeedbackMessage(it.localizedMessage ?: "Failed to export CSV")
                                                }
                                            },
                                            enabled = filteredEntries.isNotEmpty(),
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag("export_expenditure_monthly_csv")
                                        ) {
                                            Icon(Icons.Default.TableView, contentDescription = null)
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("CSV")
                                        }
                                    }
                                }
                            }
                        }

                        item(key = "month_and_head_filters") {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    item {
                                        FilterChip(
                                            selected = selectedMonth == "ALL",
                                            onClick = { selectedMonth = "ALL" },
                                            label = { Text("All Months") }
                                        )
                                    }
                                    items(availableMonths) { month ->
                                        FilterChip(
                                            selected = selectedMonth == month,
                                            onClick = { selectedMonth = month },
                                            label = { Text(month) }
                                        )
                                    }
                                }

                                if (availableHeadsInPeriod.isNotEmpty()) {
                                    Text(
                                        "Filter by Head / Subject / Title:",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        item {
                                            FilterChip(
                                                selected = selectedHead == "ALL",
                                                onClick = { selectedHead = "ALL" },
                                                label = { Text("All Heads") }
                                            )
                                        }
                                        items(availableHeadsInPeriod) { head ->
                                            FilterChip(
                                                selected = selectedHead == head,
                                                onClick = { selectedHead = head },
                                                label = { Text(head) }
                                            )
                                        }
                                    }
                                }

                                OutlinedTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    placeholder = { Text("Search head / title, purpose, date...") },
                                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                    trailingIcon = {
                                        if (searchQuery.isNotEmpty()) {
                                            IconButton(onClick = { searchQuery = "" }) {
                                                Icon(Icons.Default.Close, contentDescription = "Clear search")
                                            }
                                        }
                                    },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        if (filteredEntries.isEmpty()) {
                            item(key = "empty_expenditures") {
                                EmptyStateCard(
                                    icon = Icons.Default.ReceiptLong,
                                    title = "No Expenses for $monthLabel",
                                    subtitle = "Tap + to record an expense under a Head / Subject / Title with date and amount."
                                )
                            }
                        } else if (groupByHead) {
                            headGroups.forEach { (headName, groupEntries) ->
                                val headSubtotal = groupEntries.sumOf { it.amountInr }
                                item(key = "head_header_$headName") {
                                    Card(
                                        shape = RoundedCornerShape(14.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("expenditure_head_group_$headName")
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                modifier = Modifier.weight(1f),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(
                                                    Icons.Default.Folder,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                                Column {
                                                    Text(
                                                        headName,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                                    )
                                                    Text(
                                                        "${groupEntries.size} entry(s) • Head Subtotal: ₹${"%,.2f".format(Locale.US, headSubtotal)}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                                                    )
                                                }
                                            }
                                            OutlinedButton(
                                                onClick = { addDialogPresetHead = headName },
                                                modifier = Modifier
                                                    .height(40.dp)
                                                    .testTag("add_under_head_$headName")
                                            ) {
                                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Entry", style = MaterialTheme.typography.labelMedium)
                                            }
                                        }
                                    }
                                }
                                items(groupEntries, key = { "grouped_${it.id}" }) { entry ->
                                    ExpenditureEntryCard(
                                        entry = entry,
                                        showHeadBadge = false,
                                        onEditClick = { editingEntry = entry },
                                        onDeleteClick = { deletingEntry = entry }
                                    )
                                }
                            }
                        } else {
                            items(filteredEntries, key = { it.id }) { entry ->
                                ExpenditureEntryCard(
                                    entry = entry,
                                    showHeadBadge = true,
                                    onEditClick = { editingEntry = entry },
                                    onDeleteClick = { deletingEntry = entry }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    addDialogPresetHead?.let { presetHead ->
        val allKnownHeads = ((expendituresState as? UiState.Success)?.data ?: emptyList())
            .map { it.resolvedHead() }
            .plus(DEFAULT_EXPENSE_HEADS)
            .distinct()
        ExpenditureEditorDialog(
            existing = null,
            initialHead = presetHead,
            knownHeads = allKnownHeads,
            onDismiss = { addDialogPresetHead = null },
            onSave = { entry ->
                onCreateExpenditure(entry)
                selectedMonth = entry.monthKey
                addDialogPresetHead = null
            }
        )
    }

    editingEntry?.let { target ->
        val allKnownHeads = ((expendituresState as? UiState.Success)?.data ?: emptyList())
            .map { it.resolvedHead() }
            .plus(DEFAULT_EXPENSE_HEADS)
            .distinct()
        ExpenditureEditorDialog(
            existing = target,
            initialHead = target.resolvedHead(),
            knownHeads = allKnownHeads,
            onDismiss = { editingEntry = null },
            onSave = { updated ->
                onUpdateExpenditure(updated)
                editingEntry = null
            }
        )
    }

    deletingEntry?.let { target ->
        AdminDeleteConfirmDialog(
            title = if (isAdmin) "Move Expense to Recycle Bin?" else "Delete Your Expense Entry?",
            message = if (isAdmin) {
                "Move '${target.resolvedHead()}: ${target.purpose}' (₹${"%,.2f".format(Locale.US, target.amountInr)} on ${target.expenseDate}) to the 60-day Recycle Bin?"
            } else {
                "Permanently delete '${target.resolvedHead()}: ${target.purpose}' (₹${"%,.2f".format(Locale.US, target.amountInr)} on ${target.expenseDate})? Only you manage your staff expenditure entries."
            },
            confirmTag = "confirm_delete_expenditure_button",
            onDismiss = { deletingEntry = null },
            onConfirm = {
                onDeleteExpenditure(target.id)
                deletingEntry = null
            }
        )
    }

    reportPreview?.let { payload ->
        ReportPreviewDialog(
            payload = payload,
            onFeedbackMessage = onFeedbackMessage,
            onDismiss = { reportPreview = null }
        )
    }
}

@Composable
private fun ExpenditureEntryCard(
    entry: ExpenditureEntry,
    showHeadBadge: Boolean,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("expenditure_item_${entry.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (showHeadBadge) {
                        Text(
                            "Head: ${entry.resolvedHead()}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        entry.purpose,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "${entry.expenseDate} • ${entry.paymentMode}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        "₹${"%,.2f".format(Locale.US, entry.amountInr)}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    StatusPill(entry.category)
                }
            }
            if (entry.notes.isNotBlank()) {
                Text(
                    entry.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                OutlinedButton(
                    onClick = onEditClick,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("edit_expenditure_${entry.id}")
                ) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit Expense")
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Edit")
                }
                Spacer(modifier = Modifier.width(6.dp))
                IconButton(
                    onClick = onDeleteClick,
                    modifier = Modifier.testTag("delete_expenditure_${entry.id}")
                ) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = "Delete Expense",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExpenditureEditorDialog(
    existing: ExpenditureEntry?,
    initialHead: String,
    knownHeads: List<String>,
    onDismiss: () -> Unit,
    onSave: (ExpenditureEntry) -> Unit
) {
    val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    var expenseHead by remember(existing, initialHead) {
        mutableStateOf(existing?.expenseHead?.ifBlank { existing.category } ?: initialHead)
    }
    var purpose by remember(existing) { mutableStateOf(existing?.purpose ?: "") }
    var expenseDate by remember(existing) { mutableStateOf(existing?.expenseDate?.ifBlank { today } ?: today) }
    var amountStr by remember(existing) {
        mutableStateOf(
            if (existing != null) {
                if (existing.amountInr % 1.0 == 0.0) existing.amountInr.toLong().toString()
                else existing.amountInr.toString()
            } else ""
        )
    }
    var category by remember(existing) { mutableStateOf(existing?.category?.ifBlank { "Operations" } ?: "Operations") }
    var paymentMode by remember(existing) { mutableStateOf(existing?.paymentMode?.ifBlank { "Cash" } ?: "Cash") }
    var notes by remember(existing) { mutableStateOf(existing?.notes ?: "") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (existing == null) "Record Expense Under Head" else "Edit Expense Entry",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = expenseHead,
                    onValueChange = { expenseHead = it; errorText = null },
                    label = { Text("Expense Head / Subject / Title *") },
                    placeholder = { Text("e.g. Field Conveyance, Office Rent, Printing") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("expenditure_head_input")
                )
                Text("Quick Select Head:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    knownHeads.take(8).forEach { headOption ->
                        FilterChip(
                            selected = expenseHead.trim().equals(headOption, ignoreCase = true),
                            onClick = { expenseHead = headOption; errorText = null },
                            label = { Text(headOption) }
                        )
                    }
                }
                OutlinedTextField(
                    value = purpose,
                    onValueChange = { purpose = it; errorText = null },
                    label = { Text("Particulars / Purpose *") },
                    placeholder = { Text("e.g. Fuel for Salt Lake visit, A4 Ream Box") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("expenditure_purpose_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = expenseDate,
                        onValueChange = { expenseDate = it; errorText = null },
                        label = { Text("Date (YYYY-MM-DD) *") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("expenditure_date_input")
                    )
                    OutlinedTextField(
                        value = amountStr,
                        onValueChange = { amountStr = it; errorText = null },
                        label = { Text("Amount (₹) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("expenditure_amount_input")
                    )
                }
                Text("Category", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    EXPENSE_CATEGORIES.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat) }
                        )
                    }
                }
                Text("Payment Mode", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PAYMENT_MODES.forEach { mode ->
                        FilterChip(
                            selected = paymentMode == mode,
                            onClick = { paymentMode = mode },
                            label = { Text(mode) }
                        )
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Remarks / Voucher Ref (optional)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                if (errorText != null) {
                    Text(
                        errorText ?: "",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmedHead = expenseHead.trim()
                    val trimmedPurpose = purpose.trim()
                    val trimmedDate = expenseDate.trim()
                    val amt = amountStr.trim().toDoubleOrNull()
                    val dateValid = Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(trimmedDate)
                    when {
                        trimmedHead.length !in 2..120 ->
                            errorText = "Expense Head / Subject / Title must be 2 to 120 characters."
                        trimmedPurpose.length !in 2..160 ->
                            errorText = "Particulars / Purpose must be 2 to 160 characters."
                        !dateValid ->
                            errorText = "Date must use YYYY-MM-DD format."
                        amt == null || amt <= 0.0 ->
                            errorText = "Enter an expense amount greater than 0."
                        else -> {
                            onSave(
                                (existing ?: ExpenditureEntry()).copy(
                                    expenseHead = trimmedHead,
                                    purpose = trimmedPurpose,
                                    category = category,
                                    expenseDate = trimmedDate,
                                    monthKey = trimmedDate.take(7),
                                    amountInr = amt,
                                    paymentMode = paymentMode,
                                    notes = notes.trim()
                                )
                            )
                        }
                    }
                },
                modifier = Modifier
                    .height(48.dp)
                    .testTag("save_expenditure_button")
            ) {
                Text(if (existing == null) "Save Expense" else "Update")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
