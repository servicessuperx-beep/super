package com.example.util

import android.content.Context
import com.example.data.model.AttendanceLog
import com.example.data.model.CompanyInfo
import com.example.data.model.ContractRecord
import com.example.data.model.DebtCase
import com.example.data.model.Invoice
import com.example.data.model.OperationalTask
import com.example.data.model.StockItem
import com.example.data.model.StockUsageLog
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class OdfSheet(
    val name: String,
    val rows: List<List<String>>
)

object OdfReportExporter {
    const val ODF_SPREADSHEET_MIME = "application/vnd.oasis.opendocument.spreadsheet"

    fun exportAttendanceOdf(
        context: Context,
        monthKey: String,
        logs: List<AttendanceLog>
    ): Result<File> = runCatching {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val stamp = IstTimeHelper.formatFileStampIst()
        val file = File(dir, "SuperService_Attendance_${monthKey}_$stamp.ods")

        val timeFmt = SimpleDateFormat("hh:mm:ss a 'IST'", Locale.US).apply {
            timeZone = IstTimeHelper.IST_TIMEZONE
        }
        val grouped = logs.groupBy { it.staffUid }

        val summaryRows = mutableListOf(
            listOf("${CompanyInfo.NAME} - Monthly Attendance Report (ODF Spreadsheet)"),
            listOf("Registered Office: ${CompanyInfo.ADDRESS} | GSTIN: ${CompanyInfo.GSTIN} | Month: $monthKey"),
            listOf("Duty Rule: 8.50 Hours Duty (08h Duty + 30m Recess Time) | Multiple Check-In/Out Allowed | 1 Duty Day per Calendar Date"),
            listOf("Staff Name", "Role Title", "Total Duty Days", "Punch Sessions", "Total Duty Hours", "Standard Shift Hours (8.50h/Day incl. 30m Recess)")
        )
        grouped.values.forEach { items ->
            val first = items.first()
            val distinctDutyDays = items.map { it.dateKey }.distinct().size
            val totalHours = items.sumOf { log ->
                val outMs = log.checkOutTimeMs ?: log.checkInTimeMs
                ((outMs - log.checkInTimeMs).coerceAtLeast(0L)) / 3_600_000.0
            }
            val expectedShiftHrs = distinctDutyDays * CompanyInfo.STANDARD_DUTY_HOURS
            summaryRows.add(
                listOf(
                    first.staffName,
                    first.roleTitle,
                    distinctDutyDays.toString(),
                    items.size.toString(),
                    "%.2f".format(Locale.US, totalHours),
                    "%.1f".format(Locale.US, expectedShiftHrs)
                )
            )
        }
        if (grouped.isEmpty()) {
            summaryRows.add(listOf("No attendance logs recorded for $monthKey", "", "0", "0", "0.00", "0.0"))
        }

        val detailRows = mutableListOf(
            listOf(
                "Staff Name",
                "Date (IST)",
                "Check-In Time (IST)",
                "Check-In Address",
                "Check-In Latitude",
                "Check-In Longitude",
                "Check-Out Time (IST)",
                "Check-Out Address",
                "Check-Out Latitude",
                "Check-Out Longitude",
                "Total Duty Hours",
                "Role",
                "Status",
                "Work Summary"
            )
        )
        logs.forEach { log ->
            val inTime = if (log.checkInTimeMs > 0L) timeFmt.format(Date(log.checkInTimeMs)) else "-"
            val outTime = log.checkOutTimeMs?.let { timeFmt.format(Date(it)) } ?: "Open"
            val outLat = log.checkOutLat?.let { "%.5f".format(Locale.US, it) } ?: ""
            val outLng = log.checkOutLng?.let { "%.5f".format(Locale.US, it) } ?: ""
            val sessionHrs = ((log.checkOutTimeMs ?: log.checkInTimeMs) - log.checkInTimeMs).coerceAtLeast(0L) / 3_600_000.0
            detailRows.add(
                listOf(
                    log.staffName,
                    log.dateKey,
                    inTime,
                    log.checkInAddress,
                    "%.5f".format(Locale.US, log.checkInLat),
                    "%.5f".format(Locale.US, log.checkInLng),
                    outTime,
                    log.checkOutAddress ?: "",
                    outLat,
                    outLng,
                    "%.2f".format(Locale.US, sessionHrs),
                    log.roleTitle,
                    log.status.uppercase(Locale.US),
                    log.workSummary
                )
            )
        }

        writeOdsPackage(
            file = file,
            sheets = listOf(
                OdfSheet("Attendance Summary", summaryRows),
                OdfSheet("Detailed GPS Logs", detailRows)
            )
        )
        file
    }

