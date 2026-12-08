package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import com.example.ui.icons.Analytics
import com.example.ui.icons.BusinessCenter
import com.example.ui.icons.CalendarToday
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import com.example.ui.icons.Description
import androidx.compose.material.icons.filled.Edit
import com.example.ui.icons.EditCalendar
import com.example.ui.icons.NotificationsActive
import com.example.ui.icons.PictureAsPdf
import androidx.compose.material.icons.filled.PlayArrow
import com.example.ui.icons.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import com.example.ui.icons.Sms
import com.example.ui.icons.TableView
import com.example.ui.icons.TrackChanges
import com.example.ui.icons.Visibility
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
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.AdminCalendarNote
import com.example.data.model.Booking
import com.example.data.model.CompanyProfile
import com.example.data.model.OperationalTask
import com.example.data.model.StaffMember
import com.example.data.model.StockItem
import com.example.data.model.StockUsageLog
import com.example.data.model.TaskFollowUp
import com.example.data.model.TaskStockDeduction
import com.example.data.model.UiState
import com.example.data.model.WorkContact
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.components.UiStateContent
import com.example.util.NotificationAlertHelper
import com.example.util.OdfReportExporter
import com.example.util.OperationsHelpers
import com.example.util.ReportExporter
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TasksAndCalendarScreen(
    tasksState: UiState<List<OperationalTask>>,
    followUpsState: UiState<List<TaskFollowUp>>,
    bookingsState: UiState<List<Booking>>,
    staffList: List<StaffMember>,
    isAdmin: Boolean,
    currentUserUid: String,
    currentUserName: String,
    onCreateTask: (OperationalTask) -> Unit,
    onUpdateTaskStatus: (taskId: String, status: String) -> Unit,
    onCompleteTaskWithStock: (taskId: String, deductions: List<TaskStockDeduction>, dateKey: String, remarks: String) -> Unit = { taskId, _, _, _ ->
        onUpdateTaskStatus(taskId, "completed")
    },
    onUpdateTask: (OperationalTask) -> Unit,
    onDeleteTask: (String) -> Unit,
    onCreateFollowUp: (TaskFollowUp) -> Unit,
    onUpdateFollowUp: (TaskFollowUp) -> Unit,
    onDeleteFollowUp: (String) -> Unit,
    onSendTaskReminder: (OperationalTask) -> Unit = {},
    adminNotesState: UiState<List<AdminCalendarNote>> = UiState.Success(emptyList()),
    onCreateAdminNote: (AdminCalendarNote) -> Unit = {},
    onUpdateAdminNote: (AdminCalendarNote) -> Unit = {},
    onDeleteAdminNote: (String) -> Unit = {},
    stockItemsState: UiState<List<StockItem>> = UiState.Success(emptyList()),
    stockUsagesState: UiState<List<StockUsageLog>> = UiState.Success(emptyList()),
    highlightedTaskId: String? = null,
    onClearHighlight: () -> Unit = {},
    onFeedbackMessage: (String) -> Unit = {},
    companyProfile: CompanyProfile = CompanyProfile(),
    onOpenStockForTask: (OperationalTask) -> Unit = {},
    workContacts: List<WorkContact> = emptyList(),
    initialOpenCreateDialog: Boolean = false,
    onConsumeOpenCreateDialog: () -> Unit = {}
) {
    val context = LocalContext.current
    val taskListState = rememberLazyListState()
    val calendarDates = remember {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val dayFmt = SimpleDateFormat("EEE", Locale.US)
        val numFmt = SimpleDateFormat("dd", Locale.US)
        val cal = Calendar.getInstance()
        (0 until 14).map { offset ->
            val c = cal.clone() as Calendar
            c.add(Calendar.DAY_OF_MONTH, offset)
            Triple(fmt.format(c.time), dayFmt.format(c.time), numFmt.format(c.time))
        }
    }
    val notebookCalendarDates = remember {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val dayFmt = SimpleDateFormat("EEE", Locale.US)
        val numFmt = SimpleDateFormat("dd", Locale.US)
        val cal = Calendar.getInstance()
        (-3..10).map { offset ->
            val c = cal.clone() as Calendar
            c.add(Calendar.DAY_OF_MONTH, offset)
            Triple(fmt.format(c.time), dayFmt.format(c.time), numFmt.format(c.time))
        }
    }
    val todayDateKey = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Calendar.getInstance().time) }

    var selectedSection by remember { mutableIntStateOf(0) } // 0 = Tasks & Calendar, 1 = Follow-Up Directory, 2 = Admin Notebook
    if (!isAdmin && selectedSection == 2) {
        selectedSection = 0
    }
    var selectedDate by remember { mutableStateOf("ALL") }
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<OperationalTask?>(null) }
    var deletingTask by remember { mutableStateOf<OperationalTask?>(null) }

    var followUpSearch by remember { mutableStateOf("") }
    var followUpStatusFilter by remember { mutableStateOf("all") }
    var followUpTargetTask by remember { mutableStateOf<OperationalTask?>(null) }
    var showCreateFollowUpDialog by remember { mutableStateOf(false) }
    var editingFollowUp by remember { mutableStateOf<TaskFollowUp?>(null) }
    var deletingFollowUp by remember { mutableStateOf<TaskFollowUp?>(null) }

    var notebookDateFilter by remember { mutableStateOf("ALL") }
    var notebookTypeFilter by remember { mutableStateOf("all") }
    var notebookSearch by remember { mutableStateOf("") }
    var showCreateAdminNoteDialog by remember { mutableStateOf(false) }
    var editingAdminNote by remember { mutableStateOf<AdminCalendarNote?>(null) }
    var deletingAdminNote by remember { mutableStateOf<AdminCalendarNote?>(null) }
    var showTaskReportDialog by remember { mutableStateOf(false) }
    var completingTask by remember { mutableStateOf<OperationalTask?>(null) }

    val allTasks = (tasksState as? UiState.Success)?.data ?: emptyList()
    val allBookings = (bookingsState as? UiState.Success)?.data ?: emptyList()
    val allFollowUps = (followUpsState as? UiState.Success)?.data ?: emptyList()
    val allAdminNotes = (adminNotesState as? UiState.Success)?.data ?: emptyList()
    val allStockItems = (stockItemsState as? UiState.Success)?.data ?: emptyList()
    val allStockUsages = (stockUsagesState as? UiState.Success)?.data ?: emptyList()

    val assignableTeam = remember(staffList, workContacts, currentUserUid, currentUserName) {
        val byUid = linkedMapOf<String, StaffMember>()
        staffList.filter { it.status == "approved" }.forEach { member ->
            if (member.uid.isNotBlank()) byUid[member.uid] = member
        }
        workContacts
            .filter { it.role == "staff" || it.role == "admin" }
            .forEach { contact ->
                if (contact.uid.isNotBlank() && !byUid.containsKey(contact.uid)) {
                    byUid[contact.uid] = StaffMember(
                        uid = contact.uid,
                        fullName = contact.displayName.ifBlank { contact.email.substringBefore("@") },
                        email = contact.email,
                        phone = contact.phone,
                        roleTitle = contact.roleTitle.ifBlank { if (contact.role == "admin") "System Admin" else "Staff" },
                        department = contact.department,
                        status = "approved"
                    )
                } else if (contact.uid.isNotBlank()) {
                    val existing = byUid[contact.uid]
                    if (existing != null && existing.phone.isBlank() && contact.phone.isNotBlank()) {
                        byUid[contact.uid] = existing.copy(phone = contact.phone)
                    }
                }
            }
        if (currentUserUid.isNotBlank() && !byUid.containsKey(currentUserUid)) {
            byUid[currentUserUid] = StaffMember(
                uid = currentUserUid,
                fullName = currentUserName.ifBlank { "Me" },
                roleTitle = if (isAdmin) "System Admin" else "Staff",
                status = "approved"
            )
        }
        byUid.values.sortedWith(
            compareBy<StaffMember> { it.uid == currentUserUid }
                .thenBy { it.fullName.lowercase() }
        )
    }

    LaunchedEffect(initialOpenCreateDialog) {
        if (initialOpenCreateDialog) {
            selectedSection = 0
            showCreateDialog = true
            onConsumeOpenCreateDialog()
        }
    }

    LaunchedEffect(highlightedTaskId, allTasks) {
        val targetId = highlightedTaskId?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        selectedSection = 0
        selectedDate = "ALL"
        val idx = allTasks.indexOfFirst { it.id == targetId }
        if (idx >= 0) {
            taskListState.animateScrollToItem(idx)
        }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    when {
                        selectedSection == 0 -> showCreateDialog = true
                        selectedSection == 1 -> showCreateFollowUpDialog = true
                        isAdmin && selectedSection == 2 -> showCreateAdminNoteDialog = true
                    }
                },
                modifier = Modifier.testTag("add_task_fab")
            ) {
                Icon(
                    Icons.Default.Add,
                    contentDescription = when (selectedSection) {
                        0 -> "Schedule Task"
                        1 -> "Add Follow-Up"
                        else -> "Add Admin Note"
                    }
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            TabRow(selectedTabIndex = selectedSection) {
                Tab(
                    selected = selectedSection == 0,
                    onClick = { selectedSection = 0 },
                    text = { Text("Calendar (${allTasks.size})") }
                )
                Tab(
                    selected = selectedSection == 1,
                    onClick = { selectedSection = 1 },
                    text = { Text("Follow-Ups (${allFollowUps.size})") },
                    modifier = Modifier.testTag("tab_follow_up_directory")
                )
                if (isAdmin) {
                    Tab(
                        selected = selectedSection == 2,
                        onClick = { selectedSection = 2 },
                        text = { Text("Notebook (${allAdminNotes.size})") },
                        modifier = Modifier.testTag("tab_admin_calendar_notebook")
                    )
                }
            }

            if (selectedSection == 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Task Manager & Calendar", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            "Scheduled tasks, follow-ups & week/month task reports.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    OutlinedButton(
                        onClick = { showTaskReportDialog = true },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("open_task_report_button")
                    ) {
                        Icon(Icons.Default.Analytics, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Task Report")
                    }
                }

                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        FilterChip(
                            selected = selectedDate == "ALL",
                            onClick = { selectedDate = "ALL" },
                            label = { Text("All (${allTasks.size})") }
                        )
                    }
                    items(calendarDates) { (iso, dayName, dayNum) ->
                        val hasItem = allTasks.any { it.dueDate == iso } || allBookings.any { it.scheduledDate == iso }
                        val selected = selectedDate == iso
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                            tonalElevation = 2.dp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { selectedDate = iso }
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = dayName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = dayNum,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                )
                                if (hasItem) {
                                    Box(
                                        modifier = Modifier
                                            .padding(top = 2.dp)
                                            .size(6.dp)
                                            .background(
                                                if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.secondary,
                                                CircleShape
                                            )
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                UiStateContent(tasksState) { tasks ->
                    val filteredTasks = if (selectedDate == "ALL") tasks else tasks.filter { it.dueDate == selectedDate }
                    val dayBookings = if (selectedDate == "ALL") emptyList() else allBookings.filter { it.scheduledDate == selectedDate }

                    if (filteredTasks.isEmpty() && dayBookings.isEmpty()) {
                        EmptyStateCard(
                            icon = Icons.Default.CalendarToday,
                            title = "No Tasks on Schedule",
                            subtitle = "Tap + to create and assign a task on the operations calendar.",
                            modifier = Modifier.padding(16.dp)
                        )
                    } else {
                        LazyColumn(
                            state = taskListState,
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 84.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (dayBookings.isNotEmpty()) {
                                item {
                                    Text(
                                        "Scheduled Bookings on $selectedDate",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                                items(dayBookings, key = { "bk_${it.id}" }) { bk ->
                                    Card(
                                        colors = CardDefaults.cardColors(
                                            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                                        ),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text("${bk.serviceTitle} (${bk.scheduledSlot})", style = MaterialTheme.typography.titleSmall)
                                                Text("${bk.clientName} • ${bk.address}", style = MaterialTheme.typography.bodySmall)
                                            }
                                            StatusPill(bk.status)
                                        }
                                    }
                                }
                            }

                            items(filteredTasks, key = { it.id }) { task ->
                                val assignedStaffPhone = assignableTeam.firstOrNull { it.uid == task.assignedStaffUid }?.phone.orEmpty()
                                val creatorName = when {
                                    task.createdByUid == currentUserUid -> "You"
                                    task.createdByUid.isNotBlank() -> assignableTeam
                                        .firstOrNull { it.uid == task.createdByUid }
                                        ?.fullName
                                        ?.takeIf { it.isNotBlank() } ?: ""
                                    else -> ""
                                }
                                val taskFollowUpCount = allFollowUps.count { it.taskId == task.id }
                                val isHighlighted = !highlightedTaskId.isNullOrBlank() && task.id == highlightedTaskId
                                val canComplete = isAdmin || task.assignedStaffUid == currentUserUid
                                Card(
                                    shape = RoundedCornerShape(16.dp),
                                    border = if (isHighlighted) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (isHighlighted) {
                                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                                        } else {
                                            MaterialTheme.colorScheme.surface
                                        }
                                    ),
                                    elevation = CardDefaults.cardElevation(defaultElevation = if (isHighlighted) 5.dp else 2.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("task_card_${task.id}")
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        if (isHighlighted) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(bottom = 6.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Surface(
                                                    color = MaterialTheme.colorScheme.primary,
                                                    shape = RoundedCornerShape(8.dp)
                                                ) {
                                                    Text(
                                                        "Focused from Notification",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onPrimary,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                    )
                                                }
                                                TextButton(onClick = onClearHighlight) {
                                                    Text("Dismiss")
                                                }
                                            }
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "${task.dueDate} • ${task.dueTime} • ${task.category.replace("_", " ").uppercase()}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.secondary,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                StatusPill(task.priority)
                                                StatusPill(task.status)
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(task.title, style = MaterialTheme.typography.titleMedium)
                                        if (task.description.isNotBlank()) {
                                            Text(
                                                task.description,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (task.assignedStaffName.isNotBlank() || creatorName.isNotBlank()) {
                                            Spacer(modifier = Modifier.height(4.dp))
                                            val assignmentSummary = buildString {
                                                if (task.assignedStaffName.isNotBlank()) {
                                                    append("Assigned to: ${task.assignedStaffName}")
                                                }
                                                if (creatorName.isNotBlank() && task.createdByUid != task.assignedStaffUid) {
                                                    if (isNotEmpty()) append(" • ")
                                                    append("Created by: $creatorName")
                                                }
                                                if (taskFollowUpCount > 0) {
                                                    if (isNotEmpty()) append(" • ")
                                                    append("$taskFollowUpCount Follow-Up(s)")
                                                }
                                            }
                                            Text(
                                                assignmentSummary,
                                                style = MaterialTheme.typography.labelMedium
                                            )
                                        }
                                        val taskStockUsages = allStockUsages.filter { it.taskId == task.id }
                                        if (taskStockUsages.isNotEmpty()) {
                                            Spacer(modifier = Modifier.height(4.dp))
                                            val stockSummary = taskStockUsages.joinToString(", ") {
                                                "${it.itemName} (-${OperationsHelpers.formatStockQty(it.usedQuantity)})"
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                                            ) {
                                                Text(
                                                    "Stock Used: $stockSummary",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                        if (task.status != "completed" && !canComplete) {
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                "Completion restricted to ${task.assignedStaffName.ifBlank { "assigned staff" }} or Admin.",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.error
                                            )
                                        }

                                        Spacer(modifier = Modifier.height(10.dp))
                                        FlowRow(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            if (task.status == "todo") {
                                                OutlinedButton(
                                                    onClick = { onUpdateTaskStatus(task.id, "in_progress") },
                                                    modifier = Modifier.height(48.dp)
                                                ) {
                                                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text("Start")
                                                }
                                            }
                                            if (task.status != "completed") {
                                                Button(
                                                    onClick = { completingTask = task },
                                                    enabled = canComplete,
                                                    modifier = Modifier
                                                        .height(48.dp)
                                                        .testTag("complete_task_${task.id}")
                                                ) {
                                                    Icon(Icons.Default.CheckCircle, contentDescription = null)
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text("Complete")
                                                }
                                            }
                                            if (canComplete) {
                                                OutlinedButton(
                                                    onClick = { onOpenStockForTask(task) },
                                                    modifier = Modifier
                                                        .height(48.dp)
                                                        .testTag("use_stock_for_task_${task.id}")
                                                ) {
                                                    Icon(Icons.Default.BusinessCenter, contentDescription = null)
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text("Use Stock")
                                                }
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    followUpTargetTask = task
                                                    showCreateFollowUpDialog = true
                                                },
                                                modifier = Modifier.height(48.dp).testTag("add_followup_for_${task.id}")
                                            ) {
                                                Icon(Icons.Default.TrackChanges, contentDescription = null)
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Follow-Up")
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    val smsText = "Super Service Task: ${task.title} | Due: ${task.dueDate} ${task.dueTime} | Priority: ${task.priority.uppercase()} | Status: ${task.status}"
                                                    if (!NotificationAlertHelper.openSmsComposer(context, assignedStaffPhone, smsText)) {
                                                        onFeedbackMessage("No SMS app available")
                                                    }
                                                },
                                                modifier = Modifier.height(48.dp).testTag("sms_task_${task.id}")
                                            ) {
                                                Icon(Icons.Default.Sms, contentDescription = null)
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("SMS")
                                            }
                                            if ((isAdmin || task.createdByUid == currentUserUid) &&
                                                task.status != "completed" &&
                                                task.assignedStaffUid.isNotBlank()
                                            ) {
                                                OutlinedButton(
                                                    onClick = { onSendTaskReminder(task) },
                                                    modifier = Modifier
                                                        .height(48.dp)
                                                        .testTag("remind_task_${task.id}")
                                                ) {
                                                    Icon(Icons.Default.NotificationsActive, contentDescription = "Remind Staff")
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text("Remind")
                                                }
                                            }
                                            if (isAdmin) {
                                                OutlinedButton(
                                                    onClick = { editingTask = task },
                                                    modifier = Modifier
                                                        .height(48.dp)
                                                        .testTag("edit_task_${task.id}")
                                                ) {
                                                    Icon(Icons.Default.Edit, contentDescription = "Edit Task")
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text("Edit")
                                                }
                                                IconButton(
                                                    onClick = { deletingTask = task },
                                                    modifier = Modifier.size(48.dp).testTag("delete_task_${task.id}")
                                                ) {
                                                    Icon(
                                                        Icons.Default.Delete,
                                                        contentDescription = "Delete Task",
                                                        tint = MaterialTheme.colorScheme.error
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
            } else if (selectedSection == 1) {
                // Work & Task Follow-Up Directory
                Column(modifier = Modifier.fillMaxSize()) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "All Pending and In-Progress tasks are automatically shifted here and closed when completed.",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                    OutlinedTextField(
                        value = followUpSearch,
                        onValueChange = { followUpSearch = it },
                        placeholder = { Text("Search follow-ups by task, staff, or remarks...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        trailingIcon = {
                            if (followUpSearch.isNotEmpty()) {
                                IconButton(onClick = { followUpSearch = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "all" to "All",
                            "pending" to "Pending",
                            "in_progress" to "In Progress",
                            "escalated" to "Escalated",
                            "closed" to "Closed"
                        ).forEach { (key, label) ->
                            FilterChip(
                                selected = followUpStatusFilter == key,
                                onClick = { followUpStatusFilter = key },
                                label = { Text(label) }
                            )
                        }
                    }

                    UiStateContent(followUpsState) { followUps ->
                        val filtered = remember(followUps, followUpSearch, followUpStatusFilter) {
                            followUps.filter { fu ->
                                val statusOk = followUpStatusFilter == "all" || fu.status == followUpStatusFilter
                                val q = followUpSearch.trim()
                                val queryOk = q.isEmpty() ||
                                    fu.taskTitle.contains(q, ignoreCase = true) ||
                                    fu.staffName.contains(q, ignoreCase = true) ||
                                    fu.remarks.contains(q, ignoreCase = true)
                                statusOk && queryOk
                            }
                        }
                        if (filtered.isEmpty()) {
                            EmptyStateCard(
                                icon = Icons.Default.TrackChanges,
                                title = "No Follow-Up Entries",
                                subtitle = "Tap + or use Follow-Up on any task to log work follow-up calls, site visits, and next follow-up dates.",
                                modifier = Modifier.padding(16.dp)
                            )
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 84.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(filtered, key = { it.id }) { fu ->
                                    Card(
                                        shape = RoundedCornerShape(16.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(fu.taskTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                                StatusPill(fu.status)
                                            }
                                            Text(
                                                "Follow-Up Date: ${fu.followUpDate}${if (fu.nextFollowUpDate.isNotBlank()) "  •  Next Due: ${fu.nextFollowUpDate}" else ""}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.secondary
                                            )
                                            Text(fu.remarks, style = MaterialTheme.typography.bodySmall)
                                            Text(
                                                "Lead: ${fu.staffName}${if (fu.contactPhone.isNotBlank()) " • Ph: ${fu.contactPhone}" else ""}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )

                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                                modifier = Modifier.padding(top = 4.dp)
                                            ) {
                                                if (fu.contactPhone.isNotBlank()) {
                                                    OutlinedButton(
                                                        onClick = {
                                                            if (!NotificationAlertHelper.openDialer(context, fu.contactPhone)) {
                                                                onFeedbackMessage("No dialer app available")
                                                            }
                                                        },
                                                        modifier = Modifier.height(48.dp)
                                                    ) {
                                                        Icon(Icons.Default.Call, contentDescription = null)
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Text("Call")
                                                    }
                                                }
                                                OutlinedButton(
                                                    onClick = {
                                                        val sms = "Super Service Follow-Up (${fu.followUpDate}): ${fu.taskTitle} [${fu.status.uppercase()}] - ${fu.remarks.take(120)}"
                                                        if (!NotificationAlertHelper.openSmsComposer(context, fu.contactPhone, sms)) {
                                                            onFeedbackMessage("No SMS app available")
                                                        }
                                                    },
                                                    modifier = Modifier.height(48.dp).testTag("sms_followup_${fu.id}")
                                                ) {
                                                    Icon(Icons.Default.Sms, contentDescription = null)
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text("SMS")
                                                }
                                                OutlinedButton(
                                                    onClick = { editingFollowUp = fu },
                                                    modifier = Modifier.height(48.dp).testTag("edit_followup_${fu.id}")
                                                ) {
                                                    Icon(Icons.Default.Edit, contentDescription = null)
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text("Edit")
                                                }
                                                if (isAdmin) {
                                                    IconButton(
                                                        onClick = { deletingFollowUp = fu },
                                                        modifier = Modifier.size(48.dp).testTag("delete_followup_${fu.id}")
                                                    ) {
                                                        Icon(Icons.Default.Delete, contentDescription = "Delete Follow-Up", tint = MaterialTheme.colorScheme.error)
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
            } else if (isAdmin && selectedSection == 2) {
                // Admin-Only Calendar Notebook (Meeting & Daily Notes)
                Column(modifier = Modifier.fillMaxSize()) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.EditCalendar,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Admin-Only Calendar Notebook • Meeting & Daily Notes (Hidden from Staff & Guest Portals • Recoverable 60 days in Recycle Bin).",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }

                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item {
                            FilterChip(
                                selected = notebookDateFilter == "ALL",
                                onClick = { notebookDateFilter = "ALL" },
                                label = { Text("All Dates (${allAdminNotes.size})") },
                                modifier = Modifier.testTag("notebook_date_all_chip")
                            )
                        }
                        items(notebookCalendarDates) { (iso, dayName, dayNum) ->
                            val hasNote = allAdminNotes.any { it.dateKey == iso }
                            val selected = notebookDateFilter == iso
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                                tonalElevation = 2.dp,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { notebookDateFilter = iso }
                                    .testTag("notebook_date_$iso")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = if (iso == todayDateKey) "TODAY" else dayName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = dayNum,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                    )
                                    if (hasNote) {
                                        Box(
                                            modifier = Modifier
                                                .padding(top = 2.dp)
                                                .size(6.dp)
                                                .background(
                                                    if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.secondary,
                                                    CircleShape
                                                )
                                        )
                                    }
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = notebookSearch,
                        onValueChange = { notebookSearch = it },
                        placeholder = { Text("Search notes by title, content, date (YYYY-MM-DD), participants...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        trailingIcon = {
                            if (notebookSearch.isNotEmpty()) {
                                IconButton(onClick = { notebookSearch = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                            .testTag("notebook_search_input")
                    )

                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            "all" to "All Notes",
                            "meeting" to "Meeting Notes",
                            "daily_note" to "Daily Notes"
                        ).forEach { (key, label) ->
                            FilterChip(
                                selected = notebookTypeFilter == key,
                                onClick = { notebookTypeFilter = key },
                                label = { Text(label) },
                                modifier = Modifier.testTag("notebook_type_$key")
                            )
                        }
                    }

                    UiStateContent(adminNotesState) { notes ->
                        val filteredNotes = remember(notes, notebookDateFilter, notebookTypeFilter, notebookSearch) {
                            notes.filter { n ->
                                val dateOk = notebookDateFilter == "ALL" || n.dateKey == notebookDateFilter
                                val typeOk = notebookTypeFilter == "all" || n.noteType == notebookTypeFilter
                                val q = notebookSearch.trim()
                                val queryOk = q.isEmpty() ||
                                    n.title.contains(q, ignoreCase = true) ||
                                    n.content.contains(q, ignoreCase = true) ||
                                    n.dateKey.contains(q, ignoreCase = true) ||
                                    n.participants.contains(q, ignoreCase = true) ||
                                    n.location.contains(q, ignoreCase = true)
                                dateOk && typeOk && queryOk
                            }
                        }
                        if (filteredNotes.isEmpty()) {
                            EmptyStateCard(
                                icon = Icons.Default.Description,
                                title = "No Notebook Entries",
                                subtitle = "Tap + to record a confidential Admin meeting note or daily operational note for any calendar date.",
                                modifier = Modifier.padding(16.dp)
                            )
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 84.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(filteredNotes, key = { it.id }) { note ->
                                    val isMeeting = note.noteType == "meeting"
                                    Card(
                                        shape = RoundedCornerShape(16.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("admin_note_card_${note.id}")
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
                                                Row(
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Surface(
                                                        shape = RoundedCornerShape(8.dp),
                                                        color = if (isMeeting) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.tertiaryContainer
                                                    ) {
                                                        Text(
                                                            text = if (isMeeting) "MEETING" else "DAILY NOTE",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            color = if (isMeeting) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onTertiaryContainer,
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                        )
                                                    }
                                                    Text(
                                                        text = note.dateKey + if (note.meetingTime.isNotBlank()) " • ${note.meetingTime}" else "",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = MaterialTheme.colorScheme.secondary
                                                    )
                                                }
                                                StatusPill(note.priority)
                                            }
                                            Text(
                                                text = note.title,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = note.content,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            if (note.participants.isNotBlank()) {
                                                Text(
                                                    text = "Participants: ${note.participants}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            if (note.location.isNotBlank()) {
                                                Text(
                                                    text = "Venue / Ref: ${note.location}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Row(
                                                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                                horizontalArrangement = Arrangement.End,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                OutlinedButton(
                                                    onClick = { editingAdminNote = note },
                                                    modifier = Modifier
                                                        .height(48.dp)
                                                        .testTag("edit_admin_note_${note.id}")
                                                ) {
                                                    Icon(Icons.Default.Edit, contentDescription = "Edit Note")
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text("Edit")
                                                }
                                                Spacer(modifier = Modifier.width(6.dp))
                                                IconButton(
                                                    onClick = { deletingAdminNote = note },
                                                    modifier = Modifier
                                                        .size(48.dp)
                                                        .testTag("delete_admin_note_${note.id}")
                                                ) {
                                                    Icon(
                                                        Icons.Default.Delete,
                                                        contentDescription = "Delete Note",
                                                        tint = MaterialTheme.colorScheme.error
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

    if (showCreateDialog) {
        TaskEditorDialog(
            existingTask = null,
            defaultDate = if (selectedDate == "ALL") calendarDates.first().first else selectedDate,
            staffList = assignableTeam,
            currentUserUid = currentUserUid,
            onDismiss = { showCreateDialog = false },
            onSave = { task ->
                onCreateTask(task)
                showCreateDialog = false
                if (NotificationAlertHelper.prefsFlow.value.autoSmsPromptForTasksAndMessages) {
                    val phone = assignableTeam.firstOrNull { it.uid == task.assignedStaffUid }?.phone.orEmpty()
                    NotificationAlertHelper.openSmsComposer(
                        context = context,
                        phone = phone,
                        messageBody = "Super Service Task Assigned: ${task.title} | Due ${task.dueDate} at ${task.dueTime} (${task.priority.uppercase()})."
                    )
                }
            }
        )
    }

    editingTask?.let { task ->
        TaskEditorDialog(
            existingTask = task,
            defaultDate = task.dueDate,
            staffList = assignableTeam,
            currentUserUid = currentUserUid,
            onDismiss = { editingTask = null },
            onSave = { updated ->
                onUpdateTask(updated)
                editingTask = null
            }
        )
    }

    deletingTask?.let { task ->
        AdminDeleteConfirmDialog(
            title = "Move Task to Recycle Bin?",
            message = "Remove \"${task.title}\" (${task.dueDate}) from the operations calendar? Recoverable in Recycle Bin for 60 days.",
            confirmTag = "confirm_delete_task_button",
            onDismiss = { deletingTask = null },
            onConfirm = {
                onDeleteTask(task.id)
                deletingTask = null
            }
        )
    }

    if (showCreateFollowUpDialog) {
        FollowUpEditorDialog(
            existingFollowUp = null,
            linkedTask = followUpTargetTask,
            tasks = allTasks,
            defaultDate = calendarDates.first().first,
            defaultStaffUid = currentUserUid,
            defaultStaffName = currentUserName.ifBlank { "Operations Desk" },
            onDismiss = {
                showCreateFollowUpDialog = false
                followUpTargetTask = null
            },
            onSave = { fu ->
                onCreateFollowUp(fu)
                showCreateFollowUpDialog = false
                followUpTargetTask = null
                if (NotificationAlertHelper.prefsFlow.value.autoSmsPromptForTasksAndMessages) {
                    NotificationAlertHelper.openSmsComposer(
                        context = context,
                        phone = fu.contactPhone,
                        messageBody = "Super Service Follow-Up (${fu.followUpDate}): ${fu.taskTitle} [${fu.status.uppercase()}] - ${fu.remarks.take(120)}"
                    )
                }
            }
        )
    }

    editingFollowUp?.let { fu ->
        FollowUpEditorDialog(
            existingFollowUp = fu,
            linkedTask = null,
            tasks = allTasks,
            defaultDate = fu.followUpDate,
            defaultStaffUid = fu.staffUid,
            defaultStaffName = fu.staffName,
            onDismiss = { editingFollowUp = null },
            onSave = { updated ->
                onUpdateFollowUp(updated)
                editingFollowUp = null
            }
        )
    }

    deletingFollowUp?.let { fu ->
        AdminDeleteConfirmDialog(
            title = "Move Follow-Up to Recycle Bin?",
            message = "Move follow-up for \"${fu.taskTitle}\" (${fu.followUpDate}) to the 60-day Recycle Bin?",
            confirmTag = "confirm_delete_followup_button",
            onDismiss = { deletingFollowUp = null },
            onConfirm = {
                onDeleteFollowUp(fu.id)
                deletingFollowUp = null
            }
        )
    }

    if (isAdmin && showCreateAdminNoteDialog) {
        AdminCalendarNoteEditorDialog(
            existingNote = null,
            defaultDate = if (notebookDateFilter == "ALL") todayDateKey else notebookDateFilter,
            onDismiss = { showCreateAdminNoteDialog = false },
            onSave = { note ->
                onCreateAdminNote(note)
                showCreateAdminNoteDialog = false
            }
        )
    }

    if (isAdmin) {
        editingAdminNote?.let { note ->
            AdminCalendarNoteEditorDialog(
                existingNote = note,
                defaultDate = note.dateKey.ifBlank { todayDateKey },
                onDismiss = { editingAdminNote = null },
                onSave = { updated ->
                    onUpdateAdminNote(updated)
                    editingAdminNote = null
                }
            )
        }

        deletingAdminNote?.let { note ->
            AdminDeleteConfirmDialog(
                title = "Move Notebook Entry to Recycle Bin?",
                message = "Remove \"${note.title}\" (${note.dateKey}) from the Admin Notebook? You can restore it anytime within 60 days from Recycle Bin.",
                confirmTag = "confirm_delete_admin_note_button",
                onDismiss = { deletingAdminNote = null },
                onConfirm = {
                    onDeleteAdminNote(note.id)
                    deletingAdminNote = null
                }
            )
        }
    }

    if (showTaskReportDialog) {
        TaskPeriodReportDialog(
            tasks = allTasks,
            isAdmin = isAdmin,
            companyProfile = companyProfile,
            onFeedbackMessage = onFeedbackMessage,
            onDismiss = { showTaskReportDialog = false }
        )
    }

    completingTask?.let { target ->
        CompleteTaskWithStockDialog(
            task = target,
            stockItems = allStockItems,
            existingTaskUsages = allStockUsages.filter { it.taskId == target.id },
            isAdmin = isAdmin,
            currentUserUid = currentUserUid,
            onOpenFullStockRegister = { onOpenStockForTask(target) },
            onCompleteTask = { deductions, dateKey, remarks ->
                onCompleteTaskWithStock(target.id, deductions, dateKey, remarks)
                completingTask = null
            },
            onDismiss = { completingTask = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun TaskPeriodReportDialog(
    tasks: List<OperationalTask>,
    isAdmin: Boolean,
    companyProfile: CompanyProfile,
    onFeedbackMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var periodMode by remember { mutableStateOf("week") } // "week" or "month"
    val allBuckets = remember(tasks, periodMode) {
        OperationsHelpers.buildTaskPeriodReports(tasks, periodMode)
    }
    var selectedPeriodKey by remember(periodMode) { mutableStateOf("ALL") }
    var previewPayload by remember { mutableStateOf<ReportPreviewPayload?>(null) }
    val activeBuckets = remember(allBuckets, selectedPeriodKey) {
        if (selectedPeriodKey == "ALL") allBuckets else allBuckets.filter { it.periodKey == selectedPeriodKey }
    }
    val activeTasks = remember(activeBuckets) {
        activeBuckets.flatMap { it.tasks }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = { Text("Task Creation Report (Week / Month)", fontWeight = FontWeight.Bold) },
                        navigationIcon = {
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.testTag("close_task_report_dialog")
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Close Task Report")
                            }
                        }
                    )
                }
            ) { padding ->
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = periodMode == "week",
                                onClick = { periodMode = "week" },
                                label = { Text("Week-Wise") },
                                modifier = Modifier.testTag("task_report_mode_week")
                            )
                            FilterChip(
                                selected = periodMode == "month",
                                onClick = { periodMode = "month" },
                                label = { Text("Month-Wise") },
                                modifier = Modifier.testTag("task_report_mode_month")
                            )
                        }
                    }

                    if (allBuckets.isNotEmpty()) {
                        item {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item {
                                    FilterChip(
                                        selected = selectedPeriodKey == "ALL",
                                        onClick = { selectedPeriodKey = "ALL" },
                                        label = { Text("All (${tasks.size})") }
                                    )
                                }
                                items(allBuckets, key = { it.periodKey }) { bucket ->
                                    FilterChip(
                                        selected = selectedPeriodKey == bucket.periodKey,
                                        onClick = { selectedPeriodKey = bucket.periodKey },
                                        label = { Text("${bucket.periodKey} (${bucket.totalCreated})") }
                                    )
                                }
                            }
                        }
                    }

                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = if (periodMode == "week") "Total Tasks Created — Week-Wise" else "Total Tasks Created — Month-Wise",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Text("Total Created", style = MaterialTheme.typography.labelSmall)
                                        Text("${activeTasks.size}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                    }
                                    Column {
                                        Text("To-Do", style = MaterialTheme.typography.labelSmall)
                                        Text("${activeTasks.count { it.status == "todo" }}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                    }
                                    Column {
                                        Text("In Progress", style = MaterialTheme.typography.labelSmall)
                                        Text("${activeTasks.count { it.status == "in_progress" }}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                    }
                                    Column {
                                        Text("Completed", style = MaterialTheme.typography.labelSmall)
                                        Text("${activeTasks.count { it.status == "completed" }}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                    }
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (isAdmin) {
                                        OutlinedButton(
                                            onClick = {
                                                val pdfRes = ReportExporter.exportTaskReportPdf(
                                                    context = context,
                                                    periodMode = periodMode,
                                                    selectedPeriodKey = selectedPeriodKey,
                                                    buckets = activeBuckets,
                                                    tasks = activeTasks,
                                                    companyProfile = companyProfile
                                                )
                                                val csvFile = ReportExporter.exportTaskReportCsv(
                                                    context = context,
                                                    periodMode = periodMode,
                                                    selectedPeriodKey = selectedPeriodKey,
                                                    buckets = activeBuckets,
                                                    tasks = activeTasks
                                                ).getOrNull()
                                                val odfFile = OdfReportExporter.exportTaskReportOdf(
                                                    context = context,
                                                    periodMode = periodMode,
                                                    selectedPeriodKey = selectedPeriodKey,
                                                    buckets = activeBuckets,
                                                    tasks = activeTasks
                                                ).getOrNull()
                                                pdfRes.onSuccess { pdfFile ->
                                                    val label = if (periodMode == "week") "Week-Wise" else "Month-Wise"
                                                    previewPayload = ReportPreviewPayload(
                                                        title = "Task Creation Report Preview",
                                                        subtitle = "$label • $selectedPeriodKey (${activeTasks.size} tasks)",
                                                        pdfFile = pdfFile,
                                                        csvFile = csvFile,
                                                        odfFile = odfFile,
                                                        shareSubject = "Super Service $label Task Creation Report ($selectedPeriodKey)"
                                                    )
                                                }.onFailure { err ->
                                                    onFeedbackMessage(err.localizedMessage ?: "Preview failed")
                                                }
                                            },
                                            modifier = Modifier.height(48.dp).testTag("preview_task_report_button")
                                        ) {
                                            Icon(Icons.Default.Visibility, contentDescription = null)
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Preview")
                                        }
                                    }
                                    Button(
                                        onClick = {
                                            ReportExporter.exportTaskReportPdf(
                                                context = context,
                                                periodMode = periodMode,
                                                selectedPeriodKey = selectedPeriodKey,
                                                buckets = activeBuckets,
                                                tasks = activeTasks,
                                                companyProfile = companyProfile
                                            ).onSuccess { file ->
                                                ReportExporter.shareExportedFile(context, file, "application/pdf")
                                            }.onFailure { err ->
                                                onFeedbackMessage(err.localizedMessage ?: "PDF export failed")
                                            }
                                        },
                                        modifier = Modifier.height(48.dp).testTag("export_task_report_pdf_button")
                                    ) {
                                        Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("PDF")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            ReportExporter.exportTaskReportCsv(
                                                context = context,
                                                periodMode = periodMode,
                                                selectedPeriodKey = selectedPeriodKey,
                                                buckets = activeBuckets,
                                                tasks = activeTasks
                                            ).onSuccess { file ->
                                                ReportExporter.shareExportedFile(context, file, "text/csv")
                                            }.onFailure { err ->
                                                onFeedbackMessage(err.localizedMessage ?: "CSV export failed")
                                            }
                                        },
                                        modifier = Modifier.height(48.dp).testTag("export_task_report_csv_button")
                                    ) {
                                        Icon(Icons.Default.Share, contentDescription = null)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("CSV")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            OdfReportExporter.exportTaskReportOdf(
                                                context = context,
                                                periodMode = periodMode,
                                                selectedPeriodKey = selectedPeriodKey,
                                                buckets = activeBuckets,
                                                tasks = activeTasks
                                            ).onSuccess { file ->
                                                ReportExporter.shareExportedFile(
                                                    context,
                                                    file,
                                                    OdfReportExporter.ODF_SPREADSHEET_MIME
                                                )
                                            }.onFailure { err ->
                                                onFeedbackMessage(err.localizedMessage ?: "ODF export failed")
                                            }
                                        },
                                        modifier = Modifier.height(48.dp).testTag("export_task_report_odf_button")
                                    ) {
                                        Icon(Icons.Default.TableView, contentDescription = null)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("ODF (.ods)")
                                    }
                                }
                            }
                        }
                    }

                    if (activeBuckets.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Default.Analytics,
                                title = "No Tasks Created Yet",
                                subtitle = "Tasks created on the calendar automatically aggregate week-wise and month-wise here."
                            )
                        }
                    } else {
                        item {
                            Text(
                                text = if (periodMode == "week") "Weekly Task Creation Breakdown" else "Monthly Task Creation Breakdown",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        items(activeBuckets, key = { "b_${it.periodKey}" }) { b ->
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(b.periodLabel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        StatusPill("${b.totalCreated} created")
                                    }
                                    Text(b.dateRangeLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                                    Text(
                                        "To-Do: ${b.todoCount}  •  In Progress: ${b.inProgressCount}  •  Completed: ${b.completedCount}  •  High/Urgent: ${b.urgentHighCount}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        item {
                            Text(
                                text = "Tasks Created (${activeTasks.size})",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        items(activeTasks, key = { "tr_${it.id}_${it.dueDate}" }) { task ->
                            val createdKey = OperationsHelpers.resolveTaskCreationDateKey(task)
                            Card(
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(task.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            "Created: $createdKey  •  Due: ${task.dueDate}  •  ${task.assignedStaffName.ifBlank { "Operations Desk" }}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    StatusPill(task.status)
                                }
                            }
                        }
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
private fun AdminCalendarNoteEditorDialog(
    existingNote: AdminCalendarNote?,
    defaultDate: String,
    onDismiss: () -> Unit,
    onSave: (AdminCalendarNote) -> Unit
) {
    val isEdit = existingNote != null
    var dateKey by remember(existingNote) { mutableStateOf(existingNote?.dateKey ?: defaultDate) }
    var noteType by remember(existingNote) { mutableStateOf(existingNote?.noteType ?: "meeting") }
    var title by remember(existingNote) { mutableStateOf(existingNote?.title ?: "") }
    var content by remember(existingNote) { mutableStateOf(existingNote?.content ?: "") }
    var meetingTime by remember(existingNote) { mutableStateOf(existingNote?.meetingTime ?: "11:00 AM") }
    var participants by remember(existingNote) { mutableStateOf(existingNote?.participants ?: "") }
    var location by remember(existingNote) { mutableStateOf(existingNote?.location ?: "") }
    var priority by remember(existingNote) { mutableStateOf(existingNote?.priority ?: "normal") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isEdit) "Edit Admin Notebook Entry" else "New Calendar Notebook Entry",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Entry Type:", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = noteType == "meeting",
                        onClick = { noteType = "meeting" },
                        label = { Text("Meeting Note") },
                        modifier = Modifier.testTag("note_type_meeting_chip")
                    )
                    FilterChip(
                        selected = noteType == "daily_note",
                        onClick = { noteType = "daily_note" },
                        label = { Text("Daily Note") },
                        modifier = Modifier.testTag("note_type_daily_chip")
                    )
                }
                OutlinedTextField(
                    value = dateKey,
                    onValueChange = { dateKey = it; errorText = null },
                    label = { Text("Calendar Date (YYYY-MM-DD) *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_note_date_input")
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; errorText = null },
                    label = { Text(if (noteType == "meeting") "Meeting Agenda / Subject *" else "Daily Note Title *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_note_title_input")
                )
                if (noteType == "meeting") {
                    OutlinedTextField(
                        value = meetingTime,
                        onValueChange = { meetingTime = it },
                        label = { Text("Meeting Time (e.g., 11:00 AM)") },
                        leadingIcon = { Icon(Icons.Default.Schedule, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_note_time_input")
                    )
                    OutlinedTextField(
                        value = participants,
                        onValueChange = { participants = it },
                        label = { Text("Participants / Client / Staff") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_note_participants_input")
                    )
                    OutlinedTextField(
                        value = location,
                        onValueChange = { location = it },
                        label = { Text("Venue / Office / Online Link") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_note_location_input")
                    )
                }
                Text("Priority:", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("low", "normal", "high", "urgent").forEach { p ->
                        FilterChip(
                            selected = priority == p,
                            onClick = { priority = p },
                            label = { Text(p.uppercase()) }
                        )
                    }
                }
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it; errorText = null },
                    label = { Text("Detailed Minutes / Daily Note *") },
                    minLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_note_content_input")
                )
                if (errorText != null) {
                    Text(errorText ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val d = dateKey.trim()
                    val t = title.trim()
                    val c = content.trim()
                    when {
                        !Regex("""^\d{4}-\d{2}-\d{2}$""").matches(d) -> errorText = "Date must use YYYY-MM-DD format."
                        t.length !in 2..140 -> errorText = "Title must be 2 to 140 characters."
                        c.length !in 2..3000 -> errorText = "Note content must be 2 to 3000 characters."
                        else -> onSave(
                            (existingNote ?: AdminCalendarNote()).copy(
                                dateKey = d,
                                noteType = noteType,
                                title = t,
                                content = c,
                                meetingTime = if (noteType == "meeting") meetingTime.trim() else "",
                                participants = if (noteType == "meeting") participants.trim() else "",
                                location = if (noteType == "meeting") location.trim() else "",
                                priority = priority
                            )
                        )
                    }
                },
                modifier = Modifier
                    .height(48.dp)
                    .testTag("save_admin_note_button")
            ) {
                Text(if (isEdit) "Save Changes" else "Save Note")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FollowUpEditorDialog(
    existingFollowUp: TaskFollowUp?,
    linkedTask: OperationalTask?,
    tasks: List<OperationalTask>,
    defaultDate: String,
    defaultStaffUid: String,
    defaultStaffName: String,
    onDismiss: () -> Unit,
    onSave: (TaskFollowUp) -> Unit
) {
    val isEdit = existingFollowUp != null
    var taskId by remember(existingFollowUp, linkedTask) {
        mutableStateOf(existingFollowUp?.taskId ?: linkedTask?.id ?: "")
    }
    var taskTitle by remember(existingFollowUp, linkedTask) {
        mutableStateOf(existingFollowUp?.taskTitle ?: linkedTask?.title ?: "")
    }
    var followUpDate by remember(existingFollowUp) {
        mutableStateOf(existingFollowUp?.followUpDate ?: defaultDate)
    }
    var nextFollowUpDate by remember(existingFollowUp) {
        mutableStateOf(existingFollowUp?.nextFollowUpDate ?: "")
    }
    var status by remember(existingFollowUp) {
        mutableStateOf(existingFollowUp?.status ?: "in_progress")
    }
    var remarks by remember(existingFollowUp) {
        mutableStateOf(existingFollowUp?.remarks ?: "")
    }
    var staffName by remember(existingFollowUp, linkedTask) {
        mutableStateOf(existingFollowUp?.staffName ?: linkedTask?.assignedStaffName ?: defaultStaffName)
    }
    var contactPhone by remember(existingFollowUp) {
        mutableStateOf(existingFollowUp?.contactPhone ?: "")
    }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isEdit) "Edit Task Follow-Up" else "Log Work / Task Follow-Up",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!isEdit && linkedTask == null && tasks.isNotEmpty()) {
                    Text("Link Existing Task (optional):", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        tasks.take(6).forEach { t ->
                            FilterChip(
                                selected = taskId == t.id,
                                onClick = {
                                    taskId = t.id
                                    taskTitle = t.title
                                    if (t.assignedStaffName.isNotBlank()) staffName = t.assignedStaffName
                                },
                                label = { Text(t.title.take(22)) }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = taskTitle,
                    onValueChange = { taskTitle = it; errorText = null },
                    label = { Text("Work / Task Title *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("followup_task_title_input")
                )
                OutlinedTextField(
                    value = followUpDate,
                    onValueChange = { followUpDate = it; errorText = null },
                    label = { Text("Follow-Up Date (YYYY-MM-DD) *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = nextFollowUpDate,
                    onValueChange = { nextFollowUpDate = it },
                    label = { Text("Next Follow-Up Date (YYYY-MM-DD, optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Follow-Up Status:", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("pending", "in_progress", "escalated", "closed").forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(st.replace("_", " ").uppercase()) }
                        )
                    }
                }
                OutlinedTextField(
                    value = staffName,
                    onValueChange = { staffName = it },
                    label = { Text("Follow-Up Lead Staff") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = contactPhone,
                    onValueChange = { contactPhone = it },
                    label = { Text("Contact Phone (for Call / SMS)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = remarks,
                    onValueChange = { remarks = it; errorText = null },
                    label = { Text("Follow-Up Remarks / Progress Notes *") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("followup_remarks_input")
                )
                if (errorText != null) {
                    Text(errorText ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val t = taskTitle.trim()
                    val d = followUpDate.trim()
                    val r = remarks.trim()
                    when {
                        t.length !in 2..120 -> errorText = "Enter a valid work / task title."
                        d.length != 10 -> errorText = "Follow-up date must be YYYY-MM-DD."
                        r.length < 3 -> errorText = "Enter follow-up remarks."
                        else -> onSave(
                            (existingFollowUp ?: TaskFollowUp()).copy(
                                taskId = taskId,
                                taskTitle = t,
                                followUpDate = d,
                                nextFollowUpDate = nextFollowUpDate.trim(),
                                status = status,
                                remarks = r,
                                staffUid = existingFollowUp?.staffUid?.ifBlank { defaultStaffUid } ?: defaultStaffUid,
                                staffName = staffName.trim().ifBlank { defaultStaffName },
                                contactPhone = contactPhone.trim()
                            )
                        )
                    }
                },
                modifier = Modifier.height(48.dp).testTag("save_followup_button")
            ) {
                Text(if (isEdit) "Save Changes" else "Log Follow-Up")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TaskEditorDialog(
    existingTask: OperationalTask?,
    defaultDate: String,
    staffList: List<StaffMember>,
    currentUserUid: String = "",
    onDismiss: () -> Unit,
    onSave: (OperationalTask) -> Unit
) {
    val isEdit = existingTask != null
    var title by remember(existingTask) { mutableStateOf(existingTask?.title ?: "") }
    var description by remember(existingTask) { mutableStateOf(existingTask?.description ?: "") }
    var category by remember(existingTask) { mutableStateOf(existingTask?.category ?: "debt_recovery") }
    var priority by remember(existingTask) { mutableStateOf(existingTask?.priority ?: "high") }
    var status by remember(existingTask) { mutableStateOf(existingTask?.status ?: "todo") }
    var dueDate by remember(existingTask) { mutableStateOf(existingTask?.dueDate ?: defaultDate) }
    var dueTime by remember(existingTask) { mutableStateOf(existingTask?.dueTime ?: "10:30 AM") }
    var selectedStaff by remember(existingTask, staffList) {
        mutableStateOf(
            if (existingTask != null) {
                staffList.firstOrNull { it.uid == existingTask.assignedStaffUid }
            } else {
                staffList.firstOrNull { it.uid != currentUserUid } ?: staffList.firstOrNull()
            }
        )
    }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isEdit) "Edit Task Details" else "Create Calendar Task",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; errorText = null },
                    label = { Text("Task Title *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("task_title_input")
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Instructions / Notes") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = dueDate,
                    onValueChange = { dueDate = it; errorText = null },
                    label = { Text("Due Date (YYYY-MM-DD) *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = dueTime,
                    onValueChange = { dueTime = it; errorText = null },
                    label = { Text("Due Time *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Category:", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("debt_recovery", "facility", "billing", "admin").forEach { c ->
                        FilterChip(
                            selected = category == c,
                            onClick = { category = c },
                            label = { Text(c.replace("_", " ")) }
                        )
                    }
                }
                Text("Priority:", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("low", "medium", "high", "urgent").forEach { p ->
                        FilterChip(
                            selected = priority == p,
                            onClick = { priority = p },
                            label = { Text(p.uppercase()) }
                        )
                    }
                }
                if (isEdit) {
                    Text("Status:", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("todo", "in_progress", "completed").forEach { st ->
                            FilterChip(
                                selected = status == st,
                                onClick = { status = st },
                                label = { Text(st.replace("_", " ").uppercase()) }
                            )
                        }
                    }
                }
                if (staffList.isNotEmpty()) {
                    Text("Assign Staff / Colleague:", style = MaterialTheme.typography.labelMedium)
                    Text(
                        "Assign this task to any fellow approved staff member, Admin, or yourself.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        staffList.forEach { s ->
                            val chipLabel = if (currentUserUid.isNotBlank() && s.uid == currentUserUid) {
                                "${s.fullName} (Self)"
                            } else {
                                s.fullName
                            }
                            FilterChip(
                                selected = selectedStaff?.uid == s.uid,
                                onClick = { selectedStaff = s },
                                label = { Text(chipLabel) },
                                modifier = Modifier.testTag("assign_staff_chip_${s.uid}")
                            )
                        }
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
                    val t = title.trim()
                    val d = dueDate.trim()
                    val tm = dueTime.trim()
                    when {
                        t.length !in 3..120 -> errorText = "Title must be 3 to 120 characters."
                        d.length != 10 -> errorText = "Date must use YYYY-MM-DD format."
                        tm.length !in 3..20 -> errorText = "Due time must be 3 to 20 characters."
                        else -> onSave(
                            (existingTask ?: OperationalTask()).copy(
                                title = t,
                                description = description.trim(),
                                category = category,
                                priority = priority,
                                status = status,
                                dueDate = d,
                                dueTime = tm,
                                assignedStaffUid = selectedStaff?.uid ?: existingTask?.assignedStaffUid ?: "",
                                assignedStaffName = selectedStaff?.fullName ?: existingTask?.assignedStaffName ?: "Operations Desk"
                            )
                        )
                    }
                },
                modifier = Modifier
                    .height(48.dp)
                    .testTag("confirm_create_task_button")
            ) {
                Text(if (isEdit) "Save Changes" else "Schedule Task")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
