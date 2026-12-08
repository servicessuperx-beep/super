package com.example.util

import com.example.data.model.AttendanceLog
import com.example.data.model.CompanyInfo
import com.example.data.model.ContractRecord
import com.example.data.model.Invoice
import com.example.data.model.OperationalTask
import com.example.data.model.PaidHoliday
import com.example.data.model.StaffMember
import com.example.data.model.StaffSalaryProfile
import com.example.data.model.StockItem
import com.example.data.model.StockUsageLog
import com.example.data.model.TaskFollowUp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.GregorianCalendar
import java.util.Locale

data class FollowUpDirectoryEntry(
    val id: String,
    val taskId: String,
    val taskTitle: String,
    val followUpDate: String,
    val nextFollowUpDate: String,
    val status: String,
    val remarks: String,
    val staffUid: String,
    val staffName: String,
    val contactPhone: String,
    val isAutoFromTask: Boolean,
    val storedFollowUp: TaskFollowUp? = null,
    val linkedTask: OperationalTask? = null
)

data class OutstandingBillItem(
    val invoice: Invoice,
    val balanceDue: Double,
    val isOverdue: Boolean
)

data class TaskPeriodReportBucket(
    val periodKey: String,       // "yyyy-Www" for week or "yyyy-MM" for month
    val periodLabel: String,     // e.g., "Week 47, 2026" or "November 2026"
    val dateRangeLabel: String,  // e.g., "16 Nov - 22 Nov 2026" or "2026-11 (30 days)"
    val totalCreated: Int,
    val todoCount: Int,
    val inProgressCount: Int,
    val completedCount: Int,
    val urgentHighCount: Int,
    val tasks: List<OperationalTask>
)

data class MonthPaidHolidaySummary(
    val monthKey: String,
    val countedSundayDates: List<String>,
    val excludedSundayDates: List<String>,
    val adminMarkedHolidays: List<PaidHoliday>,
    val allEffectiveDates: List<String>,
    val totalPaidHolidayCount: Int,
    val totalPaidHolidayHours: Double,
    val paidHolidayDaysX: Double
)

data class StaffPayslip(
    val profile: StaffSalaryProfile,
    val monthKey: String,
    val daysInMonth: Int,
    val distinctDutyDays: Int,
    val totalWorkingHours: Double,
    val workingDaysEquivalentA: Double, // Total Working Hours / 8.5
    val paidHolidayDaysX: Double = 0.0, // Paid Holidays (Sundays & National Holidays) as 1 day / 8.5 hrs
    val paidHolidayHours: Double = 0.0, // paidHolidayDaysX * 8.5
    val paidHolidayCount: Int = 0,
    val sundayHolidayCount: Int = 0,
    val adminHolidayCount: Int = 0,
    val totalPayableDaysAX: Double = workingDaysEquivalentA + paidHolidayDaysX, // A + X
    val enteredMonthlySalary: Double,
    val dailyWageB: Double,             // enteredMonthlySalary / daysInMonth
    val grossSalaryC: Double,           // (A + X) * B
    val epfDeduction: Double,           // basicSalary * epfPercent / 100 (default 12% of basic)
    val pTaxDeduction: Double,          // pTaxAmount (default Rs. 130)
    val esiDeduction: Double,           // grossSalaryC * esiPercent / 100 (default 3.25% of C)
    val otherDeduction: Double,
    val totalDeduction: Double,         // D = EPF + P-Tax + ESI + Other
    val rawNetSalary: Double,           // N = C - D
    val netPayableSalary: Double        // rawNetSalary.coerceAtLeast(0.0)
)

data class StockMonthlySummary(
    val monthKey: String,
    val monthItems: List<StockItem>,
    val monthUsages: List<StockUsageLog>,
    val itemCount: Int,
    val lowOrOutCount: Int,
    val totalInitialQty: Double,
    val totalRemainingQty: Double,
    val totalUsedQtyInMonth: Double,
    val totalRemainingValueInr: Double,
    val totalUsedValueInMonthInr: Double
)

