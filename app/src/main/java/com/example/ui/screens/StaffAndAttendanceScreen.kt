package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import com.example.ui.icons.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import com.example.ui.icons.Apartment
import com.example.ui.icons.Badge
import com.example.ui.icons.Business
import androidx.compose.material.icons.filled.Call
import com.example.ui.icons.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import com.example.ui.icons.Forum
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import com.example.ui.icons.ManageAccounts
import com.example.ui.icons.MyLocation
import com.example.ui.icons.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import com.example.ui.icons.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import com.example.ui.icons.TableView
import com.example.ui.icons.Visibility
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.model.AttendanceLog
import com.example.data.model.ClientProfile
import com.example.data.model.CompanyInfo
import com.example.data.model.CompanyProfile
import com.example.data.model.Department
import com.example.data.model.PaidHoliday
import com.example.data.model.StaffMember
import com.example.data.model.StaffSalaryProfile
import com.example.data.model.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.components.UiStateContent
import com.example.util.GpsSnapshot
import com.example.util.InternetTimeHelper
import com.example.util.IstTimeHelper
import com.example.util.LocationHelper
import com.example.util.NotificationAlertHelper
import com.example.util.OdfReportExporter
import com.example.util.OperationsHelpers
import com.example.util.ReportExporter
import com.example.util.StaffPayslip
import com.example.util.VerifiedInternetTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.roundToLong

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StaffAndAttendanceScreen(
    staffState: UiState<List<StaffMember>>,
    clientsState: UiState<List<ClientProfile>>,
    departmentsState: UiState<List<Department>>,
    attendanceState: UiState<List<AttendanceLog>>,
    staffSalariesState: UiState<List<StaffSalaryProfile>> = UiState.Success(emptyList()),
    paidHolidaysState: UiState<List<PaidHoliday>> = UiState.Success(emptyList()),
    isAdmin: Boolean,
    currentUserUid: String,
    currentUserName: String,
    myStaffProfile: StaffMember?,
    onUpdateStaffByAdmin: (StaffMember) -> Unit,
    onDeleteStaff: (String) -> Unit,
    onCreateClient: (ClientProfile) -> Unit,
    onUpdateClient: (ClientProfile) -> Unit,
    onDeleteClient: (String) -> Unit,
    onCreateDepartment: (Department) -> Unit,
    onUpdateDepartment: (Department) -> Unit,
    onDeleteDepartment: (String) -> Unit,
    onDeleteAttendanceLog: (String) -> Unit,
    onSaveAttendanceRemark: (logId: String, remark: String, remarkCategory: String) -> Unit = { _, _, _ -> },
    onDeleteAttendanceRemark: (AttendanceLog) -> Unit = {},
    onUpdateAttendanceWorkedHours: (logId: String, checkInTimeMs: Long, checkOutTimeMs: Long, note: String) -> Unit = { _, _, _, _ -> },
    onCheckIn: (staffName: String, roleTitle: String, dateKey: String, monthKey: String, lat: Double, lng: Double, address: String, summary: String, capturedTimeMs: Long, timeSource: String) -> Unit,
    onCheckOut: (logId: String, lat: Double, lng: Double, address: String, summary: String, capturedTimeMs: Long, timeSource: String) -> Unit,
    onCreateStaffSalary: (StaffSalaryProfile) -> Unit = {},
    onUpdateStaffSalary: (StaffSalaryProfile) -> Unit = {},
    onDeleteStaffSalary: (String) -> Unit = {},
    onCreatePaidHoliday: (PaidHoliday) -> Unit = {},
    onUpdatePaidHoliday: (PaidHoliday) -> Unit = {},
    onDeletePaidHoliday: (String) -> Unit = {},
    onToggleSundayHoliday: (monthKey: String, dateKey: String, markAsWorkingSunday: Boolean) -> Unit = { _, _, _ -> },
    requestedSectionTabId: String? = null,
    onConsumeRequestedTab: () -> Unit = {},
    onOpenInternalMessage: (recipientUid: String?) -> Unit,
    onFeedbackMessage: (String) -> Unit,
    companyProfile: CompanyProfile = CompanyProfile()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val visibleTabs = remember(isAdmin) {
        if (isAdmin) {
            listOf(
                "staff" to "Staff",
                "salary" to "Salary & Payslip",
                "clients" to "Clients",
                "depts" to "Depts",
                "gps" to "GPS Log",
                "report" to "Report"
            )
        } else {
            listOf(
                "gps" to "GPS Log",
                "report" to "Report",
                "salary" to "Salary & Payslip",
                "depts" to "Depts",
                "clients" to "Clients"
            )
        }
    }
    var selectedTabId by remember(isAdmin) { mutableStateOf(visibleTabs.first().first) }
    LaunchedEffect(requestedSectionTabId) {
        val target = requestedSectionTabId
        if (!target.isNullOrBlank() && visibleTabs.any { it.first == target }) {
            selectedTabId = target
            onConsumeRequestedTab()
        }
    }
    val selectedTabIndex = visibleTabs.indexOfFirst { it.first == selectedTabId }.coerceAtLeast(0)
    var editingStaff by remember { mutableStateOf<StaffMember?>(null) }
    var deletingStaff by remember { mutableStateOf<StaffMember?>(null) }
    var showAddSalaryDialog by remember { mutableStateOf(false) }
    var editingSalary by remember { mutableStateOf<StaffSalaryProfile?>(null) }
    var deletingSalary by remember { mutableStateOf<StaffSalaryProfile?>(null) }
    var showAddHolidayDialog by remember { mutableStateOf(false) }
    var editingHoliday by remember { mutableStateOf<PaidHoliday?>(null) }
    var deletingHoliday by remember { mutableStateOf<PaidHoliday?>(null) }
    var showAddClientDialog by remember { mutableStateOf(false) }
    var editingClient by remember { mutableStateOf<ClientProfile?>(null) }
    var deletingClient by remember { mutableStateOf<ClientProfile?>(null) }
    var showAddDeptDialog by remember { mutableStateOf(false) }
    var editingDept by remember { mutableStateOf<Department?>(null) }
    var deletingDept by remember { mutableStateOf<Department?>(null) }
    var deletingAttendance by remember { mutableStateOf<AttendanceLog?>(null) }
    var remarkingAttendance by remember { mutableStateOf<AttendanceLog?>(null) }
    var deletingRemarkLog by remember { mutableStateOf<AttendanceLog?>(null) }
    var editingHoursLog by remember { mutableStateOf<AttendanceLog?>(null) }
    var attendanceRemarkFilter by remember { mutableStateOf("all") } // "all", "with_remarks", "false_attendance"
    var clientSearchQuery by remember { mutableStateOf("") }
    var clientStatusFilter by remember { mutableStateOf("all") }

    var isCapturingGps by remember { mutableStateOf(false) }
    var isRefreshingLiveGps by remember { mutableStateOf(false) }
    var liveGpsSnapshot by remember { mutableStateOf<GpsSnapshot?>(null) }
    var liveGpsError by remember { mutableStateOf<String?>(null) }
    var verifiedInternetTime by remember { mutableStateOf<VerifiedInternetTime?>(null) }
    var isSyncingInternetTime by remember { mutableStateOf(false) }
    var internetTimeError by remember { mutableStateOf<String?>(null) }
    var workSummary by remember { mutableStateOf("") }
    var selectedMonth by remember { mutableStateOf(IstTimeHelper.formatMonthKeyIst()) }
    var pendingCheckOutLog by remember { mutableStateOf<AttendanceLog?>(null) }
    var pendingLiveRefreshOnly by remember { mutableStateOf(false) }
    var reportPreview by remember { mutableStateOf<ReportPreviewPayload?>(null) }

    val departmentsList = (departmentsState as? UiState.Success)?.data ?: emptyList()
    val allStaffList = (staffState as? UiState.Success)?.data ?: emptyList()

    val syncInternetTime: () -> Unit = {
        if (!isSyncingInternetTime) {
            isSyncingInternetTime = true
            internetTimeError = null
            scope.launch {
                val timeRes = InternetTimeHelper.fetchVerifiedInternetTime(context)
                isSyncingInternetTime = false
                timeRes.onSuccess { synced ->
                    verifiedInternetTime = synced
                    internetTimeError = null
                }.onFailure { err ->
                    verifiedInternetTime = null
                    internetTimeError = err.localizedMessage
                        ?: "Active internet connection required to verify real-time IST."
                }
            }
        }
    }

    val refreshLiveGps: () -> Unit = {
        syncInternetTime()
        if (!isRefreshingLiveGps) {
            isRefreshingLiveGps = true
            liveGpsError = null
            scope.launch {
                val res = LocationHelper.captureCurrentLocation(context)
                isRefreshingLiveGps = false
                res.onSuccess { gps ->
                    liveGpsSnapshot = gps
                    liveGpsError = null
                }.onFailure { err ->
                    liveGpsError = err.localizedMessage ?: "Unable to read live GPS coordinates."
                }
            }
        }
    }

    val performGpsAction: (Boolean, AttendanceLog?) -> Unit = { isCheckIn, logToClose ->
        isCapturingGps = true
        scope.launch {
            val timeRes = InternetTimeHelper.fetchVerifiedInternetTime(context)
            val verifiedTime = timeRes.getOrNull()
            if (verifiedTime == null) {
                isCapturingGps = false
                val msg = timeRes.exceptionOrNull()?.localizedMessage
                    ?: "Active internet connection is required to verify real-time IST before Check-In/Check-Out."
                verifiedInternetTime = null
                internetTimeError = msg
                onFeedbackMessage(msg)
                return@launch
            }
            verifiedInternetTime = verifiedTime
            internetTimeError = null

            val gpsRes = LocationHelper.captureCurrentLocation(context)
            isCapturingGps = false
            gpsRes.onSuccess { gps ->
                val verifiedCapturedMs = verifiedTime.currentVerifiedMs()
                liveGpsSnapshot = gps.copy(capturedAtMs = verifiedCapturedMs)
                liveGpsError = null
                val dateKey = IstTimeHelper.formatDateKeyIst(verifiedCapturedMs)
                val monthKey = IstTimeHelper.formatMonthKeyIst(verifiedCapturedMs)
                val name = myStaffProfile?.fullName ?: currentUserName.ifBlank { CompanyInfo.NAME }
                val role = myStaffProfile?.roleTitle ?: if (isAdmin) "System Admin" else "Field Personnel"
                if (isCheckIn) {
                    onCheckIn(
                        name,
                        role,
                        dateKey,
                        monthKey,
                        gps.latitude,
                        gps.longitude,
                        gps.address,
                        workSummary,
                        verifiedCapturedMs,
                        "internet_verified"
                    )
                    workSummary = ""
                } else if (logToClose != null) {
                    onCheckOut(
                        logToClose.id,
                        gps.latitude,
                        gps.longitude,
                        gps.address,
                        workSummary.ifBlank { logToClose.workSummary },
                        verifiedCapturedMs,
                        "internet_verified"
                    )
                    workSummary = ""
                }
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Failed to read GPS location"
                liveGpsError = msg
                onFeedbackMessage(msg)
            }
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        val refreshOnly = pendingLiveRefreshOnly
        pendingLiveRefreshOnly = false
        if (granted) {
            if (refreshOnly) {
                pendingCheckOutLog = null
                refreshLiveGps()
            } else {
                val targetOut = pendingCheckOutLog
                pendingCheckOutLog = null
                performGpsAction(targetOut == null, targetOut)
            }
        } else {
            pendingCheckOutLog = null
            onFeedbackMessage("Location permission is required to log field GPS attendance.")
        }
    }

    val requestLiveGpsRefresh: () -> Unit = {
        val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (hasCoarse || hasFine) {
            refreshLiveGps()
        } else {
            pendingLiveRefreshOnly = true
            locationPermissionLauncher.launch(
                arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION)
            )
        }
    }

    val requestGpsAndRun: (Boolean, AttendanceLog?) -> Unit = { isCheckIn, logToClose ->
        val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (hasCoarse || hasFine) {
            performGpsAction(isCheckIn, logToClose)
        } else {
            pendingLiveRefreshOnly = false
            pendingCheckOutLog = if (isCheckIn) null else logToClose
            locationPermissionLauncher.launch(
                arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION)
            )
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        ScrollableTabRow(selectedTabIndex = selectedTabIndex, edgePadding = 8.dp) {
            visibleTabs.forEach { (tabId, label) ->
                Tab(
                    selected = selectedTabId == tabId,
                    onClick = { selectedTabId = tabId },
                    text = { Text(label) },
                    modifier = Modifier.testTag("staff_section_tab_$tabId")
                )
            }
        }

        when (selectedTabId) {
            "staff" -> {
                if (isAdmin) {
                    UiStateContent(staffState) { members ->
                        if (members.isEmpty()) {
                            EmptyStateCard(
                                icon = Icons.Default.Badge,
                                title = "No Staff Registered Yet",
                                subtitle = "Field staff can self-register from the Workspace Gate and appear here for Admin approval, editing, and permission assignment.",
                                modifier = Modifier.padding(16.dp)
                            )
                        } else {
                            val pendingFirst = members.sortedBy { if (it.status == "pending") 0 else 1 }
                            LazyColumn(
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(pendingFirst, key = { it.uid }) { member ->
                                    StaffMemberCard(
                                        member = member,
                                        isAdmin = isAdmin,
                                        onCallClick = {
                                            if (!NotificationAlertHelper.openDialer(context, member.phone)) {
                                                onFeedbackMessage("No dialer app available for ${member.phone}")
                                            }
                                        },
                                        onMessageClick = { onOpenInternalMessage(member.uid) },
                                        onManageClick = { editingStaff = member },
                                        onDeleteClick = { deletingStaff = member }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            "clients" -> {
                UiStateContent(clientsState) { clients ->
                    val filtered = remember(clients, clientSearchQuery, clientStatusFilter) {
                        clients.filter { c ->
                            val matchesStatus = clientStatusFilter == "all" || c.status == clientStatusFilter
                            val q = clientSearchQuery.trim()
                            val matchesQ = q.isEmpty() ||
                                c.clientName.contains(q, ignoreCase = true) ||
                                c.contactPerson.contains(q, ignoreCase = true) ||
                                c.phone.contains(q, ignoreCase = true) ||
                                c.gstin.contains(q, ignoreCase = true)
                            matchesStatus && matchesQ
                        }
                    }

                    Column(modifier = Modifier.fillMaxSize()) {
                        if (isAdmin) {
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 4.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            "Client Directory Manager",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                        Text(
                                            "${clients.size} Total • ${clients.count { it.status == "active" }} Active",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                        )
                                    }
                                    Button(
                                        onClick = { showAddClientDialog = true },
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("admin_add_client_button")
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null)
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Add")
                                    }
                                }
                            }
                        }

                        OutlinedTextField(
                            value = clientSearchQuery,
                            onValueChange = { clientSearchQuery = it },
                            placeholder = { Text("Search client, contact, phone, GSTIN...") },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            trailingIcon = {
                                if (clientSearchQuery.isNotEmpty()) {
                                    IconButton(onClick = { clientSearchQuery = "" }) {
                                        Icon(Icons.Default.Close, contentDescription = "Clear search")
                                    }
                                }
                            },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("all" to "All", "active" to "Active", "onboarding" to "Onboarding", "inactive" to "Inactive")
                                .forEach { (key, label) ->
                                    FilterChip(
                                        selected = clientStatusFilter == key,
                                        onClick = { clientStatusFilter = key },
                                        label = { Text(label) }
                                    )
                                }
                        }

                        if (filtered.isEmpty()) {
                            EmptyStateCard(
                                icon = Icons.Default.Business,
                                title = if (clients.isEmpty()) "No Clients in Directory" else "No Matching Clients",
                                subtitle = if (isAdmin) {
                                    "Tap Add to register a Super Service client profile with GSTIN, contact, and service scope."
                                } else {
                                    "Client directory records added by Admin appear here."
                                },
                                modifier = Modifier.padding(16.dp)
                            )
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(filtered, key = { it.id }) { client ->
                                    ClientProfileCard(
                                        client = client,
                                        isAdmin = isAdmin,
                                        onCallClick = {
                                            if (!NotificationAlertHelper.openDialer(context, client.phone)) {
                                                onFeedbackMessage("No dialer app available for ${client.phone}")
                                            }
                                        },
                                        onMessageClick = { onOpenInternalMessage(null) },
                                        onEditClick = { editingClient = client },
                                        onDeleteClick = { deletingClient = client }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            "depts" -> {
                UiStateContent(departmentsState) { depts ->
                    Column(modifier = Modifier.fillMaxSize()) {
                        if (isAdmin) {
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 6.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            "Department Manager",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                        Text(
                                            "${depts.size} Departments • ${depts.count { it.isActive }} Active",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                        )
                                    }
                                    Button(
                                        onClick = { showAddDeptDialog = true },
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("admin_add_department_button")
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null)
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Add")
                                    }
                                }
                            }
                        }

                        if (depts.isEmpty()) {
                            EmptyStateCard(
                                icon = Icons.Default.Apartment,
                                title = "No Departments Configured",
                                subtitle = if (isAdmin) "Tap Add to create or customize Super Service departments." else "Departments managed by Admin appear here.",
                                modifier = Modifier.padding(16.dp)
                            )
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(depts, key = { it.id }) { dept ->
                                    DepartmentCard(
                                        department = dept,
                                        isAdmin = isAdmin,
                                        onEditClick = { editingDept = dept },
                                        onDeleteClick = { deletingDept = dept }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            "gps" -> {
                var liveNowMs by remember { mutableStateOf(verifiedInternetTime?.currentVerifiedMs() ?: 0L) }
                LaunchedEffect(selectedTabId, verifiedInternetTime) {
                    if (selectedTabId == "gps" && verifiedInternetTime == null && !isSyncingInternetTime) {
                        syncInternetTime()
                    }
                    while (selectedTabId == "gps") {
                        liveNowMs = verifiedInternetTime?.currentVerifiedMs() ?: 0L
                        delay(1_000L)
                    }
                }
                LaunchedEffect(selectedTabId) {
                    val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                    val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                    if (selectedTabId == "gps" && (hasCoarse || hasFine) && liveGpsSnapshot == null) {
                        refreshLiveGps()
                    }
                }
                val liveIstDateKey = if (liveNowMs > 0L) IstTimeHelper.formatDateKeyIst(liveNowMs) else "Internet Sync Required"
                val liveIstClock = if (liveNowMs > 0L) IstTimeHelper.formatTimeSecondsIst(liveNowMs) else "Verifying Internet Time..."

                UiStateContent(attendanceState) { logs ->
                    val myOpenShift = logs.firstOrNull {
                        it.staffUid == currentUserUid && it.status == "checked_in"
                    }
                    val remarkedCount = logs.count { it.hasAdminRemark() }
                    val falseFlaggedCount = logs.count { it.isFalseAttendanceFlagged() }
                    val visibleLogs = remember(logs, attendanceRemarkFilter) {
                        when (attendanceRemarkFilter) {
                            "with_remarks" -> logs.filter { it.hasAdminRemark() }
                            "false_attendance" -> logs.filter { it.isFalseAttendanceFlagged() }
                            else -> logs
                        }
                    }

                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            Card(
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                                ),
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
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Default.MyLocation, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = if (myOpenShift == null) "Field GPS Check-In (IST)" else "Active Shift — Checked In (IST)",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        StatusPill("IST UTC+05:30")
                                    }

                                    // Real-Time IST Clock & Active Shift Telemetry
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("ist_live_clock_box")
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = "Verified Real-Time IST: $liveIstClock",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (liveNowMs > 0L) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                                            )
                                            Text(
                                                text = "IST Date: $liveIstDateKey • ${if (verifiedInternetTime != null) "Source: Live Internet UTC+05:30" else if (isSyncingInternetTime) "Syncing live internet clock..." else "Device clock disabled for punch"}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            if (!internetTimeError.isNullOrBlank()) {
                                                Text(
                                                    text = internetTimeError ?: "",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.error
                                                )
                                            }
                                            if (myOpenShift != null) {
                                                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                                                val elapsedText = if (liveNowMs > 0L) {
                                                    IstTimeHelper.formatElapsedDuration(myOpenShift.checkInTimeMs, liveNowMs)
                                                } else {
                                                    "Waiting for Internet IST"
                                                }
                                                Text(
                                                    text = "Checked In: ${IstTimeHelper.formatTimeSecondsIst(myOpenShift.checkInTimeMs)} • Elapsed: $elapsedText",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.secondary
                                                )
                                                Text(
                                                    text = "Check-In Location: ${myOpenShift.checkInAddress}",
                                                    style = MaterialTheme.typography.bodySmall
                                                )
                                                Text(
                                                    text = "Check-In Coords: ${IstTimeHelper.formatLatLng(myOpenShift.checkInLat, myOpenShift.checkInLng)}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            } else {
                                                Text(
                                                    text = "Internet-verified IST only • Duty: 8.50 hours/day (08h Duty + 30m Recess Time) • Multiple Check-In / Out allowed per date.",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }

                                    // Current GPS Location, Latitude & Longitude Live Preview
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("live_gps_telemetry_box")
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
                                                Text(
                                                    text = "Current Location & GPS Coordinates",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                TextButton(
                                                    onClick = requestLiveGpsRefresh,
                                                    enabled = !isRefreshingLiveGps && !isSyncingInternetTime && !isCapturingGps,
                                                    modifier = Modifier
                                                        .height(48.dp)
                                                        .testTag("refresh_live_gps_button")
                                                ) {
                                                    Icon(Icons.Default.Refresh, contentDescription = "Refresh GPS and Internet IST")
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(if (isRefreshingLiveGps || isSyncingInternetTime) "Syncing..." else "Refresh GPS & IST")
                                                }
                                            }
                                            val gps = liveGpsSnapshot
                                            when {
                                                isRefreshingLiveGps && gps == null -> {
                                                    Text(
                                                        text = "Acquiring live GPS fix (Location, Latitude & Longitude)...",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                gps != null -> {
                                                    Text(
                                                        text = "Location: ${gps.address}",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        fontWeight = FontWeight.Medium
                                                    )
                                                    Text(
                                                        text = "Latitude: ${"%.5f".format(Locale.US, gps.latitude)}  •  Longitude: ${"%.5f".format(Locale.US, gps.longitude)}",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                    val accuracyText = gps.accuracyMeters?.let { " • Accuracy: ±${it.roundToInt()} m" }.orEmpty()
                                                    Text(
                                                        text = "Captured: ${IstTimeHelper.formatTimeSecondsIst(gps.capturedAtMs)}$accuracyText",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                liveGpsError != null -> {
                                                    Text(
                                                        text = liveGpsError ?: "",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.error
                                                    )
                                                }
                                                else -> {
                                                    Text(
                                                        text = "Tap Refresh GPS or Check-In / Check-Out to capture live IST time, location, latitude, and longitude.",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    OutlinedTextField(
                                        value = workSummary,
                                        onValueChange = { workSummary = it },
                                        label = {
                                            Text(if (myOpenShift == null) "Shift Focus / Field Beat" else "Check-Out Work Summary")
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Button(
                                        onClick = {
                                            if (myOpenShift == null) requestGpsAndRun(true, null)
                                            else requestGpsAndRun(false, myOpenShift)
                                        },
                                        enabled = !isCapturingGps,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("gps_attendance_action_button")
                                    ) {
                                        if (isCapturingGps) {
                                            CircularProgressIndicator(modifier = Modifier.padding(end = 8.dp), strokeWidth = 2.dp)
                                            Text("Verifying Internet IST & GPS...")
                                        } else {
                                            Icon(Icons.Default.LocationOn, contentDescription = null)
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(if (myOpenShift == null) "Log Verified Check-In (Internet IST)" else "Log Verified Check-Out (Internet IST)")
                                        }
                                    }
                                }
                            }
                        }

                        if (remarkedCount > 0 || isAdmin) {
                            item {
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    listOf(
                                        "all" to "All (${logs.size})",
                                        "with_remarks" to "With Remarks ($remarkedCount)",
                                        "false_attendance" to "False Attendance ($falseFlaggedCount)"
                                    ).forEach { (key, label) ->
                                        FilterChip(
                                            selected = attendanceRemarkFilter == key,
                                            onClick = { attendanceRemarkFilter = key },
                                            label = { Text(label) },
                                            modifier = Modifier.testTag("attendance_filter_$key")
                                        )
                                    }
                                }
                            }
                        }

                        if (visibleLogs.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Default.LocationOn,
                                    title = if (logs.isEmpty()) "No Attendance Logs Yet" else "No Matching Attendance Logs",
                                    subtitle = if (logs.isEmpty()) {
                                        "Field staff GPS check-ins and check-outs appear here with verified coordinates."
                                    } else {
                                        "Switch the remark filter above to view all attendance records."
                                    }
                                )
                            }
                        } else {
                            items(visibleLogs, key = { it.id }) { log ->
                                Card(
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = if (log.isFalseAttendanceFlagged()) {
                                        BorderStroke(1.5.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.65f))
                                    } else {
                                        null
                                    },
                                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("attendance_log_card_${log.id}")
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                "${log.staffName} • ${log.dateKey}",
                                                style = MaterialTheme.typography.titleSmall,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                StatusPill(log.status)
                                                if (isAdmin) {
                                                    IconButton(
                                                        onClick = { deletingAttendance = log },
                                                        modifier = Modifier.testTag("delete_attendance_${log.id}")
                                                    ) {
                                                        Icon(
                                                            Icons.Default.Delete,
                                                            contentDescription = "Delete Attendance Log",
                                                            tint = MaterialTheme.colorScheme.error
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        Text(log.roleTitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                                        Spacer(modifier = Modifier.height(4.dp))
                                        val inSourceLabel = when (log.checkInTimeSource) {
                                            "internet_verified" -> " • Internet-Verified IST"
                                            "admin_adjusted" -> " • Admin Adjusted"
                                            else -> ""
                                        }
                                        Text(
                                            "In (${IstTimeHelper.formatTimeSecondsIst(log.checkInTimeMs)}$inSourceLabel): ${log.checkInAddress}",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                        Text(
                                            "Check-In GPS: ${IstTimeHelper.formatLatLng(log.checkInLat, log.checkInLng)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (log.checkOutTimeMs != null) {
                                            val outSourceLabel = when (log.checkOutTimeSource) {
                                                "internet_verified" -> " • Internet-Verified IST"
                                                "admin_adjusted" -> " • Admin Adjusted"
                                                else -> ""
                                            }
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                "Out (${IstTimeHelper.formatTimeSecondsIst(log.checkOutTimeMs)}$outSourceLabel): ${log.checkOutAddress ?: "-"}",
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                            if (log.checkOutLat != null && log.checkOutLng != null) {
                                                Text(
                                                    "Check-Out GPS: ${IstTimeHelper.formatLatLng(log.checkOutLat, log.checkOutLng)}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Text(
                                                "Worked Hours: ${"%.2f".format(Locale.US, log.workedHours())} hrs (Duty Rule: 8.50 hrs/day)",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.padding(top = 2.dp)
                                            )
                                        }
                                        if (log.hoursAdjustedByAdmin) {
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Surface(
                                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("attendance_hours_edited_badge_${log.id}")
                                            ) {
                                                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                                                    Text(
                                                        "Hours Edited by Admin (${log.hoursAdjustedByName.ifBlank { "Admin" }})",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                                    )
                                                    if (log.hoursAdjustedNote.isNotBlank()) {
                                                        Text(
                                                            log.hoursAdjustedNote,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        if (log.workSummary.isNotBlank()) {
                                            Text(
                                                "Summary: ${log.workSummary}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }

                                        if (log.hasAdminRemark()) {
                                            Spacer(modifier = Modifier.height(8.dp))
                                            val isFalseFlag = log.isFalseAttendanceFlagged()
                                            val remarkCategoryLabel = attendanceRemarkCategoryLabel(log.remarkCategory)
                                            Surface(
                                                color = if (isFalseFlag) {
                                                    MaterialTheme.colorScheme.errorContainer
                                                } else {
                                                    MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f)
                                                },
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("attendance_remark_banner_${log.id}")
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(10.dp),
                                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        Icon(
                                                            imageVector = if (isFalseFlag) Icons.Default.Warning else Icons.Default.Info,
                                                            contentDescription = null,
                                                            tint = if (isFalseFlag) {
                                                                MaterialTheme.colorScheme.error
                                                            } else {
                                                                MaterialTheme.colorScheme.onTertiaryContainer
                                                            }
                                                        )
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                        Text(
                                                            text = "ADMIN REMARK • $remarkCategoryLabel",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            color = if (isFalseFlag) {
                                                                MaterialTheme.colorScheme.onErrorContainer
                                                            } else {
                                                                MaterialTheme.colorScheme.onTertiaryContainer
                                                            }
                                                        )
                                                    }
                                                    if (log.adminRemarks.isNotBlank()) {
                                                        Text(
                                                            text = log.adminRemarks,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = if (isFalseFlag) {
                                                                MaterialTheme.colorScheme.onErrorContainer
                                                            } else {
                                                                MaterialTheme.colorScheme.onTertiaryContainer
                                                            }
                                                        )
                                                    }
                                                    if (log.remarkUpdatedByName.isNotBlank()) {
                                                        Text(
                                                            text = "Reviewed by ${log.remarkUpdatedByName}",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = (if (isFalseFlag) {
                                                                MaterialTheme.colorScheme.onErrorContainer
                                                            } else {
                                                                MaterialTheme.colorScheme.onTertiaryContainer
                                                            }).copy(alpha = 0.8f)
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        if (isAdmin) {
                                            Spacer(modifier = Modifier.height(8.dp))
                                            FlowRow(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                OutlinedButton(
                                                    onClick = { editingHoursLog = log },
                                                    modifier = Modifier
                                                        .height(48.dp)
                                                        .testTag("edit_worked_hours_${log.id}")
                                                ) {
                                                    Icon(Icons.Default.Schedule, contentDescription = null)
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text("Edit Hours")
                                                }
                                                OutlinedButton(
                                                    onClick = { remarkingAttendance = log },
                                                    modifier = Modifier
                                                        .height(48.dp)
                                                        .testTag("attendance_remark_btn_${log.id}")
                                                ) {
                                                    Icon(Icons.Default.Edit, contentDescription = null)
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(if (log.hasAdminRemark()) "Manage Remark" else "Add Remark")
                                                }
                                                if (log.hasAdminRemark()) {
                                                    IconButton(
                                                        onClick = { deletingRemarkLog = log },
                                                        modifier = Modifier.testTag("delete_attendance_remark_${log.id}")
                                                    ) {
                                                        Icon(
                                                            Icons.Default.Delete,
                                                            contentDescription = "Delete Admin Remark",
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

            "report" -> {
                UiStateContent(attendanceState) { logs ->
                    val months = (logs.map { it.monthKey } + selectedMonth).distinct().sortedDescending()
                    val monthLogs = logs.filter { it.monthKey == selectedMonth }
                    val staffSummaries = remember(monthLogs) {
                        ReportExporter.computeAttendanceSummaries(monthLogs)
                    }

                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            Text("Automated Monthly Attendance Report", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "1 Duty Day per calendar date • Multiple Check-In/Out allowed • Total Duty: 8.50 hrs/day (08h Duty + 30m Recess Time) • Internet IST",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                months.forEach { m ->
                                    FilterChip(
                                        selected = selectedMonth == m,
                                        onClick = { selectedMonth = m },
                                        label = { Text(m) }
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (isAdmin) {
                                    OutlinedButton(
                                        onClick = {
                                            val pdfRes = ReportExporter.exportAttendancePdf(
                                                context = context,
                                                monthKey = selectedMonth,
                                                logs = monthLogs,
                                                companyProfile = companyProfile
                                            )
                                            val csvFile = ReportExporter.exportAttendanceCsv(
                                                context = context,
                                                monthKey = selectedMonth,
                                                logs = monthLogs
                                            ).getOrNull()
                                            val odfFile = OdfReportExporter.exportAttendanceOdf(
                                                context = context,
                                                monthKey = selectedMonth,
                                                logs = monthLogs
                                            ).getOrNull()
                                            pdfRes.onSuccess { pdfFile ->
                                                reportPreview = ReportPreviewPayload(
                                                    title = "Attendance Report Preview",
                                                    subtitle = "Month: $selectedMonth (${staffSummaries.size} staff)",
                                                    pdfFile = pdfFile,
                                                    csvFile = csvFile,
                                                    odfFile = odfFile,
                                                    shareSubject = "Super Service Monthly Attendance ($selectedMonth)"
                                                )
                                            }.onFailure { err ->
                                                onFeedbackMessage(err.localizedMessage ?: "Preview failed")
                                            }
                                        },
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("preview_attendance_report_button")
                                    ) {
                                        Icon(Icons.Default.Visibility, contentDescription = null)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Preview")
                                    }
                                }
                                Button(
                                    onClick = {
                                        ReportExporter.exportAttendancePdf(
                                            context = context,
                                            monthKey = selectedMonth,
                                            logs = monthLogs,
                                            companyProfile = companyProfile
                                        ).onSuccess { file ->
                                            ReportExporter.shareExportedFile(context, file, "application/pdf")
                                        }.onFailure { err ->
                                            onFeedbackMessage(err.localizedMessage ?: "PDF export failed")
                                        }
                                    },
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("export_attendance_pdf_button")
                                ) {
                                    Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Export PDF")
                                }

                                OutlinedButton(
                                    onClick = {
                                        ReportExporter.exportAttendanceCsv(
                                            context = context,
                                            monthKey = selectedMonth,
                                            logs = monthLogs
                                        ).onSuccess { file ->
                                            ReportExporter.shareExportedFile(context, file, "text/csv")
                                        }.onFailure { err ->
                                            onFeedbackMessage(err.localizedMessage ?: "CSV export failed")
                                        }
                                    },
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("export_attendance_csv_button")
                                ) {
                                    Icon(Icons.Default.Share, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("CSV")
                                }

                                OutlinedButton(
                                    onClick = {
                                        OdfReportExporter.exportAttendanceOdf(
                                            context = context,
                                            monthKey = selectedMonth,
                                            logs = monthLogs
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
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("export_attendance_odf_button")
                                ) {
                                    Icon(Icons.Default.TableView, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("ODF (.ods)")
                                }
                            }
                        }

                        if (staffSummaries.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Default.CheckCircle,
                                    title = "No Logs for $selectedMonth",
                                    subtitle = "Staff GPS check-ins automatically aggregate into monthly PDF, CSV, and ODF (.ods) duty reports here."
                                )
                            }
                        } else {
                            item {
                                Text("Staff Duty Days & Total Hours", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
                            }
                            items(staffSummaries, key = { "sum_${it.staffUid}" }) { s ->
                                Card(
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(s.staffName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                            Text("${s.roleTitle} • ${s.totalPunchSessions} punches", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text("${s.totalDutyDays} Duty Day(s)", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                            Text("${"%.2f".format(Locale.US, s.totalHoursWorked)}h worked (Std ${"%.1f".format(Locale.US, s.expectedDutyHoursWithRecess)}h)", style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }
                            }
                            item {
                                Text("Detailed Check-In / Check-Out Sessions", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
                            }
                            items(
                                monthLogs.sortedWith(compareByDescending<AttendanceLog> { it.dateKey }.thenByDescending { it.checkInTimeMs }),
                                key = { "det_${it.id}" }
                            ) { log ->
                                val inTime = if (log.checkInTimeMs > 0L) IstTimeHelper.formatTimeSecondsIst(log.checkInTimeMs) else "-"
                                val outTime = log.checkOutTimeMs?.let { IstTimeHelper.formatTimeSecondsIst(it) } ?: "Open"
                                val hrs = ((log.checkOutTimeMs ?: log.checkInTimeMs) - log.checkInTimeMs).coerceAtLeast(0L) / 3_600_000.0
                                Card(
                                    shape = RoundedCornerShape(14.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text("${log.staffName} • ${log.dateKey}", style = MaterialTheme.typography.titleSmall)
                                            Text("In: $inTime | Out: $outTime", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(
                                                "In GPS: ${IstTimeHelper.formatLatLng(log.checkInLat, log.checkInLng)} (${log.checkInAddress})",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            if (log.checkOutTimeMs != null) {
                                                val outCoordsLabel = if (log.checkOutLat != null && log.checkOutLng != null) {
                                                    "${IstTimeHelper.formatLatLng(log.checkOutLat, log.checkOutLng)} (${log.checkOutAddress ?: "-"})"
                                                } else {
                                                    log.checkOutAddress ?: "-"
                                                }
                                                Text(
                                                    "Out GPS: $outCoordsLabel",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            if (log.hoursAdjustedByAdmin) {
                                                Text(
                                                    "Edited by Admin${if (log.hoursAdjustedNote.isNotBlank()) ": ${log.hoursAdjustedNote}" else ""}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.secondary
                                                )
                                            }
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text("${"%.2f".format(Locale.US, hrs)} hrs", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                            if (isAdmin) {
                                                IconButton(
                                                    onClick = { editingHoursLog = log },
                                                    modifier = Modifier.testTag("report_edit_worked_hours_${log.id}")
                                                ) {
                                                    Icon(Icons.Default.Edit, contentDescription = "Edit Worked Hours")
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

            "salary" -> {
                UiStateContent(staffSalariesState) { allSalaries ->
                    val visibleSalaries = remember(allSalaries, isAdmin, currentUserUid) {
                        if (isAdmin) allSalaries else allSalaries.filter { it.staffUid == currentUserUid }
                    }
                    val logs = (attendanceState as? UiState.Success)?.data ?: emptyList()
                    val allHolidays = (paidHolidaysState as? UiState.Success)?.data ?: emptyList()
                    val availableMonths = remember(logs, allHolidays, selectedMonth) {
                        (logs.map { it.monthKey } + allHolidays.map { it.monthKey } + selectedMonth)
                            .filter { it.isNotBlank() }
                            .distinct()
                            .sortedDescending()
                    }
                    val holidaySummary = remember(selectedMonth, allHolidays) {
                        OperationsHelpers.computeMonthPaidHolidays(selectedMonth, allHolidays)
                    }
                    val payslips = remember(visibleSalaries, logs, selectedMonth, allHolidays) {
                        visibleSalaries.map { profile ->
                            OperationsHelpers.computeStaffPayslip(
                                profile = profile,
                                attendanceLogs = logs,
                                monthKey = selectedMonth,
                                paidHolidays = allHolidays
                            )
                        }
                    }

                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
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
                                                text = if (isAdmin) "Staff Salary, UAN/IP & Monthly Payroll" else "My Statutory IDs, Salary & Payslip",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                            Text(
                                                text = if (isAdmin) {
                                                    "Admin-only edit, delete & Recycle Bin restore. Staff view strictly their own UAN, IP & payslip."
                                                } else {
                                                    "Private read-only view for your UAN No., IP No., salary & deductions managed by Admin."
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                            )
                                        }
                                        if (isAdmin) {
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Button(
                                                onClick = { showAddSalaryDialog = true },
                                                modifier = Modifier
                                                    .height(48.dp)
                                                    .testTag("add_staff_salary_button")
                                            ) {
                                                Icon(Icons.Default.Add, contentDescription = null)
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Add Salary")
                                            }
                                        }
                                    }

                                    Text(
                                        text = "Formula: X = Paid Holidays (1d / 8.5h: Sundays + National Holidays)  |  A = Working Hrs / 8.5  |  B = Salary / ${OperationsHelpers.daysInMonth(selectedMonth)}d  |  Gross C = (A + X) * B  |  D = 12% Basic EPF + Rs. 130 P-Tax + 3.25% C ESI + Other  |  Net N = C - D",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )

                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        availableMonths.forEach { m ->
                                            FilterChip(
                                                selected = selectedMonth == m,
                                                onClick = { selectedMonth = m },
                                                label = { Text("$m (${OperationsHelpers.daysInMonth(m)}d)") }
                                            )
                                        }
                                    }

                                    if (payslips.isNotEmpty()) {
                                        if (isAdmin) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column {
                                                    Text("Staff", style = MaterialTheme.typography.labelSmall)
                                                    Text("${payslips.size}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                                }
                                                Column {
                                                    Text("Gross Total (C)", style = MaterialTheme.typography.labelSmall)
                                                    Text("Rs ${"%,.0f".format(Locale.US, payslips.sumOf { it.grossSalaryC })}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                                }
                                                Column {
                                                    Text("Deductions", style = MaterialTheme.typography.labelSmall)
                                                    Text("Rs ${"%,.0f".format(Locale.US, payslips.sumOf { it.totalDeduction })}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                                }
                                                Column {
                                                    Text("Net Payable", style = MaterialTheme.typography.labelSmall)
                                                    Text("Rs ${"%,.0f".format(Locale.US, payslips.sumOf { it.netPayableSalary })}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            if (isAdmin) {
                                                OutlinedButton(
                                                    onClick = {
                                                        val pdfRes = ReportExporter.exportSalaryReportPdf(
                                                            context = context,
                                                            monthKey = selectedMonth,
                                                            payslips = payslips,
                                                            companyProfile = companyProfile,
                                                            singleStaffOnly = false
                                                        )
                                                        val csvFile = ReportExporter.exportSalaryReportCsv(
                                                            context = context,
                                                            monthKey = selectedMonth,
                                                            payslips = payslips
                                                        ).getOrNull()
                                                        val odfFile = OdfReportExporter.exportSalaryReportOdf(
                                                            context = context,
                                                            monthKey = selectedMonth,
                                                            payslips = payslips
                                                        ).getOrNull()
                                                        pdfRes.onSuccess { pdfFile ->
                                                            reportPreview = ReportPreviewPayload(
                                                                title = "Salary Report Preview",
                                                                subtitle = "Month: $selectedMonth (${payslips.size} staff)",
                                                                pdfFile = pdfFile,
                                                                csvFile = csvFile,
                                                                odfFile = odfFile,
                                                                shareSubject = "Super Service Salary Report ($selectedMonth)"
                                                            )
                                                        }.onFailure { err ->
                                                            onFeedbackMessage(err.localizedMessage ?: "Salary preview failed")
                                                        }
                                                    },
                                                    modifier = Modifier
                                                        .height(48.dp)
                                                        .testTag("preview_salary_report_button")
                                                ) {
                                                    Icon(Icons.Default.Visibility, contentDescription = null)
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text("Preview Report")
                                                }
                                            }
                                            Button(
                                                onClick = {
                                                    ReportExporter.exportSalaryReportPdf(
                                                        context = context,
                                                        monthKey = selectedMonth,
                                                        payslips = payslips,
                                                        companyProfile = companyProfile,
                                                        singleStaffOnly = !isAdmin && payslips.size == 1
                                                    ).onSuccess { file ->
                                                        ReportExporter.shareExportedFile(context, file, "application/pdf")
                                                    }.onFailure { err ->
                                                        onFeedbackMessage(err.localizedMessage ?: "Payslip PDF failed")
                                                    }
                                                },
                                                modifier = Modifier
                                                    .height(48.dp)
                                                    .testTag("export_salary_report_pdf_button")
                                            ) {
                                                Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(if (isAdmin) "Salary Report PDF" else "My Payslip PDF")
                                            }
                                            if (isAdmin) {
                                                OutlinedButton(
                                                    onClick = {
                                                        ReportExporter.exportSalaryReportCsv(
                                                            context = context,
                                                            monthKey = selectedMonth,
                                                            payslips = payslips
                                                        ).onSuccess { file ->
                                                            ReportExporter.shareExportedFile(context, file, "text/csv")
                                                        }.onFailure { err ->
                                                            onFeedbackMessage(err.localizedMessage ?: "CSV export failed")
                                                        }
                                                    },
                                                    modifier = Modifier
                                                        .height(48.dp)
                                                        .testTag("export_salary_report_csv_button")
                                                ) {
                                                    Icon(Icons.Default.Share, contentDescription = null)
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text("CSV")
                                                }
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    OdfReportExporter.exportSalaryReportOdf(
                                                        context = context,
                                                        monthKey = selectedMonth,
                                                        payslips = payslips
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
                                                modifier = Modifier
                                                    .height(48.dp)
                                                    .testTag("export_salary_report_odf_button")
                                            ) {
                                                Icon(Icons.Default.TableView, contentDescription = null)
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("ODF (.ods)")
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            val monthSundays = remember(selectedMonth) {
                                OperationsHelpers.listSundaysInMonth(selectedMonth)
                            }
                            val adminNationalHolidays = remember(holidaySummary) {
                                holidaySummary.adminMarkedHolidays
                            }
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("paid_holidays_summary_card")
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
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(
                                                    Icons.Default.CalendarToday,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.secondary
                                                )
                                                Text(
                                                    "Paid Holidays (X) — $selectedMonth",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                            val extraNatCount = adminNationalHolidays.count { it.dateKey !in holidaySummary.countedSundayDates }
                                            Text(
                                                "X = ${"%.2f".format(Locale.US, holidaySummary.paidHolidayDaysX)} working days (${"%.1f".format(Locale.US, holidaySummary.totalPaidHolidayHours)} hrs) • ${holidaySummary.countedSundayDates.size} Sundays + $extraNatCount National/Public",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (isAdmin) {
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Button(
                                                onClick = { showAddHolidayDialog = true },
                                                modifier = Modifier
                                                    .height(48.dp)
                                                    .testTag("add_paid_holiday_button")
                                            ) {
                                                Icon(Icons.Default.Add, contentDescription = null)
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Mark Holiday")
                                            }
                                        }
                                    }

                                    Text(
                                        text = if (isAdmin) {
                                            "Sundays (auto paid 8.5h = 1 day; tap chip to toggle Working Sunday):"
                                        } else {
                                            "Sundays counted in X (8.5h = 1 paid day each):"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        monthSundays.forEach { sunDate ->
                                            val isCounted = sunDate in holidaySummary.countedSundayDates
                                            val shortDay = sunDate.takeLast(2)
                                            FilterChip(
                                                selected = isCounted,
                                                onClick = {
                                                    if (isAdmin) {
                                                        onToggleSundayHoliday(selectedMonth, sunDate, isCounted)
                                                    }
                                                },
                                                enabled = isAdmin || isCounted,
                                                label = {
                                                    Text(if (isCounted) "Sun $shortDay (Paid)" else "Sun $shortDay (Work)")
                                                },
                                                modifier = Modifier.testTag("sunday_chip_$sunDate")
                                            )
                                        }
                                    }

                                    HorizontalDivider()

                                    Text(
                                        "Admin-Marked National / Public Paid Holidays",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    if (adminNationalHolidays.isEmpty()) {
                                        Text(
                                            text = if (isAdmin) {
                                                "No extra National/Public holidays marked for $selectedMonth. Tap 'Mark Holiday' to add Republic Day, Independence Day, Puja, or Company Off."
                                            } else {
                                                "No additional National/Public holidays marked by Admin for $selectedMonth."
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    } else {
                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            adminNationalHolidays.forEach { h ->
                                                Surface(
                                                    shape = RoundedCornerShape(12.dp),
                                                    color = MaterialTheme.colorScheme.surface,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .testTag("paid_holiday_row_${h.id}")
                                                ) {
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Text(
                                                                "${h.dateKey} • ${h.title}",
                                                                style = MaterialTheme.typography.titleSmall,
                                                                fontWeight = FontWeight.SemiBold
                                                            )
                                                            val typeText = when (h.holidayType) {
                                                                "national_holiday" -> "National Holiday"
                                                                "company_holiday" -> "Company Holiday"
                                                                else -> "Paid Off"
                                                            }
                                                            Text(
                                                                "$typeText • ${"%.1f".format(Locale.US, h.paidHours)}h (${"%.2f".format(Locale.US, h.workingDaysEquivalent())} d)${if (h.notes.isNotBlank()) " • ${h.notes}" else ""}",
                                                                style = MaterialTheme.typography.bodySmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                                            )
                                                        }
                                                        if (isAdmin) {
                                                            Row {
                                                                IconButton(
                                                                    onClick = { editingHoliday = h },
                                                                    modifier = Modifier.testTag("edit_holiday_${h.id}")
                                                                ) {
                                                                    Icon(Icons.Default.Edit, contentDescription = "Edit Paid Holiday")
                                                                }
                                                                IconButton(
                                                                    onClick = { deletingHoliday = h },
                                                                    modifier = Modifier.testTag("delete_holiday_${h.id}")
                                                                ) {
                                                                    Icon(
                                                                        Icons.Default.Delete,
                                                                        contentDescription = "Delete Paid Holiday",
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

                        if (payslips.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Default.AccountBalanceWallet,
                                    title = if (isAdmin) "No Staff Salary Profiles Yet" else "Salary Profile Not Configured Yet",
                                    subtitle = if (isAdmin) {
                                        "Tap 'Add Salary' above to set UAN No., IP No., Basic Pay, Allowance, Monthly Salary, and EPF/ESI/P-Tax deductions for staff."
                                    } else {
                                        "Super Service Admin will configure your UAN No., IP No., salary structure, and deduction rules here."
                                    }
                                )
                            }
                        } else {
                            items(payslips, key = { it.profile.id.ifBlank { it.profile.staffUid } }) { payslip ->
                                StaffSalaryPayslipCard(
                                    payslip = payslip,
                                    isAdmin = isAdmin,
                                    onPreviewPayslip = {
                                        val pdfRes = ReportExporter.exportSalaryReportPdf(
                                            context = context,
                                            monthKey = selectedMonth,
                                            payslips = listOf(payslip),
                                            companyProfile = companyProfile,
                                            singleStaffOnly = true
                                        )
                                        val csvFile = ReportExporter.exportSalaryReportCsv(
                                            context = context,
                                            monthKey = selectedMonth,
                                            payslips = listOf(payslip)
                                        ).getOrNull()
                                        pdfRes.onSuccess { pdfFile ->
                                            reportPreview = ReportPreviewPayload(
                                                title = "Payslip Preview: ${payslip.profile.staffName}",
                                                subtitle = "Month: $selectedMonth • UAN: ${payslip.profile.uanNumber.ifBlank { "-" }}",
                                                pdfFile = pdfFile,
                                                csvFile = csvFile,
                                                shareSubject = "Payslip - ${payslip.profile.staffName} ($selectedMonth)"
                                            )
                                        }.onFailure { err ->
                                            onFeedbackMessage(err.localizedMessage ?: "Payslip preview failed")
                                        }
                                    },
                                    onExportPayslipPdf = {
                                        ReportExporter.exportSalaryReportPdf(
                                            context = context,
                                            monthKey = selectedMonth,
                                            payslips = listOf(payslip),
                                            companyProfile = companyProfile,
                                            singleStaffOnly = true
                                        ).onSuccess { file ->
                                            ReportExporter.shareExportedFile(context, file, "application/pdf")
                                        }.onFailure { err ->
                                            onFeedbackMessage(err.localizedMessage ?: "Payslip PDF failed")
                                        }
                                    },
                                    onEditClick = { editingSalary = payslip.profile },
                                    onDeleteClick = { deletingSalary = payslip.profile }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    editingStaff?.let { staff ->
        StaffOversightEditorDialog(
            staff = staff,
            departments = departmentsList,
            onDismiss = { editingStaff = null },
            onSave = { updated ->
                onUpdateStaffByAdmin(updated)
                editingStaff = null
            }
        )
    }

    deletingStaff?.let { staff ->
        AdminDeleteConfirmDialog(
            title = "Move Staff Record to Recycle Bin?",
            message = "Remove ${staff.fullName} (${staff.roleTitle}) from the staff directory? It will stay recoverable for 60 days.",
            confirmTag = "confirm_delete_staff_button",
            onDismiss = { deletingStaff = null },
            onConfirm = {
                onDeleteStaff(staff.uid)
                deletingStaff = null
            }
        )
    }

    if (showAddClientDialog) {
        ClientEditorDialog(
            existingClient = null,
            onDismiss = { showAddClientDialog = false },
            onSave = { client ->
                onCreateClient(client)
                showAddClientDialog = false
            }
        )
    }

    editingClient?.let { client ->
        ClientEditorDialog(
            existingClient = client,
            onDismiss = { editingClient = null },
            onSave = { updated ->
                onUpdateClient(updated)
                editingClient = null
            }
        )
    }

    deletingClient?.let { client ->
        AdminDeleteConfirmDialog(
            title = "Move Client to Recycle Bin?",
            message = "Remove ${client.clientName} from the client directory? Recoverable in Recycle Bin for 60 days.",
            confirmTag = "confirm_delete_client_button",
            onDismiss = { deletingClient = null },
            onConfirm = {
                onDeleteClient(client.id)
                deletingClient = null
            }
        )
    }

    if (showAddDeptDialog) {
        DepartmentEditorDialog(
            existingDepartment = null,
            onDismiss = { showAddDeptDialog = false },
            onSave = { dept ->
                onCreateDepartment(dept)
                showAddDeptDialog = false
            }
        )
    }

    editingDept?.let { dept ->
        DepartmentEditorDialog(
            existingDepartment = dept,
            onDismiss = { editingDept = null },
            onSave = { updated ->
                onUpdateDepartment(updated)
                editingDept = null
            }
        )
    }

    deletingDept?.let { dept ->
        AdminDeleteConfirmDialog(
            title = "Move Department to Recycle Bin?",
            message = "Remove '${dept.name}' (${dept.code})? Recoverable in Recycle Bin for 60 days.",
            confirmTag = "confirm_delete_department_button",
            onDismiss = { deletingDept = null },
            onConfirm = {
                onDeleteDepartment(dept.id)
                deletingDept = null
            }
        )
    }

    deletingAttendance?.let { log ->
        AdminDeleteConfirmDialog(
            title = "Move Attendance Log to Recycle Bin?",
            message = "Remove GPS attendance record for ${log.staffName} on ${log.dateKey}? Recoverable for 60 days.",
            onDismiss = { deletingAttendance = null },
            onConfirm = {
                onDeleteAttendanceLog(log.id)
                deletingAttendance = null
            }
        )
    }

    if (isAdmin) {
        remarkingAttendance?.let { log ->
            AttendanceRemarkEditorDialog(
                log = log,
                onDismiss = { remarkingAttendance = null },
                onSave = { remarkText, category ->
                    onSaveAttendanceRemark(log.id, remarkText, category)
                    remarkingAttendance = null
                },
                onRequestDelete = {
                    remarkingAttendance = null
                    deletingRemarkLog = log
                }
            )
        }

        deletingRemarkLog?.let { log ->
            AdminDeleteConfirmDialog(
                title = "Move Attendance Remark to Recycle Bin?",
                message = "Clear the Admin remark on ${log.staffName} (${log.dateKey})? It will stay recoverable in Recycle Bin for 60 days without deleting the attendance check-in record.",
                confirmTag = "confirm_delete_attendance_remark_button",
                onDismiss = { deletingRemarkLog = null },
                onConfirm = {
                    onDeleteAttendanceRemark(log)
                    deletingRemarkLog = null
                }
            )
        }

        editingHoursLog?.let { log ->
            AdminEditWorkedHoursDialog(
                log = log,
                onDismiss = { editingHoursLog = null },
                onSave = { newInMs, newOutMs, note ->
                    onUpdateAttendanceWorkedHours(log.id, newInMs, newOutMs, note)
                    editingHoursLog = null
                }
            )
        }

        if (showAddSalaryDialog) {
            StaffSalaryEditorDialog(
                existingProfile = null,
                staffList = allStaffList,
                configuredStaffUids = ((staffSalariesState as? UiState.Success)?.data ?: emptyList()).map { it.staffUid }.toSet(),
                onDismiss = { showAddSalaryDialog = false },
                onSave = { profile ->
                    onCreateStaffSalary(profile)
                    showAddSalaryDialog = false
                }
            )
        }

        editingSalary?.let { salary ->
            StaffSalaryEditorDialog(
                existingProfile = salary,
                staffList = allStaffList,
                configuredStaffUids = emptySet(),
                onDismiss = { editingSalary = null },
                onSave = { updated ->
                    onUpdateStaffSalary(updated)
                    editingSalary = null
                }
            )
        }

        deletingSalary?.let { salary ->
            AdminDeleteConfirmDialog(
                title = "Move Staff Salary Record to Recycle Bin?",
                message = "Remove salary & statutory IDs (UAN: ${salary.uanNumber.ifBlank { "-" }}, IP: ${salary.ipNumber.ifBlank { "-" }}) for ${salary.staffName}? Recoverable in Admin Recycle Bin for 60 days.",
                confirmTag = "confirm_delete_salary_button",
                onDismiss = { deletingSalary = null },
                onConfirm = {
                    onDeleteStaffSalary(salary.id)
                    deletingSalary = null
                }
            )
        }

        if (showAddHolidayDialog) {
            PaidHolidayEditorDialog(
                existingHoliday = null,
                defaultMonthKey = selectedMonth,
                onDismiss = { showAddHolidayDialog = false },
                onSave = { holiday ->
                    onCreatePaidHoliday(holiday)
                    selectedMonth = holiday.monthKey
                    showAddHolidayDialog = false
                }
            )
        }

        editingHoliday?.let { holiday ->
            PaidHolidayEditorDialog(
                existingHoliday = holiday,
                defaultMonthKey = selectedMonth,
                onDismiss = { editingHoliday = null },
                onSave = { updated ->
                    onUpdatePaidHoliday(updated)
                    selectedMonth = updated.monthKey
                    editingHoliday = null
                }
            )
        }

        deletingHoliday?.let { holiday ->
            AdminDeleteConfirmDialog(
                title = "Move Paid Holiday to Recycle Bin?",
                message = "Remove paid holiday '${holiday.title}' (${holiday.dateKey})? Recoverable in Admin Recycle Bin for 60 days.",
                confirmTag = "confirm_delete_holiday_button",
                onDismiss = { deletingHoliday = null },
                onConfirm = {
                    onDeletePaidHoliday(holiday.id)
                    deletingHoliday = null
                }
            )
        }
    }

    reportPreview?.let { payload ->
        ReportPreviewDialog(
            payload = payload,
            onFeedbackMessage = onFeedbackMessage,
            onDismiss = { reportPreview = null }
        )
    }
}

private fun attendanceRemarkCategoryLabel(category: String): String = when (category) {
    "false_attendance" -> "False Attendance"
    "location_mismatch" -> "Location Mismatch"
    "late_entry" -> "Late Entry"
    "general_note" -> "General Note"
    else -> "Admin Note"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminEditWorkedHoursDialog(
    log: AttendanceLog,
    onDismiss: () -> Unit,
    onSave: (newCheckInMs: Long, newCheckOutMs: Long, note: String) -> Unit
) {
    val initialHours = remember(log.id) {
        if (log.checkOutTimeMs != null) log.workedHours() else 8.5
    }
    var checkInTimeText by remember(log.id) {
        mutableStateOf(
            if (log.checkInTimeMs > 0L) IstTimeHelper.formatTime24Ist(log.checkInTimeMs) else "09:30"
        )
    }
    var hoursText by remember(log.id) {
        mutableStateOf("%.2f".format(Locale.US, initialHours))
    }
    var noteText by remember(log.id) {
        mutableStateOf(log.hoursAdjustedNote)
    }
    var errorText by remember { mutableStateOf<String?>(null) }

    val computedInMs = remember(log.id, log.checkInTimeMs, checkInTimeText) {
        val parts = checkInTimeText.trim().split(":")
        val hh = parts.getOrNull(0)?.toIntOrNull()
        val mm = parts.getOrNull(1)?.toIntOrNull()
        if (hh != null && mm != null && hh in 0..23 && mm in 0..59 && log.checkInTimeMs > 0L) {
            IstTimeHelper.buildTimestampOnSameIstDate(log.checkInTimeMs, hh, mm)
        } else null
    }
    val parsedHours = hoursText.trim().toDoubleOrNull()
    val previewOutMs = if (computedInMs != null && parsedHours != null && parsedHours in 0.0..24.0) {
        computedInMs + (parsedHours * 3_600_000.0).roundToLong()
    } else null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Edit Staff Worked Hours",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "${log.staffName} • ${log.dateKey}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Current recorded: ${"%.2f".format(Locale.US, log.workedHours())} hrs (${if (log.checkOutTimeMs != null) "Checked Out" else "Open Shift"}). Updates monthly attendance & payslip immediately.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text("Quick Worked-Hours Presets:", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(
                        "4.00" to "4.0h (Half)",
                        "8.50" to "8.5h (Std)",
                        "9.50" to "9.5h (+1h)",
                        "10.50" to "10.5h (+2h)"
                    ).forEach { (hrsVal, label) ->
                        FilterChip(
                            selected = hoursText.trim() == hrsVal,
                            onClick = { hoursText = hrsVal; errorText = null },
                            label = { Text(label) }
                        )
                    }
                }

                OutlinedTextField(
                    value = hoursText,
                    onValueChange = { hoursText = it; errorText = null },
                    label = { Text("Total Worked Hours (0 - 24 hrs) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_worked_hours_input")
                )

                OutlinedTextField(
                    value = checkInTimeText,
                    onValueChange = { checkInTimeText = it; errorText = null },
                    label = { Text("Check-In Time (HH:mm IST, 24-hour)") },
                    placeholder = { Text("09:30") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_checkin_time_input")
                )

                if (computedInMs != null && previewOutMs != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Shift Window (IST): ${IstTimeHelper.formatTimeShortIst(computedInMs)} → ${IstTimeHelper.formatTimeShortIst(previewOutMs)} (${"%.2f".format(Locale.US, parsedHours ?: 0.0)} hrs)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = { Text("Admin Edit Reason / Note (Optional)") },
                    placeholder = { Text("e.g., Corrected missed check-out punch") },
                    minLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_worked_hours_note_input")
                )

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
                    val inMs = computedInMs
                    val hrs = parsedHours
                    val outMs = previewOutMs
                    when {
                        inMs == null -> errorText = "Enter Check-In time in HH:mm 24-hour format (e.g., 09:30)."
                        hrs == null || hrs < 0.0 || hrs > 24.0 -> errorText = "Worked hours must be between 0 and 24."
                        outMs == null || outMs < inMs -> errorText = "Invalid check-out calculation."
                        else -> onSave(inMs, outMs, noteText.trim())
                    }
                },
                modifier = Modifier
                    .height(48.dp)
                    .testTag("save_worked_hours_button")
            ) {
                Text("Save Hours")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.height(48.dp)
            ) {
                Text("Cancel")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AttendanceRemarkEditorDialog(
    log: AttendanceLog,
    onDismiss: () -> Unit,
    onSave: (remark: String, remarkCategory: String) -> Unit,
    onRequestDelete: () -> Unit
) {
    var selectedCategory by remember(log.id) {
        mutableStateOf(log.remarkCategory.ifBlank { "false_attendance" })
    }
    var remarkText by remember(log.id) { mutableStateOf(log.adminRemarks) }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (log.hasAdminRemark()) "Manage Attendance Remark" else "Add Attendance Remark",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "${log.staffName} • ${log.dateKey} (${log.roleTitle})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                Text(
                    text = "Staff members can view this remark on their attendance log, while only Admin can add, edit, delete, or restore it.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text("Flag Category", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(
                        "false_attendance" to "False Attendance",
                        "location_mismatch" to "Location Mismatch",
                        "late_entry" to "Late Entry",
                        "general_note" to "General Note"
                    ).forEach { (key, label) ->
                        FilterChip(
                            selected = selectedCategory == key,
                            onClick = {
                                selectedCategory = key
                                errorText = null
                            },
                            label = { Text(label) },
                            modifier = Modifier.testTag("remark_category_$key")
                        )
                    }
                }

                Text("Quick False-Attendance Presets", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(
                        "False attendance flagged — GPS location outside assigned beat.",
                        "Duplicate or proxy check-in suspected; duty requires verification.",
                        "Checked in without physical presence at client site."
                    ).forEachIndexed { idx, preset ->
                        FilterChip(
                            selected = remarkText.trim() == preset,
                            onClick = {
                                selectedCategory = "false_attendance"
                                remarkText = preset
                                errorText = null
                            },
                            label = { Text(preset.take(28) + "...") },
                            modifier = Modifier.testTag("remark_preset_$idx")
                        )
                    }
                }

                OutlinedTextField(
                    value = remarkText,
                    onValueChange = {
                        remarkText = it.take(500)
                        errorText = null
                    },
                    label = { Text("Admin Remark *") },
                    placeholder = { Text("Enter reason or clarification note for this attendance entry") },
                    minLines = 3,
                    maxLines = 5,
                    supportingText = { Text("${remarkText.length}/500") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("attendance_remark_input")
                )

                if (errorText != null) {
                    Text(
                        text = errorText ?: "",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                if (log.hasAdminRemark()) {
                    OutlinedButton(
                        onClick = onRequestDelete,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("delete_attendance_remark_button")
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Move Remark to Recycle Bin")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = remarkText.trim()
                    if (trimmed.length < 3) {
                        errorText = "Please enter at least 3 characters for the remark."
                    } else {
                        onSave(trimmed, selectedCategory)
                    }
                },
                modifier = Modifier
                    .height(48.dp)
                    .testTag("save_attendance_remark_button")
            ) {
                Text(if (log.hasAdminRemark()) "Update Remark" else "Save Remark")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.height(48.dp)
            ) {
                Text("Cancel")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StaffMemberCard(
    member: StaffMember,
    isAdmin: Boolean,
    onCallClick: () -> Unit,
    onMessageClick: () -> Unit,
    onManageClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(member.fullName, style = MaterialTheme.typography.titleMedium)
                    Text("${member.roleTitle} • ${member.department}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                }
                StatusPill(member.status)
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text("Phone: ${member.phone}  |  Email: ${member.email}", style = MaterialTheme.typography.bodySmall)
            if (member.permissions.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    member.permissions.forEach { perm ->
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = perm.replace("_", " "),
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onCallClick,
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Icon(Icons.Default.Call, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Call")
                }
                OutlinedButton(
                    onClick = onMessageClick,
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Icon(Icons.Default.Forum, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Message")
                }
            }
            if (isAdmin) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = onManageClick,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("manage_staff_${member.uid}")
                    ) {
                        Icon(Icons.Default.ManageAccounts, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (member.status == "pending") "Approve & Edit" else "Edit Details & Roles")
                    }
                    IconButton(
                        onClick = onDeleteClick,
                        modifier = Modifier.testTag("delete_staff_${member.uid}")
                    ) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = "Delete Staff",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ClientProfileCard(
    client: ClientProfile,
    isAdmin: Boolean,
    onCallClick: () -> Unit,
    onMessageClick: () -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = client.serviceScope.replace("_", " ").uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(client.clientName, style = MaterialTheme.typography.titleMedium)
                    if (client.contactPerson.isNotBlank()) {
                        Text("Contact: ${client.contactPerson}", style = MaterialTheme.typography.bodySmall)
                    }
                }
                StatusPill(client.status)
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                "Ph: ${client.phone}${if (client.email.isNotBlank()) " • ${client.email}" else ""}",
                style = MaterialTheme.typography.bodySmall
            )
            if (client.gstin.isNotBlank()) {
                Text("GSTIN: ${client.gstin}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
            Text(
                "Address: ${client.address}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (client.notes.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text("Notes: ${client.notes}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onCallClick,
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Icon(Icons.Default.Call, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Call")
                }
                OutlinedButton(
                    onClick = onMessageClick,
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Icon(Icons.Default.Forum, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Comms Hub")
                }
            }
            if (isAdmin) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onEditClick,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("edit_client_${client.id}")
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Edit Client")
                    }
                    IconButton(
                        onClick = onDeleteClick,
                        modifier = Modifier.testTag("delete_client_${client.id}")
                    ) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = "Delete Client",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DepartmentCard(
    department: Department,
    isAdmin: Boolean,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = department.code,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(department.name, style = MaterialTheme.typography.titleMedium)
                    if (department.headName.isNotBlank()) {
                        Text(
                            "Lead: ${department.headName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
                StatusPill(if (department.isActive) "active" else "inactive")
            }
            if (department.description.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    department.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (isAdmin) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onEditClick,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("edit_department_${department.id}")
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Edit Department")
                    }
                    IconButton(
                        onClick = onDeleteClick,
                        modifier = Modifier.testTag("delete_department_${department.id}")
                    ) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = "Delete Department",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StaffSalaryPayslipCard(
    payslip: StaffPayslip,
    isAdmin: Boolean,
    onPreviewPayslip: () -> Unit,
    onExportPayslipPdf: () -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val profile = payslip.profile
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("salary_card_${profile.staffUid}")
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(profile.staffName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        listOf(profile.roleTitle, profile.department).filter { it.isNotBlank() }.joinToString(" • ").ifBlank { "Super Service Staff" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StatusPill(payslip.monthKey)
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "UAN No: ${profile.uanNumber.ifBlank { "Not Entered" }}   |   IP No: ${profile.ipNumber.ifBlank { "Not Entered" }}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        "Basic: Rs ${"%,.2f".format(Locale.US, profile.basicSalary)}  •  Allowance: Rs ${"%,.2f".format(Locale.US, profile.allowanceAmount)}  •  Admin Salary: Rs ${"%,.2f".format(Locale.US, payslip.enteredMonthlySalary)}",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            Text("Payslip Breakdown (${payslip.daysInMonth} days in ${payslip.monthKey})", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
            Text(
                "Total Working Hours: ${"%.2f".format(Locale.US, payslip.totalWorkingHours)} hrs (${payslip.distinctDutyDays} duty days)",
                style = MaterialTheme.typography.bodySmall
            )
            Text(
                "Working Day (A = Hrs / 8.5): ${"%.2f".format(Locale.US, payslip.workingDaysEquivalentA)}   |   Paid Holiday (X): ${"%.2f".format(Locale.US, payslip.paidHolidayDaysX)} (${payslip.sundayHolidayCount} Sun + ${payslip.adminHolidayCount} Nat)",
                style = MaterialTheme.typography.bodySmall
            )
            Text(
                "Total Payable Days (A + X): ${"%.2f".format(Locale.US, payslip.totalPayableDaysAX)}   |   Daily Wage (B = Salary / ${payslip.daysInMonth}): Rs ${"%,.2f".format(Locale.US, payslip.dailyWageB)}",
                style = MaterialTheme.typography.bodySmall
            )
            Text(
                "Gross Salary C = (A + X) * B: Rs ${"%,.2f".format(Locale.US, payslip.grossSalaryC)}",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.28f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("Deductions Breakdown (D)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "EPF (${"%.2f".format(Locale.US, profile.epfPercent)}% of Basic): Rs ${"%,.2f".format(Locale.US, payslip.epfDeduction)}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "P-Tax: Rs ${"%,.2f".format(Locale.US, payslip.pTaxDeduction)}   |   ESI (${"%.2f".format(Locale.US, profile.esiPercent)}% of Gross C): Rs ${"%,.2f".format(Locale.US, payslip.esiDeduction)}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (payslip.otherDeduction > 0.0 || profile.otherDeductionNote.isNotBlank()) {
                        Text(
                            "Other Deduction: Rs ${"%,.2f".format(Locale.US, payslip.otherDeduction)} ${if (profile.otherDeductionNote.isNotBlank()) "(${profile.otherDeductionNote})" else ""}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Text(
                        "Total Deduction (D): Rs ${"%,.2f".format(Locale.US, payslip.totalDeduction)}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Net Salary (N = C - D)", style = MaterialTheme.typography.labelMedium)
                        if (payslip.rawNetSalary < 0.0) {
                            Text(
                                "Pending attendance hours (Raw: -Rs ${"%,.2f".format(Locale.US, kotlin.math.abs(payslip.rawNetSalary))})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    Text(
                        "Rs ${"%,.2f".format(Locale.US, payslip.netPayableSalary)}",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (isAdmin) {
                    Button(
                        onClick = onPreviewPayslip,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("preview_single_payslip_${profile.staffUid}")
                    ) {
                        Icon(Icons.Default.Visibility, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Preview")
                    }
                }
                OutlinedButton(
                    onClick = onExportPayslipPdf,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("export_single_payslip_${profile.staffUid}")
                ) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Payslip PDF")
                }
                if (isAdmin) {
                    OutlinedButton(
                        onClick = onEditClick,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("edit_salary_${profile.staffUid}")
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Edit")
                    }
                    IconButton(
                        onClick = onDeleteClick,
                        modifier = Modifier.testTag("delete_salary_${profile.staffUid}")
                    ) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = "Delete Salary Profile",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StaffSalaryEditorDialog(
    existingProfile: StaffSalaryProfile?,
    staffList: List<StaffMember>,
    configuredStaffUids: Set<String>,
    onDismiss: () -> Unit,
    onSave: (StaffSalaryProfile) -> Unit
) {
    val isEdit = existingProfile != null
    val selectableStaff = remember(staffList, configuredStaffUids, isEdit) {
        if (isEdit) {
            staffList
        } else {
            staffList.filter { it.uid !in configuredStaffUids }.sortedBy { if (it.status == "approved") 0 else 1 }
        }
    }
    var selectedStaff by remember(existingProfile) {
        mutableStateOf(
            if (existingProfile != null) {
                staffList.firstOrNull { it.uid == existingProfile.staffUid }
            } else {
                selectableStaff.firstOrNull()
            }
        )
    }
    var uanInput by remember(existingProfile) { mutableStateOf(existingProfile?.uanNumber ?: "") }
    var ipInput by remember(existingProfile) { mutableStateOf(existingProfile?.ipNumber ?: "") }
    var basicInput by remember(existingProfile) {
        mutableStateOf(existingProfile?.basicSalary?.takeIf { it > 0.0 }?.toString() ?: "")
    }
    var allowanceInput by remember(existingProfile) {
        mutableStateOf(existingProfile?.allowanceAmount?.takeIf { it > 0.0 }?.toString() ?: "")
    }
    var monthlySalaryInput by remember(existingProfile) {
        mutableStateOf(existingProfile?.monthlySalary?.takeIf { it > 0.0 }?.toString() ?: "")
    }
    var epfPercentInput by remember(existingProfile) {
        mutableStateOf((existingProfile?.epfPercent ?: 12.0).toString())
    }
    var pTaxInput by remember(existingProfile) {
        mutableStateOf((existingProfile?.pTaxAmount ?: 130.0).toString())
    }
    var esiPercentInput by remember(existingProfile) {
        mutableStateOf((existingProfile?.esiPercent ?: 3.25).toString())
    }
    var otherDeductionInput by remember(existingProfile) {
        mutableStateOf(existingProfile?.otherDeduction?.takeIf { it > 0.0 }?.toString() ?: "0")
    }
    var otherDeductionNoteInput by remember(existingProfile) {
        mutableStateOf(existingProfile?.otherDeductionNote ?: "")
    }
    var errorText by remember { mutableStateOf<String?>(null) }

    val basicVal = basicInput.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val allowanceVal = allowanceInput.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val salaryVal = monthlySalaryInput.toDoubleOrNull()?.takeIf { it > 0.0 } ?: (basicVal + allowanceVal)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (isEdit) "Edit Staff Salary & Deductions" else "Add Staff UAN, IP & Salary",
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
                if (isEdit) {
                    Text(
                        "Staff: ${existingProfile?.staffName} (${existingProfile?.roleTitle})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                } else if (selectableStaff.isEmpty()) {
                    Text(
                        "All registered staff members already have salary profiles configured. Edit an existing card to make changes.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                } else {
                    Text("Select Staff Member *", style = MaterialTheme.typography.labelMedium)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        selectableStaff.forEach { member ->
                            FilterChip(
                                selected = selectedStaff?.uid == member.uid,
                                onClick = { selectedStaff = member; errorText = null },
                                label = { Text(member.fullName) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = uanInput,
                    onValueChange = { uanInput = it; errorText = null },
                    label = { Text("UAN No. (Universal Account No.)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("salary_uan_input")
                )
                OutlinedTextField(
                    value = ipInput,
                    onValueChange = { ipInput = it; errorText = null },
                    label = { Text("IP No. (ESIC Insurance No.)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("salary_ip_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = basicInput,
                        onValueChange = { basicInput = it; errorText = null },
                        label = { Text("Basic (Rs) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("salary_basic_input")
                    )
                    OutlinedTextField(
                        value = allowanceInput,
                        onValueChange = { allowanceInput = it; errorText = null },
                        label = { Text("Allowance (Rs)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("salary_allowance_input")
                    )
                }
                OutlinedTextField(
                    value = monthlySalaryInput,
                    onValueChange = { monthlySalaryInput = it; errorText = null },
                    label = { Text("Monthly Salary Entered by Admin (optional = Basic+Allowance)") },
                    placeholder = { Text("${"%.2f".format(Locale.US, basicVal + allowanceVal)}") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("salary_monthly_input")
                )
                Text(
                    "Effective Monthly Salary: Rs ${"%,.2f".format(Locale.US, salaryVal)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )

                Text("Statutory & Other Deductions", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = epfPercentInput,
                        onValueChange = { epfPercentInput = it },
                        label = { Text("EPF % Basic") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = pTaxInput,
                        onValueChange = { pTaxInput = it },
                        label = { Text("P-Tax (Rs)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = esiPercentInput,
                        onValueChange = { esiPercentInput = it },
                        label = { Text("ESI % of C") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = otherDeductionInput,
                        onValueChange = { otherDeductionInput = it },
                        label = { Text("Other Ded. (Rs)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = otherDeductionNoteInput,
                        onValueChange = { otherDeductionNoteInput = it },
                        label = { Text("Other Note") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (errorText != null) {
                    Text(errorText ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val targetStaffUid = existingProfile?.staffUid ?: selectedStaff?.uid ?: ""
                    val targetStaffName = existingProfile?.staffName ?: selectedStaff?.fullName ?: ""
                    val targetRole = existingProfile?.roleTitle ?: selectedStaff?.roleTitle ?: ""
                    val targetDept = existingProfile?.department ?: selectedStaff?.department ?: ""
                    val parsedBasic = basicInput.toDoubleOrNull()
                    val parsedAllowance = allowanceInput.toDoubleOrNull() ?: 0.0
                    val parsedMonthly = monthlySalaryInput.toDoubleOrNull() ?: 0.0
                    val parsedEpf = epfPercentInput.toDoubleOrNull() ?: 12.0
                    val parsedPTax = pTaxInput.toDoubleOrNull() ?: 130.0
                    val parsedEsi = esiPercentInput.toDoubleOrNull() ?: 3.25
                    val parsedOther = otherDeductionInput.toDoubleOrNull() ?: 0.0
                    when {
                        targetStaffUid.isBlank() || targetStaffName.length < 2 ->
                            errorText = "Select a registered staff member."
                        parsedBasic == null || parsedBasic < 0.0 ->
                            errorText = "Enter a valid Basic salary amount (0 or higher)."
                        parsedAllowance < 0.0 || parsedMonthly < 0.0 || parsedPTax < 0.0 || parsedOther < 0.0 ->
                            errorText = "Amounts must be 0 or higher."
                        parsedEpf !in 0.0..100.0 || parsedEsi !in 0.0..100.0 ->
                            errorText = "EPF % and ESI % must be between 0 and 100."
                        else -> onSave(
                            (existingProfile ?: StaffSalaryProfile()).copy(
                                staffUid = targetStaffUid,
                                staffName = targetStaffName,
                                roleTitle = targetRole,
                                department = targetDept,
                                uanNumber = uanInput.trim(),
                                ipNumber = ipInput.trim(),
                                basicSalary = parsedBasic,
                                allowanceAmount = parsedAllowance,
                                monthlySalary = if (parsedMonthly > 0.0) parsedMonthly else (parsedBasic + parsedAllowance),
                                epfPercent = parsedEpf,
                                esiPercent = parsedEsi,
                                pTaxAmount = parsedPTax,
                                otherDeduction = parsedOther,
                                otherDeductionNote = otherDeductionNoteInput.trim()
                            )
                        )
                    }
                },
                enabled = isEdit || selectableStaff.isNotEmpty(),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("save_staff_salary_button")
            ) {
                Text(if (isEdit) "Save Salary" else "Create Salary")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PaidHolidayEditorDialog(
    existingHoliday: PaidHoliday?,
    defaultMonthKey: String,
    onDismiss: () -> Unit,
    onSave: (PaidHoliday) -> Unit
) {
    val isEdit = existingHoliday != null
    val currentYear = defaultMonthKey.take(4).takeIf { it.length == 4 } ?: SimpleDateFormat("yyyy", Locale.US).format(Date())
    var dateInput by remember(existingHoliday) {
        mutableStateOf(existingHoliday?.dateKey?.ifBlank { "$defaultMonthKey-01" } ?: "$defaultMonthKey-01")
    }
    var titleInput by remember(existingHoliday) { mutableStateOf(existingHoliday?.title ?: "") }
    var typeInput by remember(existingHoliday) { mutableStateOf(existingHoliday?.holidayType ?: "national_holiday") }
    var paidHoursInput by remember(existingHoliday) {
        mutableStateOf((existingHoliday?.paidHours ?: CompanyInfo.STANDARD_DUTY_HOURS).toString())
    }
    var notesInput by remember(existingHoliday) { mutableStateOf(existingHoliday?.notes ?: "") }
    var errorText by remember { mutableStateOf<String?>(null) }

    val holidayPresets = listOf(
        Triple("$currentYear-01-26", "Republic Day", "national_holiday"),
        Triple("$currentYear-08-15", "Independence Day", "national_holiday"),
        Triple("$currentYear-10-02", "Gandhi Jayanti", "national_holiday"),
        Triple("$currentYear-12-25", "Christmas Day", "national_holiday")
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (isEdit) "Edit Paid Holiday" else "Mark Paid Holiday (8.5h = 1 Day)",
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
                if (!isEdit) {
                    Text("Quick National Holiday Presets", style = MaterialTheme.typography.labelMedium)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        holidayPresets.forEach { (presetDate, presetTitle, presetType) ->
                            FilterChip(
                                selected = dateInput == presetDate && titleInput == presetTitle,
                                onClick = {
                                    dateInput = presetDate
                                    titleInput = presetTitle
                                    typeInput = presetType
                                    errorText = null
                                },
                                label = { Text("${presetDate.takeLast(5)} $presetTitle") }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = dateInput,
                    onValueChange = { dateInput = it; errorText = null },
                    label = { Text("Holiday Date (YYYY-MM-DD) *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("paid_holiday_date_input")
                )
                OutlinedTextField(
                    value = titleInput,
                    onValueChange = { titleInput = it; errorText = null },
                    label = { Text("Holiday Name / Occasion *") },
                    placeholder = { Text("e.g., Independence Day, Durga Puja") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("paid_holiday_title_input")
                )

                Text("Holiday Category", style = MaterialTheme.typography.labelMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(
                        "national_holiday" to "National Holiday",
                        "company_holiday" to "Company Holiday",
                        "sunday" to "Sunday Off"
                    ).forEach { (code, label) ->
                        FilterChip(
                            selected = typeInput == code,
                            onClick = { typeInput = code },
                            label = { Text(label) }
                        )
                    }
                }

                OutlinedTextField(
                    value = paidHoursInput,
                    onValueChange = { paidHoursInput = it; errorText = null },
                    label = { Text("Paid Hours (default 8.5 hrs = 1 working day)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("paid_holiday_hours_input")
                )
                OutlinedTextField(
                    value = notesInput,
                    onValueChange = { notesInput = it },
                    label = { Text("Admin Remarks / Notice (Optional)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                if (errorText != null) {
                    Text(errorText ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmedDate = dateInput.trim()
                    val trimmedTitle = titleInput.trim()
                    val parsedHours = paidHoursInput.toDoubleOrNull()
                    val isoRegex = Regex("""^\d{4}-\d{2}-\d{2}$""")
                    when {
                        !isoRegex.matches(trimmedDate) ->
                            errorText = "Enter valid date as YYYY-MM-DD (e.g., 2026-11-15)."
                        trimmedTitle.length < 2 ->
                            errorText = "Enter holiday name (at least 2 characters)."
                        parsedHours == null || parsedHours <= 0.0 || parsedHours > 24.0 ->
                            errorText = "Paid hours must be between 0.5 and 24.0 (standard 8.5 hrs)."
                        else -> onSave(
                            (existingHoliday ?: PaidHoliday()).copy(
                                dateKey = trimmedDate,
                                monthKey = trimmedDate.take(7),
                                title = trimmedTitle,
                                holidayType = typeInput,
                                paidHours = parsedHours,
                                notes = notesInput.trim()
                            )
                        )
                    }
                },
                modifier = Modifier
                    .height(48.dp)
                    .testTag("save_paid_holiday_button")
            ) {
                Text(if (isEdit) "Save Holiday" else "Mark Paid Holiday")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

