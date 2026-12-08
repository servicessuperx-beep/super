package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.model.AttendanceLog
import com.example.data.model.Booking
import com.example.data.model.ClientFeedback
import com.example.data.model.CompanyInfo
import com.example.data.model.CompanyProfile
import com.example.data.model.ContractRecord
import com.example.data.model.DebtCase
import com.example.data.model.ExpenditureEntry
import com.example.data.model.Invoice
import com.example.data.model.OfficialDocument
import com.example.data.model.OperationalTask
import com.example.data.model.StockItem
import com.example.data.model.StockUsageLog
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class AnalyticsSummary(
    val totalDebtPrincipal: Double,
    val totalDebtRecovered: Double,
    val debtRecoveryRatePct: Double,
    val settledDebtCases: Int,
    val totalDebtCases: Int,
    val totalFacilityBookings: Int,
    val completedFacilityBookings: Int,
    val avgSatisfactionRating: Double,
    val totalFeedbackCount: Int,
    val totalBilledAmount: Double,
    val totalCollectedAmount: Double,
    val totalPendingAmount: Double,
    val totalGstCollected: Double,
    val attendanceDaysCount: Int
)

data class StaffAttendanceSummary(
    val staffUid: String,
    val staffName: String,
    val roleTitle: String,
    val totalDutyDays: Int, // Distinct calendar dates only (1 duty day max per calendar date)
    val totalPunchSessions: Int,
    val totalHoursWorked: Double,
    val expectedDutyHoursWithRecess: Double // 8.5h/day (08h duty + 30m recess/tiffin time)
)

object ReportExporter {

    fun computeAttendanceSummaries(logs: List<AttendanceLog>): List<StaffAttendanceSummary> {
        return logs.groupBy { it.staffUid }.values.map { staffLogs ->
            val first = staffLogs.first()
            val distinctDays = staffLogs.map { it.dateKey }.distinct().size
            val totalHours = staffLogs.sumOf { log ->
                val outMs = log.checkOutTimeMs ?: log.checkInTimeMs
                ((outMs - log.checkInTimeMs).coerceAtLeast(0L)) / 3_600_000.0
            }
            StaffAttendanceSummary(
                staffUid = first.staffUid,
                staffName = first.staffName,
                roleTitle = first.roleTitle,
                totalDutyDays = distinctDays,
                totalPunchSessions = staffLogs.size,
                totalHoursWorked = totalHours,
                expectedDutyHoursWithRecess = distinctDays * CompanyInfo.STANDARD_DUTY_HOURS
            )
        }.sortedBy { it.staffName.lowercase(Locale.US) }
    }

    fun computeAnalytics(
        debtCases: List<DebtCase>,
        bookings: List<Booking>,
        invoices: List<Invoice>,
        feedbacks: List<ClientFeedback>,
        attendanceLogs: List<AttendanceLog>,
        departmentFilter: String,
        monthFilter: String
    ): AnalyticsSummary {
        val filteredDebt = if (departmentFilter == "Facility Management") emptyList() else debtCases
        val filteredBookings = when (departmentFilter) {
            "Debt Management" -> bookings.filter { it.category == "debt_management" }
            "Facility Management" -> bookings.filter { it.category == "facility_management" }
            else -> bookings
        }.filter { monthFilter == "All" || it.scheduledDate.startsWith(monthFilter) }

        val filteredAttendance = attendanceLogs.filter {
            monthFilter == "All" || it.monthKey == monthFilter
        }
        val distinctDutyDaysCount = filteredAttendance
            .map { "${it.staffUid}|${it.dateKey}" }
            .distinct()
            .size

        val filteredFeedback = if (departmentFilter == "All") feedbacks else feedbacks.filter {
            it.department == departmentFilter
        }

        val principal = filteredDebt.sumOf { it.principalAmount }
        val recovered = filteredDebt.sumOf { it.recoveredAmount }
        val recoveryPct = if (principal > 0.0) (recovered / principal) * 100.0 else 0.0
        val settledCount = filteredDebt.count { it.stage == "settled" || it.stage == "closed" }

        val totalBilled = invoices.sumOf { it.totalAmount }
        val totalCollected = invoices.sumOf { it.paidAmount }
        val pending = (totalBilled - totalCollected).coerceAtLeast(0.0)
        val gstTotal = invoices.filter { it.status == "paid" }.sumOf { it.gstAmount }
        val avgRating = if (filteredFeedback.isNotEmpty()) {
            filteredFeedback.map { it.rating }.average()
        } else 0.0

        return AnalyticsSummary(
            totalDebtPrincipal = principal,
            totalDebtRecovered = recovered,
            debtRecoveryRatePct = recoveryPct,
            settledDebtCases = settledCount,
            totalDebtCases = filteredDebt.size,
            totalFacilityBookings = filteredBookings.size,
            completedFacilityBookings = filteredBookings.count { it.status == "completed" },
            avgSatisfactionRating = avgRating,
            totalFeedbackCount = filteredFeedback.size,
            totalBilledAmount = totalBilled,
            totalCollectedAmount = totalCollected,
            totalPendingAmount = pending,
            totalGstCollected = gstTotal,
            attendanceDaysCount = distinctDutyDaysCount
        )
    }