data class ContractBillingSummary(
    val contract: ContractRecord,
    val reminderStartDateKey: String,
    val daysUntilEnd: Long,
    val isExpiringWithinOneMonth: Boolean,
    val isExpired: Boolean,
    val matchedInvoices: List<Invoice>,
    val totalBilledInr: Double,
    val totalPaidInr: Double,
    val outstandingInr: Double,
    val overdueInvoiceCount: Int,
    val openOutstandingCount: Int,
    val unbilledContractValueInr: Double
)

object OperationsHelpers {

    /**
     * Combines stored TaskFollowUp logs with all pending ("todo") and "in_progress"
     * OperationalTasks that do not yet have an active non-closed follow-up entry.
     * Completed tasks are excluded from auto-shifting.
     */
    fun buildFollowUpDirectoryEntries(
        tasks: List<OperationalTask>,
        storedFollowUps: List<TaskFollowUp>,
        staffList: List<StaffMember>
    ): List<FollowUpDirectoryEntry> {
        val tasksById = tasks.associateBy { it.id }
        val staffPhoneByUid = staffList.associate { it.uid to it.phone }

        val storedEntries = storedFollowUps.map { fu ->
            val linkedTask = tasksById[fu.taskId]
            val phone = fu.contactPhone.ifBlank {
                staffPhoneByUid[fu.staffUid].orEmpty().ifBlank {
                    linkedTask?.let { staffPhoneByUid[it.assignedStaffUid] }.orEmpty()
                }
            }
            FollowUpDirectoryEntry(
                id = fu.id,
                taskId = fu.taskId,
                taskTitle = fu.taskTitle,
                followUpDate = fu.followUpDate,
                nextFollowUpDate = fu.nextFollowUpDate,
                status = fu.status,
                remarks = fu.remarks,
                staffUid = fu.staffUid,
                staffName = fu.staffName,
                contactPhone = phone,
                isAutoFromTask = false,
                storedFollowUp = fu,
                linkedTask = linkedTask
            )
        }

        val activeFollowUpTaskIds = storedFollowUps
            .filter { it.status != "closed" && it.taskId.isNotBlank() }
            .map { it.taskId }
            .toSet()

        val autoEntries = tasks
            .filter { task ->
                (task.status == "todo" || task.status == "in_progress") &&
                    task.id.isNotBlank() &&
                    !activeFollowUpTaskIds.contains(task.id)
            }
            .map { task ->
                val statusLabel = if (task.status == "todo") "pending" else "in_progress"
                val defaultNote = if (task.status == "todo") {
                    "Auto-shifted from pending task scheduled ${task.dueDate} at ${task.dueTime}."
                } else {
                    "Auto-shifted from in-progress task (${task.dueDate} at ${task.dueTime})."
                }
                FollowUpDirectoryEntry(
                    id = "auto_${task.id}",
                    taskId = task.id,
                    taskTitle = task.title,
                    followUpDate = task.dueDate,
                    nextFollowUpDate = task.dueDate,
                    status = statusLabel,
                    remarks = task.description.ifBlank { defaultNote },
                    staffUid = task.assignedStaffUid,
                    staffName = task.assignedStaffName.ifBlank { "Operations Desk" },
                    contactPhone = staffPhoneByUid[task.assignedStaffUid].orEmpty(),
                    isAutoFromTask = true,
                    storedFollowUp = null,
                    linkedTask = task
                )
            }

        return autoEntries + storedEntries
    }

    /**
     * Extracts all unpaid / partially paid / overdue bills with balance > 0,
     * flagging bills whose dueDate has passed todayIso and sorting overdue items first.
     */
    fun computeOutstandingBills(
        invoices: List<Invoice>,
        todayIso: String
    ): List<OutstandingBillItem> {
        return invoices
            .mapNotNull { inv ->
                val balance = (inv.totalAmount - inv.paidAmount).coerceAtLeast(0.0)
                if (inv.status == "paid" || balance <= 0.01) {
                    null
                } else {
                    val overdue = inv.status == "overdue" ||
                        (inv.dueDate.isNotBlank() && inv.dueDate < todayIso)
                    OutstandingBillItem(
                        invoice = inv,
                        balanceDue = balance,
                        isOverdue = overdue
                    )
                }
            }
            .sortedWith(
                compareByDescending<OutstandingBillItem> { it.isOverdue }
                    .thenBy { it.invoice.dueDate.ifBlank { "9999-99-99" } }
            )
    }