    fun exportAnalyticsOdf(
        context: Context,
        roleLabel: String,
        departmentFilter: String,
        monthFilter: String,
        summary: AnalyticsSummary,
        debtCases: List<DebtCase>,
        invoices: List<Invoice>,
        attendanceLogs: List<AttendanceLog>
    ): Result<File> = runCatching {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val file = File(dir, "SuperService_Analytics_$stamp.ods")

        val kpiRows = listOf(
            listOf("${CompanyInfo.NAME} (${CompanyInfo.TAGLINE}) - Operations & KPI Report"),
            listOf("Role: $roleLabel | Department: $departmentFilter | Period: $monthFilter | GSTIN: ${CompanyInfo.GSTIN}"),
            emptyList(),
            listOf("KPI Metric", "Value"),
            listOf("Debt Principal (INR)", "%.2f".format(Locale.US, summary.totalDebtPrincipal)),
            listOf("Debt Recovered (INR)", "%.2f".format(Locale.US, summary.totalDebtRecovered)),
            listOf("Debt Collection Rate (%)", "%.1f".format(Locale.US, summary.debtRecoveryRatePct)),
            listOf("Settled / Total Debt Cases", "${summary.settledDebtCases} / ${summary.totalDebtCases}"),
            listOf("Bookings Completed / Total", "${summary.completedFacilityBookings} / ${summary.totalFacilityBookings}"),
            listOf("Client Satisfaction Avg", "${"%.2f".format(Locale.US, summary.avgSatisfactionRating)} (${summary.totalFeedbackCount} reviews)"),
            listOf("Total Billed (INR)", "%.2f".format(Locale.US, summary.totalBilledAmount)),
            listOf("Total Collected (INR)", "%.2f".format(Locale.US, summary.totalCollectedAmount)),
            listOf("Pending Receivables (INR)", "%.2f".format(Locale.US, summary.totalPendingAmount)),
            listOf("GST Collected (INR)", "%.2f".format(Locale.US, summary.totalGstCollected)),
            listOf("Attendance Logs Count", summary.attendanceDaysCount.toString())
        )

        val debtRows = mutableListOf(
            listOf("Case #", "Client", "Debtor", "Principal (INR)", "Recovered (INR)", "Stage", "Assigned Staff")
        )
        debtCases.forEach { c ->
            debtRows.add(
                listOf(
                    c.caseNumber,
                    c.clientName,
                    c.debtorName,
                    "%.2f".format(Locale.US, c.principalAmount),
                    "%.2f".format(Locale.US, c.recoveredAmount),
                    c.stage,
                    c.assignedStaffName
                )
            )
        }

        val invoiceRows = mutableListOf(
            listOf("Invoice #", "Client", "Service", "Total (INR)", "Paid (INR)", "Status", "Method", "Ref")
        )
        invoices.forEach { inv ->
            invoiceRows.add(
                listOf(
                    inv.invoiceNumber,
                    inv.clientName,
                    inv.serviceTitle,
                    "%.2f".format(Locale.US, inv.totalAmount),
                    "%.2f".format(Locale.US, inv.paidAmount),
                    inv.status,
                    inv.paymentMethod,
                    inv.transactionRef
                )
            )
        }

        val attTimeFmt = SimpleDateFormat("hh:mm:ss a 'IST'", Locale.US).apply {
            timeZone = IstTimeHelper.IST_TIMEZONE
        }
        val attRows = mutableListOf(
            listOf("Staff", "Role", "Date (IST)", "Status", "Check-In Time (IST)", "Check-In Address", "Check-In Lat", "Check-In Lng", "Check-Out Time (IST)", "Check-Out Address", "Check-Out Lat", "Check-Out Lng", "Work Summary")
        )
        attendanceLogs.forEach { att ->
            val inTime = if (att.checkInTimeMs > 0L) attTimeFmt.format(Date(att.checkInTimeMs)) else "-"
            val outTime = att.checkOutTimeMs?.let { attTimeFmt.format(Date(it)) } ?: "Open"
            val outLat = att.checkOutLat?.let { "%.5f".format(Locale.US, it) } ?: ""
            val outLng = att.checkOutLng?.let { "%.5f".format(Locale.US, it) } ?: ""
            attRows.add(
                listOf(
                    att.staffName,
                    att.roleTitle,
                    att.dateKey,
                    att.status,
                    inTime,
                    att.checkInAddress,
                    "%.5f".format(Locale.US, att.checkInLat),
                    "%.5f".format(Locale.US, att.checkInLng),
                    outTime,
                    att.checkOutAddress ?: "",
                    outLat,
                    outLng,
                    att.workSummary
                )
            )
        }

        writeOdsPackage(
            file = file,
            sheets = listOf(
                OdfSheet("KPI Summary", kpiRows),
                OdfSheet("Debt Cases", debtRows),
                OdfSheet("Invoices", invoiceRows),
                OdfSheet("Attendance GPS", attRows)
            )
        )
        file
    }

