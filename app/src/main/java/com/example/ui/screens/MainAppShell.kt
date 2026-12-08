package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import com.example.ui.icons.Logout
import com.example.ui.icons.AccountBalanceWallet
import com.example.ui.icons.Analytics
import com.example.ui.icons.AssignmentTurnedIn
import com.example.ui.icons.Badge
import com.example.ui.icons.BusinessCenter
import com.example.ui.icons.CalendarMonth
import com.example.ui.icons.Campaign
import com.example.ui.icons.Dashboard
import com.example.ui.icons.Description
import com.example.ui.icons.Forum
import com.example.ui.icons.HomeRepairService
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import com.example.ui.icons.MusicNote
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import com.example.ui.icons.ReceiptLong
import com.example.ui.icons.RestoreFromTrash
import androidx.compose.material.icons.filled.Share
import com.example.ui.icons.SupportAgent
import com.example.ui.icons.SwapHoriz
import com.example.ui.icons.SystemUpdate
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.NotificationDeepLink
import com.example.R
import com.example.data.model.CompanyInfo
import com.example.data.model.OperationalTask
import com.example.data.model.PortalMode
import com.example.data.model.UiState
import com.example.ui.viewmodel.SuperServiceViewModel
import com.example.util.NotificationAlertHelper
import com.example.worker.TaskAlertBackgroundWorker

