package com.example.ui.screens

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import com.example.ui.icons.AccountBalance
import com.example.ui.icons.Apartment
import com.example.ui.icons.AttachMoney
import androidx.compose.material.icons.filled.Delete
import com.example.ui.icons.Description
import androidx.compose.material.icons.filled.Edit
import com.example.ui.icons.PictureAsPdf
import androidx.compose.material.icons.filled.Star
import com.example.ui.icons.TableView
import com.example.ui.icons.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.data.model.AttendanceLog
import com.example.data.model.Booking
import com.example.data.model.ClientFeedback
import com.example.data.model.CompanyProfile
import com.example.data.model.DebtCase
import com.example.data.model.Department
import com.example.data.model.ExpenditureEntry
import com.example.data.model.Invoice
import com.example.data.model.OfficialDocument
import com.example.data.model.OperationalTask
import com.example.data.model.PaidHoliday
import com.example.data.model.StaffSalaryProfile
import com.example.data.model.StockItem
import com.example.data.model.StockUsageLog
import com.example.data.model.UiState
import com.example.ui.components.HorizontalComparisonBarChart
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.RecoveryDonutChart
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.IndigoNavy
import com.example.ui.theme.LotusBlue
import com.example.util.IstTimeHelper
import com.example.util.OdfReportExporter
import com.example.util.OperationsHelpers
import com.example.util.ReportExporter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AnalyticsReportScreen(
    debtCasesState: UiState<List<DebtCase>>,
    bookingsState: UiState<List<Booking>>,
    invoicesState: UiState<List<Invoice>>,
    feedbackState: UiState<List<ClientFeedback>>,
    attendanceState: UiState<List<AttendanceLog>>,
    departmentsState: UiState<List<Department>>,
    isAdmin: Boolean,
    currentUserUid: String,
    onFeedbackMessage: (String) -> Unit,
    onUpdateFeedback: (ClientFeedback) -> Unit = {},
    onDeleteFeedback: (String) -> Unit = {},
    tasksState: UiState<List<OperationalTask>> = UiState.Success(emptyList()),
    staffSalariesState: UiState<List<StaffSalaryProfile>> = UiState.Success(emptyList()),
    paidHolidaysState: UiState<List<PaidHoliday>> = UiState.Success(emptyList()),
    expendituresState: UiState<List<ExpenditureEntry>> = UiState.Success(emptyList()),
    officialDocumentsState: UiState<List<OfficialDocument>> = UiState.Success(emptyList()),
    stockItemsState: UiState<List<StockItem>> = UiState.Success(emptyList()),
    stockUsagesState: UiState<List<StockUsageLog>> = UiState.Success(emptyList()),
    companyProfile: CompanyProfile = CompanyProfile(),
    onOpenOfficialDocuments: () -> Unit = {}
) {
    val context = LocalContext.current
    val currentMonth = remember { IstTimeHelper.formatMonthKeyIst() }
    var roleView by remember(isAdmin) {
        mutableStateOf(if (isAdmin) "Admin Executive" else "Staff Personal Report")
    }
    var departmentFilter by remember { mutableStateOf("All") }
    var monthFilter by remember { mutableStateOf("All") }
    var editingFeedback by remember { mutableStateOf<ClientFeedback?>(null) }
    var deletingFeedback by remember { mutableStateOf<ClientFeedback?>(null) }
    var previewPayload by remember { mutableStateOf<ReportPreviewPayload?>(null) }
    var hubTaskPeriodMode by remember { mutableStateOf("week") }

    val debtCases = (debtCasesState as? UiState.Success)?.data ?: emptyList()
    val bookings = (bookingsState as? UiState.Success)?.data ?: emptyList()
    val invoices = (invoicesState as? UiState.Success)?.data ?: emptyList()
    val feedbacks = (feedbackState as? UiState.Success)?.data ?: emptyList()
    val attendanceLogs = (attendanceState as? UiState.Success)?.data ?: emptyList()
    val departments = (departmentsState as? UiState.Success)?.data ?: emptyList()
    val tasks = (tasksState as? UiState.Success)?.data ?: emptyList()
    val staffSalaries = (staffSalariesState as? UiState.Success)?.data ?: emptyList()
    val paidHolidays = (paidHolidaysState as? UiState.Success)?.data ?: emptyList()
    val expenditures = (expendituresState as? UiState.Success)?.data ?: emptyList()
    val officialDocuments = (officialDocumentsState as? UiState.Success)?.data ?: emptyList()
    val stockItems = (stockItemsState as? UiState.Success)?.data ?: emptyList()
    val stockUsages = (stockUsagesState as? UiState.Success)?.data ?: emptyList()

    val roleOptions = if (isAdmin) {
        listOf("Admin Executive", "Management", "Staff Operations")
    } else {
        listOf("Staff Personal Report", "Management")
    }
    val departmentOptions = remember(departments) {
        val dynamicNames = departments.filter { it.isActive }.map { it.name }
            .ifEmpty { listOf("Debt Management", "Facility Management", "Operations & Billing") }
        (listOf("All") + dynamicNames).distinct()
    }

    val scopedDebt = remember(debtCases, roleView, currentUserUid) {
        if (roleView == "Staff Personal Report") debtCases.filter { it.assignedStaffUid == currentUserUid }
        else debtCases
    }
    val scopedBookings = remember(bookings, roleView, currentUserUid) {
        if (roleView == "Staff Personal Report") bookings.filter { it.assignedStaffUid == currentUserUid }
        else bookings
    }
    val scopedAttendance = remember(attendanceLogs, roleView, currentUserUid) {
        if (roleView == "Staff Personal Report") attendanceLogs.filter { it.staffUid == currentUserUid }
        else attendanceLogs
    }

    val summary = remember(scopedDebt, scopedBookings, invoices, feedbacks, scopedAttendance, departmentFilter, monthFilter) {
        ReportExporter.computeAnalytics(
            debtCases = scopedDebt,
            bookings = scopedBookings,
            invoices = invoices,
            feedbacks = feedbacks,
            attendanceLogs = scopedAttendance,
            departmentFilter = departmentFilter,
            monthFilter = monthFilter
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = if (isAdmin) "Advanced Reporting & KPI Analytics" else "Staff & Operations Reporting",
                style = MaterialTheme.typography.headlineSmall
            )
            Text(
                "Filter KPIs by role perspective, department, and period, then export verified CSV, ODF (.ods), or PDF reports.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Report Role & Filters", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        roleOptions.forEach { r ->
                            FilterChip(selected = roleView == r, onClick = { roleView = r }, label = { Text(r) })
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        departmentOptions.forEach { d ->
                            FilterChip(selected = departmentFilter == d, onClick = { departmentFilter = d }, label = { Text(d) })
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("All", currentMonth).forEach { m ->
                            FilterChip(selected = monthFilter == m, onClick = { monthFilter = m }, label = { Text(if (m == "All") "All Time" else m) })
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                KpiMetricCard(
                    title = "Debt Recovery",
                    value = "${"%.1f".format(Locale.US, summary.debtRecoveryRatePct)}%",
                    subtitle = "${summary.settledDebtCases}/${summary.totalDebtCases} settled",
                    icon = Icons.Default.AccountBalance,
                    accentColor = IndigoNavy,
                    modifier = Modifier.weight(1f)
                )
                KpiMetricCard(
                    title = "Facility Schedules",
                    value = "${summary.completedFacilityBookings}/${summary.totalFacilityBookings}",
                    subtitle = "Bookings completed",
                    icon = Icons.Default.Apartment,
                    accentColor = LotusBlue,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                KpiMetricCard(
                    title = "Client Satisfaction",
                    value = if (summary.totalFeedbackCount > 0) "${"%.1f".format(Locale.US, summary.avgSatisfactionRating)} ★" else "N/A",
                    subtitle = "${summary.totalFeedbackCount} verified reviews",
                    icon = Icons.Default.Star,
                    accentColor = AmberWarning,
                    modifier = Modifier.weight(1f)
                )
                KpiMetricCard(
                    title = "Revenue Collected",
                    value = "₹${"%,.0f".format(summary.totalCollectedAmount)}",
                    subtitle = "GST: ₹${"%,.0f".format(summary.totalGstCollected)}",
                    icon = Icons.Default.AttachMoney,
                    accentColor = EmeraldSuccess,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RecoveryDonutChart(
                        percentage = summary.debtRecoveryRatePct.toFloat(),
                        centerLabel = "${summary.debtRecoveryRatePct.toInt()}%",
                        activeColor = LotusBlue,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.size(92.dp)
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Debt Collection Success Rate", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Recovered ₹${"%,.0f".format(summary.totalDebtRecovered)} of ₹${"%,.0f".format(summary.totalDebtPrincipal)} total principal across ${summary.totalDebtCases} active & settled cases.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Financial & Recovery Breakdown ($roleView)", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalComparisonBarChart(
                        items = listOf(
                            Triple("Total Billed (incl. GST)", summary.totalBilledAmount, IndigoNavy),
                            Triple("Collected Revenue", summary.totalCollectedAmount, EmeraldSuccess),
                            Triple("Pending Receivables", summary.totalPendingAmount, AmberWarning),
                            Triple("Debt Recovered", summary.totalDebtRecovered, LotusBlue)
                        )
                    )
                }
            }
        }

        item {
            Text("Secure Report Exports", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        ReportExporter.exportCsvReport(
                            context = context,
                            roleLabel = roleView,
                            departmentFilter = departmentFilter,
                            monthFilter = monthFilter,
                            summary = summary,
                            debtCases = scopedDebt,
                            invoices = invoices,
                            attendanceLogs = scopedAttendance
                        ).onSuccess { file ->
                            ReportExporter.shareExportedFile(context, file, "text/csv")
                        }.onFailure {
                            onFeedbackMessage(it.localizedMessage ?: "CSV export failed")
                        }
                    },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("export_csv_button")
                ) {
                    Icon(Icons.Default.Description, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("CSV")
                }

                OutlinedButton(
                    onClick = {
                        OdfReportExporter.exportAnalyticsOdf(
                            context = context,
                            roleLabel = roleView,
                            departmentFilter = departmentFilter,
                            monthFilter = monthFilter,
                            summary = summary,
                            debtCases = scopedDebt,
                            invoices = invoices,
                            attendanceLogs = scopedAttendance
                        ).onSuccess { file ->
                            ReportExporter.shareExportedFile(context, file, OdfReportExporter.ODF_SPREADSHEET_MIME)
                        }.onFailure {
                            onFeedbackMessage(it.localizedMessage ?: "ODF export failed")
                        }
                    },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("export_analytics_odf_button")
                ) {
                    Icon(Icons.Default.TableView, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("ODF (.ods)")
                }

                if (isAdmin) {
                    OutlinedButton(
                        onClick = {
                            val pdfRes = ReportExporter.exportPdfReport(
                                context = context,
                                roleLabel = roleView,
                                departmentFilter = departmentFilter,
                                monthFilter = monthFilter,
                                summary = summary,
                                debtCases = scopedDebt,
                                invoices = invoices,
                                attendanceLogs = scopedAttendance
                            )
                            val csvFile = ReportExporter.exportCsvReport(
                                context = context,
                                roleLabel = roleView,
                                departmentFilter = departmentFilter,
                                monthFilter = monthFilter,
                                summary = summary,
                                debtCases = scopedDebt,
                                invoices = invoices,
                                attendanceLogs = scopedAttendance
                            ).getOrNull()
                            val odfFile = OdfReportExporter.exportAnalyticsOdf(
                                context = context,
                                roleLabel = roleView,
                                departmentFilter = departmentFilter,
                                monthFilter = monthFilter,
                                summary = summary,
                                debtCases = scopedDebt,
                                invoices = invoices,
                                attendanceLogs = scopedAttendance
                            ).getOrNull()
                            pdfRes.onSuccess { pdfFile ->
                                previewPayload = ReportPreviewPayload(
                                    title = "Analytics & KPI Report Preview",
                                    subtitle = "$roleView • Dept: $departmentFilter • Period: $monthFilter",
                                    pdfFile = pdfFile,
                                    csvFile = csvFile,
                                    odfFile = odfFile,
                                    shareSubject = "Super Service Analytics Report ($roleView)"
                                )
                            }.onFailure {
                                onFeedbackMessage(it.localizedMessage ?: "Preview failed")
                            }
                        },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("preview_analytics_report_button")
                    ) {
                        Icon(Icons.Default.Visibility, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Preview")
                    }
                }

                Button(
                    onClick = {
                        ReportExporter.exportPdfReport(
                            context = context,
                            roleLabel = roleView,
                            departmentFilter = departmentFilter,
                            monthFilter = monthFilter,
                            summary = summary,
                            debtCases = scopedDebt,
                            invoices = invoices,
                            attendanceLogs = scopedAttendance
                        ).onSuccess { file ->
                            ReportExporter.shareExportedFile(context, file, "application/pdf")
                        }.onFailure {
                            onFeedbackMessage(it.localizedMessage ?: "PDF export failed")
                        }
                    },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("export_pdf_button")
                ) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("PDF")
                }
            }
        }

        if (isAdmin) {
            item {
                val monthLogs = remember(attendanceLogs, currentMonth) {
                    attendanceLogs.filter { it.monthKey == currentMonth }
                }
                val adminMonthlyExpenses = remember(expenditures, currentMonth) {
                    val adminEntries = expenditures.filter { it.createdByRole != "staff" }
                    val monthMatches = adminEntries.filter { it.monthKey == currentMonth }
                    monthMatches.ifEmpty { adminEntries }
                }
                val todayIso = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
                val outstandingRows = remember(invoices, todayIso) {
                    OperationsHelpers.computeOutstandingBills(invoices, todayIso)
                }
                val latestInvoice = remember(invoices) {
                    invoices.maxByOrNull { it.createdAt?.seconds ?: 0L }
                }

                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_all_reports_preview_center")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            "All Reports Preview Center (Admin)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Preview every company report in PDF page view and CSV table view, then print or share via WhatsApp / Email.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        // 1. Analytics & KPI Report
                        AdminReportPreviewHubRow(
                            title = "1. Executive Analytics & KPI Report",
                            subtitle = "Role: $roleView • Dept: $departmentFilter • ${debtCases.size} cases, ${invoices.size} bills",
                            testTag = "hub_preview_analytics",
                            onPreview = {
                                val pdfRes = ReportExporter.exportPdfReport(
                                    context, roleView, departmentFilter, monthFilter, summary, scopedDebt, invoices, scopedAttendance
                                )
                                val csv = ReportExporter.exportCsvReport(
                                    context, roleView, departmentFilter, monthFilter, summary, scopedDebt, invoices, scopedAttendance
                                ).getOrNull()
                                val odf = OdfReportExporter.exportAnalyticsOdf(
                                    context, roleView, departmentFilter, monthFilter, summary, scopedDebt, invoices, scopedAttendance
                                ).getOrNull()
                                pdfRes.onSuccess { pdf ->
                                    previewPayload = ReportPreviewPayload(
                                        title = "Analytics & KPI Report",
                                        subtitle = "$roleView • $departmentFilter • $monthFilter",
                                        pdfFile = pdf,
                                        csvFile = csv,
                                        odfFile = odf,
                                        shareSubject = "Super Service Analytics Report"
                                    )
                                }.onFailure { onFeedbackMessage(it.localizedMessage ?: "Preview failed") }
                            }
                        )

                        HorizontalDivider()

                        // 2. Task Creation Report (Week / Month toggle)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterChip(
                                selected = hubTaskPeriodMode == "week",
                                onClick = { hubTaskPeriodMode = "week" },
                                label = { Text("Week-Wise Tasks") },
                                modifier = Modifier.testTag("hub_task_mode_week")
                            )
                            FilterChip(
                                selected = hubTaskPeriodMode == "month",
                                onClick = { hubTaskPeriodMode = "month" },
                                label = { Text("Month-Wise Tasks") },
                                modifier = Modifier.testTag("hub_task_mode_month")
                            )
                        }
                        AdminReportPreviewHubRow(
                            title = "2. Total Task Created Report (${if (hubTaskPeriodMode == "week") "Week-Wise" else "Month-Wise"})",
                            subtitle = "${tasks.size} total operational tasks tracked across teams",
                            testTag = "hub_preview_tasks",
                            onPreview = {
                                val buckets = OperationsHelpers.buildTaskPeriodReports(tasks, hubTaskPeriodMode)
                                val activeTasks = buckets.flatMap { it.tasks }
                                val pdfRes = ReportExporter.exportTaskReportPdf(
                                    context = context,
                                    periodMode = hubTaskPeriodMode,
                                    selectedPeriodKey = "ALL",
                                    buckets = buckets,
                                    tasks = activeTasks,
                                    companyProfile = companyProfile
                                )
                                val csv = ReportExporter.exportTaskReportCsv(context, hubTaskPeriodMode, "ALL", buckets, activeTasks).getOrNull()
                                val odf = OdfReportExporter.exportTaskReportOdf(context, hubTaskPeriodMode, "ALL", buckets, activeTasks).getOrNull()
                                pdfRes.onSuccess { pdf ->
                                    val modeTitle = if (hubTaskPeriodMode == "week") "Week-Wise" else "Month-Wise"
                                    previewPayload = ReportPreviewPayload(
                                        title = "Task Creation Report ($modeTitle)",
                                        subtitle = "${activeTasks.size} tasks • ${buckets.size} periods",
                                        pdfFile = pdf,
                                        csvFile = csv,
                                        odfFile = odf,
                                        shareSubject = "Super Service $modeTitle Task Creation Report"
                                    )
                                }.onFailure { onFeedbackMessage(it.localizedMessage ?: "Preview failed") }
                            }
                        )

                        HorizontalDivider()

                        // 3. Monthly Attendance Report
                        AdminReportPreviewHubRow(
                            title = "3. Monthly Staff Attendance Report ($currentMonth)",
                            subtitle = "${monthLogs.size} GPS check-in logs • 8.5h duty rule (30m recess)",
                            testTag = "hub_preview_attendance",
                            onPreview = {
                                val pdfRes = ReportExporter.exportAttendancePdf(context, currentMonth, monthLogs, companyProfile)
                                val csv = ReportExporter.exportAttendanceCsv(context, currentMonth, monthLogs).getOrNull()
                                val odf = OdfReportExporter.exportAttendanceOdf(context, currentMonth, monthLogs).getOrNull()
                                pdfRes.onSuccess { pdf ->
                                    previewPayload = ReportPreviewPayload(
                                        title = "Attendance Report ($currentMonth)",
                                        subtitle = "${monthLogs.size} check-in records",
                                        pdfFile = pdf,
                                        csvFile = csv,
                                        odfFile = odf,
                                        shareSubject = "Super Service Attendance Report - $currentMonth"
                                    )
                                }.onFailure { onFeedbackMessage(it.localizedMessage ?: "Preview failed") }
                            }
                        )

                        HorizontalDivider()

                        // 4. Staff Salary & Payslips Report
                        AdminReportPreviewHubRow(
                            title = "4. Staff Salary & Statutory Payslips ($currentMonth)",
                            subtitle = "${staffSalaries.size} profiles • Includes Paid Holidays (X = Sundays + National) • C=(A+X)*B, N=C-D",
                            testTag = "hub_preview_salary",
                            onPreview = {
                                if (staffSalaries.isEmpty()) {
                                    onFeedbackMessage("No staff salary profiles configured yet.")
                                } else {
                                    val slips = staffSalaries.map {
                                        OperationsHelpers.computeStaffPayslip(
                                            profile = it,
                                            attendanceLogs = attendanceLogs,
                                            monthKey = currentMonth,
                                            paidHolidays = paidHolidays
                                        )
                                    }
                                    val pdfRes = ReportExporter.exportSalaryReportPdf(context, currentMonth, slips, companyProfile, singleStaffOnly = false)
                                    val csv = ReportExporter.exportSalaryReportCsv(context, currentMonth, slips).getOrNull()
                                    val odf = OdfReportExporter.exportSalaryReportOdf(context, currentMonth, slips).getOrNull()
                                    pdfRes.onSuccess { pdf ->
                                        previewPayload = ReportPreviewPayload(
                                            title = "Staff Salary & Payslips ($currentMonth)",
                                            subtitle = "${slips.size} staff payslips • Days: ${OperationsHelpers.daysInMonth(currentMonth)}",
                                            pdfFile = pdf,
                                            csvFile = csv,
                                            odfFile = odf,
                                            shareSubject = "Super Service Salary Statement - $currentMonth"
                                        )
                                    }.onFailure { onFeedbackMessage(it.localizedMessage ?: "Preview failed") }
                                }
                            }
                        )

                        HorizontalDivider()

                        // 5. Expenditure Book Monthly Report
                        AdminReportPreviewHubRow(
                            title = "5. Admin Expenditure Book Report ($currentMonth)",
                            subtitle = "${adminMonthlyExpenses.size} admin ledger vouchers",
                            testTag = "hub_preview_expenditure",
                            onPreview = {
                                if (adminMonthlyExpenses.isEmpty()) {
                                    onFeedbackMessage("No Admin expenditure entries recorded yet.")
                                } else {
                                    val label = if (adminMonthlyExpenses.all { it.monthKey == currentMonth }) currentMonth else "ALL"
                                    val pdfRes = ReportExporter.exportExpenditureMonthlyPdf(
                                        context, adminMonthlyExpenses, label, companyProfile, "Admin Expenditure Book"
                                    )
                                    val csv = ReportExporter.exportExpenditureMonthlyCsv(
                                        context, adminMonthlyExpenses, label, companyProfile, "Admin Expenditure Book"
                                    ).getOrNull()
                                    pdfRes.onSuccess { pdf ->
                                        previewPayload = ReportPreviewPayload(
                                            title = "Expenditure Report ($label)",
                                            subtitle = "Admin Expenditure Book • ${adminMonthlyExpenses.size} entries",
                                            pdfFile = pdf,
                                            csvFile = csv,
                                            shareSubject = "Super Service Expenditure Report - $label"
                                        )
                                    }.onFailure { onFeedbackMessage(it.localizedMessage ?: "Preview failed") }
                                }
                            }
                        )

                        HorizontalDivider()

                        // 6. Outstanding Bills Statement
                        AdminReportPreviewHubRow(
                            title = "6. Outstanding Bills & Receivables Statement",
                            subtitle = "${outstandingRows.size} unpaid / overdue client bills",
                            testTag = "hub_preview_outstanding",
                            onPreview = {
                                val openList = outstandingRows.map { it.invoice }
                                if (openList.isEmpty()) {
                                    onFeedbackMessage("All client invoices are settled.")
                                } else {
                                    val pdfRes = ReportExporter.exportOutstandingBillsPdf(context, openList, companyProfile)
                                    val csv = ReportExporter.exportOutstandingBillsCsv(context, openList, companyProfile).getOrNull()
                                    pdfRes.onSuccess { pdf ->
                                        previewPayload = ReportPreviewPayload(
                                            title = "Outstanding Bills Statement",
                                            subtitle = "${openList.size} open bills",
                                            pdfFile = pdf,
                                            csvFile = csv,
                                            shareSubject = "Super Service Outstanding Receivables Statement"
                                        )
                                    }.onFailure { onFeedbackMessage(it.localizedMessage ?: "Preview failed") }
                                }
                            }
                        )

                        HorizontalDivider()

                        // 7. Issued Official Documents Register
                        AdminReportPreviewHubRow(
                            title = "7. Issued Letters, Notices & Quotations Register",
                            subtitle = "${officialDocuments.size} official documents issued with seal",
                            testTag = "hub_preview_official_docs",
                            secondaryActionLabel = "Open Desk",
                            onSecondaryAction = onOpenOfficialDocuments,
                            onPreview = {
                                val pdfRes = ReportExporter.exportIssuedDocumentsDirectoryPdf(context, officialDocuments, companyProfile)
                                val csv = ReportExporter.exportIssuedDocumentsDirectoryCsv(context, officialDocuments).getOrNull()
                                pdfRes.onSuccess { pdf ->
                                    previewPayload = ReportPreviewPayload(
                                        title = "Issued Documents Directory",
                                        subtitle = "${officialDocuments.size} letters, notices & quotations",
                                        pdfFile = pdf,
                                        csvFile = csv,
                                        shareSubject = "Super Service Issued Documents Register"
                                    )
                                }.onFailure { onFeedbackMessage(it.localizedMessage ?: "Preview failed") }
                            }
                        )

                        HorizontalDivider()

                        // 8. Monthly Stock & Inventory Register Report
                        val stockMonthSummary = remember(stockItems, stockUsages, currentMonth) {
                            OperationsHelpers.buildMonthlyStockSummary(stockItems, stockUsages, currentMonth)
                        }
                        AdminReportPreviewHubRow(
                            title = "8. Monthly Stock & Inventory Register ($currentMonth)",
                            subtitle = "${stockMonthSummary.itemCount} items • Avail Qty: ${OperationsHelpers.formatStockQty(stockMonthSummary.totalRemainingQty)} • Used: ${OperationsHelpers.formatStockQty(stockMonthSummary.totalUsedQtyInMonth)} • Value: ₹${"%,.0f".format(stockMonthSummary.totalRemainingValueInr)}",
                            testTag = "hub_preview_stock_inventory",
                            onPreview = {
                                val pdfRes = ReportExporter.exportStockMonthlyPdf(
                                    context = context,
                                    monthKey = currentMonth,
                                    stockItems = stockItems,
                                    stockUsages = stockUsages,
                                    companyProfile = companyProfile
                                )
                                val csv = ReportExporter.exportStockMonthlyCsv(context, currentMonth, stockItems, stockUsages).getOrNull()
                                val odf = OdfReportExporter.exportStockMonthlyOdf(context, currentMonth, stockItems, stockUsages).getOrNull()
                                pdfRes.onSuccess { pdf ->
                                    previewPayload = ReportPreviewPayload(
                                        title = "Stock & Inventory Register ($currentMonth)",
                                        subtitle = "${stockMonthSummary.itemCount} items • ${stockMonthSummary.monthUsages.size} usage log(s)",
                                        pdfFile = pdf,
                                        csvFile = csv,
                                        odfFile = odf,
                                        shareSubject = "Super Service Stock & Inventory Report - $currentMonth"
                                    )
                                }.onFailure { onFeedbackMessage(it.localizedMessage ?: "Preview failed") }
                            }
                        )

                        if (latestInvoice != null) {
                            HorizontalDivider()
                            // 9. Latest GST Invoice
                            AdminReportPreviewHubRow(
                                title = "9. Latest GST Invoice (${latestInvoice.invoiceNumber})",
                                subtitle = "${latestInvoice.clientName} • ₹${"%,.2f".format(latestInvoice.totalAmount)} (${latestInvoice.status.uppercase(Locale.US)})",
                                testTag = "hub_preview_latest_invoice",
                                onPreview = {
                                    ReportExporter.exportInvoicePdf(context, latestInvoice, companyProfile).onSuccess { pdf ->
                                        previewPayload = ReportPreviewPayload(
                                            title = "GST Invoice ${latestInvoice.invoiceNumber}",
                                            subtitle = "${latestInvoice.clientName} • ${latestInvoice.serviceTitle}",
                                            pdfFile = pdf,
                                            shareSubject = "GST Tax Invoice ${latestInvoice.invoiceNumber}",
                                            shareBody = "Please find GST Tax Invoice ${latestInvoice.invoiceNumber} attached."
                                        )
                                    }.onFailure { onFeedbackMessage(it.localizedMessage ?: "Preview failed") }
                                }
                            )
                        }
                    }
                }
            }
        }

        if (isAdmin && feedbacks.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(6.dp))
                Text("Client Reviews Moderation (Admin Edit / Recycle Bin)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    feedbacks.forEach { fb ->
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${fb.clientName} • ${fb.rating} ★", style = MaterialTheme.typography.titleSmall)
                                    Text("${fb.serviceTitle} (${fb.department})", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                                    if (fb.comment.isNotBlank()) {
                                        Text(fb.comment, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                                Row {
                                    IconButton(onClick = { editingFeedback = fb }) {
                                        Icon(Icons.Default.Edit, contentDescription = "Edit Review")
                                    }
                                    IconButton(onClick = { deletingFeedback = fb }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete Review", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editingFeedback?.let { fb ->
        var svc by remember(fb) { mutableStateOf(fb.serviceTitle) }
        var dept by remember(fb) { mutableStateOf(fb.department) }
        var comment by remember(fb) { mutableStateOf(fb.comment) }
        var rating by remember(fb) { mutableStateOf(fb.rating) }
        AlertDialog(
            onDismissRequest = { editingFeedback = null },
            title = { Text("Edit Client Review", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = svc, onValueChange = { svc = it }, label = { Text("Service Title") }, singleLine = true)
                    OutlinedTextField(value = dept, onValueChange = { dept = it }, label = { Text("Department") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        (1..5).forEach { r ->
                            FilterChip(selected = rating == r, onClick = { rating = r }, label = { Text("$r★") })
                        }
                    }
                    OutlinedTextField(value = comment, onValueChange = { comment = it }, label = { Text("Review Comment") }, minLines = 2)
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (svc.trim().length >= 2) {
                        onUpdateFeedback(fb.copy(serviceTitle = svc.trim(), department = dept.trim(), rating = rating, comment = comment.trim()))
                        editingFeedback = null
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editingFeedback = null }) { Text("Cancel") } }
        )
    }

    deletingFeedback?.let { fb ->
        AdminDeleteConfirmDialog(
            title = "Move Review to Recycle Bin?",
            message = "Move review from ${fb.clientName} to the 60-day Recycle Bin?",
            onDismiss = { deletingFeedback = null },
            onConfirm = {
                onDeleteFeedback(fb.id)
                deletingFeedback = null
            }
        )
    }

    previewPayload?.let { payload ->
        ReportPreviewDialog(
            payload = payload,
            onFeedbackMessage = onFeedbackMessage,
            onDismiss = { previewPayload = null }
        )
    }
}

@Composable
private fun AdminReportPreviewHubRow(
    title: String,
    subtitle: String,
    testTag: String,
    onPreview: () -> Unit,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Text(
            subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = onPreview,
                modifier = Modifier
                    .height(48.dp)
                    .testTag(testTag)
            ) {
                Icon(Icons.Default.Visibility, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Preview Report")
            }
            if (secondaryActionLabel != null && onSecondaryAction != null) {
                OutlinedButton(
                    onClick = onSecondaryAction,
                    modifier = Modifier.height(48.dp)
                ) {
                    Text(secondaryActionLabel)
                }
            }
        }
    }
}