    fun exportTaskReportOdf(
        context: Context,
        periodMode: String,
        selectedPeriodKey: String,
        buckets: List<TaskPeriodReportBucket>,
        tasks: List<OperationalTask>
    ): Result<File> = runCatching {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val modeTitle = if (periodMode.equals("week", ignoreCase = true)) "WeekWise" else "MonthWise"
        val file = File(dir, "SuperService_Task_Report_${modeTitle}_$stamp.ods")

        val summaryRows = mutableListOf(
            listOf("${CompanyInfo.NAME} - Task Creation Report ($modeTitle)"),
            listOf("Filter: $selectedPeriodKey | Total Tasks Created: ${tasks.size} | GSTIN: ${CompanyInfo.GSTIN}"),
            emptyList(),
            listOf("Period Key", "Period Label", "Date Range", "Total Created", "To-Do", "In Progress", "Completed", "High/Urgent")
        )
        buckets.forEach { b ->
            summaryRows.add(
                listOf(
                    b.periodKey,
                    b.periodLabel,
                    b.dateRangeLabel,
                    b.totalCreated.toString(),
                    b.todoCount.toString(),
                    b.inProgressCount.toString(),
                    b.completedCount.toString(),
                    b.urgentHighCount.toString()
                )
            )
        }
        val detailRows = mutableListOf(
            listOf("Created Date", "Due Date", "Due Time", "Title", "Category", "Priority", "Status", "Assigned Staff")
        )
        tasks.forEach { t ->
            detailRows.add(
                listOf(
                    OperationsHelpers.resolveTaskCreationDateKey(t),
                    t.dueDate,
                    t.dueTime,
                    t.title,
                    t.category,
                    t.priority,
                    t.status,
                    t.assignedStaffName
                )
            )
        }
        writeOdsPackage(
            file = file,
            sheets = listOf(
                OdfSheet("Period Summary", summaryRows),
                OdfSheet("Task Details", detailRows)
            )
        )
        file
    }

    fun exportSalaryReportOdf(
        context: Context,
        monthKey: String,
        payslips: List<StaffPayslip>
    ): Result<File> = runCatching {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val file = File(dir, "SuperService_Salary_Report_${monthKey}_$stamp.ods")

        val rows = mutableListOf(
            listOf("${CompanyInfo.NAME} - Staff Salary Report & Payslips ($monthKey)"),
            listOf("Formula: X = Paid Holidays (1d/8.5h) | A = Working Hrs / 8.5 | B = Monthly Salary / Days | Gross C = (A + X) * B | D = EPF% Basic + P-Tax + ESI% C + Other | Net N = C - D"),
            emptyList(),
            listOf(
                "Staff Name", "Role", "Department", "UAN No", "IP No",
                "Basic (INR)", "Allowance (INR)", "Entered Salary (INR)",
                "Days in Month", "Working Hours", "Working Day A",
                "Paid Holiday X", "Paid Holiday Hrs", "Payable Days (A+X)",
                "Daily Wage B", "Gross Salary C = (A+X)*B", "EPF Deduction",
                "P-Tax", "ESI Deduction", "Other Deduction", "Total Deduction D", "Net Salary N = C - D (INR)"
            )
        )
        payslips.forEach { p ->
            rows.add(
                listOf(
                    p.profile.staffName,
                    p.profile.roleTitle,
                    p.profile.department,
                    p.profile.uanNumber,
                    p.profile.ipNumber,
                    "%.2f".format(Locale.US, p.profile.basicSalary),
                    "%.2f".format(Locale.US, p.profile.allowanceAmount),
                    "%.2f".format(Locale.US, p.enteredMonthlySalary),
                    p.daysInMonth.toString(),
                    "%.2f".format(Locale.US, p.totalWorkingHours),
                    "%.4f".format(Locale.US, p.workingDaysEquivalentA),
                    "%.4f".format(Locale.US, p.paidHolidayDaysX),
                    "%.2f".format(Locale.US, p.paidHolidayHours),
                    "%.4f".format(Locale.US, p.totalPayableDaysAX),
                    "%.2f".format(Locale.US, p.dailyWageB),
                    "%.2f".format(Locale.US, p.grossSalaryC),
                    "%.2f".format(Locale.US, p.epfDeduction),
                    "%.2f".format(Locale.US, p.pTaxDeduction),
                    "%.2f".format(Locale.US, p.esiDeduction),
                    "%.2f".format(Locale.US, p.otherDeduction),
                    "%.2f".format(Locale.US, p.totalDeduction),
                    "%.2f".format(Locale.US, p.netPayableSalary)
                )
            )
        }
        writeOdsPackage(
            file = file,
            sheets = listOf(OdfSheet("Salary & Payslips", rows))
        )
        file
    }