    fun exportAttendancePdf(
        context: Context,
        monthKey: String,
        logs: List<AttendanceLog>,
        companyProfile: CompanyProfile = CompanyProfile()
    ): Result<File> = runCatching {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val file = File(dir, "SuperService_Attendance_${monthKey}_$stamp.pdf")

        val doc = PdfDocument()
        val navyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#231F6E")
            textSize = 16f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bluePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#008CD6")
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 9.5f
        }
        val boldBodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 8.5f
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 1f
        }

        val timeFmt = SimpleDateFormat("hh:mm:ss a", Locale.US).apply {
            timeZone = IstTimeHelper.IST_TIMEZONE
        }
        val summaries = computeAttendanceSummaries(logs)
        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNum).create())
        var canvas = page.canvas

        fun drawHeader(c: Canvas, isFirstPage: Boolean): Float {
            if (isFirstPage) {
                val logo: Bitmap? = BitmapFactory.decodeResource(context.resources, R.drawable.logo_super_service)
                if (logo != null) {
                    c.drawBitmap(logo, null, Rect(36, 24, 114, 70), null)
                }
                c.drawText(companyProfile.companyName.uppercase(Locale.US), 124f, 40f, navyPaint)
                c.drawText("MONTHLY STAFF ATTENDANCE REPORT ($monthKey)", 124f, 55f, bluePaint)
                c.drawText("${companyProfile.registeredOffice} | GSTIN: ${companyProfile.gstin}", 124f, 68f, mutedPaint)
                c.drawLine(36f, 80f, 559f, 80f, linePaint)
                c.drawText(
                    "Duty Rule: 8.50 Hours Duty (08h Duty + 30m Recess Time) • Multiple Check-In/Out Allowed • 1 Duty Day / Date",
                    36f,
                    94f,
                    mutedPaint
                )
                return 112f
            } else {
                c.drawText("${companyProfile.companyName} - Attendance Report ($monthKey) [Page $pageNum]", 36f, 36f, boldBodyPaint)
                c.drawLine(36f, 44f, 559f, 44f, linePaint)
                return 60f
            }
        }

        var y = drawHeader(canvas, true)

        fun ensureSpace(needed: Float) {
            if (y + needed > 800f) {
                canvas.drawText("Page $pageNum • ${companyProfile.companyName}", 36f, 822f, mutedPaint)
                doc.finishPage(page)
                pageNum += 1
                page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNum).create())
                canvas = page.canvas
                y = drawHeader(canvas, false)
            }
        }

        canvas.drawText("1. STAFF DUTY SUMMARY (TOTAL DUTY DAYS & DUTY HOURS)", 36f, y, bluePaint)
        y += 16f
        canvas.drawText("Staff Name", 36f, y, boldBodyPaint)
        canvas.drawText("Role", 180f, y, boldBodyPaint)
        canvas.drawText("Duty Days", 300f, y, boldBodyPaint)
        canvas.drawText("Punches", 370f, y, boldBodyPaint)
        canvas.drawText("Total Hrs", 435f, y, boldBodyPaint)
        canvas.drawText("Shift Std", 500f, y, boldBodyPaint)
        y += 6f
        canvas.drawLine(36f, y, 559f, y, linePaint)
        y += 14f

        if (summaries.isEmpty()) {
            canvas.drawText("No attendance entries found for $monthKey.", 36f, y, mutedPaint)
            y += 16f
        } else {
            summaries.forEach { s ->
                ensureSpace(18f)
                canvas.drawText(s.staffName.take(24), 36f, y, bodyPaint)
                canvas.drawText(s.roleTitle.take(18), 180f, y, bodyPaint)
                canvas.drawText("${s.totalDutyDays}", 308f, y, boldBodyPaint)
                canvas.drawText("${s.totalPunchSessions}", 380f, y, bodyPaint)
                canvas.drawText("${"%.2f".format(Locale.US, s.totalHoursWorked)}h", 435f, y, boldBodyPaint)
                canvas.drawText("${"%.1f".format(Locale.US, s.expectedDutyHoursWithRecess)}h (30m/d)", 492f, y, mutedPaint)
                y += 16f
            }
        }

        y += 10f
        ensureSpace(40f)
        canvas.drawLine(36f, y, 559f, y, linePaint)
        y += 18f
        canvas.drawText("2. DETAILED CHECK-IN & CHECK-OUT LOGS (IST • GPS COORDINATES)", 36f, y, bluePaint)
        y += 16f
        canvas.drawText("Staff Name", 36f, y, boldBodyPaint)
        canvas.drawText("Date (IST)", 160f, y, boldBodyPaint)
        canvas.drawText("Check-In (IST)", 228f, y, boldBodyPaint)
        canvas.drawText("Check-Out (IST)", 318f, y, boldBodyPaint)
        canvas.drawText("Duty Hrs", 412f, y, boldBodyPaint)
        canvas.drawText("Status", 472f, y, boldBodyPaint)
        y += 6f
        canvas.drawLine(36f, y, 559f, y, linePaint)
        y += 14f

        if (logs.isEmpty()) {
            canvas.drawText("No detailed check-in / check-out logs recorded.", 36f, y, mutedPaint)
        } else {
            logs.sortedWith(compareBy<AttendanceLog> { it.dateKey }.thenBy { it.staffName }.thenBy { it.checkInTimeMs }).forEach { log ->
                val hasRemark = log.hasAdminRemark()
                val hasOutCoords = log.checkOutTimeMs != null
                val blockHeight = 16f + 13f + (if (hasOutCoords) 13f else 0f) + (if (hasRemark) 14f else 0f) + 4f
                ensureSpace(blockHeight)
                val inTime = if (log.checkInTimeMs > 0L) timeFmt.format(Date(log.checkInTimeMs)) else "-"
                val outTime = log.checkOutTimeMs?.let { timeFmt.format(Date(it)) } ?: "Open"
                val hrs = ((log.checkOutTimeMs ?: log.checkInTimeMs) - log.checkInTimeMs).coerceAtLeast(0L) / 3_600_000.0
                canvas.drawText(log.staffName.take(20), 36f, y, bodyPaint)
                canvas.drawText(log.dateKey, 160f, y, bodyPaint)
                canvas.drawText(inTime, 228f, y, bodyPaint)
                canvas.drawText(outTime, 318f, y, bodyPaint)
                canvas.drawText("${"%.2f".format(Locale.US, hrs)}h", 412f, y, bodyPaint)
                canvas.drawText(log.status.uppercase(Locale.US), 472f, y, mutedPaint)
                y += 13f
                val inCoords = IstTimeHelper.formatLatLng(log.checkInLat, log.checkInLng)
                canvas.drawText(
                    "  In GPS: $inCoords | Loc: ${log.checkInAddress.take(56)}",
                    44f,
                    y,
                    mutedPaint
                )
                y += 12f
                if (hasOutCoords) {
                    val outCoords = if (log.checkOutLat != null && log.checkOutLng != null) {
                        IstTimeHelper.formatLatLng(log.checkOutLat, log.checkOutLng)
                    } else {
                        "Auto/Admin Out"
                    }
                    val outLoc = (log.checkOutAddress ?: "-").take(54)
                    canvas.drawText("  Out GPS: $outCoords | Loc: $outLoc", 44f, y, mutedPaint)
                    y += 12f
                }
                if (hasRemark) {
                    val remarkLabel = when (log.remarkCategory) {
                        "false_attendance" -> "FALSE ATTENDANCE"
                        "location_mismatch" -> "LOCATION MISMATCH"
                        "late_entry" -> "LATE ENTRY"
                        else -> "ADMIN REMARK"
                    }
                    val remarkText = "[$remarkLabel] ${log.adminRemarks}".take(96)
                    canvas.drawText("  Remark: $remarkText", 44f, y, mutedPaint)
                    y += 13f
                }
                y += 3f
            }
        }

        canvas.drawText("Page $pageNum • Generated by ${companyProfile.companyName} (IST)", 36f, 822f, mutedPaint)
        doc.finishPage(page)
        FileOutputStream(file).use { out -> doc.writeTo(out) }
        doc.close()
        file
    }

    fun exportCsvReport(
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
        val stamp = IstTimeHelper.formatFileStampIst()
        val file = File(dir, "SuperService_Report_$stamp.csv")
        val timeFmt = SimpleDateFormat("hh:mm:ss a 'IST'", Locale.US).apply {
            timeZone = IstTimeHelper.IST_TIMEZONE
        }
        val sb = StringBuilder()
        sb.appendLine("Company,${CompanyInfo.NAME} (${CompanyInfo.TAGLINE})")
        sb.appendLine("Address,\"${CompanyInfo.ADDRESS}\"")
        sb.appendLine("GSTIN,${CompanyInfo.GSTIN}")
        sb.appendLine("Contact,${CompanyInfo.MOBILE} | ${CompanyInfo.ADMIN_EMAIL}")
        sb.appendLine("Report Role,$roleLabel,Department,$departmentFilter,Month,$monthFilter")
        sb.appendLine()
        sb.appendLine("KPI Metric,Value")
        sb.appendLine("Debt Principal (INR),${"%.2f".format(Locale.US, summary.totalDebtPrincipal)}")
        sb.appendLine("Debt Recovered (INR),${"%.2f".format(Locale.US, summary.totalDebtRecovered)}")
        sb.appendLine("Debt Collection Rate (%),${"%.1f".format(Locale.US, summary.debtRecoveryRatePct)}")
        sb.appendLine("Settled / Total Debt Cases,${summary.settledDebtCases} / ${summary.totalDebtCases}")
        sb.appendLine("Bookings Completed / Total,${summary.completedFacilityBookings} / ${summary.totalFacilityBookings}")
        sb.appendLine("Client Satisfaction Avg,${"%.2f".format(Locale.US, summary.avgSatisfactionRating)} (${summary.totalFeedbackCount} reviews)")
        sb.appendLine("Total Billed (INR),${"%.2f".format(Locale.US, summary.totalBilledAmount)}")
        sb.appendLine("Total Collected (INR),${"%.2f".format(Locale.US, summary.totalCollectedAmount)}")
        sb.appendLine("Pending Receivables (INR),${"%.2f".format(Locale.US, summary.totalPendingAmount)}")
        sb.appendLine("GST Collected (INR),${"%.2f".format(Locale.US, summary.totalGstCollected)}")
        sb.appendLine("Distinct Attendance Duty Days,${summary.attendanceDaysCount}")
        sb.appendLine()
        sb.appendLine("--- DEBT CASES ---")
        sb.appendLine("Case Number,Client,Debtor,Principal,Recovered,Stage,Assigned Staff")
        for (c in debtCases) {
            sb.appendLine("${esc(c.caseNumber)},${esc(c.clientName)},${esc(c.debtorName)},${c.principalAmount},${c.recoveredAmount},${c.stage},${esc(c.assignedStaffName)}")
        }
        sb.appendLine()
        sb.appendLine("--- INVOICES ---")
        sb.appendLine("Invoice #,Client,Service,Total (INR),Paid (INR),Status,Method,Ref")
        for (inv in invoices) {
            sb.appendLine("${esc(inv.invoiceNumber)},${esc(inv.clientName)},${esc(inv.serviceTitle)},${inv.totalAmount},${inv.paidAmount},${inv.status},${esc(inv.paymentMethod)},${esc(inv.transactionRef)}")
        }
        sb.appendLine()
        sb.appendLine("--- STAFF ATTENDANCE GPS LOGS (IST) ---")
        sb.appendLine("Staff,Role,Date (IST),CheckIn Time (IST),CheckIn Address,CheckIn Latitude,CheckIn Longitude,CheckOut Time (IST),CheckOut Address,CheckOut Latitude,CheckOut Longitude,Duty Hours,Status")
        for (att in attendanceLogs) {
            val inStr = if (att.checkInTimeMs > 0L) timeFmt.format(Date(att.checkInTimeMs)) else "-"
            val outStr = att.checkOutTimeMs?.let { timeFmt.format(Date(it)) } ?: "Open"
            val outLat = att.checkOutLat?.let { "%.5f".format(Locale.US, it) } ?: ""
            val outLng = att.checkOutLng?.let { "%.5f".format(Locale.US, it) } ?: ""
            val hrs = ((att.checkOutTimeMs ?: att.checkInTimeMs) - att.checkInTimeMs).coerceAtLeast(0L) / 3_600_000.0
            sb.appendLine(
                "${esc(att.staffName)},${esc(att.roleTitle)},${att.dateKey},${esc(inStr)},${esc(att.checkInAddress)},${"%.5f".format(Locale.US, att.checkInLat)},${"%.5f".format(Locale.US, att.checkInLng)},${esc(outStr)},${esc(att.checkOutAddress ?: "")},$outLat,$outLng,${"%.2f".format(Locale.US, hrs)},${att.status}"
            )
        }
        file.writeText(sb.toString())
        file
    }

    fun exportPdfReport(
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
        val file = File(dir, "SuperService_Report_$stamp.pdf")

        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas: Canvas = page.canvas

        val navyPaint = Paint().apply {
            color = Color.parseColor("#231F6E")
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bluePaint = Paint().apply {
            color = Color.parseColor("#008CD6")
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint().apply {
            color = Color.parseColor("#1E293B")
            textSize = 10f
        }
        val mutedPaint = Paint().apply {
            color = Color.parseColor("#64748B")
            textSize = 9f
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 1f
        }

        val logo: Bitmap? = BitmapFactory.decodeResource(context.resources, R.drawable.logo_super_service)
        if (logo != null) {
            val dest = Rect(36, 28, 120, 78)
            canvas.drawBitmap(logo, null, dest, null)
        }

        canvas.drawText(CompanyInfo.NAME.uppercase(Locale.US), 134f, 44f, navyPaint)
        canvas.drawText(CompanyInfo.TAGLINE, 134f, 60f, bluePaint)
        canvas.drawText("${CompanyInfo.ADDRESS} | Mob: ${CompanyInfo.MOBILE}", 134f, 74f, mutedPaint)
        canvas.drawText("GSTIN: ${CompanyInfo.GSTIN} | Email: ${CompanyInfo.ADMIN_EMAIL}", 134f, 86f, mutedPaint)

        canvas.drawLine(36f, 100f, 559f, 100f, linePaint)

        var y = 122f
        canvas.drawText("EXECUTIVE ANALYTICS & OPERATIONS REPORT", 36f, y, navyPaint.apply { textSize = 14f })
        y += 16f
        canvas.drawText("Role View: $roleLabel   |   Dept: $departmentFilter   |   Period: $monthFilter", 36f, y, mutedPaint)
        y += 22f

        canvas.drawText("1. KEY PERFORMANCE INDICATORS", 36f, y, bluePaint)
        y += 16f
        val kpis = listOf(
            "Debt Recovery Rate: ${"%.1f".format(Locale.US, summary.debtRecoveryRatePct)}% (Rs ${"%.0f".format(Locale.US, summary.totalDebtRecovered)} / Rs ${"%.0f".format(Locale.US, summary.totalDebtPrincipal)})",
            "Settled Debt Cases: ${summary.settledDebtCases} of ${summary.totalDebtCases}",
            "Facility & Service Bookings: ${summary.completedFacilityBookings} completed / ${summary.totalFacilityBookings} total",
            "Client Satisfaction Score: ${"%.2f".format(Locale.US, summary.avgSatisfactionRating)} / 5.0 (${summary.totalFeedbackCount} ratings)",
            "Financial Summary: Billed Rs ${"%.2f".format(Locale.US, summary.totalBilledAmount)} | Collected Rs ${"%.2f".format(Locale.US, summary.totalCollectedAmount)} | Pending Rs ${"%.2f".format(Locale.US, summary.totalPendingAmount)}",
            "GST Collected (18%): Rs ${"%.2f".format(Locale.US, summary.totalGstCollected)} | Distinct Duty Days: ${summary.attendanceDaysCount}"
        )
        for (line in kpis) {
            canvas.drawText("• $line", 44f, y, bodyPaint)
            y += 15f
        }

        y += 10f
        canvas.drawLine(36f, y, 559f, y, linePaint)
        y += 20f
        canvas.drawText("2. TOP DEBT RECOVERY CASES", 36f, y, bluePaint)
        y += 16f
        for (c in debtCases.take(6)) {
            canvas.drawText("${c.caseNumber} | ${c.debtorName} | Recovered Rs ${"%.0f".format(Locale.US, c.recoveredAmount)}/${"%.0f".format(Locale.US, c.principalAmount)} | ${c.stage.uppercase(Locale.US)}", 44f, y, bodyPaint)
            y += 14f
        }
        if (debtCases.isEmpty()) {
            canvas.drawText("No debt cases recorded for this filter.", 44f, y, mutedPaint)
            y += 14f
        }

        y += 10f
        canvas.drawLine(36f, y, 559f, y, linePaint)
        y += 20f
        canvas.drawText("3. RECENT INVOICES & COLLECTIONS", 36f, y, bluePaint)
        y += 16f
        for (inv in invoices.take(6)) {
            canvas.drawText("${inv.invoiceNumber} | ${inv.clientName} | Total Rs ${"%.2f".format(Locale.US, inv.totalAmount)} | Paid Rs ${"%.2f".format(Locale.US, inv.paidAmount)} (${inv.status.uppercase(Locale.US)})", 44f, y, bodyPaint)
            y += 14f
        }
        if (invoices.isEmpty()) {
            canvas.drawText("No invoices recorded yet.", 44f, y, mutedPaint)
            y += 14f
        }

        y += 10f
        canvas.drawLine(36f, y, 559f, y, linePaint)
        y += 20f
        canvas.drawText("4. STAFF DUTY DAYS SUMMARY (9h/DAY INCL. 1h RECESS)", 36f, y, bluePaint)
        y += 16f
        computeAttendanceSummaries(attendanceLogs).take(6).forEach { s ->
            canvas.drawText("${s.staffName} (${s.roleTitle}) | Duty Days: ${s.totalDutyDays} | Hours: ${"%.2f".format(Locale.US, s.totalHoursWorked)}h", 44f, y, bodyPaint)
            y += 14f
        }

        canvas.drawText("Generated by Super Service Platform • Confidential Management Copy", 36f, 810f, mutedPaint)
        doc.finishPage(page)
        FileOutputStream(file).use { out -> doc.writeTo(out) }
        doc.close()
        file
    }

    fun exportInvoicePdf(
        context: Context,
        invoice: Invoice,
        companyProfile: CompanyProfile = CompanyProfile()
    ): Result<File> = runCatching {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "${invoice.invoiceNumber.replace("/", "_")}.pdf")
        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
        val canvas = page.canvas

        val navyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#231F6E")
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bluePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#008CD6")
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 11f
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 10f
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 1f
        }

        val logo: Bitmap? = BitmapFactory.decodeResource(context.resources, R.drawable.logo_super_service)
        if (logo != null) {
            canvas.drawBitmap(logo, null, Rect(36, 30, 120, 80), null)
        }
        canvas.drawText(companyProfile.companyName.uppercase(Locale.US), 134f, 48f, navyPaint)
        canvas.drawText("GSTIN: ${companyProfile.gstin} | Mob: ${companyProfile.mobile}", 134f, 66f, mutedPaint)
        canvas.drawText(companyProfile.registeredOffice, 134f, 80f, mutedPaint)

        var y = 130f
        canvas.drawText("TAX INVOICE: ${invoice.invoiceNumber}", 36f, y, navyPaint.apply { textSize = 15f })
        y += 24f
        canvas.drawText("Billed To: ${invoice.clientName} (${invoice.clientEmail})", 36f, y, bodyPaint); y += 18f
        if (invoice.clientGstin.isNotBlank()) {
            canvas.drawText("Client GSTIN: ${invoice.clientGstin}", 36f, y, bodyPaint); y += 18f
        }
        canvas.drawText("Service: ${invoice.serviceTitle}", 36f, y, bodyPaint); y += 18f
        canvas.drawText("Due Date: ${invoice.dueDate}   |   Status: ${invoice.status.uppercase(Locale.US)}", 36f, y, bodyPaint); y += 26f
        canvas.drawText("Subtotal: Rs ${"%.2f".format(Locale.US, invoice.subtotal)}", 36f, y, bodyPaint); y += 18f
        canvas.drawText("GST (${invoice.gstRate}%): Rs ${"%.2f".format(Locale.US, invoice.gstAmount)}", 36f, y, bodyPaint); y += 18f
        canvas.drawText("Total Payable: Rs ${"%.2f".format(Locale.US, invoice.totalAmount)}", 36f, y, navyPaint.apply { textSize = 13f }); y += 22f
        canvas.drawText("Paid Amount: Rs ${"%.2f".format(Locale.US, invoice.paidAmount)}", 36f, y, bodyPaint); y += 18f
        if (invoice.transactionRef.isNotBlank()) {
            canvas.drawText("Payment Method: ${invoice.paymentMethod} | Ref: ${invoice.transactionRef}", 36f, y, bodyPaint)
            y += 22f
        }

        // Bank NEFT + Bank QR Code section
        y += 14f
        canvas.drawLine(36f, y, 559f, y, linePaint)
        y += 22f
        canvas.drawText("COMPANY BANK DETAILS (NEFT / RTGS / QR PAYMENT)", 36f, y, bluePaint)
        y += 18f
        canvas.drawText("Bank: ${companyProfile.bankName}  |  Account Holder: ${companyProfile.accountHolderName}", 36f, y, bodyPaint); y += 16f
        canvas.drawText("Account No: ${companyProfile.accountNumber}  |  IFSC: ${companyProfile.ifscCode}", 36f, y, navyPaint.apply { textSize = 11f }); y += 16f
        canvas.drawText("Modes: ${companyProfile.paymentModesNote}", 36f, y, mutedPaint)

        val balanceDue = (invoice.totalAmount - invoice.paidAmount).takeIf { it > 0.0 }
        val qrBmp = QrCodeGenerator.generateBankQrBitmap(
            profile = companyProfile,
            amountInr = balanceDue,
            note = "Invoice ${invoice.invoiceNumber}",
            sizePx = 280
        )
        if (qrBmp != null) {
            val qrTop = (y - 44f).toInt().coerceAtLeast(380)
            canvas.drawBitmap(qrBmp, null, Rect(425, qrTop, 545, qrTop + 120), null)
            canvas.drawText("Scan Bank QR", 452f, qrTop + 134f, mutedPaint)
        }

        doc.finishPage(page)
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        file
    }

    fun exportOfficialDocumentPdf(
        context: Context,
        officialDoc: OfficialDocument,
        companyProfile: CompanyProfile = CompanyProfile()
    ): Result<File> = runCatching {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeNum = officialDoc.docNumber.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "DOC" }
        val file = File(dir, "SuperService_${officialDoc.docType.uppercase(Locale.US)}_$safeNum.pdf")

        val pdf = PdfDocument()
        var pageNum = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNum).create())
        var canvas = page.canvas

        val navyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#231F6E")
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bluePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#008CD6")
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 10.5f
        }
        val boldBodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 9f
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 1f
        }

        // Letterhead
        val logo: Bitmap? = BitmapFactory.decodeResource(context.resources, R.drawable.logo_super_service)
        if (logo != null) {
            canvas.drawBitmap(logo, null, Rect(36, 26, 120, 76), null)
        }
        canvas.drawText(companyProfile.companyName.uppercase(Locale.US), 132f, 42f, navyPaint)
        canvas.drawText(companyProfile.tagline, 132f, 57f, bluePaint)
        canvas.drawText("${companyProfile.registeredOffice} | Mob: ${companyProfile.mobile}", 132f, 70f, mutedPaint)
        canvas.drawText("GSTIN: ${companyProfile.gstin} | Email: ${companyProfile.email}", 132f, 82f, mutedPaint)
        canvas.drawLine(36f, 94f, 559f, 94f, linePaint)

        var y = 116f
        val docHeading = when (officialDoc.docType) {
            "notice" -> "OFFICIAL NOTICE"
            "quotation" -> "COMMERCIAL QUOTATION"
            else -> "OFFICIAL LETTER"
        }
        canvas.drawText(docHeading, 36f, y, navyPaint.apply { textSize = 14f })
        canvas.drawText("Ref No: ${officialDoc.docNumber}", 360f, y, boldBodyPaint)
        y += 16f
        canvas.drawText("Issue Date: ${officialDoc.issueDate}", 360f, y, mutedPaint)
        if (officialDoc.validUntil.isNotBlank()) {
            y += 12f
            canvas.drawText("Valid Until: ${officialDoc.validUntil}", 360f, y, mutedPaint)
        }

        y += 18f
        canvas.drawText("To:", 36f, y, boldBodyPaint)
        y += 14f
        canvas.drawText(officialDoc.recipientName, 36f, y, boldBodyPaint); y += 14f
        if (officialDoc.recipientAddress.isNotBlank()) {
            wrapLines(officialDoc.recipientAddress, 75).forEach { line ->
                canvas.drawText(line, 36f, y, bodyPaint); y += 13f
            }
        }
        val contactLine = listOfNotNull(
            officialDoc.recipientPhone.takeIf { it.isNotBlank() }?.let { "Ph: $it" },
            officialDoc.recipientEmail.takeIf { it.isNotBlank() }?.let { "Email: $it" }
        ).joinToString("  |  ")
        if (contactLine.isNotBlank()) {
            canvas.drawText(contactLine, 36f, y, mutedPaint); y += 16f
        }

        y += 8f
        canvas.drawLine(36f, y, 559f, y, linePaint)
        y += 18f
        canvas.drawText("Subject: ${officialDoc.subject}", 36f, y, boldBodyPaint)
        y += 20f

        fun startNextPageIfNeeded(neededHeight: Float) {
            if (y + neededHeight > 790f) {
                canvas.drawText("${companyProfile.companyName} • Ref ${officialDoc.docNumber} (Page $pageNum)", 36f, 822f, mutedPaint)
                pdf.finishPage(page)
                pageNum += 1
                page = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNum).create())
                canvas = page.canvas
                y = 48f
            }
        }

        officialDoc.bodyContent.split("\n").forEach { para ->
            val wrapped = wrapLines(para.ifBlank { " " }, 88)
            wrapped.forEach { line ->
                startNextPageIfNeeded(18f)
                canvas.drawText(line, 36f, y, bodyPaint)
                y += 14.5f
            }
            y += 4f
        }

        if (officialDoc.amountInr > 0.0) {
            startNextPageIfNeeded(34f)
            y += 6f
            canvas.drawText(
                "Quoted / Payable Amount: Rs ${"%,.2f".format(Locale.US, officialDoc.amountInr)}",
                36f,
                y,
                navyPaint.apply { textSize = 12f }
            )
            y += 20f
        }

        if (officialDoc.includeBankDetails) {
            startNextPageIfNeeded(115f)
            y += 8f
            canvas.drawLine(36f, y, 559f, y, linePaint)
            y += 16f
            canvas.drawText("BANK DETAILS FOR NEFT / QR PAYMENT", 36f, y, bluePaint)
            val qrBmp = QrCodeGenerator.generateBankQrBitmap(
                profile = companyProfile,
                amountInr = officialDoc.amountInr.takeIf { it > 0.0 },
                note = officialDoc.docNumber,
                sizePx = 220
            )
            if (qrBmp != null) {
                canvas.drawBitmap(qrBmp, null, Rect(455, y.toInt(), 545, y.toInt() + 90), null)
                canvas.drawText("Bank QR", 482f, y + 100f, mutedPaint)
            }
            y += 16f
            canvas.drawText("Bank Name: ${companyProfile.bankName}  |  A/c Holder: ${companyProfile.accountHolderName}", 36f, y, bodyPaint); y += 14f
            canvas.drawText("Account No: ${companyProfile.accountNumber}  |  IFSC: ${companyProfile.ifscCode}", 36f, y, boldBodyPaint); y += 14f
            canvas.drawText("Accepted: ${companyProfile.paymentModesNote}", 36f, y, mutedPaint); y += 34f
        }

        // End of Letter: Proprietor Seal & Sign reference image and/or Round Stamp
        val hasFooterStamps = officialDoc.includeSeal || officialDoc.referenceImageMode != "none"
        if (hasFooterStamps) {
            val stampHeight = 50f * (officialDoc.stampSizePercent.coerceIn(50, 160) / 100f)
            startNextPageIfNeeded(stampHeight + 56f)
            y += 10f
            canvas.drawLine(36f, y, 559f, y, linePaint)
            y += 16f
            y = QrCodeGenerator.drawCompanySealAndReferences(
                context = context,
                canvas = canvas,
                startY = y,
                includeSeal = officialDoc.includeSeal,
                referenceImageMode = officialDoc.referenceImageMode,
                stampSizePercent = officialDoc.stampSizePercent
            )
        }

        canvas.drawText("${companyProfile.companyName} • Ref ${officialDoc.docNumber} (Page $pageNum)", 36f, 822f, mutedPaint)
        pdf.finishPage(page)
        FileOutputStream(file).use { pdf.writeTo(it) }
        pdf.close()
        file
    }

    fun exportOutstandingBillsPdf(
        context: Context,
        outstandingInvoices: List<Invoice>,
        companyProfile: CompanyProfile = CompanyProfile()
    ): Result<File> = runCatching {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val file = File(dir, "SuperService_Outstanding_Bills_$stamp.pdf")
        val pdf = PdfDocument()
        var pageNum = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNum).create())
        var canvas = page.canvas

        val navyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#231F6E")
            textSize = 16f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bluePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#008CD6")
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 9.5f
        }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 8.5f
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 1f
        }

        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val totalDue = outstandingInvoices.sumOf { (it.totalAmount - it.paidAmount).coerceAtLeast(0.0) }

        fun drawHeader(c: Canvas, isFirst: Boolean): Float {
            if (isFirst) {
                val logo = BitmapFactory.decodeResource(context.resources, R.drawable.logo_super_service)
                if (logo != null) c.drawBitmap(logo, null, Rect(36, 24, 114, 70), null)
                c.drawText(companyProfile.companyName.uppercase(Locale.US), 124f, 40f, navyPaint)
                c.drawText("OUTSTANDING BILLS & RECEIVABLES STATEMENT ($today)", 124f, 55f, bluePaint)
                c.drawText("Bank: ${companyProfile.bankName} A/c ${companyProfile.accountNumber} | IFSC: ${companyProfile.ifscCode}", 124f, 68f, mutedPaint)
                c.drawLine(36f, 80f, 559f, 80f, linePaint)
                c.drawText(
                    "Open Bills: ${outstandingInvoices.size}   |   Total Outstanding Balance: Rs ${"%,.2f".format(Locale.US, totalDue)}",
                    36f,
                    96f,
                    boldPaint
                )
                return 116f
            } else {
                c.drawText("${companyProfile.companyName} - Outstanding Bills [Page $pageNum]", 36f, 36f, boldPaint)
                c.drawLine(36f, 44f, 559f, 44f, linePaint)
                return 60f
            }
        }

        var y = drawHeader(canvas, true)
        canvas.drawText("Invoice #", 36f, y, boldPaint)
        canvas.drawText("Client", 130f, y, boldPaint)
        canvas.drawText("Due Date", 265f, y, boldPaint)
        canvas.drawText("Total", 340f, y, boldPaint)
        canvas.drawText("Paid", 405f, y, boldPaint)
        canvas.drawText("Balance", 470f, y, boldPaint)
        canvas.drawText("Status", 528f, y, boldPaint)
        y += 6f
        canvas.drawLine(36f, y, 559f, y, linePaint)
        y += 14f

        outstandingInvoices.forEach { inv ->
            if (y + 18f > 800f) {
                canvas.drawText("Page $pageNum • ${companyProfile.companyName}", 36f, 822f, mutedPaint)
                pdf.finishPage(page)
                pageNum += 1
                page = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNum).create())
                canvas = page.canvas
                y = drawHeader(canvas, false)
            }
            val balance = (inv.totalAmount - inv.paidAmount).coerceAtLeast(0.0)
            val isOverdue = inv.dueDate.length == 10 && inv.dueDate < today && balance > 0.0
            canvas.drawText(inv.invoiceNumber.take(15), 36f, y, bodyPaint)
            canvas.drawText(inv.clientName.take(20), 130f, y, bodyPaint)
            canvas.drawText(inv.dueDate, 265f, y, bodyPaint)
            canvas.drawText("Rs ${inv.totalAmount.toInt()}", 340f, y, bodyPaint)
            canvas.drawText("Rs ${inv.paidAmount.toInt()}", 405f, y, bodyPaint)
            canvas.drawText("Rs ${balance.toInt()}", 470f, y, boldPaint)
            canvas.drawText(if (isOverdue) "OVERDUE" else inv.status.uppercase(Locale.US), 524f, y, mutedPaint)
            y += 16f
        }

        canvas.drawText("Page $pageNum • NEFT/QR: ${companyProfile.bankName} A/c ${companyProfile.accountNumber} (${companyProfile.ifscCode})", 36f, 822f, mutedPaint)
        pdf.finishPage(page)
        FileOutputStream(file).use { pdf.writeTo(it) }
        pdf.close()
        file
    }

    fun exportOutstandingBillsCsv(
        context: Context,
        outstandingInvoices: List<Invoice>,
        companyProfile: CompanyProfile = CompanyProfile()
    ): Result<File> = runCatching {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val file = File(dir, "SuperService_Outstanding_Bills_$stamp.csv")
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val sb = StringBuilder()
        sb.appendLine("Company,${esc(companyProfile.companyName)},Bank,${esc("${companyProfile.bankName} A/c ${companyProfile.accountNumber} IFSC ${companyProfile.ifscCode}")}")
        sb.appendLine("Invoice #,Client,Client Email,Service,Due Date,Total (INR),Paid (INR),Balance Due (INR),Status,Overdue")
        outstandingInvoices.forEach { inv ->
            val balance = (inv.totalAmount - inv.paidAmount).coerceAtLeast(0.0)
            val isOverdue = inv.dueDate.length == 10 && inv.dueDate < today && balance > 0.0
            sb.appendLine("${esc(inv.invoiceNumber)},${esc(inv.clientName)},${esc(inv.clientEmail)},${esc(inv.serviceTitle)},${inv.dueDate},${inv.totalAmount},${inv.paidAmount},$balance,${inv.status},${if (isOverdue) "OVERDUE" else "DUE"}")
        }
        file.writeText(sb.toString())
        file
    }

    fun exportIssuedDocumentsDirectoryPdf(
        context: Context,
        docs: List<OfficialDocument>,
        companyProfile: CompanyProfile = CompanyProfile()
    ): Result<File> = runCatching {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val file = File(dir, "SuperService_Issued_Documents_Directory_$stamp.pdf")
        val pdf = PdfDocument()
        var pageNum = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNum).create())
        var canvas = page.canvas

        val navyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#231F6E")
            textSize = 15f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bluePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#008CD6")
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 9f
        }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 9f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 8f
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 1f
        }

        val letterCount = docs.count { it.docType == "letter" }
        val noticeCount = docs.count { it.docType == "notice" }
        val quoteCount = docs.count { it.docType == "quotation" }

        fun drawHeader(c: Canvas, isFirst: Boolean): Float {
            if (isFirst) {
                val logo = BitmapFactory.decodeResource(context.resources, R.drawable.logo_super_service)
                if (logo != null) c.drawBitmap(logo, null, Rect(36, 24, 114, 70), null)
                c.drawText(companyProfile.companyName.uppercase(Locale.US), 124f, 40f, navyPaint)
                c.drawText("TOTAL ISSUED LETTERS, NOTICES & QUOTATIONS DIRECTORY", 124f, 55f, bluePaint)
                c.drawText("${companyProfile.registeredOffice} | GSTIN: ${companyProfile.gstin}", 124f, 68f, mutedPaint)
                c.drawLine(36f, 80f, 559f, 80f, linePaint)
                c.drawText(
                    "Total Issued: ${docs.size}   (Letters: $letterCount  |  Notices: $noticeCount  |  Quotations: $quoteCount)",
                    36f,
                    96f,
                    boldPaint
                )
                return 114f
            } else {
                c.drawText("${companyProfile.companyName} - Issued Documents Register [Page $pageNum]", 36f, 36f, boldPaint)
                c.drawLine(36f, 44f, 559f, 44f, linePaint)
                return 60f
            }
        }

        var y = drawHeader(canvas, true)
        canvas.drawText("Ref No", 36f, y, boldPaint)
        canvas.drawText("Type", 122f, y, boldPaint)
        canvas.drawText("Date", 182f, y, boldPaint)
        canvas.drawText("Recipient", 244f, y, boldPaint)
        canvas.drawText("Subject", 362f, y, boldPaint)
        canvas.drawText("Amount", 506f, y, boldPaint)
        y += 6f
        canvas.drawLine(36f, y, 559f, y, linePaint)
        y += 14f

        docs.forEach { d ->
            if (y + 18f > 800f) {
                canvas.drawText("Page $pageNum • ${companyProfile.companyName}", 36f, 822f, mutedPaint)
                pdf.finishPage(page)
                pageNum += 1
                page = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNum).create())
                canvas = page.canvas
                y = drawHeader(canvas, false)
            }
            canvas.drawText(d.docNumber.take(14), 36f, y, bodyPaint)
            canvas.drawText(d.docType.uppercase(Locale.US).take(9), 122f, y, boldPaint)
            canvas.drawText(d.issueDate, 182f, y, bodyPaint)
            canvas.drawText(d.recipientName.take(19), 244f, y, bodyPaint)
            canvas.drawText(d.subject.take(24), 362f, y, bodyPaint)
            canvas.drawText(if (d.amountInr > 0.0) "Rs ${d.amountInr.toInt()}" else "-", 506f, y, bodyPaint)
            y += 15f
        }

        canvas.drawText("Page $pageNum • Admin Register • ${companyProfile.companyName}", 36f, 822f, mutedPaint)
        pdf.finishPage(page)
        FileOutputStream(file).use { pdf.writeTo(it) }
        pdf.close()
        file
    }

    fun exportIssuedDocumentsDirectoryCsv(
        context: Context,
        docs: List<OfficialDocument>
    ): Result<File> = runCatching {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val file = File(dir, "SuperService_Issued_Documents_Directory_$stamp.csv")
        val sb = StringBuilder()
        sb.appendLine("Ref No,Type,Issue Date,Valid Until,Recipient Name,Recipient Phone,Recipient Email,Subject,Amount (INR),Include Seal,Reference Stamp")
        docs.forEach { d ->
            sb.appendLine("${esc(d.docNumber)},${d.docType},${d.issueDate},${d.validUntil},${esc(d.recipientName)},${esc(d.recipientPhone)},${esc(d.recipientEmail)},${esc(d.subject)},${d.amountInr},${d.includeSeal},${d.referenceImageMode}")
        }
        file.writeText(sb.toString())
        file
    }

    fun exportExpenditureMonthlyPdf(
        context: Context,
        entries: List<ExpenditureEntry>,
        monthLabel: String,
        companyProfile: CompanyProfile = CompanyProfile(),
        bookOwnerLabel: String = "Admin Expenditure Book"
    ): Result<File> = runCatching {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val safeMonth = monthLabel.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val file = File(dir, "SuperService_Expenditure_Report_${safeMonth}_$stamp.pdf")
        val pdf = PdfDocument()
        var pageNum = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNum).create())
        var canvas = page.canvas

        val navyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#231F6E")
            textSize = 15f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bluePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#008CD6")
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 9.5f
        }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 8.5f
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 1f
        }

        val totalSpend = entries.sumOf { it.amountInr }
        val headTotals = entries.groupBy { it.resolvedHead() }
            .mapValues { (_, list) -> list.size to list.sumOf { it.amountInr } }
            .toList()
            .sortedByDescending { it.second.second }

        fun drawHeader(c: Canvas, isFirst: Boolean): Float {
            if (isFirst) {
                val logo = BitmapFactory.decodeResource(context.resources, R.drawable.logo_super_service)
                if (logo != null) c.drawBitmap(logo, null, Rect(36, 24, 114, 70), null)
                c.drawText(companyProfile.companyName.uppercase(Locale.US), 124f, 40f, navyPaint)
                c.drawText("${bookOwnerLabel.uppercase(Locale.US)} — MONTHLY STATEMENT ($monthLabel)", 124f, 55f, bluePaint)
                c.drawText("${companyProfile.registeredOffice} | GSTIN: ${companyProfile.gstin}", 124f, 68f, mutedPaint)
                c.drawLine(36f, 80f, 559f, 80f, linePaint)
                c.drawText(
                    "Period: $monthLabel   |   Heads: ${headTotals.size}   |   Entries: ${entries.size}   |   Total: Rs ${"%,.2f".format(Locale.US, totalSpend)}",
                    36f,
                    98f,
                    boldPaint
                )
                return 116f
            } else {
                c.drawText("${companyProfile.companyName} - $bookOwnerLabel ($monthLabel) [Page $pageNum]", 36f, 36f, boldPaint)
                c.drawLine(36f, 44f, 559f, 44f, linePaint)
                return 60f
            }
        }

        var y = drawHeader(canvas, true)
        if (headTotals.isNotEmpty()) {
            canvas.drawText("Summary by Head / Subject / Title:", 36f, y, boldPaint)
            y += 14f
            headTotals.forEach { (head, pair) ->
                if (y + 16f > 800f) {
                    canvas.drawText("Page $pageNum • $bookOwnerLabel • ${companyProfile.companyName}", 36f, 822f, mutedPaint)
                    pdf.finishPage(page)
                    pageNum += 1
                    page = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNum).create())
                    canvas = page.canvas
                    y = drawHeader(canvas, false)
                }
                canvas.drawText("• ${head.take(36)} (${pair.first} entries): Rs ${"%,.2f".format(Locale.US, pair.second)}", 44f, y, bodyPaint)
                y += 13f
            }
            y += 6f
            canvas.drawLine(36f, y, 559f, y, linePaint)
            y += 14f
        }

        canvas.drawText("Date", 36f, y, boldPaint)
        canvas.drawText("Head / Subject / Title", 104f, y, boldPaint)
        canvas.drawText("Particulars / Purpose", 256f, y, boldPaint)
        canvas.drawText("Mode", 422f, y, boldPaint)
        canvas.drawText("Amount", 482f, y, boldPaint)
        y += 6f
        canvas.drawLine(36f, y, 559f, y, linePaint)
        y += 14f

        entries.forEach { e ->
            if (y + 20f > 800f) {
                canvas.drawText("Page $pageNum • $bookOwnerLabel • ${companyProfile.companyName}", 36f, 822f, mutedPaint)
                pdf.finishPage(page)
                pageNum += 1
                page = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNum).create())
                canvas = page.canvas
                y = drawHeader(canvas, false)
            }
            canvas.drawText(e.expenseDate, 36f, y, bodyPaint)
            canvas.drawText(e.resolvedHead().take(22), 104f, y, boldPaint)
            canvas.drawText(e.purpose.take(26), 256f, y, bodyPaint)
            canvas.drawText(e.paymentMode.take(9), 422f, y, bodyPaint)
            canvas.drawText("Rs ${"%,.2f".format(Locale.US, e.amountInr)}", 482f, y, boldPaint)
            y += 16f
        }

        if (y + 24f > 800f) {
            canvas.drawText("Page $pageNum • $bookOwnerLabel", 36f, 822f, mutedPaint)
            pdf.finishPage(page)
            pageNum += 1
            page = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNum).create())
            canvas = page.canvas
            y = drawHeader(canvas, false)
        }
        canvas.drawLine(36f, y, 559f, y, linePaint)
        y += 16f
        canvas.drawText("TOTAL EXPENDITURE ($monthLabel): Rs ${"%,.2f".format(Locale.US, totalSpend)}", 310f, y, boldPaint)

        canvas.drawText("Page $pageNum • $bookOwnerLabel • ${companyProfile.companyName}", 36f, 822f, mutedPaint)
        pdf.finishPage(page)
        FileOutputStream(file).use { pdf.writeTo(it) }
        pdf.close()
        file
    }

    fun exportExpenditureMonthlyCsv(
        context: Context,
        entries: List<ExpenditureEntry>,
        monthLabel: String,
        companyProfile: CompanyProfile = CompanyProfile(),
        bookOwnerLabel: String = "Admin Expenditure Book"
    ): Result<File> = runCatching {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val safeMonth = monthLabel.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val file = File(dir, "SuperService_Expenditure_Report_${safeMonth}_$stamp.csv")
        val sb = StringBuilder()
        sb.appendLine("Company,${esc(companyProfile.companyName)},Book,${esc(bookOwnerLabel)},Period,${esc(monthLabel)},Total INR,${entries.sumOf { it.amountInr }}")
        sb.appendLine("Date,Month,Head / Subject / Title,Purpose / Particulars,Category,Payment Mode,Amount (INR),Notes")
        entries.forEach { e ->
            sb.appendLine("${e.expenseDate},${e.monthKey},${esc(e.resolvedHead())},${esc(e.purpose)},${esc(e.category)},${esc(e.paymentMode)},${e.amountInr},${esc(e.notes)}")
        }
        file.writeText(sb.toString())
        file
    }

    fun exportTaskReportPdf(
        context: Context,
        periodMode: String,
        selectedPeriodKey: String,
        buckets: List<TaskPeriodReportBucket>,
        tasks: List<OperationalTask>,
        companyProfile: CompanyProfile = CompanyProfile()
    ): Result<File> = runCatching {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val modeTitle = if (periodMode.equals("week", ignoreCase = true)) "WEEK-WISE" else "MONTH-WISE"
        val safeFilter = selectedPeriodKey.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val file = File(dir, "SuperService_Task_Report_${modeTitle}_${safeFilter}_$stamp.pdf")
        val pdf = PdfDocument()
        var pageNum = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNum).create())
        var canvas = page.canvas

        val navyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#231F6E")
            textSize = 15f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bluePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#008CD6")
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 9.5f
        }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 8.5f
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 1f
        }

        val totalCreated = tasks.size
        val completedCount = tasks.count { it.status == "completed" }
        val pendingCount = tasks.count { it.status != "completed" }

        fun drawHeader(c: Canvas, isFirst: Boolean): Float {
            if (isFirst) {
                val logo = BitmapFactory.decodeResource(context.resources, R.drawable.logo_super_service)
                if (logo != null) c.drawBitmap(logo, null, Rect(36, 24, 114, 70), null)
                c.drawText(companyProfile.companyName.uppercase(Locale.US), 124f, 40f, navyPaint)
                c.drawText("TASK CREATION REPORT ($modeTitle) — Filter: $selectedPeriodKey", 124f, 55f, bluePaint)
                c.drawText("${companyProfile.registeredOffice} | GSTIN: ${companyProfile.gstin}", 124f, 68f, mutedPaint)
                c.drawLine(36f, 80f, 559f, 80f, linePaint)
                c.drawText(
                    "Total Tasks Created: $totalCreated   |   Completed: $completedCount   |   Open/In-Progress: $pendingCount",
                    36f,
                    98f,
                    boldPaint
                )
                return 116f
            } else {
                c.drawText("${companyProfile.companyName} - Task Report ($modeTitle) [Page $pageNum]", 36f, 36f, boldPaint)
                c.drawLine(36f, 44f, 559f, 44f, linePaint)
                return 60f
            }
        }

        var y = drawHeader(canvas, true)
        canvas.drawText("Period", 36f, y, boldPaint)
        canvas.drawText("Range", 128f, y, boldPaint)
        canvas.drawText("Created", 300f, y, boldPaint)
        canvas.drawText("To-Do", 362f, y, boldPaint)
        canvas.drawText("In Prog", 418f, y, boldPaint)
        canvas.drawText("Done", 480f, y, boldPaint)
        canvas.drawText("High", 528f, y, boldPaint)
        y += 6f
        canvas.drawLine(36f, y, 559f, y, linePaint)
        y += 14f

        buckets.forEach { b ->
            if (y + 18f > 800f) {
                canvas.drawText("Page $pageNum • ${companyProfile.companyName}", 36f, 822f, mutedPaint)
                pdf.finishPage(page)
                pageNum += 1
                page = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNum).create())
                canvas = page.canvas
                y = drawHeader(canvas, false)
            }
            canvas.drawText(b.periodLabel.take(16), 36f, y, boldPaint)
            canvas.drawText(b.dateRangeLabel.take(28), 128f, y, bodyPaint)
            canvas.drawText(b.totalCreated.toString(), 310f, y, boldPaint)
            canvas.drawText(b.todoCount.toString(), 370f, y, bodyPaint)
            canvas.drawText(b.inProgressCount.toString(), 428f, y, bodyPaint)
            canvas.drawText(b.completedCount.toString(), 486f, y, bodyPaint)
            canvas.drawText(b.urgentHighCount.toString(), 534f, y, bodyPaint)
            y += 15f
        }

        y += 10f
        if (y + 36f > 800f) {
            canvas.drawText("Page $pageNum • ${companyProfile.companyName}", 36f, 822f, mutedPaint)
            pdf.finishPage(page)
            pageNum += 1
            page = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNum).create())
            canvas = page.canvas
            y = drawHeader(canvas, false)
        }
        canvas.drawLine(36f, y, 559f, y, linePaint)
        y += 14f
        canvas.drawText("Created Date", 36f, y, boldPaint)
        canvas.drawText("Task Title", 110f, y, boldPaint)
        canvas.drawText("Category", 285f, y, boldPaint)
        canvas.drawText("Staff", 368f, y, boldPaint)
        canvas.drawText("Priority", 460f, y, boldPaint)
        canvas.drawText("Status", 514f, y, boldPaint)
        y += 6f
        canvas.drawLine(36f, y, 559f, y, linePaint)
        y += 14f

        tasks.forEach { t ->
            if (y + 18f > 800f) {
                canvas.drawText("Page $pageNum • ${companyProfile.companyName}", 36f, 822f, mutedPaint)
                pdf.finishPage(page)
                pageNum += 1
                page = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNum).create())
                canvas = page.canvas
                y = drawHeader(canvas, false)
            }
            val createdKey = OperationsHelpers.resolveTaskCreationDateKey(t)
            canvas.drawText(createdKey, 36f, y, bodyPaint)
            canvas.drawText(t.title.take(28), 110f, y, boldPaint)
            canvas.drawText(t.category.take(14), 285f, y, bodyPaint)
            canvas.drawText(t.assignedStaffName.ifBlank { "Unassigned" }.take(15), 368f, y, bodyPaint)
            canvas.drawText(t.priority.uppercase(Locale.US).take(8), 460f, y, bodyPaint)
            canvas.drawText(t.status.uppercase(Locale.US).take(10), 514f, y, bodyPaint)
            y += 15f
        }

        canvas.drawText("Page $pageNum • Task Creation Report • ${companyProfile.companyName}", 36f, 822f, mutedPaint)
        pdf.finishPage(page)
        FileOutputStream(file).use { pdf.writeTo(it) }
        pdf.close()
        file
    }

    fun exportTaskReportCsv(
        context: Context,
        periodMode: String,
        selectedPeriodKey: String,
        buckets: List<TaskPeriodReportBucket>,
        tasks: List<OperationalTask>
    ): Result<File> = runCatching {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val mode = if (periodMode.equals("week", ignoreCase = true)) "WeekWise" else "MonthWise"
        val file = File(dir, "SuperService_Task_Report_${mode}_$stamp.csv")
        val sb = StringBuilder()
        sb.appendLine("Report Mode,$mode,Filter,${esc(selectedPeriodKey)},Total Tasks,${tasks.size}")
        sb.appendLine()
        sb.appendLine("Period Key,Period Label,Date Range,Total Created,To-Do,In Progress,Completed,High/Urgent")
        buckets.forEach { b ->
            sb.appendLine("${esc(b.periodKey)},${esc(b.periodLabel)},${esc(b.dateRangeLabel)},${b.totalCreated},${b.todoCount},${b.inProgressCount},${b.completedCount},${b.urgentHighCount}")
        }
        sb.appendLine()
        sb.appendLine("Created Date,Due Date,Due Time,Title,Category,Priority,Status,Assigned Staff")
        tasks.forEach { t ->
            sb.appendLine("${OperationsHelpers.resolveTaskCreationDateKey(t)},${t.dueDate},${esc(t.dueTime)},${esc(t.title)},${esc(t.category)},${esc(t.priority)},${esc(t.status)},${esc(t.assignedStaffName)}")
        }
        file.writeText(sb.toString())
        file
    }

    fun exportSalaryReportPdf(
        context: Context,
        monthKey: String,
        payslips: List<StaffPayslip>,
        companyProfile: CompanyProfile = CompanyProfile(),
        singleStaffOnly: Boolean = false
    ): Result<File> = runCatching {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val prefix = if (singleStaffOnly && payslips.size == 1) {
            "SuperService_Payslip_${payslips.first().profile.staffName.replace(Regex("[^a-zA-Z0-9_-]"), "_")}"
        } else {
            "SuperService_Salary_Report"
        }
        val file = File(dir, "${prefix}_${monthKey}_$stamp.pdf")
        val pdf = PdfDocument()
        var pageNum = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNum).create())
        var canvas = page.canvas

        val navyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#231F6E")
            textSize = 15f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bluePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#008CD6")
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 9.5f
        }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 8.5f
        }
        val netPayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#231F6E")
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val boxPaint = Paint().apply {
            color = Color.parseColor("#F8FAFC")
            style = Paint.Style.FILL
        }
        val borderPaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        val sealBmp = BitmapFactory.decodeResource(context.resources, R.drawable.round_stamp)

        fun drawHeader(c: Canvas): Float {
            val logo = BitmapFactory.decodeResource(context.resources, R.drawable.logo_super_service)
            if (logo != null) c.drawBitmap(logo, null, Rect(36, 24, 114, 70), null)
            c.drawText(companyProfile.companyName.uppercase(Locale.US), 124f, 40f, navyPaint)
            c.drawText(
                if (singleStaffOnly) "STAFF PAYSLIP & STATUTORY STATEMENT — $monthKey"
                else "MONTHLY STAFF SALARY REPORT & PAYSLIPS — $monthKey",
                124f,
                55f,
                bluePaint
            )
            c.drawText("${companyProfile.registeredOffice} | GSTIN: ${companyProfile.gstin}", 124f, 68f, mutedPaint)
            c.drawLine(36f, 80f, 559f, 80f, borderPaint)
            c.drawText(
                "X = Paid Holidays (1d/8.5h) | A = Hrs/8.5 | B = Salary/Days | Gross C = (A+X)*B | D = EPF+P-Tax+ESI+Other | Net N = C-D",
                36f,
                95f,
                mutedPaint
            )
            return 112f
        }

        var y = drawHeader(canvas)
        payslips.forEach { p ->
            val cardHeight = 222f
            if (y + cardHeight > 790f) {
                canvas.drawText("Page $pageNum • ${companyProfile.companyName}", 36f, 822f, mutedPaint)
                pdf.finishPage(page)
                pageNum += 1
                page = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNum).create())
                canvas = page.canvas
                y = drawHeader(canvas)
            }

            canvas.drawRect(36f, y, 559f, y + cardHeight, boxPaint)
            canvas.drawRect(36f, y, 559f, y + cardHeight, borderPaint)

            var cy = y + 18f
            canvas.drawText("${p.profile.staffName} (${p.profile.roleTitle.ifBlank { "Staff" }})", 46f, cy, boldPaint)
            canvas.drawText("Month: ${p.monthKey} (${p.daysInMonth} days)", 420f, cy, boldPaint)
            cy += 14f
            canvas.drawText(
                "Dept: ${p.profile.department.ifBlank { "-" }}   |   UAN No: ${p.profile.uanNumber.ifBlank { "-" }}   |   IP No: ${p.profile.ipNumber.ifBlank { "-" }}",
                46f,
                cy,
                bodyPaint
            )
            cy += 10f
            canvas.drawLine(46f, cy, 549f, cy, borderPaint)
            cy += 14f

            canvas.drawText("Basic Pay: Rs ${"%,.2f".format(Locale.US, p.profile.basicSalary)}", 46f, cy, bodyPaint)
            canvas.drawText("Allowance: Rs ${"%,.2f".format(Locale.US, p.profile.allowanceAmount)}", 215f, cy, bodyPaint)
            canvas.drawText("Admin Salary: Rs ${"%,.2f".format(Locale.US, p.enteredMonthlySalary)}", 385f, cy, boldPaint)
            cy += 15f

            canvas.drawText("Hours Worked: ${"%.2f".format(Locale.US, p.totalWorkingHours)} hrs (${p.distinctDutyDays} days)", 46f, cy, bodyPaint)
            canvas.drawText("Working Day (A = Hrs/8.5): ${"%.2f".format(Locale.US, p.workingDaysEquivalentA)}", 245f, cy, boldPaint)
            canvas.drawText("Daily Wage (B): Rs ${"%,.2f".format(Locale.US, p.dailyWageB)}", 415f, cy, boldPaint)
            cy += 15f

            canvas.drawText(
                "Paid Holiday (X): ${"%.2f".format(Locale.US, p.paidHolidayDaysX)} d (${"%.1f".format(Locale.US, p.paidHolidayHours)}h • ${p.sundayHolidayCount} Sun + ${p.adminHolidayCount} Nat)",
                46f,
                cy,
                bodyPaint
            )
            canvas.drawText(
                "Payable Days (A+X): ${"%.2f".format(Locale.US, p.totalPayableDaysAX)}",
                385f,
                cy,
                boldPaint
            )
            cy += 16f

            canvas.drawText("GROSS SALARY C = (A + X) * B: Rs ${"%,.2f".format(Locale.US, p.grossSalaryC)}", 46f, cy, bluePaint)
            cy += 16f

            canvas.drawText("Deductions (D):", 46f, cy, boldPaint)
            cy += 14f
            canvas.drawText(
                "EPF (${"%.2f".format(Locale.US, p.profile.epfPercent)}% Basic): Rs ${"%,.2f".format(Locale.US, p.epfDeduction)}   |   P-Tax: Rs ${"%,.2f".format(Locale.US, p.pTaxDeduction)}",
                46f,
                cy,
                bodyPaint
            )
            cy += 14f
            canvas.drawText(
                "ESI (${"%.2f".format(Locale.US, p.profile.esiPercent)}% of C): Rs ${"%,.2f".format(Locale.US, p.esiDeduction)}   |   Other: Rs ${"%,.2f".format(Locale.US, p.otherDeduction)} ${if (p.profile.otherDeductionNote.isNotBlank()) "(${p.profile.otherDeductionNote.take(18)})" else ""}",
                46f,
                cy,
                bodyPaint
            )
            cy += 10f
            canvas.drawLine(46f, cy, 549f, cy, borderPaint)
            cy += 16f

            canvas.drawText("Total Deduction (D): Rs ${"%,.2f".format(Locale.US, p.totalDeduction)}", 46f, cy, boldPaint)
            canvas.drawText(
                "NET SALARY (N = C - D): Rs ${"%,.2f".format(Locale.US, p.netPayableSalary)}",
                245f,
                cy,
                netPayPaint
            )
            if (p.rawNetSalary < 0.0) {
                cy += 13f
                canvas.drawText("Raw Balance: -Rs ${"%,.2f".format(Locale.US, kotlin.math.abs(p.rawNetSalary))} (Pending Hours)", 245f, cy, mutedPaint)
            }
            if (sealBmp != null) {
                canvas.drawBitmap(sealBmp, null, Rect(496, (y + cardHeight - 58f).toInt(), 548, (y + cardHeight - 6f).toInt()), null)
            }
            y += cardHeight + 14f
        }

        if (payslips.isNotEmpty() && !singleStaffOnly) {
            val totalGross = payslips.sumOf { it.grossSalaryC }
            val totalDed = payslips.sumOf { it.totalDeduction }
            val totalNet = payslips.sumOf { it.netPayableSalary }
            if (y + 30f > 800f) {
                canvas.drawText("Page $pageNum • ${companyProfile.companyName}", 36f, 822f, mutedPaint)
                pdf.finishPage(page)
                pageNum += 1
                page = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNum).create())
                canvas = page.canvas
                y = drawHeader(canvas)
            }
            canvas.drawText(
                "TOTAL (${payslips.size} Staff)  |  Gross C: Rs ${"%,.2f".format(Locale.US, totalGross)}  |  Deduction: Rs ${"%,.2f".format(Locale.US, totalDed)}  |  Net Payable: Rs ${"%,.2f".format(Locale.US, totalNet)}",
                36f,
                y + 10f,
                boldPaint
            )
        }

        canvas.drawText("Page $pageNum • ${companyProfile.companyName} • Authorised Payroll Statement", 36f, 822f, mutedPaint)
        pdf.finishPage(page)
        FileOutputStream(file).use { pdf.writeTo(it) }
        pdf.close()
        file
    }

    fun exportSalaryReportCsv(
        context: Context,
        monthKey: String,
        payslips: List<StaffPayslip>
    ): Result<File> = runCatching {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val file = File(dir, "SuperService_Salary_Report_${monthKey}_$stamp.csv")
        val sb = StringBuilder()
        sb.appendLine("Month,Staff Name,Role,Department,UAN No,IP No,Basic (INR),Allowance (INR),Entered Monthly Salary (INR),Days In Month,Working Hours,Working Day A (Hrs/8.5),Paid Holiday Days X (1d/8.5h),Paid Holiday Hours,Total Days (A+X),Daily Wage B (Salary/Days),Gross Salary C ((A+X)*B),EPF Deduction,P-Tax Deduction,ESI Deduction,Other Deduction,Total Deduction D,Net Salary N (C - D)")
        payslips.forEach { p ->
            sb.appendLine(
                "${p.monthKey},${esc(p.profile.staffName)},${esc(p.profile.roleTitle)},${esc(p.profile.department)},${esc(p.profile.uanNumber)},${esc(p.profile.ipNumber)}," +
                    "${"%.2f".format(Locale.US, p.profile.basicSalary)},${"%.2f".format(Locale.US, p.profile.allowanceAmount)},${"%.2f".format(Locale.US, p.enteredMonthlySalary)}," +
                    "${p.daysInMonth},${"%.2f".format(Locale.US, p.totalWorkingHours)},${"%.4f".format(Locale.US, p.workingDaysEquivalentA)}," +
                    "${"%.2f".format(Locale.US, p.paidHolidayDaysX)},${"%.2f".format(Locale.US, p.paidHolidayHours)},${"%.4f".format(Locale.US, p.totalPayableDaysAX)}," +
                    "${"%.2f".format(Locale.US, p.dailyWageB)},${"%.2f".format(Locale.US, p.grossSalaryC)},${"%.2f".format(Locale.US, p.epfDeduction)},${"%.2f".format(Locale.US, p.pTaxDeduction)}," +
                    "${"%.2f".format(Locale.US, p.esiDeduction)},${"%.2f".format(Locale.US, p.otherDeduction)},${"%.2f".format(Locale.US, p.totalDeduction)},${"%.2f".format(Locale.US, p.netPayableSalary)}"
            )
        }
        file.writeText(sb.toString())
        file
    }

    fun exportStockMonthlyPdf(
        context: Context,
        monthKey: String,
        stockItems: List<StockItem>,
        stockUsages: List<StockUsageLog>,
        companyProfile: CompanyProfile = CompanyProfile()
    ): Result<File> = runCatching {
        val summary = OperationsHelpers.buildMonthlyStockSummary(stockItems, stockUsages, monthKey)
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val safeMonth = summary.monthKey.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val file = File(dir, "SuperService_Stock_Inventory_${safeMonth}_$stamp.pdf")

        val pdf = PdfDocument()
        var pageNum = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNum).create())
        var canvas = page.canvas

        val navyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#231F6E")
            textSize = 15f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bluePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#008CD6")
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 9.2f
        }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 9.2f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 8.2f
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 1f
        }

        val periodLabel = if (summary.monthKey == "ALL") "All Months" else summary.monthKey

        fun drawHeader(c: Canvas, isFirst: Boolean): Float {
            if (isFirst) {
                val logo = BitmapFactory.decodeResource(context.resources, R.drawable.logo_super_service)
                if (logo != null) c.drawBitmap(logo, null, Rect(36, 24, 114, 70), null)
                c.drawText(companyProfile.companyName.uppercase(Locale.US), 124f, 40f, navyPaint)
                c.drawText("STOCK & INVENTORY REGISTER REPORT — $periodLabel", 124f, 55f, bluePaint)
                c.drawText("${companyProfile.registeredOffice} | GSTIN: ${companyProfile.gstin}", 124f, 68f, mutedPaint)
                c.drawLine(36f, 80f, 559f, 80f, linePaint)
                c.drawText(
                    "Items: ${summary.itemCount}  |  Remaining Qty: ${OperationsHelpers.formatStockQty(summary.totalRemainingQty)}  |  Used ($periodLabel): ${OperationsHelpers.formatStockQty(summary.totalUsedQtyInMonth)}",
                    36f,
                    96f,
                    boldPaint
                )
                c.drawText(
                    "Remaining Value: Rs ${"%,.2f".format(Locale.US, summary.totalRemainingValueInr)}  |  Consumed Value ($periodLabel): Rs ${"%,.2f".format(Locale.US, summary.totalUsedValueInMonthInr)}",
                    36f,
                    110f,
                    bodyPaint
                )
                return 126f
            } else {
                c.drawText("${companyProfile.companyName} - Stock & Inventory Register ($periodLabel) [Page $pageNum]", 36f, 36f, boldPaint)
                c.drawLine(36f, 44f, 559f, 44f, linePaint)
                return 60f
            }
        }

        fun ensureSpace(needed: Float, currentY: Float): Float {
            if (currentY + needed > 800f) {
                canvas.drawText("Page $pageNum • Stock & Inventory Register • ${companyProfile.companyName}", 36f, 822f, mutedPaint)
                pdf.finishPage(page)
                pageNum += 1
                page = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNum).create())
                canvas = page.canvas
                return drawHeader(canvas, false)
            }
            return currentY
        }

        var y = drawHeader(canvas, true)
        canvas.drawText("SECTION 1: STOCK INVENTORY REGISTER ($periodLabel)", 36f, y, bluePaint)
        y += 14f
        canvas.drawText("Date", 36f, y, boldPaint)
        canvas.drawText("Item Name", 98f, y, boldPaint)
        canvas.drawText("Init/Used", 232f, y, boldPaint)
        canvas.drawText("Avail", 292f, y, boldPaint)
        canvas.drawText("Unit Price", 336f, y, boldPaint)
        canvas.drawText("Stock Value", 404f, y, boldPaint)
        canvas.drawText("Remarks / Staff", 476f, y, boldPaint)
        y += 6f
        canvas.drawLine(36f, y, 559f, y, linePaint)
        y += 13f

        if (summary.monthItems.isEmpty()) {
            canvas.drawText("No stock items recorded for $periodLabel.", 36f, y, mutedPaint)
            y += 18f
        } else {
            summary.monthItems.forEach { item ->
                y = ensureSpace(18f, y)
                val initQty = if (item.initialQuantity > 0.0) item.initialQuantity else (item.quantity + item.usedQuantity)
                val staffOrRemark = buildString {
                    if (item.assignedStaffName.isNotBlank()) append("[${item.assignedStaffName.take(10)}] ")
                    append(item.remarks.ifBlank { "-" })
                }
                canvas.drawText(item.dateKey.take(10), 36f, y, bodyPaint)
                canvas.drawText(item.itemName.take(22), 98f, y, boldPaint)
                canvas.drawText("${OperationsHelpers.formatStockQty(initQty)}/${OperationsHelpers.formatStockQty(item.usedQuantity)}", 232f, y, bodyPaint)
                canvas.drawText(OperationsHelpers.formatStockQty(item.quantity), 292f, y, boldPaint)
                canvas.drawText("Rs ${"%,.0f".format(Locale.US, item.price)}", 336f, y, bodyPaint)
                canvas.drawText("Rs ${"%,.0f".format(Locale.US, item.totalRemainingValue())}", 404f, y, boldPaint)
                canvas.drawText(staffOrRemark.take(18), 476f, y, mutedPaint)
                y += 15f
            }
        }

        y = ensureSpace(42f, y + 8f)
        canvas.drawLine(36f, y, 559f, y, linePaint)
        y += 16f
        canvas.drawText("SECTION 2: STAFF ITEM USAGE LOG ($periodLabel — ${summary.monthUsages.size} entries)", 36f, y, bluePaint)
        y += 14f
        canvas.drawText("Date", 36f, y, boldPaint)
        canvas.drawText("Item Name", 98f, y, boldPaint)
        canvas.drawText("Used", 224f, y, boldPaint)
        canvas.drawText("Bal", 266f, y, boldPaint)
        canvas.drawText("Used By", 306f, y, boldPaint)
        canvas.drawText("Task / Remarks", 398f, y, boldPaint)
        canvas.drawText("Value", 514f, y, boldPaint)
        y += 6f
        canvas.drawLine(36f, y, 559f, y, linePaint)
        y += 13f

        if (summary.monthUsages.isEmpty()) {
            canvas.drawText("No item consumption logs recorded for $periodLabel.", 36f, y, mutedPaint)
            y += 16f
        } else {
            summary.monthUsages.forEach { u ->
                y = ensureSpace(18f, y)
                val contextNote = listOf(u.taskTitle.take(16), u.remarks.take(18))
                    .filter { it.isNotBlank() }
                    .joinToString(" • ")
                    .ifBlank { "-" }
                canvas.drawText(u.dateKey.take(10), 36f, y, bodyPaint)
                canvas.drawText(u.itemName.take(20), 98f, y, boldPaint)
                canvas.drawText(OperationsHelpers.formatStockQty(u.usedQuantity), 224f, y, boldPaint)
                canvas.drawText(OperationsHelpers.formatStockQty(u.remainingAfter), 266f, y, bodyPaint)
                canvas.drawText(u.usedByName.ifBlank { "Staff" }.take(15), 306f, y, bodyPaint)
                canvas.drawText(contextNote.take(20), 398f, y, mutedPaint)
                canvas.drawText("Rs ${"%,.0f".format(Locale.US, u.totalValue)}", 514f, y, boldPaint)
                y += 15f
            }
        }

        canvas.drawText("Page $pageNum • Stock & Inventory Register • ${companyProfile.companyName}", 36f, 822f, mutedPaint)
        pdf.finishPage(page)
        FileOutputStream(file).use { pdf.writeTo(it) }
        pdf.close()
        file
    }

    fun exportStockMonthlyCsv(
        context: Context,
        monthKey: String,
        stockItems: List<StockItem>,
        stockUsages: List<StockUsageLog>
    ): Result<File> = runCatching {
        val summary = OperationsHelpers.buildMonthlyStockSummary(stockItems, stockUsages, monthKey)
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val safeMonth = summary.monthKey.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val file = File(dir, "SuperService_Stock_Inventory_${safeMonth}_$stamp.csv")
        val sb = StringBuilder()
        sb.appendLine("Period,${esc(summary.monthKey)},Total Items,${summary.itemCount},Remaining Qty,${OperationsHelpers.formatStockQty(summary.totalRemainingQty)},Remaining Value INR,${"%.2f".format(Locale.US, summary.totalRemainingValueInr)},Used Qty In Period,${OperationsHelpers.formatStockQty(summary.totalUsedQtyInMonth)},Consumed Value INR,${"%.2f".format(Locale.US, summary.totalUsedValueInMonthInr)}")
        sb.appendLine()
        sb.appendLine("Date,Month,Item Name,Initial Qty,Used Qty,Remaining Qty,Unit Price (INR),Remaining Value (INR),Assigned Staff,Last Used By,Remarks")
        summary.monthItems.forEach { item ->
            val initQty = if (item.initialQuantity > 0.0) item.initialQuantity else (item.quantity + item.usedQuantity)
            sb.appendLine(
                "${item.dateKey},${item.monthKey},${esc(item.itemName)},${OperationsHelpers.formatStockQty(initQty)}," +
                    "${OperationsHelpers.formatStockQty(item.usedQuantity)},${OperationsHelpers.formatStockQty(item.quantity)}," +
                    "${"%.2f".format(Locale.US, item.price)},${"%.2f".format(Locale.US, item.totalRemainingValue())}," +
                    "${esc(item.assignedStaffName)},${esc(item.lastUsedByName)},${esc(item.remarks)}"
            )
        }
        sb.appendLine()
        sb.appendLine("Usage Date,Item Name,Used Qty,Remaining After,Unit Price (INR),Total Value (INR),Used By Staff,Task Title,Remarks")
        summary.monthUsages.forEach { u ->
            sb.appendLine(
                "${u.dateKey},${esc(u.itemName)},${OperationsHelpers.formatStockQty(u.usedQuantity)},${OperationsHelpers.formatStockQty(u.remainingAfter)}," +
                    "${"%.2f".format(Locale.US, u.unitPrice)},${"%.2f".format(Locale.US, u.totalValue)},${esc(u.usedByName)},${esc(u.taskTitle)},${esc(u.remarks)}"
            )
        }
        file.writeText(sb.toString())
        file
    }

    fun exportContractsPdf(
        context: Context,
        contracts: List<ContractRecord>,
        invoices: List<Invoice>,
        companyProfile: CompanyProfile = CompanyProfile()
    ): Result<File> = runCatching {
        val todayIst = IstTimeHelper.formatDateKeyIst()
        val summaries = contracts.map { OperationsHelpers.computeContractSummary(it, invoices, todayIst) }
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val file = File(dir, "SuperService_Contract_Track_$stamp.pdf")

        val pdf = PdfDocument()
        var pageNum = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNum).create())
        var canvas = page.canvas

        val navyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#231F6E")
            textSize = 15f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bluePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#008CD6")
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 9.2f
        }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 9.2f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val alertPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#B91C1C")
            textSize = 9.0f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 8.2f
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 1f
        }

        val totalValue = summaries.sumOf { it.contract.contractValueInr }
        val totalBilled = summaries.sumOf { it.totalBilledInr }
        val totalPaid = summaries.sumOf { it.totalPaidInr }
        val totalOutstanding = summaries.sumOf { it.outstandingInr }
        val expiringCount = summaries.count { it.isExpiringWithinOneMonth }

        fun drawHeader(c: Canvas, isFirst: Boolean): Float {
            if (isFirst) {
                val logo = BitmapFactory.decodeResource(context.resources, R.drawable.logo_super_service)
                if (logo != null) c.drawBitmap(logo, null, Rect(36, 24, 114, 70), null)
                c.drawText(companyProfile.companyName.uppercase(Locale.US), 124f, 40f, navyPaint)
                c.drawText("ADMIN CONTRACT TRACK & OUTSTANDING BILLING REPORT", 124f, 55f, bluePaint)
                c.drawText("As of $todayIst (IST) | ${companyProfile.registeredOffice}", 124f, 68f, mutedPaint)
                c.drawLine(36f, 80f, 559f, 80f, linePaint)
                c.drawText(
                    "Contracts: ${summaries.size} | Expiring <= 1 Mo: $expiringCount | Total Value: Rs ${"%,.0f".format(Locale.US, totalValue)}",
                    36f,
                    96f,
                    boldPaint
                )
                c.drawText(
                    "Billed: Rs ${"%,.0f".format(Locale.US, totalBilled)} | Collected: Rs ${"%,.0f".format(Locale.US, totalPaid)} | Outstanding Due: Rs ${"%,.0f".format(Locale.US, totalOutstanding)}",
                    36f,
                    110f,
                    bodyPaint
                )
                return 128f
            } else {
                c.drawText("${companyProfile.companyName} - Contract Track Report [Page $pageNum]", 36f, 36f, boldPaint)
                c.drawLine(36f, 44f, 559f, 44f, linePaint)
                return 60f
            }
        }

        fun ensureSpace(needed: Float, currentY: Float): Float {
            if (currentY + needed > 800f) {
                canvas.drawText("Page $pageNum • Admin Contract Track • ${companyProfile.companyName}", 36f, 822f, mutedPaint)
                pdf.finishPage(page)
                pageNum += 1
                page = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNum).create())
                canvas = page.canvas
                return drawHeader(canvas, false)
            }
            return currentY
        }

        var y = drawHeader(canvas, true)
        if (summaries.isEmpty()) {
            canvas.drawText("No contracts recorded.", 36f, y, mutedPaint)
        } else {
            summaries.forEach { s ->
                val c = s.contract
                y = ensureSpace(78f, y)
                canvas.drawText("${c.contractNumber} • ${c.buyerName} (${c.title.take(36)})", 36f, y, boldPaint)
                canvas.drawText(c.status.uppercase(Locale.US), 495f, y, if (s.isExpired || s.isExpiringWithinOneMonth) alertPaint else bluePaint)
                y += 13f
                canvas.drawText(
                    "Period: ${c.startDate} to ${c.endDate} (${s.daysUntilEnd}d) • 1-Mo Reminder: ${s.reminderStartDateKey} • Cycle: ${c.billingCycle}",
                    36f,
                    y,
                    bodyPaint
                )
                y += 12f
                canvas.drawText(
                    "Buyer Contact: ${c.buyerContactPerson.ifBlank { "-" }} | ${c.buyerPhone.ifBlank { "-" }} | GSTIN: ${c.buyerGstin.ifBlank { "-" }}",
                    36f,
                    y,
                    mutedPaint
                )
                y += 12f
                canvas.drawText(
                    "Value: Rs ${"%,.0f".format(Locale.US, c.contractValueInr)} | Billed: Rs ${"%,.0f".format(Locale.US, s.totalBilledInr)} | Paid: Rs ${"%,.0f".format(Locale.US, s.totalPaidInr)} | Outstanding: Rs ${"%,.0f".format(Locale.US, s.outstandingInr)} (${s.matchedInvoices.size} bills)",
                    36f,
                    y,
                    if (s.outstandingInr > 0.01) alertPaint else boldPaint
                )
                y += 10f
                canvas.drawLine(36f, y, 559f, y, linePaint)
                y += 12f
            }
        }

        canvas.drawText("Page $pageNum • Admin Contract Track • ${companyProfile.companyName}", 36f, 822f, mutedPaint)
        pdf.finishPage(page)
        FileOutputStream(file).use { pdf.writeTo(it) }
        pdf.close()
        file
    }

    fun exportContractsCsv(
        context: Context,
        contracts: List<ContractRecord>,
        invoices: List<Invoice>
    ): Result<File> = runCatching {
        val todayIst = IstTimeHelper.formatDateKeyIst()
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val file = File(dir, "SuperService_Contract_Track_$stamp.csv")
        val sb = StringBuilder()
        sb.appendLine("Contract No,Title,Status,Buyer Name,Contact Person,Phone,Email,GSTIN,Start Date,End Date,1-Mo Reminder Date,Days Until End,Expiring <=1 Mo,Contract Value (INR),Billing Cycle,Security Deposit (INR),Matched Bills,Billed (INR),Collected (INR),Outstanding Due (INR),Unbilled Value (INR)")
        contracts.forEach { c ->
            val s = OperationsHelpers.computeContractSummary(c, invoices, todayIst)
            sb.appendLine(
                "${esc(c.contractNumber)},${esc(c.title)},${esc(c.status)},${esc(c.buyerName)},${esc(c.buyerContactPerson)}," +
                    "${esc(c.buyerPhone)},${esc(c.buyerEmail)},${esc(c.buyerGstin)},${c.startDate},${c.endDate}," +
                    "${s.reminderStartDateKey},${s.daysUntilEnd},${s.isExpiringWithinOneMonth}," +
                    "${"%.2f".format(Locale.US, c.contractValueInr)},${esc(c.billingCycle)},${"%.2f".format(Locale.US, c.securityDepositInr)}," +
                    "${s.matchedInvoices.size},${"%.2f".format(Locale.US, s.totalBilledInr)},${"%.2f".format(Locale.US, s.totalPaidInr)}," +
                    "${"%.2f".format(Locale.US, s.outstandingInr)},${"%.2f".format(Locale.US, s.unbilledContractValueInr)}"
            )
        }
        file.writeText(sb.toString())
        file
    }

    fun shareExportedFile(
        context: Context,
        file: File,
        mimeType: String,
        subject: String = "Super Service Report - ${file.name}",
        bodyText: String = ""
    ) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, subject)
            if (bodyText.isNotBlank()) putExtra(Intent.EXTRA_TEXT, bodyText)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share Super Service File"))
    }

    fun shareFileViaWhatsApp(
        context: Context,
        file: File,
        mimeType: String,
        captionText: String
    ) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val whatsappIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            setPackage("com.whatsapp")
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, captionText)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val started = runCatching {
            context.startActivity(whatsappIntent)
            true
        }.getOrDefault(false)
        if (!started) {
            shareExportedFile(context, file, mimeType, "Super Service Document", captionText)
        }
    }

    fun shareFileViaEmail(
        context: Context,
        file: File,
        mimeType: String,
        recipientEmail: String,
        subject: String,
        bodyText: String
    ) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val emailIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            if (recipientEmail.isNotBlank()) {
                putExtra(Intent.EXTRA_EMAIL, arrayOf(recipientEmail.trim()))
            }
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, bodyText)
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(emailIntent, "Send via Email"))
    }

    fun exportAttendanceCsv(
        context: Context,
        monthKey: String,
        logs: List<AttendanceLog>
    ): Result<File> = runCatching {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "Attendance_$monthKey.csv")
        val timeFmt = SimpleDateFormat("hh:mm:ss a 'IST'", Locale.US).apply {
            timeZone = IstTimeHelper.IST_TIMEZONE
        }
        val staffSummaries = computeAttendanceSummaries(logs)
        val sb = StringBuilder()
        sb.appendLine("Duty Rule,8.50 Hours Duty (08h Duty + 30m Recess Time),1 Duty Day per Calendar Date,Timezone: IST (Asia/Kolkata UTC+05:30)")
        sb.appendLine()
        sb.appendLine("Staff Name,Role,Total Duty Days,Punch Sessions,Total Hours of Duty,Expected Hours (8.50h/day)")
        staffSummaries.forEach { s ->
            sb.appendLine("${esc(s.staffName)},${esc(s.roleTitle)},${s.totalDutyDays},${s.totalPunchSessions},${"%.2f".format(Locale.US, s.totalHoursWorked)},${"%.1f".format(Locale.US, s.expectedDutyHoursWithRecess)}")
        }
        sb.appendLine()
        sb.appendLine("Staff Name,Date (IST),Check-In Time (IST),Check-In Location,Check-In Latitude,Check-In Longitude,Check-Out Time (IST),Check-Out Location,Check-Out Latitude,Check-Out Longitude,Total Hours of Duty,Status")
        logs.sortedWith(compareBy<AttendanceLog> { it.dateKey }.thenBy { it.staffName }.thenBy { it.checkInTimeMs }).forEach { log ->
            val inStr = if (log.checkInTimeMs > 0L) timeFmt.format(Date(log.checkInTimeMs)) else "-"
            val outStr = log.checkOutTimeMs?.let { timeFmt.format(Date(it)) } ?: "Open"
            val outLat = log.checkOutLat?.let { "%.5f".format(Locale.US, it) } ?: ""
            val outLng = log.checkOutLng?.let { "%.5f".format(Locale.US, it) } ?: ""
            val hrs = ((log.checkOutTimeMs ?: log.checkInTimeMs) - log.checkInTimeMs).coerceAtLeast(0L) / 3_600_000.0
            sb.appendLine(
                "${esc(log.staffName)},${log.dateKey},${esc(inStr)},${esc(log.checkInAddress)},${"%.5f".format(Locale.US, log.checkInLat)},${"%.5f".format(Locale.US, log.checkInLng)},${esc(outStr)},${esc(log.checkOutAddress ?: "")},$outLat,$outLng,${"%.2f".format(Locale.US, hrs)},${esc(log.status)}"
            )
        }
        file.writeText(sb.toString())
        file
    }

    fun printPdfFile(
        context: Context,
        pdfFile: File,
        jobName: String
    ): Result<Unit> = runCatching {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
            ?: error("Print service unavailable on this device.")
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(pdfFile.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                try {
                    FileInputStream(pdfFile).use { input ->
                        FileOutputStream(destination.fileDescriptor).use { output ->
                            val buffer = ByteArray(8192)
                            var bytesRead: Int
                            while (input.read(buffer).also { bytesRead = it } >= 0) {
                                if (cancellationSignal?.isCanceled == true) {
                                    callback.onWriteCancelled()
                                    return
                                }
                                output.write(buffer, 0, bytesRead)
                            }
                        }
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.localizedMessage ?: "Failed to print PDF")
                }
            }
        }
        printManager.print(jobName.ifBlank { "Super Service Report" }, adapter, PrintAttributes.Builder().build())
    }

    fun parseCsvRows(csvContent: String, maxRows: Int = 200): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val currentRow = mutableListOf<String>()
        val cell = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < csvContent.length) {
            val ch = csvContent[i]
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < csvContent.length && csvContent[i + 1] == '"') {
                        cell.append('"')
                        i++
                    } else {
                        inQuotes = false
                    }
                } else {
                    cell.append(ch)
                }
            } else {
                when (ch) {
                    '"' -> inQuotes = true
                    ',' -> {
                        currentRow.add(cell.toString())
                        cell.setLength(0)
                    }
                    '\r' -> { /* ignore CR */ }
                    '\n' -> {
                        currentRow.add(cell.toString())
                        cell.setLength(0)
                        if (currentRow.any { it.isNotBlank() }) {
                            rows.add(currentRow.toList())
                            if (rows.size >= maxRows) return rows
                        }
                        currentRow.clear()
                    }
                    else -> cell.append(ch)
                }
            }
            i++
        }
        if (cell.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(cell.toString())
            if (currentRow.any { it.isNotBlank() }) {
                rows.add(currentRow.toList())
            }
        }
        return rows
    }

    private fun wrapLines(text: String, maxChars: Int): List<String> {
        if (text.length <= maxChars) return listOf(text)
        val words = text.split(" ")
        val lines = mutableListOf<String>()
        var current = StringBuilder()
        for (word in words) {
            if (current.isEmpty()) {
                current.append(word)
            } else if (current.length + 1 + word.length <= maxChars) {
                current.append(' ').append(word)
            } else {
                lines.add(current.toString())
                current = StringBuilder(word)
            }
        }
        if (current.isNotEmpty()) lines.add(current.toString())
        return lines
    }

    private fun esc(value: String): String =
        "\"${value.replace("\"", "\"\"")}\""
}