    /**
     * Resolves a task's creation date ("yyyy-MM-dd") using server createdAt when available,
     * falling back cleanly to dueDate (or todayIso if missing) for offline/unit-test items.
     */
    fun resolveTaskCreationDateKey(
        task: OperationalTask,
        todayIso: String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    ): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val created = task.createdAt?.toDate()
        if (created != null) return fmt.format(created)
        val due = task.dueDate.trim()
        return if (due.length == 10) due else todayIso
    }

    /**
     * Groups tasks into week-wise ("week", ISO Monday-Sunday YYYY-Www) or
     * month-wise ("month", YYYY-MM) buckets ordered newest period first.
     */
    fun buildTaskPeriodReports(
        tasks: List<OperationalTask>,
        periodMode: String,
        todayIso: String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    ): List<TaskPeriodReportBucket> {
        val isoFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
        val rangeFmt = SimpleDateFormat("dd MMM", Locale.US)
        val rangeFullFmt = SimpleDateFormat("dd MMM yyyy", Locale.US)
        val monthTitleFmt = SimpleDateFormat("MMMM yyyy", Locale.US)
        val isWeekMode = periodMode.equals("week", ignoreCase = true)

        val grouped = linkedMapOf<String, Triple<String, String, MutableList<OperationalTask>>>()
        tasks.forEach { task ->
            val dateKey = resolveTaskCreationDateKey(task, todayIso)
            val parsedDate = runCatching { isoFmt.parse(dateKey) }.getOrNull() ?: Date()
            if (isWeekMode) {
                val cal = Calendar.getInstance(Locale.US).apply {
                    firstDayOfWeek = Calendar.MONDAY
                    minimalDaysInFirstWeek = 4
                    time = parsedDate
                }
                val weekCal = (cal.clone() as Calendar).apply {
                    set(Calendar.DAY_OF_WEEK, Calendar.THURSDAY)
                }
                val weekYear = weekCal.get(Calendar.YEAR)
                val weekNum = weekCal.get(Calendar.WEEK_OF_YEAR)
                val mondayCal = (cal.clone() as Calendar).apply {
                    set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
                }
                val sundayCal = (mondayCal.clone() as Calendar).apply {
                    add(Calendar.DAY_OF_MONTH, 6)
                }
                val key = "%04d-W%02d".format(Locale.US, weekYear, weekNum)
                val label = "Week %02d, %04d".format(Locale.US, weekNum, weekYear)
                val range = "${rangeFmt.format(mondayCal.time)} – ${rangeFullFmt.format(sundayCal.time)}"
                val bucket = grouped.getOrPut(key) { Triple(label, range, mutableListOf()) }
                bucket.third.add(task)
            } else {
                val monthKey = dateKey.take(7)
                val label = monthTitleFmt.format(parsedDate)
                val range = "$monthKey (${daysInMonth(monthKey)} days)"
                val bucket = grouped.getOrPut(monthKey) { Triple(label, range, mutableListOf()) }
                bucket.third.add(task)
            }
        }

        return grouped.entries
            .sortedByDescending { it.key }
            .map { (key, triple) ->
                val list = triple.third.sortedByDescending { resolveTaskCreationDateKey(it, todayIso) }
                TaskPeriodReportBucket(
                    periodKey = key,
                    periodLabel = triple.first,
                    dateRangeLabel = triple.second,
                    totalCreated = list.size,
                    todoCount = list.count { it.status == "todo" },
                    inProgressCount = list.count { it.status == "in_progress" },
                    completedCount = list.count { it.status == "completed" },
                    urgentHighCount = list.count { it.priority == "urgent" || it.priority == "high" },
                    tasks = list
                )
            }
    }

    fun daysInMonth(monthKey: String): Int {
        val parts = monthKey.trim().split("-")
        if (parts.size != 2) return 30
        val year = parts[0].toIntOrNull() ?: return 30
        val month = parts[1].toIntOrNull()?.takeIf { it in 1..12 } ?: return 30
        return GregorianCalendar(year, month - 1, 1).getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    fun listSundaysInMonth(monthKey: String): List<String> {
        val parts = monthKey.trim().split("-")
        if (parts.size != 2) return emptyList()
        val year = parts[0].toIntOrNull() ?: return emptyList()
        val month = parts[1].toIntOrNull()?.takeIf { it in 1..12 } ?: return emptyList()
        val cal = GregorianCalendar(year, month - 1, 1)
        val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val sundays = mutableListOf<String>()
        for (day in 1..maxDay) {
            cal.set(Calendar.DAY_OF_MONTH, day)
            if (cal.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY) {
                sundays.add("%04d-%02d-%02d".format(Locale.US, year, month, day))
            }
        }
        return sundays
    }

    /**
     * Resolves Paid Holidays (Sundays + Admin-marked National/Public Holidays) for a given month:
     * - Each paid holiday counts as 1 working day / 8.5 hours.
     * - Duplicate dates (e.g. a National Holiday falling on a Sunday) are counted once.
     * - Admin can override a specific Sunday with holidayType == "working_sunday" if needed.
     */
    fun computeMonthPaidHolidays(
        monthKey: String,
        paidHolidays: List<PaidHoliday>,
        includeSundays: Boolean = true
    ): MonthPaidHolidaySummary {
        val monthEntries = paidHolidays.filter {
            (it.monthKey == monthKey || it.dateKey.startsWith("$monthKey-")) && it.dateKey.length == 10
        }
        val excludedSet = monthEntries
            .filter { it.isExcludedSunday() }
            .map { it.dateKey }
            .toSet()

        val activeAdminEntries = monthEntries
            .filter { !it.isExcludedSunday() }
            .sortedBy { it.dateKey }

        val dateHoursMap = linkedMapOf<String, Double>()
        activeAdminEntries.forEach { entry ->
            val hrs = if (entry.paidHours > 0.0) entry.paidHours else CompanyInfo.STANDARD_DUTY_HOURS
            dateHoursMap[entry.dateKey] = hrs
        }

        val allMonthSundays = if (includeSundays) listSundaysInMonth(monthKey) else emptyList()
        val countedSundays = allMonthSundays.filter { it !in excludedSet }
        countedSundays.forEach { sundayDate ->
            if (!dateHoursMap.containsKey(sundayDate)) {
                dateHoursMap[sundayDate] = CompanyInfo.STANDARD_DUTY_HOURS
            }
        }

        val totalHours = dateHoursMap.values.sum()
        val daysX = totalHours / CompanyInfo.STANDARD_DUTY_HOURS

        return MonthPaidHolidaySummary(
            monthKey = monthKey,
            countedSundayDates = countedSundays,
            excludedSundayDates = excludedSet.sorted(),
            adminMarkedHolidays = activeAdminEntries,
            allEffectiveDates = dateHoursMap.keys.sorted(),
            totalPaidHolidayCount = dateHoursMap.size,
            totalPaidHolidayHours = totalHours,
            paidHolidayDaysX = daysX
        )
    }

    /**
     * Exact Staff Payslip formula:
     * X = Paid Holidays (Sundays & Admin-marked National Holidays), each = 1 working day / 8.5 hours
     * A = Total Working Hours / 8.5 (08h duty + 30m recess)
     * B = Admin-Entered Monthly Salary / Total Days in That Month
     * Gross Salary C = (A + X) * B
     * Total Deduction D = (EPF % of Basic, default 12%) + P-Tax (default Rs. 130) +
     *                     (ESI % of C, default 3.25%) + Other Deduction
     * Net Salary N = C - D
     */
    fun computeStaffPayslip(
        profile: StaffSalaryProfile,
        attendanceLogs: List<AttendanceLog>,
        monthKey: String,
        paidHolidays: List<PaidHoliday> = emptyList(),
        includeSundays: Boolean = true
    ): StaffPayslip {
        val monthLogs = attendanceLogs.filter {
            it.staffUid == profile.staffUid && (monthKey.isBlank() || it.monthKey == monthKey)
        }
        val distinctDays = monthLogs.map { it.dateKey }.distinct().size
        val totalHours = monthLogs.sumOf { log ->
            val outMs = log.checkOutTimeMs ?: log.checkInTimeMs
            ((outMs - log.checkInTimeMs).coerceAtLeast(0L)) / 3_600_000.0
        }
        val workingDaysA = totalHours / CompanyInfo.STANDARD_DUTY_HOURS
        val holidaySummary = computeMonthPaidHolidays(
            monthKey = monthKey,
            paidHolidays = paidHolidays,
            includeSundays = includeSundays
        )
        val paidHolidayDaysX = holidaySummary.paidHolidayDaysX
        val totalPayableDaysAX = workingDaysA + paidHolidayDaysX
        val totalMonthDays = daysInMonth(monthKey)
        val enteredMonthlySalary = profile.effectiveMonthlySalary()
        val dailyWageB = if (totalMonthDays > 0) enteredMonthlySalary / totalMonthDays.toDouble() else 0.0
        val grossSalaryC = totalPayableDaysAX * dailyWageB
        val epfDeduction = (profile.basicSalary.coerceAtLeast(0.0) * (profile.epfPercent.coerceIn(0.0, 100.0) / 100.0))
        val pTaxDeduction = profile.pTaxAmount.coerceAtLeast(0.0)
        val esiDeduction = (grossSalaryC * (profile.esiPercent.coerceIn(0.0, 100.0) / 100.0))
        val otherDeduction = profile.otherDeduction.coerceAtLeast(0.0)
        val totalDeduction = epfDeduction + pTaxDeduction + esiDeduction + otherDeduction
        val rawNet = grossSalaryC - totalDeduction
        val adminOnlyHolidays = holidaySummary.adminMarkedHolidays.count { it.dateKey !in holidaySummary.countedSundayDates }
        return StaffPayslip(
            profile = profile,
            monthKey = monthKey,
            daysInMonth = totalMonthDays,
            distinctDutyDays = distinctDays,
            totalWorkingHours = totalHours,
            workingDaysEquivalentA = workingDaysA,
            paidHolidayDaysX = paidHolidayDaysX,
            paidHolidayHours = holidaySummary.totalPaidHolidayHours,
            paidHolidayCount = holidaySummary.totalPaidHolidayCount,
            sundayHolidayCount = holidaySummary.countedSundayDates.size,
            adminHolidayCount = adminOnlyHolidays,
            totalPayableDaysAX = totalPayableDaysAX,
            enteredMonthlySalary = enteredMonthlySalary,
            dailyWageB = dailyWageB,
            grossSalaryC = grossSalaryC,
            epfDeduction = epfDeduction,
            pTaxDeduction = pTaxDeduction,
            esiDeduction = esiDeduction,
            otherDeduction = otherDeduction,
            totalDeduction = totalDeduction,
            rawNetSalary = rawNet,
            netPayableSalary = rawNet.coerceAtLeast(0.0)
        )
    }

    fun formatStockQty(qty: Double): String {
        val rounded = kotlin.math.round(qty)
        return if (kotlin.math.abs(qty - rounded) < 0.001) {
            rounded.toLong().toString()
        } else {
            "%.2f".format(Locale.US, qty).trimEnd('0').trimEnd('.')
        }
    }

    /**
     * Builds the Monthly Stock & Inventory Register report for a given YYYY-MM month:
     * - Includes all stock items added in `monthKey` plus any item actively used in `monthKey`.
     * - Summarizes remaining quantities, remaining stock valuation, and staff usage totals.
     */
    fun buildMonthlyStockSummary(
        stockItems: List<StockItem>,
        stockUsages: List<StockUsageLog>,
        monthKey: String
    ): StockMonthlySummary {
        val cleanMonth = monthKey.trim()
        val monthUsages = stockUsages
            .filter { cleanMonth.isBlank() || cleanMonth == "ALL" || it.monthKey == cleanMonth || it.dateKey.startsWith("$cleanMonth-") }
            .sortedByDescending { it.dateKey }
        val usedItemIds = monthUsages.map { it.stockItemId }.toSet()
        val monthItems = stockItems
            .filter {
                cleanMonth.isBlank() || cleanMonth == "ALL" ||
                    it.monthKey == cleanMonth ||
                    it.dateKey.startsWith("$cleanMonth-") ||
                    it.id in usedItemIds
            }
            .sortedWith(
                compareByDescending<StockItem> { it.dateKey }
                    .thenBy { it.itemName.lowercase() }
            )

        return StockMonthlySummary(
            monthKey = cleanMonth.ifBlank { "ALL" },
            monthItems = monthItems,
            monthUsages = monthUsages,
            itemCount = monthItems.size,
            lowOrOutCount = monthItems.count { it.quantity <= 2.0 },
            totalInitialQty = monthItems.sumOf { if (it.initialQuantity > 0.0) it.initialQuantity else (it.quantity + it.usedQuantity) },
            totalRemainingQty = monthItems.sumOf { it.quantity.coerceAtLeast(0.0) },
            totalUsedQtyInMonth = monthUsages.sumOf { it.usedQuantity.coerceAtLeast(0.0) },
            totalRemainingValueInr = monthItems.sumOf { it.totalRemainingValue() },
            totalUsedValueInMonthInr = monthUsages.sumOf { it.totalValue.coerceAtLeast(0.0) }
        )
    }

    /**
     * Computes the exact date key 01 calendar month before [endDateKey] ("yyyy-MM-dd").
     * Safely clamps end-of-month dates (e.g., 2026-03-31 -> 2026-02-28).
     */
    fun computeOneMonthBeforeDateKey(endDateKey: String): String {
        val parts = endDateKey.trim().split("-")
        if (parts.size != 3) return ""
        val year = parts[0].toIntOrNull() ?: return ""
        val month = parts[1].toIntOrNull()?.takeIf { it in 1..12 } ?: return ""
        val day = parts[2].toIntOrNull()?.takeIf { it in 1..31 } ?: return ""
        val cal = GregorianCalendar(year, month - 1, 1).apply {
            add(Calendar.MONTH, -1)
        }
        val maxDayInPrevMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        cal.set(Calendar.DAY_OF_MONTH, day.coerceAtMost(maxDayInPrevMonth))
        return "%04d-%02d-%02d".format(
            Locale.US,
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun computeDaysBetweenDateKeys(fromDateKey: String, toDateKey: String): Int? {
        val fParts = fromDateKey.trim().split("-")
        val tParts = toDateKey.trim().split("-")
        if (fParts.size != 3 || tParts.size != 3) return null
        val fY = fParts[0].toIntOrNull() ?: return null
        val fM = fParts[1].toIntOrNull()?.takeIf { it in 1..12 } ?: return null
        val fD = fParts[2].toIntOrNull()?.takeIf { it in 1..31 } ?: return null
        val tY = tParts[0].toIntOrNull() ?: return null
        val tM = tParts[1].toIntOrNull()?.takeIf { it in 1..12 } ?: return null
        val tD = tParts[2].toIntOrNull()?.takeIf { it in 1..31 } ?: return null
        val fromCal = GregorianCalendar(fY, fM - 1, fD).apply {
            timeZone = IstTimeHelper.IST_TIMEZONE
        }
        val toCal = GregorianCalendar(tY, tM - 1, tD).apply {
            timeZone = IstTimeHelper.IST_TIMEZONE
        }
        val diffMs = toCal.timeInMillis - fromCal.timeInMillis
        return kotlin.math.round(diffMs / 86_400_000.0).toInt()
    }

    /**
     * Fetches live billing & outstanding invoice metrics from the Invoice & Outstanding section
     * matching this contract's buyer / client UID / linked invoice IDs, and evaluates the
     * 01-month pre-expiry contract end reminder window.
     */
    fun computeContractSummary(
        contract: ContractRecord,
        invoices: List<Invoice>,
        todayIso: String = IstTimeHelper.formatDateKeyIst()
    ): ContractBillingSummary {
        val cleanEnd = contract.endDate.trim()
        val daysUntilEnd = if (cleanEnd.length == 10) {
            computeDaysBetweenDateKeys(todayIso, cleanEnd)?.toLong() ?: 0L
        } else 0L

        val oneMonthBefore = if (cleanEnd.length == 10) {
            computeOneMonthBeforeDateKey(cleanEnd)
        } else ""

        val customShiftDate = if (cleanEnd.length == 10 && contract.reminderDaysBefore > 0 && contract.reminderDaysBefore != 30) {
            val parts = cleanEnd.split("-")
            if (parts.size == 3) {
                val y = parts[0].toIntOrNull()
                val m = parts[1].toIntOrNull()
                val d = parts[2].toIntOrNull()
                if (y != null && m != null && d != null) {
                    val cal = GregorianCalendar(y, m - 1, d).apply {
                        add(Calendar.DAY_OF_MONTH, -contract.reminderDaysBefore)
                    }
                    "%04d-%02d-%02d".format(
                        Locale.US,
                        cal.get(Calendar.YEAR),
                        cal.get(Calendar.MONTH) + 1,
                        cal.get(Calendar.DAY_OF_MONTH)
                    )
                } else oneMonthBefore
            } else oneMonthBefore
        } else oneMonthBefore

        val reminderStartDateKey = customShiftDate.ifBlank { oneMonthBefore }
        val isExpired = contract.status == "expired" ||
            (cleanEnd.length == 10 && todayIso > cleanEnd && contract.status != "renewed" && contract.status != "terminated")
        val isActiveLike = contract.status in listOf("active", "renewed")
        val isExpiringWithinOneMonth = contract.reminderEnabled &&
            isActiveLike &&
            cleanEnd.length == 10 &&
            reminderStartDateKey.length == 10 &&
            todayIso >= reminderStartDateKey &&
            todayIso <= cleanEnd

        val linkedSet = contract.linkedInvoiceIds.filter { it.isNotBlank() }.toSet()
        val buyerTrim = contract.buyerName.trim()
        val matchedInvoices = invoices.filter { inv ->
            inv.id in linkedSet ||
                (contract.linkedClientUid.isNotBlank() && inv.clientUid == contract.linkedClientUid) ||
                (buyerTrim.isNotBlank() && inv.clientName.trim().equals(buyerTrim, ignoreCase = true))
        }.sortedByDescending { it.dueDate }

        val totalBilled = matchedInvoices.sumOf { it.totalAmount.coerceAtLeast(0.0) }
        val totalPaid = matchedInvoices.sumOf { it.paidAmount.coerceAtLeast(0.0) }
        val openInvoices = matchedInvoices.filter { inv ->
            val bal = (inv.totalAmount - inv.paidAmount).coerceAtLeast(0.0)
            inv.status != "paid" && bal > 0.01
        }
        val totalOutstanding = openInvoices.sumOf { (it.totalAmount - it.paidAmount).coerceAtLeast(0.0) }
        val overdueCount = openInvoices.count { inv ->
            inv.status == "overdue" || (inv.dueDate.length == 10 && inv.dueDate < todayIso)
        }
        val unbilledValue = (contract.contractValueInr - totalBilled).coerceAtLeast(0.0)

        return ContractBillingSummary(
            contract = contract,
            reminderStartDateKey = reminderStartDateKey,
            daysUntilEnd = daysUntilEnd,
            isExpiringWithinOneMonth = isExpiringWithinOneMonth,
            isExpired = isExpired,
            matchedInvoices = matchedInvoices,
            totalBilledInr = totalBilled,
            totalPaidInr = totalPaid,
            outstandingInr = totalOutstanding,
            overdueInvoiceCount = overdueCount,
            openOutstandingCount = openInvoices.size,
            unbilledContractValueInr = unbilledValue
        )
    }
}