    fun exportStockMonthlyOdf(
        context: Context,
        monthKey: String,
        stockItems: List<StockItem>,
        stockUsages: List<StockUsageLog>
    ): Result<File> = runCatching {
        val summary = OperationsHelpers.buildMonthlyStockSummary(stockItems, stockUsages, monthKey)
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val safeMonth = summary.monthKey.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val file = File(dir, "SuperService_Stock_Inventory_${safeMonth}_$stamp.ods")

        val registerRows = mutableListOf(
            listOf("${CompanyInfo.NAME} - Monthly Stock & Inventory Register (${summary.monthKey})"),
            listOf("Items: ${summary.itemCount} | Remaining Qty: ${OperationsHelpers.formatStockQty(summary.totalRemainingQty)} | Remaining Value: Rs ${"%.2f".format(Locale.US, summary.totalRemainingValueInr)} | Used Qty: ${OperationsHelpers.formatStockQty(summary.totalUsedQtyInMonth)}"),
            emptyList(),
            listOf(
                "Date", "Month", "Item Name", "Initial Qty", "Used Qty",
                "Remaining Qty", "Unit Price (INR)", "Remaining Value (INR)",
                "Assigned Staff", "Last Used By", "Remarks"
            )
        )
        summary.monthItems.forEach { item ->
            val initQty = if (item.initialQuantity > 0.0) item.initialQuantity else (item.quantity + item.usedQuantity)
            registerRows.add(
                listOf(
                    item.dateKey,
                    item.monthKey,
                    item.itemName,
                    OperationsHelpers.formatStockQty(initQty),
                    OperationsHelpers.formatStockQty(item.usedQuantity),
                    OperationsHelpers.formatStockQty(item.quantity),
                    "%.2f".format(Locale.US, item.price),
                    "%.2f".format(Locale.US, item.totalRemainingValue()),
                    item.assignedStaffName,
                    item.lastUsedByName,
                    item.remarks
                )
            )
        }
        if (summary.monthItems.isEmpty()) {
            registerRows.add(listOf("No stock items recorded for ${summary.monthKey}", "", "", "0", "0", "0", "0.00", "0.00", "", "", ""))
        }

        val usageRows = mutableListOf(
            listOf("${CompanyInfo.NAME} - Staff Stock Usage Log (${summary.monthKey})"),
            listOf("Total Usage Entries: ${summary.monthUsages.size} | Total Consumed Value: Rs ${"%.2f".format(Locale.US, summary.totalUsedValueInMonthInr)}"),
            emptyList(),
            listOf("Usage Date", "Item Name", "Used Qty", "Remaining After", "Unit Price (INR)", "Total Value (INR)", "Used By Staff", "Task Title", "Remarks")
        )
        summary.monthUsages.forEach { u ->
            usageRows.add(
                listOf(
                    u.dateKey,
                    u.itemName,
                    OperationsHelpers.formatStockQty(u.usedQuantity),
                    OperationsHelpers.formatStockQty(u.remainingAfter),
                    "%.2f".format(Locale.US, u.unitPrice),
                    "%.2f".format(Locale.US, u.totalValue),
                    u.usedByName,
                    u.taskTitle,
                    u.remarks
                )
            )
        }
        if (summary.monthUsages.isEmpty()) {
            usageRows.add(listOf("No item consumption logs recorded for ${summary.monthKey}", "", "0", "0", "0.00", "0.00", "", "", ""))
        }

        writeOdsPackage(
            file = file,
            sheets = listOf(
                OdfSheet("Stock Register", registerRows),
                OdfSheet("Staff Item Usage", usageRows)
            )
        )
        file
    }

