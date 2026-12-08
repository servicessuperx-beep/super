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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import com.example.ui.icons.BusinessCenter
import com.example.ui.icons.PictureAsPdf
import com.example.ui.icons.ReceiptLong
import com.example.ui.icons.RestoreFromTrash
import com.example.ui.icons.TableView
import com.example.ui.icons.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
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
import com.example.data.model.OperationalTask
import com.example.data.model.StaffMember
import com.example.data.model.StockItem
import com.example.data.model.StockUsageLog
import com.example.data.model.TaskStockDeduction
import com.example.data.model.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.components.UiStateContent
import com.example.util.OdfReportExporter
import com.example.util.OperationsHelpers
import com.example.util.ReportExporter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StockInventoryDialog(
    stockItemsState: UiState<List<StockItem>>,
    stockUsagesState: UiState<List<StockUsageLog>>,
    staffList: List<StaffMember>,
    tasks: List<OperationalTask>,
    companyProfile: CompanyProfile,
    isAdmin: Boolean,
    currentUserUid: String,
    currentUserName: String,
    preselectedTask: OperationalTask? = null,
    onCreateStockItem: (StockItem) -> Unit,
    onUpdateStockItem: (StockItem) -> Unit,
    onDeleteStockItem: (String) -> Unit,
    onUseStockItem: (
        stockItemId: String,
        usedQuantity: Double,
        dateKey: String,
        taskId: String,
        taskTitle: String,
        remarks: String
    ) -> Unit,
    onMarkTaskCompleted: ((OperationalTask) -> Unit)? = null,
    onOpenRecycleBin: () -> Unit = {},
    onFeedbackMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val currentMonthKey = remember { SimpleDateFormat("yyyy-MM", Locale.US).format(Date()) }
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Register, 1 = Usage Log
    var selectedMonth by remember { mutableStateOf(currentMonthKey) }
    var lowStockOnly by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<StockItem?>(null) }
    var deletingItem by remember { mutableStateOf<StockItem?>(null) }
    var usingItem by remember { mutableStateOf<StockItem?>(null) }
    var reportPreview by remember { mutableStateOf<ReportPreviewPayload?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = { Text("Stock & Inventory Register", fontWeight = FontWeight.Bold) },
                        navigationIcon = {
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.testTag("close_stock_inventory_dialog")
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Close")
                            }
                        },
                        actions = {
                            if (isAdmin) {
                                IconButton(
                                    onClick = {
                                        onDismiss()
                                        onOpenRecycleBin()
                                    },
                                    modifier = Modifier.testTag("open_stock_recycle_bin")
                                ) {
                                    Icon(
                                        Icons.Default.RestoreFromTrash,
                                        contentDescription = "Restore Deleted Stock from Recycle Bin"
                                    )
                                }
                            }
                        }
                    )
                },
                floatingActionButton = {
                    if (selectedTab == 0) {
                        FloatingActionButton(
                            onClick = { showAddDialog = true },
                            modifier = Modifier.testTag("add_stock_item_fab")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Add Stock Item")
                        }
                    }
                }
            ) { padding ->
                UiStateContent(stockItemsState) { allItems ->
                    val allUsages = (stockUsagesState as? UiState.Success)?.data ?: emptyList()
                    val availableMonths = remember(allItems, allUsages, currentMonthKey) {
                        (listOf(currentMonthKey) +
                            allItems.map { it.monthKey.ifBlank { it.dateKey.take(7) } } +
                            allUsages.map { it.monthKey.ifBlank { it.dateKey.take(7) } })
                            .filter { it.length == 7 }
                            .distinct()
                            .sortedDescending()
                    }
                    val monthlySummary = remember(allItems, allUsages, selectedMonth) {
                        OperationsHelpers.buildMonthlyStockSummary(allItems, allUsages, selectedMonth)
                    }
                    val q = searchQuery.trim()
                    val filteredItems = remember(monthlySummary.monthItems, lowStockOnly, q) {
                        monthlySummary.monthItems.filter { item ->
                            val matchesLow = !lowStockOnly || item.quantity <= 2.0
                            val matchesSearch = q.isEmpty() ||
                                item.itemName.contains(q, ignoreCase = true) ||
                                item.remarks.contains(q, ignoreCase = true) ||
                                item.dateKey.contains(q, ignoreCase = true) ||
                                item.assignedStaffName.contains(q, ignoreCase = true) ||
                                item.lastUsedByName.contains(q, ignoreCase = true)
                            matchesLow && matchesSearch
                        }
                    }
                    val filteredUsages = remember(monthlySummary.monthUsages, q) {
                        monthlySummary.monthUsages.filter { u ->
                            q.isEmpty() ||
                                u.itemName.contains(q, ignoreCase = true) ||
                                u.usedByName.contains(q, ignoreCase = true) ||
                                u.taskTitle.contains(q, ignoreCase = true) ||
                                u.remarks.contains(q, ignoreCase = true) ||
                                u.dateKey.contains(q, ignoreCase = true)
                        }
                    }
                    val monthLabel = if (selectedMonth == "ALL") "All Months" else selectedMonth

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding)
                    ) {
                        TabRow(selectedTabIndex = selectedTab) {
                            Tab(
                                selected = selectedTab == 0,
                                onClick = { selectedTab = 0 },
                                text = { Text("Stock Register (${filteredItems.size})") },
                                modifier = Modifier.testTag("stock_tab_register")
                            )
                            Tab(
                                selected = selectedTab == 1,
                                onClick = { selectedTab = 1 },
                                text = { Text("Usage Log (${filteredUsages.size})") },
                                modifier = Modifier.testTag("stock_tab_usage")
                            )
                        }

                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 88.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (preselectedTask != null) {
                                val taskUsages = allUsages.filter { it.taskId == preselectedTask.id }
                                item(key = "preselected_task_banner") {
                                    Card(
                                        shape = RoundedCornerShape(14.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                "Using Stock for Task: ${preselectedTask.title}",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer
                                            )
                                            Text(
                                                "Due ${preselectedTask.dueDate} • Tap 'Use Item' on an item below to reduce stock and log it against this task.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer
                                            )
                                            if (taskUsages.isNotEmpty()) {
                                                val loggedSummary = taskUsages.joinToString(", ") {
                                                    "${it.itemName} (-${OperationsHelpers.formatStockQty(it.usedQuantity)})"
                                                }
                                                Text(
                                                    "Already deducted: $loggedSummary",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            if (preselectedTask.status != "completed" && onMarkTaskCompleted != null) {
                                                Button(
                                                    onClick = {
                                                        onMarkTaskCompleted(preselectedTask)
                                                        onDismiss()
                                                    },
                                                    modifier = Modifier
                                                        .height(48.dp)
                                                        .testTag("complete_preselected_task_from_stock")
                                                ) {
                                                    Icon(Icons.Default.CheckCircle, contentDescription = null)
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text("Mark Task Completed")
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            item(key = "stock_summary_card") {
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
                                                    "Inventory Summary ($monthLabel)",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                                )
                                                Text(
                                                    "₹${"%,.2f".format(Locale.US, monthlySummary.totalRemainingValueInr)}",
                                                    style = MaterialTheme.typography.headlineMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                                )
                                                Text(
                                                    "${monthlySummary.itemCount} item(s) • Avail Qty: ${OperationsHelpers.formatStockQty(monthlySummary.totalRemainingQty)} • Used: ${OperationsHelpers.formatStockQty(monthlySummary.totalUsedQtyInMonth)} (₹${"%,.0f".format(Locale.US, monthlySummary.totalUsedValueInMonthInr)})",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                                )
                                                Text(
                                                    if (isAdmin) {
                                                        "Admin Access: Add, Edit, Manage, Delete & Restore (via Recycle Bin)"
                                                    } else {
                                                        "Staff Access: Add, Edit, Manage, Delete & Use assigned/shared stock"
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                                )
                                            }
                                            Button(
                                                onClick = { showAddDialog = true },
                                                modifier = Modifier
                                                    .height(48.dp)
                                                    .testTag("add_stock_header_button")
                                            ) {
                                                Icon(Icons.Default.Add, contentDescription = null)
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Add")
                                            }
                                        }

                                        FlowRow(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            OutlinedButton(
                                                onClick = {
                                                    val pdfRes = ReportExporter.exportStockMonthlyPdf(
                                                        context = context,
                                                        monthKey = selectedMonth,
                                                        stockItems = allItems,
                                                        stockUsages = allUsages,
                                                        companyProfile = companyProfile
                                                    )
                                                    val csvFile = ReportExporter.exportStockMonthlyCsv(
                                                        context = context,
                                                        monthKey = selectedMonth,
                                                        stockItems = allItems,
                                                        stockUsages = allUsages
                                                    ).getOrNull()
                                                    val odfFile = OdfReportExporter.exportStockMonthlyOdf(
                                                        context = context,
                                                        monthKey = selectedMonth,
                                                        stockItems = allItems,
                                                        stockUsages = allUsages
                                                    ).getOrNull()
                                                    pdfRes.onSuccess { pdfFile ->
                                                        reportPreview = ReportPreviewPayload(
                                                            title = "Stock & Inventory Register ($monthLabel)",
                                                            subtitle = "${monthlySummary.itemCount} items • Avail ${OperationsHelpers.formatStockQty(monthlySummary.totalRemainingQty)} • Used ${OperationsHelpers.formatStockQty(monthlySummary.totalUsedQtyInMonth)}",
                                                            pdfFile = pdfFile,
                                                            csvFile = csvFile,
                                                            odfFile = odfFile,
                                                            shareSubject = "Super Service Stock & Inventory Report ($monthLabel)"
                                                        )
                                                    }.onFailure {
                                                        onFeedbackMessage(it.localizedMessage ?: "Failed to preview stock report")
                                                    }
                                                },
                                                modifier = Modifier
                                                    .height(48.dp)
                                                    .testTag("preview_stock_monthly_report")
                                            ) {
                                                Icon(Icons.Default.Visibility, contentDescription = null)
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Preview")
                                            }
                                            Button(
                                                onClick = {
                                                    ReportExporter.exportStockMonthlyPdf(
                                                        context = context,
                                                        monthKey = selectedMonth,
                                                        stockItems = allItems,
                                                        stockUsages = allUsages,
                                                        companyProfile = companyProfile
                                                    ).onSuccess { file ->
                                                        ReportExporter.shareExportedFile(
                                                            context = context,
                                                            file = file,
                                                            mimeType = "application/pdf",
                                                            subject = "Super Service Stock & Inventory Report ($monthLabel)"
                                                        )
                                                    }.onFailure {
                                                        onFeedbackMessage(it.localizedMessage ?: "PDF export failed")
                                                    }
                                                },
                                                modifier = Modifier
                                                    .height(48.dp)
                                                    .testTag("export_stock_monthly_pdf")
                                            ) {
                                                Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Monthly PDF")
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    ReportExporter.exportStockMonthlyCsv(
                                                        context = context,
                                                        monthKey = selectedMonth,
                                                        stockItems = allItems,
                                                        stockUsages = allUsages
                                                    ).onSuccess { file ->
                                                        ReportExporter.shareExportedFile(
                                                            context = context,
                                                            file = file,
                                                            mimeType = "text/csv",
                                                            subject = "Super Service Stock CSV ($monthLabel)"
                                                        )
                                                    }.onFailure {
                                                        onFeedbackMessage(it.localizedMessage ?: "CSV export failed")
                                                    }
                                                },
                                                modifier = Modifier
                                                    .height(48.dp)
                                                    .testTag("export_stock_monthly_csv")
                                            ) {
                                                Icon(Icons.Default.TableView, contentDescription = null)
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("CSV")
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    OdfReportExporter.exportStockMonthlyOdf(
                                                        context = context,
                                                        monthKey = selectedMonth,
                                                        stockItems = allItems,
                                                        stockUsages = allUsages
                                                    ).onSuccess { file ->
                                                        ReportExporter.shareExportedFile(
                                                            context = context,
                                                            file = file,
                                                            mimeType = OdfReportExporter.ODF_SPREADSHEET_MIME,
                                                            subject = "Super Service Stock ODF ($monthLabel)"
                                                        )
                                                    }.onFailure {
                                                        onFeedbackMessage(it.localizedMessage ?: "ODF export failed")
                                                    }
                                                },
                                                modifier = Modifier
                                                    .height(48.dp)
                                                    .testTag("export_stock_monthly_odf")
                                            ) {
                                                Icon(Icons.Default.TableView, contentDescription = null)
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("ODF (.ods)")
                                            }
                                        }
                                    }
                                }
                            }

                            item(key = "stock_filters") {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
                                        if (selectedTab == 0) {
                                            item {
                                                FilterChip(
                                                    selected = lowStockOnly,
                                                    onClick = { lowStockOnly = !lowStockOnly },
                                                    label = { Text("Low Stock (${monthlySummary.lowOrOutCount})") },
                                                    modifier = Modifier.testTag("filter_low_stock_chip")
                                                )
                                            }
                                        }
                                    }

                                    OutlinedTextField(
                                        value = searchQuery,
                                        onValueChange = { searchQuery = it },
                                        placeholder = { Text("Search item name, remarks, date, or staff...") },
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
                                            .testTag("stock_search_input")
                                    )
                                }
                            }

                            if (selectedTab == 0) {
                                if (filteredItems.isEmpty()) {
                                    item(key = "empty_stock_items") {
                                        EmptyStateCard(
                                            icon = Icons.Default.BusinessCenter,
                                            title = "No Stock Items in $monthLabel",
                                            subtitle = "Tap + to add stock items with date, name, quantity, unit price, and remarks."
                                        )
                                    }
                                } else {
                                    items(filteredItems, key = { it.id }) { item ->
                                        val canUseItem = item.quantity > 0.0 &&
                                            (isAdmin || item.assignedStaffUid.isBlank() || item.assignedStaffUid == currentUserUid)
                                        StockItemCard(
                                            item = item,
                                            canUse = canUseItem,
                                            onUseClick = { usingItem = item },
                                            onEditClick = { editingItem = item },
                                            onDeleteClick = { deletingItem = item }
                                        )
                                    }
                                }
                            } else {
                                if (filteredUsages.isEmpty()) {
                                    item(key = "empty_stock_usages") {
                                        EmptyStateCard(
                                            icon = Icons.Default.ReceiptLong,
                                            title = "No Usage Logs for $monthLabel",
                                            subtitle = "When staff or admin use items from Stock Register, quantity deducts automatically and logs appear here."
                                        )
                                    }
                                } else {
                                    items(filteredUsages, key = { it.id }) { usage ->
                                        StockUsageLogCard(usage = usage)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        StockItemEditorDialog(
            existing = null,
            staffList = staffList,
            isAdmin = isAdmin,
            currentUserUid = currentUserUid,
            currentUserName = currentUserName,
            onDismiss = { showAddDialog = false },
            onSave = { item ->
                onCreateStockItem(item)
                selectedMonth = item.monthKey
                showAddDialog = false
            }
        )
    }

    editingItem?.let { target ->
        StockItemEditorDialog(
            existing = target,
            staffList = staffList,
            isAdmin = isAdmin,
            currentUserUid = currentUserUid,
            currentUserName = currentUserName,
            onDismiss = { editingItem = null },
            onSave = { updated ->
                onUpdateStockItem(updated)
                editingItem = null
            }
        )
    }

    usingItem?.let { target ->
        UseStockItemDialog(
            item = target,
            tasks = tasks,
            preselectedTask = preselectedTask,
            isAdmin = isAdmin,
            currentUserUid = currentUserUid,
            onDismiss = { usingItem = null },
            onConfirmUse = { usedQty, dateKey, taskId, taskTitle, remarks ->
                onUseStockItem(target.id, usedQty, dateKey, taskId, taskTitle, remarks)
                selectedMonth = dateKey.take(7)
                usingItem = null
            }
        )
    }

    deletingItem?.let { target ->
        AdminDeleteConfirmDialog(
            title = if (isAdmin) "Move Stock Item to Recycle Bin?" else "Delete Stock Item?",
            message = if (isAdmin) {
                "Move '${target.itemName}' (Qty: ${OperationsHelpers.formatStockQty(target.quantity)} @ ₹${"%.2f".format(Locale.US, target.price)}) to the 60-day Recycle Bin?"
            } else {
                "Remove '${target.itemName}' (Qty: ${OperationsHelpers.formatStockQty(target.quantity)}) from active inventory? Only Admin can restore deleted items from the Recycle Bin."
            },
            confirmTag = "confirm_delete_stock_item",
            onDismiss = { deletingItem = null },
            onConfirm = {
                onDeleteStockItem(target.id)
                deletingItem = null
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StockItemCard(
    item: StockItem,
    canUse: Boolean,
    onUseClick: () -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val statusLabel = when {
        item.quantity <= 0.0 -> "out_of_stock"
        item.quantity <= 2.0 -> "low_stock"
        else -> "in_stock"
    }
    val initQty = if (item.initialQuantity > 0.0) item.initialQuantity else (item.quantity + item.usedQuantity)

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("stock_item_card_${item.id}")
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
                    Text(
                        item.itemName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Date: ${item.dateKey} • Unit Price: ₹${"%,.2f".format(Locale.US, item.price)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    StatusPill(statusLabel)
                    Text(
                        "Avail: ${OperationsHelpers.formatStockQty(item.quantity)}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (item.quantity <= 2.0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "Initial: ${OperationsHelpers.formatStockQty(initQty)} • Used: ${OperationsHelpers.formatStockQty(item.usedQuantity)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "Stock Value: ₹${"%,.2f".format(Locale.US, item.totalRemainingValue())}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (item.assignedStaffName.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)
                ) {
                    Text(
                        "Assigned Staff: ${item.assignedStaffName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            } else {
                Text(
                    "Access: Shared (Any Approved Staff or Admin can use)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (item.lastUsedByName.isNotBlank()) {
                Text(
                    "Last used by ${item.lastUsedByName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }

            if (item.remarks.isNotBlank()) {
                Text(
                    "Remarks: ${item.remarks}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(2.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Button(
                    onClick = onUseClick,
                    enabled = canUse,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("use_stock_item_${item.id}")
                ) {
                    Text(
                        when {
                            item.quantity <= 0.0 -> "Out of Stock"
                            !canUse -> "Assigned to ${item.assignedStaffName.ifBlank { "Other" }}"
                            else -> "Use Item"
                        }
                    )
                }
                OutlinedButton(
                    onClick = onEditClick,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("edit_stock_item_${item.id}")
                ) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit Stock Item")
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Edit")
                }
                IconButton(
                    onClick = onDeleteClick,
                    modifier = Modifier.testTag("delete_stock_item_${item.id}")
                ) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = "Delete Stock Item",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun StockUsageLogCard(usage: StockUsageLog) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("stock_usage_log_${usage.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        usage.itemName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "${usage.dateKey} • Used by ${usage.usedByName.ifBlank { "Staff" }}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        "-${OperationsHelpers.formatStockQty(usage.usedQuantity)} used",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.error
                    )
                    Text(
                        "Bal: ${OperationsHelpers.formatStockQty(usage.remainingAfter)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Text(
                "Consumed Value: ₹${"%,.2f".format(Locale.US, usage.totalValue)} (₹${"%,.2f".format(Locale.US, usage.unitPrice)}/unit)",
                style = MaterialTheme.typography.bodySmall
            )
            if (usage.taskTitle.isNotBlank()) {
                Text(
                    "Task: ${usage.taskTitle}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            if (usage.remarks.isNotBlank()) {
                Text(
                    "Remarks: ${usage.remarks}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StockItemEditorDialog(
    existing: StockItem?,
    staffList: List<StaffMember>,
    isAdmin: Boolean,
    currentUserUid: String,
    currentUserName: String,
    onDismiss: () -> Unit,
    onSave: (StockItem) -> Unit
) {
    val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    var dateKey by remember(existing) { mutableStateOf(existing?.dateKey?.ifBlank { today } ?: today) }
    var itemName by remember(existing) { mutableStateOf(existing?.itemName ?: "") }
    var quantityStr by remember(existing) {
        mutableStateOf(
            if (existing != null) OperationsHelpers.formatStockQty(existing.quantity) else ""
        )
    }
    var priceStr by remember(existing) {
        mutableStateOf(
            if (existing != null) {
                if (existing.price % 1.0 == 0.0) existing.price.toLong().toString()
                else existing.price.toString()
            } else ""
        )
    }
    var assignedUid by remember(existing) { mutableStateOf(existing?.assignedStaffUid ?: "") }
    var assignedName by remember(existing) { mutableStateOf(existing?.assignedStaffName ?: "") }
    var remarks by remember(existing) { mutableStateOf(existing?.remarks ?: "") }
    var errorText by remember { mutableStateOf<String?>(null) }

    val approvedStaff = remember(staffList) {
        staffList.filter { it.status == "approved" }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (existing == null) "Add Stock / Inventory Item" else "Edit Stock Item",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = dateKey,
                    onValueChange = { dateKey = it; errorText = null },
                    label = { Text("Date (YYYY-MM-DD) *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("stock_date_input")
                )
                OutlinedTextField(
                    value = itemName,
                    onValueChange = { itemName = it; errorText = null },
                    label = { Text("Item Name *") },
                    placeholder = { Text("e.g. Sanitizer 5L Can, Mop Refill, A4 Paper") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("stock_item_name_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = quantityStr,
                        onValueChange = { quantityStr = it; errorText = null },
                        label = { Text("Quantity *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("stock_quantity_input")
                    )
                    OutlinedTextField(
                        value = priceStr,
                        onValueChange = { priceStr = it; errorText = null },
                        label = { Text("Unit Price (₹) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("stock_price_input")
                    )
                }

                Text("Assign to Staff (Optional — blank lets any approved staff use):", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FilterChip(
                        selected = assignedUid.isBlank(),
                        onClick = {
                            assignedUid = ""
                            assignedName = ""
                        },
                        label = { Text("Any Approved Staff") }
                    )
                    if (isAdmin && approvedStaff.isNotEmpty()) {
                        approvedStaff.forEach { member ->
                            FilterChip(
                                selected = assignedUid == member.uid,
                                onClick = {
                                    assignedUid = member.uid
                                    assignedName = member.fullName
                                },
                                label = { Text(member.fullName) }
                            )
                        }
                    } else if (!isAdmin) {
                        val selfLabel = currentUserName.ifBlank { "Me" }
                        FilterChip(
                            selected = assignedUid == currentUserUid,
                            onClick = {
                                assignedUid = currentUserUid
                                assignedName = selfLabel
                            },
                            label = { Text("Only Me ($selfLabel)") }
                        )
                    }
                }

                OutlinedTextField(
                    value = remarks,
                    onValueChange = { remarks = it },
                    label = { Text("Remarks (vendor, batch, unit, location)") },
                    minLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("stock_remarks_input")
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
                    val cleanDate = dateKey.trim()
                    val cleanName = itemName.trim()
                    val qty = quantityStr.trim().toDoubleOrNull()
                    val price = priceStr.trim().toDoubleOrNull()
                    when {
                        !Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(cleanDate) ->
                            errorText = "Date must use YYYY-MM-DD format."
                        cleanName.length !in 2..140 ->
                            errorText = "Item Name must be 2 to 140 characters."
                        qty == null || qty < 0.0 ->
                            errorText = "Enter a valid non-negative quantity."
                        existing == null && qty <= 0.0 ->
                            errorText = "Initial stock quantity must be greater than 0."
                        price == null || price < 0.0 ->
                            errorText = "Enter a valid non-negative unit price."
                        else -> {
                            onSave(
                                (existing ?: StockItem()).copy(
                                    dateKey = cleanDate,
                                    monthKey = cleanDate.take(7),
                                    itemName = cleanName,
                                    quantity = qty,
                                    initialQuantity = existing?.initialQuantity?.coerceAtLeast(qty + existing.usedQuantity) ?: qty,
                                    price = price,
                                    assignedStaffUid = assignedUid,
                                    assignedStaffName = assignedName,
                                    remarks = remarks.trim()
                                )
                            )
                        }
                    }
                },
                modifier = Modifier
                    .height(48.dp)
                    .testTag("save_stock_item_button")
            ) {
                Text(if (existing == null) "Save Stock" else "Update")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UseStockItemDialog(
    item: StockItem,
    tasks: List<OperationalTask>,
    preselectedTask: OperationalTask?,
    isAdmin: Boolean,
    currentUserUid: String,
    onDismiss: () -> Unit,
    onConfirmUse: (usedQty: Double, dateKey: String, taskId: String, taskTitle: String, remarks: String) -> Unit
) {
    val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    var usedQtyStr by remember(item) { mutableStateOf("1") }
    var dateKey by remember { mutableStateOf(today) }
    var selectedTaskId by remember(preselectedTask) { mutableStateOf(preselectedTask?.id ?: "") }
    var selectedTaskTitle by remember(preselectedTask) { mutableStateOf(preselectedTask?.title ?: "") }
    var remarks by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    val relevantTasks = remember(tasks, isAdmin, currentUserUid, preselectedTask) {
        val openList = tasks.filter {
            it.status != "completed" && (isAdmin || it.assignedStaffUid == currentUserUid || it.assignedStaffUid.isBlank())
        }
        val combined = if (preselectedTask != null && openList.none { it.id == preselectedTask.id }) {
            listOf(preselectedTask) + openList
        } else {
            openList
        }
        combined.take(8)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Use Stock Item", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    item.itemName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    "Available Stock: ${OperationsHelpers.formatStockQty(item.quantity)} • Unit Price: ₹${"%,.2f".format(Locale.US, item.price)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )

                OutlinedTextField(
                    value = usedQtyStr,
                    onValueChange = { usedQtyStr = it; errorText = null },
                    label = { Text("Quantity Used *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("use_stock_quantity_input")
                )

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(1.0, 2.0, 5.0).filter { it <= item.quantity }.forEach { preset ->
                        FilterChip(
                            selected = usedQtyStr == OperationsHelpers.formatStockQty(preset),
                            onClick = { usedQtyStr = OperationsHelpers.formatStockQty(preset); errorText = null },
                            label = { Text(OperationsHelpers.formatStockQty(preset)) }
                        )
                    }
                    FilterChip(
                        selected = usedQtyStr == OperationsHelpers.formatStockQty(item.quantity),
                        onClick = { usedQtyStr = OperationsHelpers.formatStockQty(item.quantity); errorText = null },
                        label = { Text("All (${OperationsHelpers.formatStockQty(item.quantity)})") }
                    )
                }

                val parsedQty = usedQtyStr.trim().toDoubleOrNull()
                if (parsedQty != null && parsedQty > 0.0 && parsedQty <= item.quantity + 1e-6) {
                    val remaining = (item.quantity - parsedQty).coerceAtLeast(0.0)
                    Text(
                        "Remaining after use: ${OperationsHelpers.formatStockQty(remaining)} (Usage value: ₹${"%,.2f".format(Locale.US, parsedQty * item.price)})",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }

                OutlinedTextField(
                    value = dateKey,
                    onValueChange = { dateKey = it; errorText = null },
                    label = { Text("Usage Date (YYYY-MM-DD) *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("use_stock_date_input")
                )

                if (relevantTasks.isNotEmpty()) {
                    Text("Link to Assigned Task (optional):", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FilterChip(
                            selected = selectedTaskId.isBlank(),
                            onClick = {
                                selectedTaskId = ""
                                selectedTaskTitle = ""
                            },
                            label = { Text("General / No Task") }
                        )
                        relevantTasks.forEach { t ->
                            FilterChip(
                                selected = selectedTaskId == t.id,
                                onClick = {
                                    selectedTaskId = t.id
                                    selectedTaskTitle = t.title
                                },
                                label = { Text(t.title.take(26)) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = remarks,
                    onValueChange = { remarks = it },
                    label = { Text("Usage Remarks (site / purpose)") },
                    minLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("use_stock_remarks_input")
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
                    val qty = usedQtyStr.trim().toDoubleOrNull()
                    val cleanDate = dateKey.trim()
                    when {
                        qty == null || qty <= 0.0 ->
                            errorText = "Enter a quantity greater than 0."
                        qty > item.quantity + 1e-6 ->
                            errorText = "Cannot use more than available stock (${OperationsHelpers.formatStockQty(item.quantity)})."
                        !Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(cleanDate) ->
                            errorText = "Usage Date must use YYYY-MM-DD format."
                        else ->
                            onConfirmUse(qty, cleanDate, selectedTaskId, selectedTaskTitle, remarks.trim())
                    }
                },
                modifier = Modifier
                    .height(48.dp)
                    .testTag("confirm_use_stock_button")
            ) {
                Text("Confirm Use")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CompleteTaskWithStockDialog(
    task: OperationalTask,
    stockItems: List<StockItem>,
    existingTaskUsages: List<StockUsageLog>,
    isAdmin: Boolean,
    currentUserUid: String,
    onOpenFullStockRegister: () -> Unit,
    onCompleteTask: (deductions: List<TaskStockDeduction>, dateKey: String, remarks: String) -> Unit,
    onDismiss: () -> Unit
) {
    val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    var dateKey by remember { mutableStateOf(today) }
    var remarks by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    val availableItems = remember(stockItems, isAdmin, currentUserUid) {
        stockItems.filter {
            it.quantity > 0.0 && (isAdmin || it.assignedStaffUid.isBlank() || it.assignedStaffUid == currentUserUid)
        }
    }
    val selectedIds = remember { mutableStateMapOf<String, Boolean>() }
    val qtyInputs = remember { mutableStateMapOf<String, String>() }

    val selectedCount = availableItems.count { selectedIds[it.id] == true }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Complete Task", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            task.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Due ${task.dueDate} ${task.dueTime}" +
                                if (task.assignedStaffName.isNotBlank()) " • ${task.assignedStaffName}" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }

                if (existingTaskUsages.isNotEmpty()) {
                    val alreadyUsedText = existingTaskUsages.joinToString(", ") {
                        "${it.itemName} (-${OperationsHelpers.formatStockQty(it.usedQuantity)})"
                    }
                    Text(
                        "Already used on this task: $alreadyUsedText",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Text(
                    "Stock & Inventory Used for Completing Task (Optional):",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )

                if (availableItems.isEmpty()) {
                    Text(
                        "No available stock items to deduct right now. You can complete without stock or open Stock Register to add items.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    availableItems.forEach { item ->
                        val isChecked = selectedIds[item.id] == true
                        val qtyStr = qtyInputs[item.id] ?: "1"
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isChecked) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Checkbox(
                                        checked = isChecked,
                                        onCheckedChange = { checked ->
                                            selectedIds[item.id] = checked
                                            if (checked && qtyInputs[item.id].isNullOrBlank()) {
                                                qtyInputs[item.id] = if (item.quantity >= 1.0) "1" else OperationsHelpers.formatStockQty(item.quantity)
                                            }
                                            errorText = null
                                        },
                                        modifier = Modifier.testTag("complete_task_stock_check_${item.id}")
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            item.itemName,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            "Avail: ${OperationsHelpers.formatStockQty(item.quantity)} • ₹${"%,.2f".format(Locale.US, item.price)}/unit",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                if (isChecked) {
                                    OutlinedTextField(
                                        value = qtyStr,
                                        onValueChange = {
                                            qtyInputs[item.id] = it
                                            errorText = null
                                        },
                                        label = { Text("Qty Used *") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("complete_task_stock_qty_${item.id}")
                                    )
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        listOf(1.0, 2.0, 5.0).filter { it <= item.quantity }.forEach { preset ->
                                            FilterChip(
                                                selected = qtyStr == OperationsHelpers.formatStockQty(preset),
                                                onClick = {
                                                    qtyInputs[item.id] = OperationsHelpers.formatStockQty(preset)
                                                    errorText = null
                                                },
                                                label = { Text(OperationsHelpers.formatStockQty(preset)) }
                                            )
                                        }
                                        FilterChip(
                                            selected = qtyStr == OperationsHelpers.formatStockQty(item.quantity),
                                            onClick = {
                                                qtyInputs[item.id] = OperationsHelpers.formatStockQty(item.quantity)
                                                errorText = null
                                            },
                                            label = { Text("All (${OperationsHelpers.formatStockQty(item.quantity)})") }
                                        )
                                    }
                                    val parsed = qtyStr.trim().toDoubleOrNull()
                                    if (parsed != null && parsed > 0.0 && parsed <= item.quantity + 1e-6) {
                                        val after = (item.quantity - parsed).coerceAtLeast(0.0)
                                        Text(
                                            "Remaining after completion: ${OperationsHelpers.formatStockQty(after)} • Value: ₹${"%,.2f".format(Locale.US, parsed * item.price)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (selectedCount > 0) {
                    HorizontalDivider()
                    OutlinedTextField(
                        value = dateKey,
                        onValueChange = { dateKey = it; errorText = null },
                        label = { Text("Usage Date (YYYY-MM-DD) *") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("complete_task_stock_date_input")
                    )
                    OutlinedTextField(
                        value = remarks,
                        onValueChange = { remarks = it },
                        label = { Text("Usage / Completion Remarks") },
                        minLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("complete_task_stock_remarks_input")
                    )
                }

                TextButton(
                    onClick = {
                        onDismiss()
                        onOpenFullStockRegister()
                    },
                    modifier = Modifier.testTag("open_stock_register_from_complete")
                ) {
                    Icon(Icons.Default.BusinessCenter, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Open Full Stock & Inventory Register")
                }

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
                    val chosenItems = availableItems.filter { selectedIds[it.id] == true }
                    if (chosenItems.isEmpty()) {
                        onCompleteTask(emptyList(), today, remarks.trim())
                        return@Button
                    }
                    val cleanDate = dateKey.trim()
                    if (!Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(cleanDate)) {
                        errorText = "Usage Date must use YYYY-MM-DD format."
                        return@Button
                    }
                    val built = mutableListOf<TaskStockDeduction>()
                    for (item in chosenItems) {
                        val qty = qtyInputs[item.id]?.trim()?.toDoubleOrNull()
                        if (qty == null || qty <= 0.0) {
                            errorText = "Enter quantity > 0 for '${item.itemName}'."
                            return@Button
                        }
                        if (qty > item.quantity + 1e-6) {
                            errorText = "Cannot use more than available stock for '${item.itemName}' (${OperationsHelpers.formatStockQty(item.quantity)})."
                            return@Button
                        }
                        built.add(
                            TaskStockDeduction(
                                stockItemId = item.id,
                                usedQuantity = qty,
                                remarks = remarks.trim()
                            )
                        )
                    }
                    onCompleteTask(built, cleanDate, remarks.trim())
                },
                modifier = Modifier
                    .height(48.dp)
                    .testTag("confirm_complete_task_button")
            ) {
                Text(
                    if (selectedCount > 0) "Complete & Deduct ($selectedCount)"
                    else "Complete (No Stock)"
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