private data class NavTab(
    val id: String,
    val label: String,
    val icon: ImageVector
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainAppShell(
    viewModel: SuperServiceViewModel,
    portalMode: PortalMode,
    deepLink: NotificationDeepLink? = null,
    onConsumeDeepLink: () -> Unit = {},
    onSwitchWorkspace: (() -> Unit)?,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val servicesState by viewModel.servicesState.collectAsStateWithLifecycle()
    val serviceSubCategoriesState by viewModel.serviceSubCategoriesState.collectAsStateWithLifecycle()
    val bookingsState by viewModel.bookingsState.collectAsStateWithLifecycle()
    val requestsState by viewModel.serviceRequestsState.collectAsStateWithLifecycle()
    val feedbackState by viewModel.feedbackState.collectAsStateWithLifecycle()
    val staffState by viewModel.allStaffState.collectAsStateWithLifecycle()
    val clientsState by viewModel.clientsState.collectAsStateWithLifecycle()
    val departmentsState by viewModel.departmentsState.collectAsStateWithLifecycle()
    val myStaffState by viewModel.myStaffProfile.collectAsStateWithLifecycle()
    val attendanceState by viewModel.attendanceState.collectAsStateWithLifecycle()
    val tasksState by viewModel.tasksState.collectAsStateWithLifecycle()
    val debtCasesState by viewModel.debtCasesState.collectAsStateWithLifecycle()
    val invoicesState by viewModel.invoicesState.collectAsStateWithLifecycle()
    val messagesState by viewModel.messagesState.collectAsStateWithLifecycle()
    val notificationsState by viewModel.notificationsState.collectAsStateWithLifecycle()
    val workContactsState by viewModel.workContactsState.collectAsStateWithLifecycle()
    val internalMessagesState by viewModel.internalMessagesState.collectAsStateWithLifecycle()
    val recycleBinState by viewModel.recycleBinState.collectAsStateWithLifecycle()
    val companyProfile by viewModel.companyProfileState.collectAsStateWithLifecycle()
    val appReleaseConfig by viewModel.appReleaseState.collectAsStateWithLifecycle()
    val taskFollowUpsState by viewModel.taskFollowUpsState.collectAsStateWithLifecycle()
    val officialDocumentsState by viewModel.officialDocumentsState.collectAsStateWithLifecycle()
    val expendituresState by viewModel.expendituresState.collectAsStateWithLifecycle()
    val serviceSuggestionsState by viewModel.serviceSuggestionsState.collectAsStateWithLifecycle()
    val broadcastNotificationsState by viewModel.broadcastNotificationsState.collectAsStateWithLifecycle()
    val adminCalendarNotesState by viewModel.adminCalendarNotesState.collectAsStateWithLifecycle()
    val staffSalariesState by viewModel.staffSalariesState.collectAsStateWithLifecycle()
    val paidHolidaysState by viewModel.paidHolidaysState.collectAsStateWithLifecycle()
    val stockItemsState by viewModel.stockItemsState.collectAsStateWithLifecycle()
    val stockUsagesState by viewModel.stockUsagesState.collectAsStateWithLifecycle()
    val contractsState by viewModel.contractsState.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            NotificationAlertHelper.syncScreenOffMonitorService(context)
        }
    }
    var requestedNotifPermThisSession by remember { mutableStateOf(false) }

    LaunchedEffect(portalMode) {
        viewModel.setActivePortalMode(portalMode)
        NotificationAlertHelper.setActivePortalMode(context, portalMode.name)
        NotificationAlertHelper.syncScreenOffMonitorService(context)
        if (!requestedNotifPermThisSession &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !NotificationAlertHelper.hasNotificationPermission(context)
        ) {
            requestedNotifPermThisSession = true
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(actionMessage) {
        val msg = actionMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
        }
    }

    // Real-time mobile alert sound triggers for new Tasks and Messages (Admin/Staff portals only; Guest User receives personal notifications + broadcasts only)
    val seenTaskIds = remember { mutableSetOf<String>() }
    var tasksInitialized by remember { mutableStateOf(false) }
    LaunchedEffect(tasksState, notificationsState, portalMode) {
        if (portalMode == PortalMode.GUEST_USER) return@LaunchedEffect
        val list = (tasksState as? UiState.Success)?.data ?: return@LaunchedEffect
        val currentNotifs = (notificationsState as? UiState.Success)?.data ?: emptyList()

        // Remove notification bar alerts whenever a task is completed, schedule due reminders, and notify pending assigned tasks
        list.forEach { t ->
            TaskAlertBackgroundWorker.scheduleTaskDueReminder(context, t)
            if (t.status == "completed") {
                val relatedNotifIds = currentNotifs.filter { it.relatedId == t.id }.map { it.id }
                NotificationAlertHelper.cancelTaskNotifications(context, t.id, relatedNotifIds)
            } else if (t.assignedStaffUid == viewModel.currentUserId &&
                NotificationAlertHelper.shouldFirePendingTaskReminder(context, t)
            ) {
                NotificationAlertHelper.showTaskNotification(
                    context = context,
                    title = "Pending Task Reminder: ${t.title}",
                    body = NotificationAlertHelper.formatPendingTaskReminderBody(t),
                    notificationId = NotificationAlertHelper.notificationIdForTask("rem_${t.id}"),
                    taskId = t.id
                )
            }
        }

        if (!tasksInitialized) {
            list.forEach {
                seenTaskIds.add(it.id)
                NotificationAlertHelper.markBgNotified(context, "bg_task_${it.id}")
            }
            tasksInitialized = true
        } else {
            val newTasks = list.filter {
                seenTaskIds.add(it.id) &&
                    it.createdByUid != viewModel.currentUserId &&
                    it.status != "completed" &&
                    NotificationAlertHelper.tryMarkAlerted(context, "bg_task_${it.id}")
            }
            newTasks.forEach { t ->
                NotificationAlertHelper.showTaskNotification(
                    context = context,
                    title = "New Task: ${t.title}",
                    body = "Due ${t.dueDate} at ${t.dueTime} (${t.priority.uppercase()})",
                    notificationId = NotificationAlertHelper.notificationIdForTask(t.id),
                    taskId = t.id
                )
            }
        }
    }

    val seenInternalMsgIds = remember { mutableSetOf<String>() }
    var internalMsgsInitialized by remember { mutableStateOf(false) }
    LaunchedEffect(internalMessagesState, portalMode) {
        if (portalMode == PortalMode.GUEST_USER) return@LaunchedEffect
        val list = (internalMessagesState as? UiState.Success)?.data ?: return@LaunchedEffect
        if (!internalMsgsInitialized) {
            list.forEach {
                seenInternalMsgIds.add(it.id)
                NotificationAlertHelper.markBgNotified(context, "msg_${it.id}")
            }
            internalMsgsInitialized = true
        } else {
            val incomingMsgs = list.filter {
                seenInternalMsgIds.add(it.id) &&
                    it.recipientUid == viewModel.currentUserId &&
                    !it.isRead &&
                    NotificationAlertHelper.tryMarkAlerted(context, "msg_${it.id}")
            }
            incomingMsgs.forEach { m ->
                NotificationAlertHelper.showMessageNotification(
                    context = context,
                    title = "Message from ${m.senderName}",
                    body = m.body,
                    notificationId = m.id.hashCode(),
                    targetRoute = NotificationAlertHelper.ROUTE_COMMS,
                    targetId = m.id
                )
            }
        }
    }

    val seenRequestIds = remember { mutableSetOf<String>() }
    var requestsInitialized by remember { mutableStateOf(false) }
    LaunchedEffect(requestsState, notificationsState, portalMode) {
        val list = (requestsState as? UiState.Success)?.data ?: return@LaunchedEffect
        val currentNotifs = (notificationsState as? UiState.Success)?.data ?: emptyList()

        list.forEach { req ->
            if (req.status == "resolved") {
                val relatedNotifIds = currentNotifs.filter { it.relatedId == req.id }.map { it.id }
                NotificationAlertHelper.cancelRequestNotifications(context, req.id, relatedNotifIds)
            }
        }

        if (!requestsInitialized) {
            list.forEach {
                val key = "bg_req_${it.id}_${it.status}"
                seenRequestIds.add("${it.id}_${it.status}")
                NotificationAlertHelper.markBgNotified(context, key)
            }
            requestsInitialized = true
        } else if (portalMode == PortalMode.ADMIN || portalMode == PortalMode.STAFF) {
            val incomingReqs = list.filter { req ->
                val stateKey = "${req.id}_${req.status}"
                seenRequestIds.add(stateKey) &&
                    req.status != "resolved" &&
                    req.requesterUid != viewModel.currentUserId &&
                    (portalMode == PortalMode.ADMIN || req.assignedStaffUid == viewModel.currentUserId || req.status == "new") &&
                    NotificationAlertHelper.tryMarkAlerted(context, "bg_req_$stateKey")
            }
            val unreadTotal = currentNotifs.count { !it.isRead }
            incomingReqs.forEach { req ->
                NotificationAlertHelper.showRequestNotification(
                    context = context,
                    title = "Service Request: ${req.subject}",
                    body = "${req.requesterName} • ${req.priority.uppercase()} • ${req.location}",
                    notificationId = NotificationAlertHelper.notificationIdForRequest(req.id),
                    requestId = req.id,
                    unreadCount = unreadTotal
                )
            }
        }
    }

    val seenNotifIds = remember { mutableSetOf<String>() }
    var notifsInitialized by remember { mutableStateOf(false) }
    LaunchedEffect(notificationsState, tasksState, requestsState) {
        val list = (notificationsState as? UiState.Success)?.data ?: return@LaunchedEffect
        val completedTaskIds = ((tasksState as? UiState.Success)?.data ?: emptyList())
            .filter { it.status == "completed" }.map { it.id }.toSet()
        val resolvedReqIds = ((requestsState as? UiState.Success)?.data ?: emptyList())
            .filter { it.status == "resolved" }.map { it.id }.toSet()

        list.forEach { alert ->
            val linkedDone = (alert.type == "task_alert" && alert.relatedId in completedTaskIds) ||
                (alert.type == "request_update" && alert.relatedId in resolvedReqIds)
            if (alert.isRead || linkedDone) {
                NotificationAlertHelper.cancelNotificationForRecord(context, alert)
            }
        }
        val unreadTotal = list.count { !it.isRead }
        if (!notifsInitialized) {
            list.forEach {
                seenNotifIds.add(it.id)
                NotificationAlertHelper.markBgNotified(context, "notif_${it.id}")
            }
            notifsInitialized = true
        } else {
            val incomingAlerts = list.filter { n ->
                seenNotifIds.add(n.id) && !n.isRead &&
                    !(n.type == "task_alert" && n.relatedId in completedTaskIds) &&
                    !(n.type == "request_update" && n.relatedId in resolvedReqIds) &&
                    NotificationAlertHelper.tryMarkAlerted(context, "notif_${n.id}")
            }
            incomingAlerts.forEach { n ->
                NotificationAlertHelper.showNotificationForRecord(context, n, unreadTotal)
                if (portalMode == PortalMode.ADMIN && n.type == "attendance_alert") {
                    scope.launch {
                        snackbarHostState.showSnackbar("${n.title} — ${n.body}")
                    }
                }
            }
        }
    }

    val isPrivileged = portalMode == PortalMode.ADMIN || portalMode == PortalMode.STAFF
    val tabs = remember(portalMode) {
        when (portalMode) {
            PortalMode.ADMIN -> listOf(
                NavTab("catalog", "Catalog", Icons.Default.HomeRepairService),
                NavTab("requests", "Requests", Icons.Default.SupportAgent),
                NavTab("staff", "Staff/Clients", Icons.Default.Badge),
                NavTab("tasks", "Calendar", Icons.Default.CalendarMonth),
                NavTab("finance", "Debt/Bill", Icons.Default.AccountBalanceWallet),
                NavTab("analytics", "Reports", Icons.Default.Analytics)
            )
            PortalMode.STAFF -> listOf(
                NavTab("dashboard", "My Desk", Icons.Default.Dashboard),
                NavTab("requests", "Requests", Icons.Default.SupportAgent),
                NavTab("staff", "Attendance", Icons.Default.Badge),
                NavTab("tasks", "Tasks", Icons.Default.CalendarMonth),
                NavTab("catalog", "Catalog", Icons.Default.HomeRepairService),
                NavTab("finance", "Billing", Icons.Default.AccountBalanceWallet),
                NavTab("analytics", "Reports", Icons.Default.Analytics)
            )
            PortalMode.GUEST_USER -> listOf(
                NavTab("catalog", "Catalog", Icons.Default.HomeRepairService),
                NavTab("requests", "Requests", Icons.Default.SupportAgent),
                NavTab("client", "Guest Hub", Icons.Default.Person),
                NavTab("finance", "Billing", Icons.Default.AccountBalanceWallet)
            )
        }
    }

    var currentTabId by remember(portalMode) { mutableStateOf(tabs.first().id) }
    var highlightedTaskId by remember { mutableStateOf<String?>(null) }
    var highlightedRequestId by remember { mutableStateOf<String?>(null) }
    var requestedStaffSectionTab by remember { mutableStateOf<String?>(null) }
    var showCompanyInfo by remember { mutableStateOf(false) }
    var showAlertTunesDialog by remember { mutableStateOf(false) }
    var showInternalCommsDialog by remember { mutableStateOf(false) }
    var commsTargetUid by remember { mutableStateOf<String?>(null) }
    var showRecycleBinDialog by remember { mutableStateOf(false) }
    var showOfficialDocsDialog by remember { mutableStateOf(false) }
    var showExpenditureBookDialog by remember { mutableStateOf(false) }
    var showStockInventoryDialog by remember { mutableStateOf(false) }
    var stockPrefillTask by remember { mutableStateOf<OperationalTask?>(null) }
    var showBroadcastDialog by remember { mutableStateOf(false) }
    var showAppUpdatesDialog by remember { mutableStateOf(false) }
    var showShareAppDialog by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    val hasAppUpdate = appReleaseConfig.latestVersionCode > BuildConfig.VERSION_CODE

    fun routeFromNotification(
        targetRoute: String,
        targetId: String,
        docId: String,
        isBroadcastHint: Boolean? = null
    ) {
        if (docId.isNotBlank()) {
            val matchingAlert = ((notificationsState as? UiState.Success)?.data ?: emptyList())
                .firstOrNull { it.id == docId }
            if (matchingAlert != null) {
                NotificationAlertHelper.cancelNotificationForRecord(context, matchingAlert)
            } else {
                NotificationAlertHelper.cancelNotificationByDocId(context, docId)
            }
            viewModel.markNotificationRead(docId, isBroadcastHint)
        }
        if (targetRoute == NotificationAlertHelper.ROUTE_COMMS) {
            showInternalCommsDialog = true
        } else if (targetRoute == NotificationAlertHelper.ROUTE_NOTIFICATIONS) {
            showAlertTunesDialog = true
        } else {
            val destinationTab = when (targetRoute) {
                NotificationAlertHelper.ROUTE_TASKS -> when {
                    portalMode == PortalMode.STAFF && tabs.any { it.id == "dashboard" } -> {
                        val allTasks = (tasksState as? UiState.Success)?.data ?: emptyList()
                        val targetTask = allTasks.firstOrNull { it.id == targetId }
                        if (targetTask == null || targetTask.assignedStaffUid == viewModel.currentUserId) {
                            "dashboard"
                        } else {
                            "tasks"
                        }
                    }
                    tabs.any { it.id == "tasks" } -> "tasks"
                    else -> tabs.first().id
                }
                NotificationAlertHelper.ROUTE_FINANCE -> if (tabs.any { it.id == "finance" }) "finance" else tabs.first().id
                NotificationAlertHelper.ROUTE_CATALOG -> if (tabs.any { it.id == "catalog" }) "catalog" else tabs.first().id
                NotificationAlertHelper.ROUTE_REQUESTS -> if (tabs.any { it.id == "requests" }) "requests" else tabs.first().id
                NotificationAlertHelper.ROUTE_STAFF -> if (tabs.any { it.id == "staff" }) "staff" else tabs.first().id
                NotificationAlertHelper.ROUTE_CONTRACTS -> if (portalMode == PortalMode.ADMIN) "contracts" else tabs.first().id
                NotificationAlertHelper.ROUTE_CLIENT_HUB -> when {
                    tabs.any { it.id == "client" } -> "client"
                    tabs.any { it.id == "staff" } -> "staff"
                    else -> tabs.first().id
                }
                else -> if (tabs.any { it.id == "tasks" }) "tasks" else tabs.first().id
            }
            val matchingAlert = if (docId.isNotBlank()) {
                ((notificationsState as? UiState.Success)?.data ?: emptyList())
                    .firstOrNull { it.id == docId }
            } else {
                null
            }
            currentTabId = destinationTab
            if (targetRoute == NotificationAlertHelper.ROUTE_TASKS && targetId.isNotBlank()) {
                highlightedTaskId = targetId
            } else if (targetRoute == NotificationAlertHelper.ROUTE_REQUESTS && targetId.isNotBlank()) {
                highlightedRequestId = targetId
            } else if (targetRoute == NotificationAlertHelper.ROUTE_STAFF &&
                (matchingAlert?.type == "attendance_alert" || targetId.startsWith("gps:"))
            ) {
                requestedStaffSectionTab = "gps"
            }
        }
    }

    LaunchedEffect(deepLink?.eventToken) {
        val link = deepLink ?: return@LaunchedEffect
        routeFromNotification(
            targetRoute = link.targetRoute,
            targetId = link.targetId,
            docId = link.notificationDocId,
            isBroadcastHint = link.isBroadcast
        )
        onConsumeDeepLink()
    }

    if (currentTabId != tabs.first().id) {
        BackHandler { currentTabId = tabs.first().id }
    }

    val unreadAlerts = ((notificationsState as? UiState.Success)?.data ?: emptyList()).count { !it.isRead }
    val unreadInternalMsgs = ((internalMessagesState as? UiState.Success)?.data ?: emptyList()).count {
        it.recipientUid == viewModel.currentUserId && !it.isRead
    }
    val recycleBinCount = ((recycleBinState as? UiState.Success)?.data ?: emptyList()).size
    val staffList = (staffState as? UiState.Success)?.data ?: emptyList()
    val workContacts = (workContactsState as? UiState.Success)?.data ?: emptyList()
    val myStaffProfile = (myStaffState as? UiState.Success)?.data
    var openTaskCreatorOnCalendar by remember { mutableStateOf(false) }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(id = R.drawable.logo_super_service),
                            contentDescription = "Super Service Logo",
                            modifier = Modifier.height(34.dp),
                            contentScale = ContentScale.Fit
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = companyProfile.companyName.ifBlank { CompanyInfo.NAME },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = "${portalMode.displayTitle().uppercase()} PORTAL",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            commsTargetUid = null
                            showInternalCommsDialog = true
                        },
                        modifier = Modifier.testTag("open_internal_comms_button")
                    ) {
                        BadgedBox(
                            badge = {
                                if (unreadInternalMsgs > 0) {
                                    Badge { Text(unreadInternalMsgs.toString()) }
                                }
                            }
                        ) {
                            Icon(
                                Icons.Default.Forum,
                                contentDescription = if (portalMode == PortalMode.GUEST_USER) {
                                    "Call & Message Admin"
                                } else {
                                    "Internal Call & Messages"
                                }
                            )
                        }
                    }

                    IconButton(
                        onClick = { showAlertTunesDialog = true },
                        modifier = Modifier.testTag("open_alert_tunes_button")
                    ) {
                        BadgedBox(
                            badge = {
                                if (unreadAlerts > 0) {
                                    Badge { Text(unreadAlerts.toString()) }
                                }
                            }
                        ) {
                            Icon(
                                Icons.Default.Notifications,
                                contentDescription = if (portalMode == PortalMode.GUEST_USER) {
                                    "Notifications & Alerts"
                                } else {
                                    "Alerts & Notification Tunes"
                                }
                            )
                        }
                    }

                    IconButton(
                        onClick = { showShareAppDialog = true },
                        modifier = Modifier.testTag("open_share_app_button")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = "Share App")
                    }

                    Box {
                        IconButton(
                            onClick = { showMoreMenu = true },
                            modifier = Modifier.testTag("more_options_button")
                        ) {
                            Icon(Icons.Default.MoreVert, contentDescription = "More Options")
                        }
                        DropdownMenu(
                            expanded = showMoreMenu,
                            onDismissRequest = { showMoreMenu = false }
                        ) {
                            if (portalMode == PortalMode.ADMIN) {
                                DropdownMenuItem(
                                    text = { Text("Contract Track (Admin)") },
                                    leadingIcon = { Icon(Icons.Default.AssignmentTurnedIn, contentDescription = null) },
                                    onClick = {
                                        showMoreMenu = false
                                        currentTabId = "contracts"
                                    },
                                    modifier = Modifier.testTag("menu_contracts_track")
                                )
                                DropdownMenuItem(
                                    text = { Text("Letters / Notices / Quotes") },
                                    leadingIcon = { Icon(Icons.Default.Description, contentDescription = null) },
                                    onClick = {
                                        showMoreMenu = false
                                        showOfficialDocsDialog = true
                                    },
                                    modifier = Modifier.testTag("menu_official_documents")
                                )
                            }
                            if (portalMode == PortalMode.ADMIN || portalMode == PortalMode.STAFF) {
                                DropdownMenuItem(
                                    text = { Text("Stock & Inventory Register") },
                                    leadingIcon = { Icon(Icons.Default.BusinessCenter, contentDescription = null) },
                                    onClick = {
                                        showMoreMenu = false
                                        stockPrefillTask = null
                                        showStockInventoryDialog = true
                                    },
                                    modifier = Modifier.testTag("menu_stock_inventory")
                                )
                                DropdownMenuItem(
                                    text = { Text("Expenditure Book") },
                                    leadingIcon = { Icon(Icons.Default.ReceiptLong, contentDescription = null) },
                                    onClick = {
                                        showMoreMenu = false
                                        showExpenditureBookDialog = true
                                    },
                                    modifier = Modifier.testTag("menu_expenditure_book")
                                )
                            }
                            if (portalMode == PortalMode.ADMIN) {
                                DropdownMenuItem(
                                    text = { Text("Broadcast Alert") },
                                    leadingIcon = { Icon(Icons.Default.Campaign, contentDescription = null) },
                                    onClick = {
                                        showMoreMenu = false
                                        showBroadcastDialog = true
                                    },
                                    modifier = Modifier.testTag("menu_broadcast_alert")
                                )
                                DropdownMenuItem(
                                    text = { Text("Recycle Bin ($recycleBinCount)") },
                                    leadingIcon = { Icon(Icons.Default.RestoreFromTrash, contentDescription = null) },
                                    onClick = {
                                        showMoreMenu = false
                                        showRecycleBinDialog = true
                                    },
                                    modifier = Modifier.testTag("menu_recycle_bin")
                                )
                            }
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (portalMode == PortalMode.GUEST_USER) "Notifications & Alert Sound"
                                        else "Alert Tunes & SMS"
                                    )
                                },
                                leadingIcon = { Icon(Icons.Default.MusicNote, contentDescription = null) },
                                onClick = {
                                    showMoreMenu = false
                                    showAlertTunesDialog = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Company Profile & Bank QR") },
                                leadingIcon = { Icon(Icons.Default.Info, contentDescription = null) },
                                onClick = {
                                    showMoreMenu = false
                                    showCompanyInfo = true
                                },
                                modifier = Modifier.testTag("menu_company_profile_qr")
                            )
                            DropdownMenuItem(
                                text = { Text("Share App") },
                                leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                                onClick = {
                                    showMoreMenu = false
                                    showShareAppDialog = true
                                },
                                modifier = Modifier.testTag("menu_share_app")
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(if (hasAppUpdate) "App Updates (New v${appReleaseConfig.latestVersionName})" else "App Updates")
                                },
                                leadingIcon = { Icon(Icons.Default.SystemUpdate, contentDescription = null) },
                                onClick = {
                                    showMoreMenu = false
                                    showAppUpdatesDialog = true
                                },
                                modifier = Modifier.testTag("menu_app_updates")
                            )
                            if (onSwitchWorkspace != null) {
                                DropdownMenuItem(
                                    text = { Text("Switch Workspace") },
                                    leadingIcon = { Icon(Icons.Default.SwapHoriz, contentDescription = null) },
                                    onClick = {
                                        showMoreMenu = false
                                        onSwitchWorkspace()
                                    },
                                    modifier = Modifier.testTag("switch_workspace_button")
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Sign Out") },
                                leadingIcon = { Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null) },
                                onClick = {
                                    showMoreMenu = false
                                    onSignOut()
                                },
                                modifier = Modifier.testTag("sign_out_button")
                            )
                        }
                    }
                }
            )
        },
        bottomBar = {
            BoxWithConstraints {
                if (maxWidth < 640.dp) {
                    NavigationBar {
                        tabs.forEach { tab ->
                            NavigationBarItem(
                                selected = currentTabId == tab.id,
                                onClick = { currentTabId = tab.id },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = {
                                    Text(
                                        tab.label,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val useRail = maxWidth >= 640.dp
            Row(modifier = Modifier.fillMaxSize()) {
                if (useRail) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        tabs.forEach { tab ->
                            NavigationRailItem(
                                selected = currentTabId == tab.id,
                                onClick = { currentTabId = tab.id },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label) }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (currentTabId) {
                        "dashboard" -> StaffDashboardScreen(
                            myStaffProfile = myStaffProfile,
                            currentUserUid = viewModel.currentUserId,
                            currentUserName = viewModel.userDisplayName,
                            tasksState = tasksState,
                            requestsState = requestsState,
                            attendanceState = attendanceState,
                            notificationsState = notificationsState,
                            stockItemsState = stockItemsState,
                            stockUsagesState = stockUsagesState,
                            highlightedTaskId = highlightedTaskId,
                            onClearHighlight = { highlightedTaskId = null },
                            onUpdateTaskStatus = viewModel::updateTaskStatus,
                            onCompleteTaskWithStock = viewModel::completeTaskWithStockUsage,
                            onResolveRequest = { req ->
                                viewModel.updateServiceRequest(
                                    req = req,
                                    newStatus = "resolved",
                                    staffUid = req.assignedStaffUid ?: viewModel.currentUserId,
                                    staffName = req.assignedStaffName ?: viewModel.userDisplayName,
                                    remarks = req.staffRemarks ?: "Resolved by ${viewModel.userDisplayName}"
                                )
                            },
                            onMarkNotificationRead = { alert ->
                                NotificationAlertHelper.cancelNotificationForRecord(context, alert)
                                viewModel.markNotificationRead(alert.id)
                            },
                            onOpenNotificationsDialog = { showAlertTunesDialog = true },
                            onOpenAttendance = { currentTabId = "staff" },
                            onOpenSalaryPayslip = {
                                requestedStaffSectionTab = "salary"
                                currentTabId = "staff"
                            },
                            onOpenExpenditureBook = { showExpenditureBookDialog = true },
                            onOpenStockRegister = {
                                stockPrefillTask = null
                                showStockInventoryDialog = true
                            },
                            onOpenStockForTask = { task ->
                                stockPrefillTask = task
                                showStockInventoryDialog = true
                            },
                            onOpenTaskInCalendar = { taskId ->
                                highlightedTaskId = taskId
                                currentTabId = "tasks"
                            },
                            onFeedbackMessage = viewModel::showMessage,
                            workContacts = workContacts,
                            onOpenCreateTask = {
                                openTaskCreatorOnCalendar = true
                                currentTabId = "tasks"
                            }
                        )

                        "catalog" -> CatalogAndBookingScreen(
                            servicesState = servicesState,
                            subCategoriesState = serviceSubCategoriesState,
                            bookingsState = bookingsState,
                            suggestionsState = serviceSuggestionsState,
                            staffList = staffList,
                            isAdmin = portalMode == PortalMode.ADMIN,
                            isStaff = portalMode == PortalMode.STAFF,
                            isGuest = portalMode == PortalMode.GUEST_USER,
                            currentUserUid = viewModel.currentUserId,
                            currentUserName = viewModel.userDisplayName,
                            currentUserEmail = viewModel.userEmail,
                            onSeedDefaults = viewModel::seedCatalogIfNeeded,
                            onAddService = viewModel::addService,
                            onUpdateService = viewModel::updateService,
                            onDeleteService = viewModel::deleteService,
                            onAddSubCategory = viewModel::createServiceSubCategory,
                            onUpdateSubCategory = viewModel::updateServiceSubCategory,
                            onDeleteSubCategory = viewModel::deleteServiceSubCategory,
                            onUpdateServiceAvailability = viewModel::updateServiceAvailability,
                            onCreateBooking = viewModel::createBooking,
                            onUpdateBookingStatus = viewModel::updateBookingStatus,
                            onUpdateBookingDetails = viewModel::updateBookingDetails,
                            onDeleteBooking = viewModel::deleteBooking,
                            onCancelBooking = viewModel::cancelBooking,
                            onSubmitSuggestion = viewModel::submitServiceSuggestion,
                            onReviewSuggestion = viewModel::reviewServiceSuggestion,
                            onApproveSuggestionAndAddService = viewModel::approveSuggestionAndAddService,
                            onDeleteSuggestion = viewModel::deleteServiceSuggestion
                        )

                        "requests" -> ServiceRequestsScreen(
                            requestsState = requestsState,
                            staffList = staffList,
                            isAdmin = portalMode == PortalMode.ADMIN,
                            isPrivileged = isPrivileged,
                            isGuestMode = false,
                            currentUserUid = viewModel.currentUserId,
                            currentUserName = viewModel.userDisplayName,
                            currentUserEmail = viewModel.userEmail,
                            onSubmitRequest = viewModel::submitServiceRequest,
                            onUpdateRequest = viewModel::updateServiceRequest,
                            onUpdateRequestDetails = viewModel::updateServiceRequestDetails,
                            onDeleteRequest = viewModel::deleteServiceRequest,
                            highlightedRequestId = highlightedRequestId,
                            onClearHighlight = { highlightedRequestId = null }
                        )

                        "staff" -> StaffAndAttendanceScreen(
                            staffState = staffState,
                            clientsState = clientsState,
                            departmentsState = departmentsState,
                            attendanceState = attendanceState,
                            staffSalariesState = staffSalariesState,
                            paidHolidaysState = paidHolidaysState,
                            isAdmin = portalMode == PortalMode.ADMIN,
                            currentUserUid = viewModel.currentUserId,
                            currentUserName = viewModel.userDisplayName,
                            myStaffProfile = myStaffProfile,
                            onUpdateStaffByAdmin = viewModel::updateStaffMemberByAdmin,
                            onDeleteStaff = viewModel::deleteStaffMember,
                            onCreateClient = viewModel::createClient,
                            onUpdateClient = viewModel::updateClient,
                            onDeleteClient = viewModel::deleteClient,
                            onCreateDepartment = viewModel::createDepartment,
                            onUpdateDepartment = viewModel::updateDepartment,
                            onDeleteDepartment = viewModel::deleteDepartment,
                            onDeleteAttendanceLog = viewModel::deleteAttendanceLog,
                            onSaveAttendanceRemark = viewModel::saveAttendanceRemark,
                            onDeleteAttendanceRemark = viewModel::deleteAttendanceRemark,
                            onUpdateAttendanceWorkedHours = viewModel::updateAttendanceWorkedHours,
                            onCheckIn = { name, role, dateKey, monthKey, lat, lng, address, summary, capturedMs, timeSource ->
                                viewModel.checkInAttendance(name, role, dateKey, monthKey, lat, lng, address, summary, capturedMs, timeSource)
                            },
                            onCheckOut = { logId, lat, lng, address, summary, capturedMs, timeSource ->
                                viewModel.checkOutAttendance(logId, lat, lng, address, summary, capturedMs, timeSource)
                            },
                            onCreateStaffSalary = viewModel::createStaffSalary,
                            onUpdateStaffSalary = viewModel::updateStaffSalary,
                            onDeleteStaffSalary = viewModel::deleteStaffSalary,
                            onCreatePaidHoliday = viewModel::createPaidHoliday,
                            onUpdatePaidHoliday = viewModel::updatePaidHoliday,
                            onDeletePaidHoliday = viewModel::deletePaidHoliday,
                            onToggleSundayHoliday = viewModel::toggleSundayPaidHoliday,
                            requestedSectionTabId = requestedStaffSectionTab,
                            onConsumeRequestedTab = { requestedStaffSectionTab = null },
                            onOpenInternalMessage = { uid ->
                                commsTargetUid = uid
                                showInternalCommsDialog = true
                            },
                            onFeedbackMessage = viewModel::showMessage,
                            companyProfile = companyProfile
                        )

                        "tasks" -> TasksAndCalendarScreen(
                            tasksState = tasksState,
                            followUpsState = taskFollowUpsState,
                            bookingsState = bookingsState,
                            staffList = staffList,
                            isAdmin = portalMode == PortalMode.ADMIN,
                            currentUserUid = viewModel.currentUserId,
                            currentUserName = viewModel.userDisplayName,
                            onCreateTask = viewModel::createTask,
                            onUpdateTaskStatus = viewModel::updateTaskStatus,
                            onCompleteTaskWithStock = viewModel::completeTaskWithStockUsage,
                            onUpdateTask = viewModel::updateTask,
                            onDeleteTask = viewModel::deleteTask,
                            onCreateFollowUp = viewModel::createTaskFollowUp,
                            onUpdateFollowUp = viewModel::updateTaskFollowUp,
                            onDeleteFollowUp = viewModel::deleteTaskFollowUp,
                            onSendTaskReminder = viewModel::sendPendingTaskReminder,
                            adminNotesState = adminCalendarNotesState,
                            onCreateAdminNote = viewModel::createAdminCalendarNote,
                            onUpdateAdminNote = viewModel::updateAdminCalendarNote,
                            onDeleteAdminNote = viewModel::deleteAdminCalendarNote,
                            stockItemsState = stockItemsState,
                            stockUsagesState = stockUsagesState,
                            highlightedTaskId = highlightedTaskId,
                            onClearHighlight = { highlightedTaskId = null },
                            onFeedbackMessage = viewModel::showMessage,
                            companyProfile = companyProfile,
                            onOpenStockForTask = { task ->
                                stockPrefillTask = task
                                showStockInventoryDialog = true
                            },
                            workContacts = workContacts,
                            initialOpenCreateDialog = openTaskCreatorOnCalendar,
                            onConsumeOpenCreateDialog = { openTaskCreatorOnCalendar = false }
                        )

                        "finance" -> DebtAndBillingScreen(
                            debtCasesState = debtCasesState,
                            invoicesState = invoicesState,
                            staffList = staffList,
                            isAdmin = portalMode == PortalMode.ADMIN,
                            isPrivileged = isPrivileged,
                            currentUserUid = viewModel.currentUserId,
                            currentUserName = viewModel.userDisplayName,
                            currentUserEmail = viewModel.userEmail,
                            onCreateDebtCase = viewModel::createDebtCase,
                            onUpdateDebtCase = viewModel::updateDebtCase,
                            onUpdateDebtCaseDetails = viewModel::updateDebtCaseDetails,
                            onDeleteDebtCase = viewModel::deleteDebtCase,
                            onCreateInvoice = viewModel::createInvoice,
                            onPayInvoice = viewModel::payInvoice,
                            onUpdateInvoiceDetails = viewModel::updateInvoiceDetails,
                            onDeleteInvoice = viewModel::deleteInvoice,
                            onFeedbackMessage = viewModel::showMessage,
                            companyProfile = companyProfile,
                            onOpenContracts = if (portalMode == PortalMode.ADMIN) {
                                { currentTabId = "contracts" }
                            } else null
                        )

                        "contracts" -> ContractsScreen(
                            contractsState = contractsState,
                            invoicesState = invoicesState,
                            clientsState = clientsState,
                            isAdmin = portalMode == PortalMode.ADMIN,
                            companyProfile = companyProfile,
                            onCreateContract = viewModel::createContract,
                            onUpdateContract = viewModel::updateContract,
                            onDeleteContract = viewModel::deleteContract,
                            onOpenBilling = { currentTabId = "finance" },
                            onOpenRecycleBin = { showRecycleBinDialog = true },
                            onFeedbackMessage = viewModel::showMessage
                        )

                        "client" -> ClientPortalScreen(
                            bookingsState = bookingsState,
                            debtCasesState = debtCasesState,
                            invoicesState = invoicesState,
                            messagesState = messagesState,
                            notificationsState = notificationsState,
                            isPrivileged = isPrivileged,
                            currentUserUid = viewModel.currentUserId,
                            currentUserName = viewModel.userDisplayName,
                            onPayInvoice = viewModel::payInvoice,
                            onSendMessage = viewModel::sendClientMessage,
                            onMarkNotificationRead = viewModel::markNotificationRead,
                            onMarkAllNotificationsRead = viewModel::markAllNotificationsRead,
                            onRemoveNotification = viewModel::removeNotification,
                            onClearReadNotifications = viewModel::clearReadNotifications,
                            onSubmitFeedback = viewModel::submitClientFeedback,
                            onOpenInternalComms = {
                                commsTargetUid = null
                                showInternalCommsDialog = true
                            },
                            onOpenAlertTunes = { showAlertTunesDialog = true },
                            onFeedbackMessage = viewModel::showMessage,
                            companyProfile = companyProfile,
                            isAdmin = portalMode == PortalMode.ADMIN,
                            onUpdateClientMessage = viewModel::updateClientMessageByAdmin,
                            onDeleteClientMessage = viewModel::deleteClientMessage
                        )

                        "analytics" -> AnalyticsReportScreen(
                            debtCasesState = debtCasesState,
                            bookingsState = bookingsState,
                            invoicesState = invoicesState,
                            feedbackState = feedbackState,
                            attendanceState = attendanceState,
                            departmentsState = departmentsState,
                            isAdmin = portalMode == PortalMode.ADMIN,
                            currentUserUid = viewModel.currentUserId,
                            onFeedbackMessage = viewModel::showMessage,
                            onUpdateFeedback = viewModel::updateClientFeedbackByAdmin,
                            onDeleteFeedback = viewModel::deleteClientFeedback,
                            tasksState = tasksState,
                            staffSalariesState = staffSalariesState,
                            paidHolidaysState = paidHolidaysState,
                            expendituresState = expendituresState,
                            officialDocumentsState = officialDocumentsState,
                            stockItemsState = stockItemsState,
                            stockUsagesState = stockUsagesState,
                            companyProfile = companyProfile,
                            onOpenOfficialDocuments = { showOfficialDocsDialog = true }
                        )
                    }
                }
            }
        }
    }

    if (showAlertTunesDialog) {
        NotificationAlertsAndTunesDialog(
            notificationsState = notificationsState,
            isAdmin = portalMode == PortalMode.ADMIN,
            isGuestPortal = portalMode == PortalMode.GUEST_USER,
            onOpenBroadcastComposer = {
                showAlertTunesDialog = false
                showBroadcastDialog = true
            },
            onMarkNotificationRead = { docId ->
                val alert = ((notificationsState as? UiState.Success)?.data ?: emptyList()).firstOrNull { it.id == docId }
                if (alert != null) {
                    NotificationAlertHelper.cancelNotificationForRecord(context, alert)
                } else {
                    NotificationAlertHelper.cancelNotificationByDocId(context, docId)
                }
                viewModel.markNotificationRead(docId, alert?.isBroadcast)
            },
            onMarkAllRead = {
                val allAlerts = (notificationsState as? UiState.Success)?.data ?: emptyList()
                allAlerts.filter { !it.isRead }.forEach {
                    NotificationAlertHelper.cancelNotificationForRecord(context, it)
                }
                viewModel.markAllNotificationsRead()
            },
            onRemoveNotification = viewModel::removeNotification,
            onClearReadNotifications = viewModel::clearReadNotifications,
            onNotificationClick = { alert ->
                val targetRoute = NotificationAlertHelper.targetRouteForNotificationType(alert.type)
                if (alert.isBroadcast || targetRoute == NotificationAlertHelper.ROUTE_NOTIFICATIONS) {
                    NotificationAlertHelper.cancelNotificationForRecord(context, alert)
                    if (!alert.isRead) {
                        viewModel.markNotificationRead(alert.id, alert.isBroadcast)
                    }
                } else {
                    showAlertTunesDialog = false
                    routeFromNotification(
                        targetRoute = targetRoute,
                        targetId = alert.relatedId,
                        docId = alert.id,
                        isBroadcastHint = alert.isBroadcast
                    )
                }
            },
            onFeedbackMessage = viewModel::showMessage,
            onDismiss = { showAlertTunesDialog = false }
        )
    }

    if (showInternalCommsDialog) {
        InternalCommsDialog(
            contactsState = workContactsState,
            messagesState = internalMessagesState,
            currentUserUid = viewModel.currentUserId,
            isPrivileged = isPrivileged,
            isAdmin = portalMode == PortalMode.ADMIN,
            isGuestPortal = portalMode == PortalMode.GUEST_USER,
            companyProfile = companyProfile,
            initialRecipientUid = commsTargetUid,
            onSendMessage = viewModel::sendInternalMessage,
            onMarkMessageRead = viewModel::markInternalMessageRead,
            onDeleteMessage = viewModel::deleteInternalMessage,
            onFeedbackMessage = viewModel::showMessage,
            onDismiss = { showInternalCommsDialog = false }
        )
    }

    if (showRecycleBinDialog && portalMode == PortalMode.ADMIN) {
        RecycleBinDialog(
            recycleBinState = recycleBinState,
            onRestoreItem = viewModel::restoreRecycleBinItem,
            onDeleteForever = viewModel::permanentlyDeleteRecycleBinItem,
            onPurgeExpired = viewModel::purgeExpiredRecycleBinItems,
            onDismiss = { showRecycleBinDialog = false }
        )
    }

    if (showOfficialDocsDialog && portalMode == PortalMode.ADMIN) {
        OfficialDocumentsDialog(
            documentsState = officialDocumentsState,
            companyProfile = companyProfile,
            onCreateDocument = viewModel::createOfficialDocument,
            onUpdateDocument = viewModel::updateOfficialDocument,
            onDeleteDocument = viewModel::deleteOfficialDocument,
            onFeedbackMessage = viewModel::showMessage,
            onDismiss = { showOfficialDocsDialog = false }
        )
    }

    if (showAppUpdatesDialog) {
        AppUpdatesDialog(
            releaseConfig = appReleaseConfig,
            companyProfile = companyProfile,
            isAdmin = portalMode == PortalMode.ADMIN,
            onPublishRelease = viewModel::publishAppReleaseConfig,
            onSaveShareUrl = viewModel::saveAppShareUrl,
            onFeedbackMessage = viewModel::showMessage,
            onDismiss = { showAppUpdatesDialog = false }
        )
    }

    if (showCompanyInfo) {
        CompanyProfileAndQrDialog(
            profile = companyProfile,
            releaseConfig = appReleaseConfig,
            signedInEmail = viewModel.userEmail,
            isAdmin = portalMode == PortalMode.ADMIN,
            onSaveProfile = viewModel::saveCompanyProfile,
            onSaveShareUrl = viewModel::saveAppShareUrl,
            onFeedbackMessage = viewModel::showMessage,
            onDismiss = { showCompanyInfo = false }
        )
    }

    if (showShareAppDialog) {
        ShareAppDialog(
            companyProfile = companyProfile,
            releaseConfig = appReleaseConfig,
            isAdmin = portalMode == PortalMode.ADMIN,
            onSaveShareUrl = viewModel::saveAppShareUrl,
            onFeedbackMessage = viewModel::showMessage,
            onDismiss = { showShareAppDialog = false }
        )
    }

    if (showExpenditureBookDialog && (portalMode == PortalMode.ADMIN || portalMode == PortalMode.STAFF)) {
        val ownerLabel = if (portalMode == PortalMode.ADMIN) {
            "${CompanyInfo.NAME} Admin"
        } else {
            myStaffProfile?.fullName?.ifBlank { viewModel.userDisplayName } ?: viewModel.userDisplayName
        }
        ExpenditureBookDialog(
            expendituresState = expendituresState,
            companyProfile = companyProfile,
            isAdmin = portalMode == PortalMode.ADMIN,
            ownerDisplayName = ownerLabel,
            onCreateExpenditure = viewModel::createExpenditure,
            onUpdateExpenditure = viewModel::updateExpenditure,
            onDeleteExpenditure = viewModel::deleteExpenditure,
            onFeedbackMessage = viewModel::showMessage,
            onDismiss = { showExpenditureBookDialog = false }
        )
    }

    if (showStockInventoryDialog && (portalMode == PortalMode.ADMIN || portalMode == PortalMode.STAFF)) {
        val operatorLabel = if (portalMode == PortalMode.ADMIN) {
            "${CompanyInfo.NAME} Admin"
        } else {
            myStaffProfile?.fullName?.ifBlank { viewModel.userDisplayName } ?: viewModel.userDisplayName
        }
        StockInventoryDialog(
            stockItemsState = stockItemsState,
            stockUsagesState = stockUsagesState,
            staffList = staffList,
            tasks = (tasksState as? UiState.Success)?.data ?: emptyList(),
            companyProfile = companyProfile,
            isAdmin = portalMode == PortalMode.ADMIN,
            currentUserUid = viewModel.currentUserId,
            currentUserName = operatorLabel,
            preselectedTask = stockPrefillTask,
            onCreateStockItem = viewModel::createStockItem,
            onUpdateStockItem = viewModel::updateStockItem,
            onDeleteStockItem = viewModel::deleteStockItem,
            onUseStockItem = viewModel::useStockItem,
            onMarkTaskCompleted = { task ->
                viewModel.updateTaskStatus(task.id, "completed")
                stockPrefillTask = null
            },
            onOpenRecycleBin = {
                if (portalMode == PortalMode.ADMIN) showRecycleBinDialog = true
            },
            onFeedbackMessage = viewModel::showMessage,
            onDismiss = {
                showStockInventoryDialog = false
                stockPrefillTask = null
            }
        )
    }

    if (showBroadcastDialog && portalMode == PortalMode.ADMIN) {
        BroadcastNotificationDialog(
            broadcastsState = broadcastNotificationsState,
            onSendBroadcast = viewModel::sendBroadcastNotification,
            onDeleteBroadcast = viewModel::deleteBroadcastNotification,
            onDismiss = { showBroadcastDialog = false }
        )
    }
}
