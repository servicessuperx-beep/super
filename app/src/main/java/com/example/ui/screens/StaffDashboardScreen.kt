package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import com.example.ui.icons.AccountBalanceWallet
import com.example.ui.icons.AssignmentTurnedIn
import com.example.ui.icons.BusinessCenter
import com.example.ui.icons.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import com.example.ui.icons.DoneAll
import com.example.ui.icons.Fingerprint
import com.example.ui.icons.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import com.example.ui.icons.ReceiptLong
import com.example.ui.icons.Sms
import com.example.ui.icons.SupportAgent
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.example.data.model.AppNotification
import com.example.data.model.AttendanceLog
import com.example.data.model.OperationalTask
import com.example.data.model.ServiceRequest
import com.example.data.model.StaffMember
import com.example.data.model.StockItem
import com.example.data.model.StockUsageLog
import com.example.data.model.TaskStockDeduction
import com.example.data.model.UiState
import com.example.data.model.WorkContact
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.components.UiStateContent
import com.example.util.IstTimeHelper
import com.example.util.NotificationAlertHelper
import com.example.util.OperationsHelpers

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StaffDashboardScreen(
    myStaffProfile: StaffMember?,
    currentUserUid: String,
    currentUserName: String,
    tasksState: UiState<List<OperationalTask>>,
    requestsState: UiState<List<ServiceRequest>>,
    attendanceState: UiState<List<AttendanceLog>>,
    notificationsState: UiState<List<AppNotification>>,
    stockItemsState: UiState<List<StockItem>> = UiState.Success(emptyList()),
    stockUsagesState: UiState<List<StockUsageLog>> = UiState.Success(emptyList()),
    highlightedTaskId: String? = null,
    onClearHighlight: () -> Unit = {},
    onUpdateTaskStatus: (taskId: String, status: String) -> Unit,
    onCompleteTaskWithStock: (taskId: String, deductions: List<TaskStockDeduction>, dateKey: String, remarks: String) -> Unit = { taskId, _, _, _ ->
        onUpdateTaskStatus(taskId, "completed")
    },
    onResolveRequest: (ServiceRequest) -> Unit,
    onMarkNotificationRead: (AppNotification) -> Unit,
    onOpenNotificationsDialog: () -> Unit,
    onOpenAttendance: () -> Unit,
    onOpenSalaryPayslip: () -> Unit = {},
    onOpenExpenditureBook: () -> Unit = {},
    onOpenStockRegister: () -> Unit = {},
    onOpenStockForTask: (OperationalTask) -> Unit = {},
    onOpenTaskInCalendar: (String) -> Unit,
    onFeedbackMessage: (String) -> Unit,
    workContacts: List<WorkContact> = emptyList(),
    onOpenCreateTask: () -> Unit = {}
) {
    val context = LocalContext.current
    val listState = rememberLazyListState()
    var taskFilter by remember { mutableStateOf("open") } // "open", "in_progress", "completed", "created_by_me", "all"
    var completingTask by remember { mutableStateOf<OperationalTask?>(null) }

    val todayKey = remember { IstTimeHelper.formatDateKeyIst() }

    val allTasks = (tasksState as? UiState.Success)?.data ?: emptyList()
    val assignedTasks = remember(allTasks, currentUserUid) {
        allTasks.filter { it.assignedStaffUid == currentUserUid }
    }
    val createdByMeTasks = remember(allTasks, currentUserUid) {
        allTasks.filter { it.createdByUid == currentUserUid }
    }
    val openTasksCount = assignedTasks.count { it.status != "completed" }
    val inProgressCount = assignedTasks.count { it.status == "in_progress" }
    val completedCount = assignedTasks.count { it.status == "completed" }

    val allRequests = (requestsState as? UiState.Success)?.data ?: emptyList()
    val assignedRequests = remember(allRequests, currentUserUid) {
        allRequests.filter { it.assignedStaffUid == currentUserUid && it.status != "resolved" }
    }

    val notifications = (notificationsState as? UiState.Success)?.data ?: emptyList()
    val unreadNotifications = remember(notifications, currentUserUid) {
        notifications.filter { !it.isRead && it.recipientUid == currentUserUid }
    }

    val attendanceLogs = (attendanceState as? UiState.Success)?.data ?: emptyList()
    val todayLogs = remember(attendanceLogs, currentUserUid, todayKey) {
        attendanceLogs.filter { it.staffUid == currentUserUid && it.dateKey == todayKey }
    }
    val myRemarkedLogs = remember(attendanceLogs, currentUserUid) {
        attendanceLogs.filter { it.staffUid == currentUserUid && it.hasAdminRemark() }
    }
    val allStockItems = (stockItemsState as? UiState.Success)?.data ?: emptyList()
    val allStockUsages = (stockUsagesState as? UiState.Success)?.data ?: emptyList()
    val activeShift = todayLogs.firstOrNull { it.status == "checked_in" }

    val filteredTasks = remember(assignedTasks, createdByMeTasks, taskFilter) {
        when (taskFilter) {
            "open" -> assignedTasks.filter { it.status != "completed" }
            "in_progress" -> assignedTasks.filter { it.status == "in_progress" }
            "completed" -> assignedTasks.filter { it.status == "completed" }
            "created_by_me" -> createdByMeTasks
            else -> assignedTasks
        }
    }

    LaunchedEffect(highlightedTaskId, assignedTasks) {
        val targetId = highlightedTaskId?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        val targetTask = assignedTasks.firstOrNull { it.id == targetId } ?: return@LaunchedEffect
        if (targetTask.status == "completed") {
            taskFilter = "all"
        } else if (taskFilter == "completed") {
            taskFilter = "open"
        }
    }

    LaunchedEffect(highlightedTaskId, filteredTasks) {
        val targetId = highlightedTaskId?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        val taskIdx = filteredTasks.indexOfFirst { it.id == targetId }
        if (taskIdx >= 0) {
            // Account for header cards above the task list items
            listState.animateScrollToItem(index = (taskIdx + 4).coerceAtLeast(0))
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .testTag("staff_dashboard_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 84.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Employee Greeting & Shift Status Card
        item(key = "staff_header") {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = myStaffProfile?.fullName?.ifBlank { currentUserName } ?: currentUserName,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = listOfNotNull(
                                    myStaffProfile?.roleTitle?.takeIf { it.isNotBlank() },
                                    myStaffProfile?.department?.takeIf { it.isNotBlank() }
                                ).joinToString(" • ").ifBlank { "Approved Super Service Staff" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                            )
                        }
                        StatusPill(if (activeShift != null) "ON SHIFT" else "OFF DUTY")
                    }

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (activeShift != null) {
                                buildString {
                                    append("Checked in at ${IstTimeHelper.formatTimeSecondsIst(activeShift.checkInTimeMs)}")
                                    if (activeShift.checkInAddress.isNotBlank()) {
                                        append("\nLoc: ${activeShift.checkInAddress}")
                                    }
                                    append("\n${IstTimeHelper.formatLatLng(activeShift.checkInLat, activeShift.checkInLng)}")
                                }
                            } else {
                                "${todayLogs.size} shift check-in(s) logged today ($todayKey IST)"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedButton(
                            onClick = onOpenAttendance,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("dashboard_open_attendance_button")
                        ) {
                            Icon(Icons.Default.Fingerprint, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Attendance")
                        }
                        Button(
                            onClick = onOpenExpenditureBook,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("dashboard_open_expenditure_book_button")
                        ) {
                            Icon(Icons.Default.ReceiptLong, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Expenditure Book")
                        }
                        OutlinedButton(
                            onClick = onOpenSalaryPayslip,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("dashboard_open_salary_payslip_button")
                        ) {
                            Icon(Icons.Default.AccountBalanceWallet, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Salary & Payslip")
                        }
                        OutlinedButton(
                            onClick = onOpenStockRegister,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("dashboard_open_stock_register_button")
                        ) {
                            Icon(Icons.Default.BusinessCenter, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Stock Register")
                        }
                        OutlinedButton(
                            onClick = onOpenCreateTask,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("dashboard_assign_task_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Assign Task")
                        }
                    }
                }
            }
        }

        // 2. KPI Summary Row
        item(key = "kpi_row") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DashboardKpiCard(
                    label = "Open Tasks",
                    value = openTasksCount.toString(),
                    highlight = openTasksCount > 0,
                    modifier = Modifier.weight(1f),
                    onClick = { taskFilter = "open" }
                )
                DashboardKpiCard(
                    label = "In Progress",
                    value = inProgressCount.toString(),
                    highlight = false,
                    modifier = Modifier.weight(1f),
                    onClick = { taskFilter = "in_progress" }
                )
                DashboardKpiCard(
                    label = "Completed",
                    value = completedCount.toString(),
                    highlight = false,
                    modifier = Modifier.weight(1f),
                    onClick = { taskFilter = "completed" }
                )
                DashboardKpiCard(
                    label = "Unread Alerts",
                    value = unreadNotifications.size.toString(),
                    highlight = unreadNotifications.isNotEmpty(),
                    modifier = Modifier.weight(1f),
                    onClick = onOpenNotificationsDialog
                )
            }
        }

        // 2b. Read-only Admin Attendance Remarks Notice for Staff (never editable by Staff)
        if (myRemarkedLogs.isNotEmpty()) {
            val hasFalseFlag = myRemarkedLogs.any { it.isFalseAttendanceFlagged() }
            item(key = "staff_attendance_remarks_notice") {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (hasFalseFlag) {
                            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f)
                        } else {
                            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f)
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("staff_dashboard_attendance_remarks_card")
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(
                                    Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = if (hasFalseFlag) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onTertiaryContainer
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Admin Attendance Remarks (${myRemarkedLogs.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (hasFalseFlag) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                            TextButton(
                                onClick = onOpenAttendance,
                                modifier = Modifier.testTag("staff_dashboard_view_remarks_attendance_btn")
                            ) {
                                Text("View Attendance")
                            }
                        }
                        myRemarkedLogs.take(2).forEach { log ->
                            val catLabel = when (log.remarkCategory) {
                                "false_attendance" -> "False Attendance"
                                "location_mismatch" -> "Location Mismatch"
                                "late_entry" -> "Late Entry"
                                else -> "Admin Note"
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "${log.dateKey} • $catLabel",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (log.isFalseAttendanceFlagged()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                    )
                                    if (log.adminRemarks.isNotBlank()) {
                                        Text(
                                            text = log.adminRemarks,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Unread Notification Strip (mark read clears notification bar & lowers badge count)
        if (unreadNotifications.isNotEmpty()) {
            item(key = "unread_alerts_banner") {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.NotificationsActive,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    "Unread Alerts (${unreadNotifications.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            TextButton(onClick = onOpenNotificationsDialog) {
                                Text("View All")
                            }
                        }
                        unreadNotifications.take(3).forEach { alert ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            alert.title,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            alert.body,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    TextButton(
                                        onClick = { onMarkNotificationRead(alert) },
                                        modifier = Modifier.testTag("dashboard_mark_read_${alert.id}")
                                    ) {
                                        Text("Mark Read")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. Filter Chips for Assigned Tasks
        item(key = "task_filters") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "My Assigned Tasks",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(
                        "open" to "Open ($openTasksCount)",
                        "in_progress" to "In Progress ($inProgressCount)",
                        "completed" to "Completed ($completedCount)",
                        "created_by_me" to "Created by Me (${createdByMeTasks.size})",
                        "all" to "All (${assignedTasks.size})"
                    ).forEach { (key, label) ->
                        FilterChip(
                            selected = taskFilter == key,
                            onClick = { taskFilter = key },
                            label = { Text(label) },
                            modifier = Modifier.testTag("staff_dashboard_filter_$key")
                        )
                    }
                }
            }
        }

        // 5. Assigned Tasks List
        if (tasksState is UiState.Success) {
            if (filteredTasks.isEmpty()) {
                item(key = "empty_tasks") {
                    EmptyStateCard(
                        icon = Icons.Default.AssignmentTurnedIn,
                        title = if (taskFilter == "open") "All Caught Up!" else "No Matching Tasks",
                        subtitle = if (taskFilter == "open") {
                            "You have no open assigned tasks. Completed tasks automatically clear your alert notifications."
                        } else {
                            "Switch filter above or check the Calendar tab for full team schedules."
                        }
                    )
                }
            } else {
                items(filteredTasks, key = { "dash_task_${it.id}" }) { task ->
                    val isHighlighted = !highlightedTaskId.isNullOrBlank() && task.id == highlightedTaskId
                    val linkedUnreadCount = unreadNotifications.count { it.relatedId == task.id }
                    val staffPhone = myStaffProfile?.phone.orEmpty()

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
                            .testTag("staff_dashboard_task_${task.id}")
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (isHighlighted) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.primary,
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            "Assigned Task from Notification",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                    TextButton(onClick = onClearHighlight) { Text("Dismiss") }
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
                                    if (linkedUnreadCount > 0) {
                                        StatusPill("$linkedUnreadCount alert")
                                    }
                                    StatusPill(task.priority)
                                    StatusPill(task.status)
                                }
                            }
                            Text(task.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            val creatorName = workContacts.firstOrNull { it.uid == task.createdByUid }?.displayName
                            val isAssignedToMe = task.assignedStaffUid == currentUserUid
                            if (task.assignedStaffName.isNotBlank() && (!isAssignedToMe || !creatorName.isNullOrBlank())) {
                                val metaLine = buildString {
                                    if (!isAssignedToMe) {
                                        append("Assigned to: ${task.assignedStaffName}")
                                    }
                                    if (!creatorName.isNullOrBlank() && task.createdByUid != currentUserUid) {
                                        if (isNotEmpty()) append(" • ")
                                        append("From: $creatorName")
                                    }
                                }
                                if (metaLine.isNotBlank()) {
                                    Text(
                                        metaLine,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            if (task.description.isNotBlank()) {
                                Text(
                                    task.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            val taskUsages = allStockUsages.filter { it.taskId == task.id }
                            if (taskUsages.isNotEmpty()) {
                                val usedSummary = taskUsages.joinToString(", ") {
                                    "${it.itemName} (-${OperationsHelpers.formatStockQty(it.usedQuantity)})"
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
                                ) {
                                    Text(
                                        "Stock Used: $usedSummary",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(4.dp))
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                val isAssignee = task.assignedStaffUid == currentUserUid
                                if (task.status == "todo") {
                                    OutlinedButton(
                                        onClick = { onUpdateTaskStatus(task.id, "in_progress") },
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("staff_dashboard_start_task_${task.id}")
                                    ) {
                                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Start Work")
                                    }
                                }
                                if (task.status != "completed" && isAssignee) {
                                    Button(
                                        onClick = { completingTask = task },
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("staff_dashboard_complete_task_${task.id}")
                                    ) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null)
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Mark Completed")
                                    }
                                }
                                if (isAssignee) {
                                    OutlinedButton(
                                        onClick = { onOpenStockForTask(task) },
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("staff_dashboard_use_stock_${task.id}")
                                    ) {
                                        Icon(Icons.Default.BusinessCenter, contentDescription = null)
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Use Stock")
                                    }
                                }
                                OutlinedButton(
                                    onClick = {
                                        val smsText = "Super Service Task: ${task.title} | Due: ${task.dueDate} ${task.dueTime} | Status: ${task.status}"
                                        if (!NotificationAlertHelper.openSmsComposer(context, staffPhone, smsText)) {
                                            onFeedbackMessage("No SMS app available")
                                        }
                                    },
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Icon(Icons.Default.Sms, contentDescription = null)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("SMS")
                                }
                                OutlinedButton(
                                    onClick = { onOpenTaskInCalendar(task.id) },
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Icon(Icons.Default.CalendarMonth, contentDescription = null)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Calendar")
                                }
                            }
                        }
                    }
                }
            }
        } else {
            item(key = "tasks_state_holder") {
                UiStateContent(tasksState) { }
            }
        }

        // 6. Assigned Service Requests Section
        if (assignedRequests.isNotEmpty()) {
            item(key = "assigned_requests_header") {
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.SupportAgent, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        "My Assigned Service Requests (${assignedRequests.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            items(assignedRequests, key = { "dash_req_${it.id}" }) { req ->
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("staff_dashboard_request_${req.id}")
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                req.requestType.replace("_", " ").uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                fontWeight = FontWeight.Bold
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                StatusPill(req.priority)
                                StatusPill(req.status)
                            }
                        }
                        Text(req.subject, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "${req.requesterName} (${req.requesterPhone}) • ${req.location}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = { onResolveRequest(req) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("staff_dashboard_resolve_request_${req.id}")
                        ) {
                            Icon(Icons.Default.DoneAll, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Mark Request Resolved")
                        }
                    }
                }
            }
        }
    }

    completingTask?.let { target ->
        CompleteTaskWithStockDialog(
            task = target,
            stockItems = allStockItems,
            existingTaskUsages = allStockUsages.filter { it.taskId == target.id },
            isAdmin = false,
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

@Composable
private fun DashboardKpiCard(
    label: String,
    value: String,
    highlight: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (highlight) {
                MaterialTheme.colorScheme.tertiaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            }
        ),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