    fun exportContractsOdf(
        context: Context,
        contracts: List<ContractRecord>,
        invoices: List<Invoice>
    ): Result<File> = runCatching {
        val todayIst = IstTimeHelper.formatDateKeyIst()
        val summaries = contracts.map { OperationsHelpers.computeContractSummary(it, invoices, todayIst) }
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val stamp = IstTimeHelper.formatFileStampIst()
        val file = File(dir, "SuperService_Contract_Track_$stamp.ods")

        val contractRows = mutableListOf(
            listOf("${CompanyInfo.NAME} - Admin Contract Track & Billing Register (ODF)"),
            listOf("As of $todayIst (IST) | Total Contracts: ${summaries.size} | Total Value: Rs ${"%.2f".format(Locale.US, summaries.sumOf { it.contract.contractValueInr })} | Outstanding Due: Rs ${"%.2f".format(Locale.US, summaries.sumOf { it.outstandingInr })}"),
            emptyList(),
            listOf(
                "Contract No", "Title", "Status", "Buyer Name", "Contact Person", "Phone", "GSTIN",
                "Start Date", "End Date", "1-Mo Reminder Date", "Days Left", "Expiring <=1 Mo",
                "Contract Value (INR)", "Billing Cycle", "Matched Bills", "Total Billed (INR)",
                "Collected (INR)", "Outstanding Due (INR)", "Unbilled Value (INR)"
            )
        )
        summaries.forEach { s ->
            val c = s.contract
            contractRows.add(
                listOf(
                    c.contractNumber,
                    c.title,
                    c.status,
                    c.buyerName,
                    c.buyerContactPerson,
                    c.buyerPhone,
                    c.buyerGstin,
                    c.startDate,
                    c.endDate,
                    s.reminderStartDateKey,
                    s.daysUntilEnd.toString(),
                    if (s.isExpiringWithinOneMonth) "YES" else "NO",
                    "%.2f".format(Locale.US, c.contractValueInr),
                    c.billingCycle,
                    s.matchedInvoices.size.toString(),
                    "%.2f".format(Locale.US, s.totalBilledInr),
                    "%.2f".format(Locale.US, s.totalPaidInr),
                    "%.2f".format(Locale.US, s.outstandingInr),
                    "%.2f".format(Locale.US, s.unbilledContractValueInr)
                )
            )
        }
        writeOdsPackage(file = file, sheets = listOf(OdfSheet("Contract Track", contractRows)))
        file
    }

    private fun writeOdsPackage(file: File, sheets: List<OdfSheet>) {
        FileOutputStream(file).use { fos ->
            ZipOutputStream(fos).use { zos ->
                // Per ODF 1.2 spec, mimetype MUST be the first entry, STORED uncompressed with no extra fields
                val mimeBytes = ODF_SPREADSHEET_MIME.toByteArray(StandardCharsets.US_ASCII)
                val crc = CRC32().apply { update(mimeBytes) }.value
                val mimeEntry = ZipEntry("mimetype").apply {
                    method = ZipEntry.STORED
                    size = mimeBytes.size.toLong()
                    compressedSize = mimeBytes.size.toLong()
                    this.crc = crc
                }
                zos.putNextEntry(mimeEntry)
                zos.write(mimeBytes)
                zos.closeEntry()

                writeUtf8Entry(zos, "META-INF/manifest.xml", buildManifestXml())
                writeUtf8Entry(zos, "meta.xml", buildMetaXml())
                writeUtf8Entry(zos, "styles.xml", buildStylesXml())
                writeUtf8Entry(zos, "content.xml", buildContentXml(sheets))
            }
        }
    }

    private fun writeUtf8Entry(zos: ZipOutputStream, entryName: String, xml: String) {
        val bytes = xml.toByteArray(StandardCharsets.UTF_8)
        zos.putNextEntry(ZipEntry(entryName))
        zos.write(bytes)
        zos.closeEntry()
    }

    private fun buildManifestXml(): String = """
        <?xml version="1.0" encoding="UTF-8"?>
        <manifest:manifest xmlns:manifest="urn:oasis:names:tc:opendocument:xmlns:manifest:1.0" manifest:version="1.2">
          <manifest:file-entry manifest:full-path="/" manifest:version="1.2" manifest:media-type="$ODF_SPREADSHEET_MIME"/>
          <manifest:file-entry manifest:full-path="content.xml" manifest:media-type="text/xml"/>
          <manifest:file-entry manifest:full-path="styles.xml" manifest:media-type="text/xml"/>
          <manifest:file-entry manifest:full-path="meta.xml" manifest:media-type="text/xml"/>
        </manifest:manifest>
    """.trimIndent()

    private fun buildMetaXml(): String {
        val isoDate = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).format(Date())
        return """
            <?xml version="1.0" encoding="UTF-8"?>
            <office:document-meta xmlns:office="urn:oasis:names:tc:opendocument:xmlns:office:1.0"
                xmlns:dc="http://purl.org/dc/elements/1.1/"
                xmlns:meta="urn:oasis:names:tc:opendocument:xmlns:meta:1.0"
                office:version="1.2">
              <office:meta>
                <dc:creator>${xmlEsc(CompanyInfo.NAME)}</dc:creator>
                <dc:date>$isoDate</dc:date>
                <meta:generator>SuperService Android ODF Exporter</meta:generator>
              </office:meta>
            </office:document-meta>
        """.trimIndent()
    }

    private fun buildStylesXml(): String = """
        <?xml version="1.0" encoding="UTF-8"?>
        <office:document-styles xmlns:office="urn:oasis:names:tc:opendocument:xmlns:office:1.0"
            xmlns:style="urn:oasis:names:tc:opendocument:xmlns:style:1.0"
            xmlns:fo="urn:oasis:names:tc:opendocument:xmlns:xsl-fo-compatible:1.0"
            office:version="1.2">
          <office:styles>
            <style:default-style style:family="table-cell">
              <style:text-properties fo:font-size="10pt" fo:font-family="Liberation Sans"/>
            </style:default-style>
          </office:styles>
        </office:document-styles>
    """.trimIndent()

    private fun buildContentXml(sheets: List<OdfSheet>): String {
        val sb = StringBuilder()
        sb.append(
            """
            <?xml version="1.0" encoding="UTF-8"?>
            <office:document-content xmlns:office="urn:oasis:names:tc:opendocument:xmlns:office:1.0"
                xmlns:style="urn:oasis:names:tc:opendocument:xmlns:style:1.0"
                xmlns:text="urn:oasis:names:tc:opendocument:xmlns:text:1.0"
                xmlns:table="urn:oasis:names:tc:opendocument:xmlns:table:1.0"
                xmlns:fo="urn:oasis:names:tc:opendocument:xmlns:xsl-fo-compatible:1.0"
                office:version="1.2">
              <office:automatic-styles>
                <style:style style:name="HeaderCell" style:family="table-cell">
                  <style:table-cell-properties fo:background-color="#E2E8F0"/>
                  <style:text-properties fo:font-weight="bold" fo:color="#1E293B"/>
                </style:style>
                <style:style style:name="DefaultCol" style:family="table-column">
                  <style:table-column-properties style:column-width="4.2cm"/>
                </style:style>
              </office:automatic-styles>
              <office:body>
                <office:spreadsheet>
            """.trimIndent()
        )
        sheets.forEach { sheet ->
            val maxCols = sheet.rows.maxOfOrNull { it.size }?.coerceAtLeast(1) ?: 1
            sb.append("<table:table table:name=\"${xmlEsc(sheet.name)}\">")
            sb.append("<table:table-column table:style-name=\"DefaultCol\" table:number-columns-repeated=\"$maxCols\"/>")
            sheet.rows.forEachIndexed { rowIdx, row ->
                sb.append("<table:table-row>")
                val styleAttr = if (rowIdx == 0 || rowIdx == 3) " table:style-name=\"HeaderCell\"" else ""
                row.forEach { cell ->
                    sb.append("<table:table-cell$styleAttr office:value-type=\"string\">")
                    sb.append("<text:p>${xmlEsc(cell)}</text:p>")
                    sb.append("</table:table-cell>")
                }
                sb.append("</table:table-row>")
            }
            sb.append("</table:table>")
        }
        sb.append("</office:spreadsheet></office:body></office:document-content>")
        return sb.toString()
    }

    private fun xmlEsc(value: String): String {
        val sb = StringBuilder(value.length)
        value.forEach { ch ->
            when {
                ch == '&' -> sb.append("&amp;")
                ch == '<' -> sb.append("&lt;")
                ch == '>' -> sb.append("&gt;")
                ch == '"' -> sb.append("&quot;")
                ch == '\'' -> sb.append("&apos;")
                ch.code >= 0x20 || ch == '\t' || ch == '\n' || ch == '\r' -> sb.append(ch)
            }
        }
        return sb.toString()
    }
}
