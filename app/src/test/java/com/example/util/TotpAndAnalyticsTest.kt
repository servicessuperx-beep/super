package com.example.util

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
import com.example.data.model.StaffMember
import com.example.data.model.TaskFollowUp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TotpAndAnalyticsTest {

    @Test
    fun totpGenerationAndVerification_worksWithinWindow() {
        val secret = TotpMfaHelper.generateBase32Secret()
        assertTrue(secret.length >= 16)
        val code = TotpMfaHelper.generateTotpCode(secret)
        assertEquals(6, code.length)
        assertTrue(TotpMfaHelper.verifyTotpCode(secret, code))
        assertFalse(TotpMfaHelper.verifyTotpCode(secret, "000000_bad"))
    }

    @Test
    fun sha256Hex_produces64CharDigest() {
        val hash1 = TotpMfaHelper.sha256Hex("123456")
        val hash2 = TotpMfaHelper.sha256Hex("123456")
        assertEquals(64, hash1.length)
        assertEquals(hash1, hash2)
    }

    @Test
    fun computeAnalytics_aggregatesKpisCorrectly() {
        val summary = ReportExporter.computeAnalytics(
            debtCases = listOf(
                DebtCase(principalAmount = 100000.0, recoveredAmount = 75000.0, stage = "settled")
            ),
            bookings = listOf(
                Booking(category = "facility_management", scheduledDate = "2026-11-12", status = "completed"),
                Booking(category = "facility_management", scheduledDate = "2026-11-13", status = "confirmed")
            ),
            invoices = listOf(
                Invoice(totalAmount = 11800.0, paidAmount = 11800.0, gstAmount = 1800.0, status = "paid"),
                Invoice(totalAmount = 5900.0, paidAmount = 0.0, gstAmount = 900.0, status = "unpaid")
            ),
            feedbacks = listOf(
                ClientFeedback(department = "Facility Management", rating = 5),
                ClientFeedback(department = "Debt Management", rating = 4)
            ),
            attendanceLogs = listOf(
                AttendanceLog(monthKey = "2026-11")
            ),
            departmentFilter = "All",
            monthFilter = "2026-11"
        )

        assertEquals(75.0, summary.debtRecoveryRatePct, 0.01)
        assertEquals(1, summary.settledDebtCases)
        assertEquals(2, summary.totalFacilityBookings)
        assertEquals(1, summary.completedFacilityBookings)
        assertEquals(4.5, summary.avgSatisfactionRating, 0.01)
        assertEquals(17700.0, summary.totalBilledAmount, 0.01)
        assertEquals(11800.0, summary.totalCollectedAmount, 0.01)
        assertEquals(5900.0, summary.totalPendingAmount, 0.01)
        assertEquals(1800.0, summary.totalGstCollected, 0.01)
        assertEquals(1, summary.attendanceDaysCount)
    }

    @Test
    fun computeAttendanceSummaries_countsOneDutyDayPerDateWithMultiplePunches() {
        val base = 1_762_900_000_000L
        val logs = listOf(
            // Same calendar day morning + afternoon split around 1h recess (4.5h + 4.5h = 9.0h)
            AttendanceLog(
                id = "a1",
                staffUid = "staff_1",
                staffName = "Rohan Sen",
                roleTitle = "Field Executive",
                dateKey = "2026-11-12",
                monthKey = "2026-11",
                checkInTimeMs = base,
                checkOutTimeMs = base + 16_200_000L, // 4.5 hours
                status = "checked_out"
            ),
            AttendanceLog(
                id = "a2",
                staffUid = "staff_1",
                staffName = "Rohan Sen",
                roleTitle = "Field Executive",
                dateKey = "2026-11-12",
                monthKey = "2026-11",
                checkInTimeMs = base + 19_800_000L,
                checkOutTimeMs = base + 36_000_000L, // + 4.5 hours
                status = "checked_out"
            ),
            // Next day single 8h punch
            AttendanceLog(
                id = "a3",
                staffUid = "staff_1",
                staffName = "Rohan Sen",
                roleTitle = "Field Executive",
                dateKey = "2026-11-13",
                monthKey = "2026-11",
                checkInTimeMs = base + 86_400_000L,
                checkOutTimeMs = base + 86_400_000L + 28_800_000L, // 8.0 hours
                status = "checked_out"
            )
        )

        val summaries = ReportExporter.computeAttendanceSummaries(logs)
        assertEquals(1, summaries.size)
        val summary = summaries.first()
        assertEquals(2, summary.totalDutyDays) // 2 distinct dates even though 3 punches
        assertEquals(3, summary.totalPunchSessions)
        assertEquals(17.0, summary.totalHoursWorked, 0.01)
        assertEquals(17.0, summary.expectedDutyHoursWithRecess, 0.01) // 2 days * 8.5h (8h duty + 30m recess)
        assertEquals(8.5, com.example.data.model.CompanyInfo.STANDARD_DUTY_HOURS, 0.01)
        assertEquals(8.0, com.example.data.model.CompanyInfo.NET_DUTY_HOURS, 0.01)
        assertEquals(0.5, com.example.data.model.CompanyInfo.RECESS_TIFFIN_HOURS, 0.01)
        assertEquals(30, com.example.data.model.CompanyInfo.RECESS_TIFFIN_MINUTES)
    }

    @Test
    fun companyProfile_buildBankQrUri_usesSbiAccountAndIfsc() {
        val profile = CompanyProfile()
        assertEquals("SBI", profile.bankName)
        assertEquals("38375173941", profile.accountNumber)
        assertEquals("SBIN0006788", profile.ifscCode)

        val uri = profile.buildBankQrUri(amountInr = 5000.0, note = "INV-101")
        assertTrue(uri.startsWith("upi://pay?pa=38375173941@SBIN0006788.ifsc.npci"))
        assertTrue(uri.contains("&am=5000.00"))
        assertTrue(uri.contains("&cu=INR"))
    }

    @Test
    fun buildFollowUpDirectoryEntries_autoShiftsTodoAndInProgressWithoutDuplicates() {
        val staffList = listOf(
            StaffMember(uid = "s1", fullName = "Rahul Sen", phone = "9830011223"),
            StaffMember(uid = "s2", fullName = "Ananya Roy", phone = "9830099887")
        )
        val tasks = listOf(
            OperationalTask(
                id = "t_todo",
                title = "Collect Cheque Copy",
                dueDate = "2026-11-14",
                dueTime = "10:30 AM",
                assignedStaffUid = "s1",
                assignedStaffName = "Rahul Sen",
                status = "todo"
            ),
            OperationalTask(
                id = "t_prog_no_log",
                title = "DG Set Inspection",
                dueDate = "2026-11-14",
                dueTime = "02:00 PM",
                assignedStaffUid = "s2",
                assignedStaffName = "Ananya Roy",
                status = "in_progress"
            ),
            OperationalTask(
                id = "t_prog_has_log",
                title = "Follow Up Legal Notice",
                dueDate = "2026-11-15",
                dueTime = "11:00 AM",
                assignedStaffUid = "s1",
                assignedStaffName = "Rahul Sen",
                status = "in_progress"
            ),
            OperationalTask(
                id = "t_done",
                title = "Completed Audit",
                dueDate = "2026-11-10",
                dueTime = "05:00 PM",
                assignedStaffUid = "s1",
                assignedStaffName = "Rahul Sen",
                status = "completed"
            )
        )
        val storedFollowUps = listOf(
            TaskFollowUp(
                id = "fu_existing",
                taskId = "t_prog_has_log",
                taskTitle = "Follow Up Legal Notice",
                followUpDate = "2026-11-13",
                nextFollowUpDate = "2026-11-15",
                status = "escalated",
                remarks = "Awaiting debtor reply",
                staffUid = "s1",
                staffName = "Rahul Sen"
            )
        )

        val entries = OperationsHelpers.buildFollowUpDirectoryEntries(tasks, storedFollowUps, staffList)

        assertEquals(3, entries.size)
        val autoTodo = entries.first { it.taskId == "t_todo" }
        assertTrue(autoTodo.isAutoFromTask)
        assertEquals("pending", autoTodo.status)
        assertEquals("9830011223", autoTodo.contactPhone)

        val autoProg = entries.first { it.taskId == "t_prog_no_log" }
        assertTrue(autoProg.isAutoFromTask)
        assertEquals("in_progress", autoProg.status)
        assertEquals("9830099887", autoProg.contactPhone)

        val existingStored = entries.filter { it.taskId == "t_prog_has_log" }
        assertEquals(1, existingStored.size)
        assertFalse(existingStored.first().isAutoFromTask)
        assertEquals("escalated", existingStored.first().status)

        assertTrue(entries.none { it.taskId == "t_done" })
    }

    @Test
    fun computeOutstandingBills_filtersPaidFlagsOverdueAndSortsByUrgency() {
        val invoices = listOf(
            Invoice(
                id = "inv_paid",
                invoiceNumber = "SS-001",
                totalAmount = 5000.0,
                paidAmount = 5000.0,
                dueDate = "2026-11-01",
                status = "paid"
            ),
            Invoice(
                id = "inv_future_unpaid",
                invoiceNumber = "SS-002",
                totalAmount = 10000.0,
                paidAmount = 0.0,
                dueDate = "2026-11-20",
                status = "unpaid"
            ),
            Invoice(
                id = "inv_past_due_partial",
                invoiceNumber = "SS-003",
                totalAmount = 12000.0,
                paidAmount = 4000.0,
                dueDate = "2026-11-05",
                status = "partial"
            ),
            Invoice(
                id = "inv_explicit_overdue",
                invoiceNumber = "SS-004",
                totalAmount = 7500.0,
                paidAmount = 0.0,
                dueDate = "2026-11-18",
                status = "overdue"
            )
        )

        val outstanding = OperationsHelpers.computeOutstandingBills(invoices, todayIso = "2026-11-13")

        assertEquals(3, outstanding.size)
        assertTrue(outstanding.none { it.invoice.id == "inv_paid" })

        // Past-due sorted before later overdue, and both overdue sorted before future unpaid
        assertEquals("inv_past_due_partial", outstanding[0].invoice.id)
        assertTrue(outstanding[0].isOverdue)
        assertEquals(8000.0, outstanding[0].balanceDue, 0.01)

        assertEquals("inv_explicit_overdue", outstanding[1].invoice.id)
        assertTrue(outstanding[1].isOverdue)
        assertEquals(7500.0, outstanding[1].balanceDue, 0.01)

        assertEquals("inv_future_unpaid", outstanding[2].invoice.id)
        assertFalse(outstanding[2].isOverdue)
        assertEquals(10000.0, outstanding[2].balanceDue, 0.01)
    }

    @Test
    fun officialDocumentAndExpenditureModels_preserveStampSizeAndRoleDefaults() {
        val defaultDoc = OfficialDocument()
        assertEquals(100, defaultDoc.stampSizePercent)

        val resizedDoc = defaultDoc.copy(stampSizePercent = 135)
        assertEquals(135, resizedDoc.stampSizePercent)

        val staffEntry = ExpenditureEntry(
            expenseHead = "",
            purpose = "Metro Fare",
            category = "Travel",
            createdByRole = "staff",
            createdByName = "Rahul Sen"
        )
        assertEquals("Travel", staffEntry.resolvedHead())
        assertEquals("staff", staffEntry.createdByRole)
        assertEquals("Rahul Sen", staffEntry.createdByName)
    }

    @Test
    fun appShareHelper_normalizeShareUrl_prefersCustomShareUrlAndPrependsHttps() {
        val withCustom = com.example.data.model.AppReleaseConfig(
            updateUrl = "https://update.example.com",
            appShareUrl = "superservicekolkata.in/app"
        )
        assertEquals(
            "https://superservicekolkata.in/app",
            AppShareHelper.normalizeShareUrl(withCustom, "com.aistudio.superservice.kolkdx")
        )

        val fallbackUpdate = com.example.data.model.AppReleaseConfig(
            updateUrl = "https://update.example.com/apk",
            appShareUrl = ""
        )
        assertEquals(
            "https://update.example.com/apk",
            AppShareHelper.normalizeShareUrl(fallbackUpdate, "com.aistudio.superservice.kolkdx")
        )

        val fallbackPlayStore = com.example.data.model.AppReleaseConfig(
            updateUrl = "",
            appShareUrl = ""
        )
        assertEquals(
            "https://play.google.com/store/apps/details?id=com.aistudio.superservice.kolkdx",
            AppShareHelper.normalizeShareUrl(fallbackPlayStore, "com.aistudio.superservice.kolkdx")
        )
    }

    @Test
    fun unifiedGuestUserPortalAndSubCatalogueModels_matchExpectedStructure() {
        assertEquals(3, com.example.data.model.PortalMode.entries.size)
        assertEquals("Guest User", com.example.data.model.PortalMode.GUEST_USER.displayTitle())

        val sub = com.example.data.model.ServiceSubCategory(
            id = "sub_1",
            name = "Commercial Recovery",
            parentCategory = "debt_management",
            description = "B2B invoices & recovery retainers",
            isActive = true,
            displayOrder = 1
        )
        val svc = com.example.data.model.ServiceItem(
            id = "svc_1",
            title = "Corporate Debt Recovery",
            category = "debt_management",
            subCategoryId = sub.id,
            subCategoryName = sub.name
        )
        assertEquals("sub_1", svc.subCategoryId)
        assertEquals("Commercial Recovery", svc.subCategoryName)
        assertEquals("debt_management", sub.parentCategory)
    }

    @Test
    fun guestUserPortal_notificationScopingAndReadBeforeRemove_enforcesStrictRules() {
        val guestUid = "guest_uid_1"
        val personalForGuest = com.example.data.model.AppNotification(
            id = "n_guest_invoice",
            recipientUid = guestUid,
            title = "Invoice Ready",
            body = "Please review invoice #101.",
            type = "invoice",
            isRead = false
        )
        val personalStaffTask = com.example.data.model.AppNotification(
            id = "n_staff_task",
            recipientUid = guestUid,
            title = "Assigned Task",
            body = "Field visit",
            type = "task_alert",
            isRead = false
        )
        val personalForOtherUser = com.example.data.model.AppNotification(
            id = "n_other_user",
            recipientUid = "other_uid_2",
            title = "Other User Alert",
            body = "Private alert",
            type = "invoice",
            isRead = false
        )
        val broadcastAll = com.example.data.model.BroadcastNotification(
            id = "b_all",
            title = "Holiday Notice",
            body = "Closed tomorrow",
            targetAudience = "all"
        )
        val broadcastGuest = com.example.data.model.BroadcastNotification(
            id = "b_guest",
            title = "Guest Offer",
            body = "New facility package",
            targetAudience = "guest"
        )
        val broadcastStaffOnly = com.example.data.model.BroadcastNotification(
            id = "b_staff",
            title = "Staff Shift",
            body = "Morning briefing",
            targetAudience = "staff"
        )
        val broadcastRemoved = com.example.data.model.BroadcastNotification(
            id = "b_removed",
            title = "Old Broadcast",
            body = "Already dismissed",
            targetAudience = "all"
        )
        val receipts = mapOf(
            "b_guest" to com.example.data.model.BroadcastReceipt(id = "b_guest", isRead = true, isRemoved = false),
            "b_removed" to com.example.data.model.BroadcastReceipt(id = "b_removed", isRead = true, isRemoved = true)
        )

        val guestFeed = com.example.util.NotificationScopeHelper.filterNotificationsForUserAndPortal(
            personal = listOf(personalForGuest, personalStaffTask, personalForOtherUser),
            broadcasts = listOf(broadcastAll, broadcastGuest, broadcastStaffOnly, broadcastRemoved),
            receipts = receipts,
            currentUserId = guestUid,
            portalMode = com.example.data.model.PortalMode.GUEST_USER
        )

        val ids = guestFeed.map { it.id }.toSet()
        assertEquals(setOf("n_guest_invoice", "b_all", "b_guest"), ids)
        assertFalse(com.example.util.NotificationScopeHelper.canRemoveNotification(personalForGuest))
        assertTrue(com.example.util.NotificationScopeHelper.canRemoveNotification(personalForGuest.copy(isRead = true)))
        assertEquals(
            listOf("client", "guest", "all"),
            com.example.util.NotificationScopeHelper.broadcastAudiencesForPortal(
                portalMode = com.example.data.model.PortalMode.GUEST_USER,
                isPrivilegedUser = true
            )
        )
    }

    @Test
    fun attendanceRemarksAndCompulsoryUpdateGate_behaveAsExpected() {
        val plainLog = AttendanceLog(id = "log_plain", staffName = "Rahul Sen")
        assertFalse(plainLog.hasAdminRemark())
        assertFalse(plainLog.isFalseAttendanceFlagged())

        val falseFlagLog = plainLog.copy(
            adminRemarks = "False attendance flagged — GPS outside assigned beat.",
            remarkCategory = "false_attendance",
            remarkUpdatedByName = "Super Service Admin",
            remarkUpdatedAtMs = 1_763_450_000_000L
        )
        assertTrue(falseFlagLog.hasAdminRemark())
        assertTrue(falseFlagLog.isFalseAttendanceFlagged())

        val generalRemarkLog = plainLog.copy(
            adminRemarks = "Late check-in approved due to traffic.",
            remarkCategory = "late_entry"
        )
        assertTrue(generalRemarkLog.hasAdminRemark())
        assertFalse(generalRemarkLog.isFalseAttendanceFlagged())

        // Compulsory update gate: strictly triggers whenever latestVersionCode > installedVersionCode,
        // even if isMandatory was left false in remote config.
        val sameVersionConfig = com.example.data.model.AppReleaseConfig(
            latestVersionCode = 5,
            latestVersionName = "5.0",
            isMandatory = false
        )
        assertFalse(sameVersionConfig.hasAvailableUpdate(5))
        assertFalse(sameVersionConfig.requiresCompulsoryUpdate(5))
        assertFalse(sameVersionConfig.requiresCompulsoryUpdate(6))

        val newerVersionConfig = com.example.data.model.AppReleaseConfig(
            latestVersionCode = 6,
            latestVersionName = "6.0",
            isMandatory = false
        )
        assertTrue(newerVersionConfig.hasAvailableUpdate(5))
        assertTrue(newerVersionConfig.requiresCompulsoryUpdate(5))
    }

    @Test
    fun pendingTaskRemindersAndAdminCalendarNotebook_workAsExpected() {
        val nowMs = NotificationAlertHelper.parseTaskDueTimestampMs("2026-11-19", "02:00 PM")!!
        val pendingTodayTask = OperationalTask(
            id = "task_p1",
            title = "Collect Signed Agreement",
            description = "Visit Salt Lake Sector V office",
            dueDate = "2026-11-19",
            dueTime = "11:00 AM",
            priority = "high",
            status = "todo",
            assignedStaffUid = "staff_1"
        )
        // Due/overdue pending task with no prior reminder fires immediately
        assertTrue(NotificationAlertHelper.evaluatePendingTaskReminder(pendingTodayTask, nowMs, 0L))
        // Suppresses duplicate reminder inside 4h cooldown window
        assertFalse(NotificationAlertHelper.evaluatePendingTaskReminder(pendingTodayTask, nowMs, nowMs - 3_600_000L))
        // Fires again once cooldown elapses
        assertTrue(NotificationAlertHelper.evaluatePendingTaskReminder(pendingTodayTask, nowMs, nowMs - 5 * 3_600_000L))
        // Completed task or unassigned task never fires pending reminder
        assertFalse(NotificationAlertHelper.evaluatePendingTaskReminder(pendingTodayTask.copy(status = "completed"), nowMs, 0L))
        assertFalse(NotificationAlertHelper.evaluatePendingTaskReminder(pendingTodayTask.copy(assignedStaffUid = ""), nowMs, 0L))
        // Future-date pending task waits until due window
        val futureTask = pendingTodayTask.copy(dueDate = "2026-11-25")
        assertFalse(NotificationAlertHelper.evaluatePendingTaskReminder(futureTask, nowMs, 0L))

        val body = NotificationAlertHelper.formatPendingTaskReminderBody(pendingTodayTask, nowMs)
        assertTrue(body.startsWith("OVERDUE"))
        assertTrue(body.contains("2026-11-19"))

        val note = com.example.data.model.AdminCalendarNote(
            id = "note_1",
            dateKey = "2026-11-19",
            noteType = "meeting",
            title = "Client SLA Review",
            content = "Discuss monthly billing and attendance targets",
            meetingTime = "04:00 PM",
            participants = "Admin, Finance Lead",
            location = "Kolkata HQ",
            priority = "urgent"
        )
        assertEquals("meeting", note.noteType)
        assertEquals("2026-11-19", note.dateKey)
    }

    @Test
    fun taskPeriodReports_groupsWeekAndMonthWiseAccurately() {
        val fmt = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
        fun tsFor(iso: String): com.google.firebase.Timestamp =
            com.google.firebase.Timestamp(fmt.parse(iso)!!)

        val tasks = listOf(
            OperationalTask(
                id = "t1",
                title = "Monday Audit",
                dueDate = "2026-11-16",
                status = "todo",
                priority = "urgent",
                createdAt = tsFor("2026-11-16")
            ),
            OperationalTask(
                id = "t2",
                title = "Wednesday Recovery",
                dueDate = "2026-11-18",
                status = "in_progress",
                priority = "high",
                createdAt = tsFor("2026-11-18")
            ),
            OperationalTask(
                id = "t3",
                title = "Next Week Maintenance",
                dueDate = "2026-11-24",
                status = "completed",
                priority = "normal",
                createdAt = tsFor("2026-11-24")
            ),
            OperationalTask(
                id = "t4",
                title = "October Legacy Check",
                dueDate = "2026-10-12",
                status = "completed",
                priority = "low",
                createdAt = tsFor("2026-10-12")
            )
        )

        val weekBuckets = OperationsHelpers.buildTaskPeriodReports(tasks, periodMode = "week", todayIso = "2026-11-24")
        assertEquals(3, weekBuckets.size)
        // Sorted newest period first
        assertEquals("2026-W48", weekBuckets[0].periodKey)
        assertEquals(1, weekBuckets[0].totalCreated)
        assertEquals(1, weekBuckets[0].completedCount)

        assertEquals("2026-W47", weekBuckets[1].periodKey)
        assertEquals(2, weekBuckets[1].totalCreated)
        assertEquals(1, weekBuckets[1].todoCount)
        assertEquals(1, weekBuckets[1].inProgressCount)
        assertEquals(2, weekBuckets[1].urgentHighCount)

        val monthBuckets = OperationsHelpers.buildTaskPeriodReports(tasks, periodMode = "month", todayIso = "2026-11-24")
        assertEquals(2, monthBuckets.size)
        assertEquals("2026-11", monthBuckets[0].periodKey)
        assertEquals(3, monthBuckets[0].totalCreated)
        assertEquals(1, monthBuckets[0].todoCount)
        assertEquals(1, monthBuckets[0].inProgressCount)
        assertEquals(1, monthBuckets[0].completedCount)
        assertEquals(2, monthBuckets[0].urgentHighCount)
        assertEquals("2026-10", monthBuckets[1].periodKey)
        assertEquals(1, monthBuckets[1].totalCreated)
    }

    @Test
    fun computeStaffPayslip_followsExactFormulaAndMonthDays() {
        assertEquals(30, OperationsHelpers.daysInMonth("2026-11"))
        assertEquals(31, OperationsHelpers.daysInMonth("2026-12"))
        assertEquals(28, OperationsHelpers.daysInMonth("2026-02"))
        assertEquals(29, OperationsHelpers.daysInMonth("2024-02"))

        // November 2026 has 5 Sundays (01, 08, 15, 22, 29)
        assertEquals(
            listOf("2026-11-01", "2026-11-08", "2026-11-15", "2026-11-22", "2026-11-29"),
            OperationsHelpers.listSundaysInMonth("2026-11")
        )

        val profile = com.example.data.model.StaffSalaryProfile(
            id = "sal_1",
            staffUid = "staff_1",
            staffName = "Rahul Sen",
            roleTitle = "Senior Technician",
            department = "Facility",
            uanNumber = "101234567890",
            ipNumber = "3112345678",
            basicSalary = 18000.0,
            allowanceAmount = 12000.0,
            monthlySalary = 30000.0,
            epfPercent = 12.0,
            esiPercent = 3.25,
            pTaxAmount = 130.0,
            otherDeduction = 0.0
        )

        // 10 shifts of exactly 8.5 hours = 85.0 working hours in November 2026 (30 days)
        val baseInMs = 1_763_200_000_000L
        val shiftMs = (8.5 * 3_600_000.0).toLong()
        val logs = (1..10).map { day ->
            AttendanceLog(
                id = "log_$day",
                staffUid = "staff_1",
                staffName = "Rahul Sen",
                dateKey = "2026-11-%02d".format(day),
                monthKey = "2026-11",
                checkInTimeMs = baseInMs + day * 86_400_000L,
                checkOutTimeMs = baseInMs + day * 86_400_000L + shiftMs
            )
        }

        // Case 1: Pure working days (includeSundays = false) -> A = 10, X = 0, C = 10000, N = 7385
        val noHolidaySlip = OperationsHelpers.computeStaffPayslip(
            profile = profile,
            attendanceLogs = logs,
            monthKey = "2026-11",
            includeSundays = false
        )
        assertEquals(85.0, noHolidaySlip.totalWorkingHours, 0.001)
        assertEquals(10.0, noHolidaySlip.workingDaysEquivalentA, 0.001)
        assertEquals(0.0, noHolidaySlip.paidHolidayDaysX, 0.001)
        assertEquals(1000.0, noHolidaySlip.dailyWageB, 0.001)
        assertEquals(10000.0, noHolidaySlip.grossSalaryC, 0.001)
        assertEquals(2615.0, noHolidaySlip.totalDeduction, 0.001)
        assertEquals(7385.0, noHolidaySlip.netPayableSalary, 0.001)

        // Case 2: November 2026 automatic 5 Sundays + 1 Admin-marked National Holiday (2026-11-19)
        // + Duplicate National Holiday marked on Sunday (2026-11-15) should NOT double-count!
        val adminHolidays = listOf(
            com.example.data.model.PaidHoliday(
                id = "h1",
                dateKey = "2026-11-19",
                monthKey = "2026-11",
                title = "National Integration Holiday",
                holidayType = "national_holiday",
                paidHours = 8.5
            ),
            com.example.data.model.PaidHoliday(
                id = "h_dup_sun",
                dateKey = "2026-11-15",
                monthKey = "2026-11",
                title = "Sunday Festival Overlap",
                holidayType = "national_holiday",
                paidHours = 8.5
            )
        )
        val fullSlip = OperationsHelpers.computeStaffPayslip(
            profile = profile,
            attendanceLogs = logs,
            monthKey = "2026-11",
            paidHolidays = adminHolidays
        )
        // X = 5 Sundays + 1 non-Sunday National Holiday = 6.0 working days (51.0 hrs)
        assertEquals(10.0, fullSlip.workingDaysEquivalentA, 0.001)
        assertEquals(6.0, fullSlip.paidHolidayDaysX, 0.001)
        assertEquals(51.0, fullSlip.paidHolidayHours, 0.001)
        assertEquals(5, fullSlip.sundayHolidayCount)
        assertEquals(1, fullSlip.adminHolidayCount)
        assertEquals(16.0, fullSlip.totalPayableDaysAX, 0.001)
        // B = 30000 / 30 = 1000.0; C = (10 + 6) * 1000 = 16000.0
        assertEquals(16000.0, fullSlip.grossSalaryC, 0.001)
        // D = EPF (12% of 18000 = 2160) + P-Tax (130) + ESI (3.25% of 16000 = 520) = 2810.0
        assertEquals(2160.0, fullSlip.epfDeduction, 0.001)
        assertEquals(130.0, fullSlip.pTaxDeduction, 0.001)
        assertEquals(520.0, fullSlip.esiDeduction, 0.001)
        assertEquals(2810.0, fullSlip.totalDeduction, 0.001)
        // N = C - D = 16000 - 2810 = 13190.0
        assertEquals(13190.0, fullSlip.rawNetSalary, 0.001)
        assertEquals(13190.0, fullSlip.netPayableSalary, 0.001)

        // Case 3: Admin excludes 1 Sunday as working_sunday override -> X drops from 5 to 4 Sundays
        val workingSundaySummary = OperationsHelpers.computeMonthPaidHolidays(
            monthKey = "2026-11",
            paidHolidays = listOf(
                com.example.data.model.PaidHoliday(
                    id = "ws_1",
                    dateKey = "2026-11-08",
                    monthKey = "2026-11",
                    title = "Special Audit Sunday",
                    holidayType = "working_sunday",
                    paidHours = 0.0
                )
            )
        )
        assertEquals(4.0, workingSundaySummary.paidHolidayDaysX, 0.001)
        assertEquals(listOf("2026-11-08"), workingSundaySummary.excludedSundayDates)

        // Zero hours with includeSundays = false produces negative rawNetSalary (-2290) and 0.0 payable floor
        val zeroSlip = OperationsHelpers.computeStaffPayslip(
            profile = profile,
            attendanceLogs = emptyList(),
            monthKey = "2026-11",
            includeSundays = false
        )
        assertEquals(0.0, zeroSlip.grossSalaryC, 0.001)
        assertEquals(-2290.0, zeroSlip.rawNetSalary, 0.001)
        assertEquals(0.0, zeroSlip.netPayableSalary, 0.001)
    }

    @Test
    fun parseCsvRows_handlesQuotedCommasEscapedQuotesAndMaxRows() {
        val csv = buildString {
            appendLine("Header A,Header B,\"Header, C\"")
            appendLine()
            appendLine("\"Roy, Ananya\",\"Note: \"\"VIP\"\" client\",12500.00")
            appendLine("Row 3,Value,300")
            appendLine("Row 4,Skipped,400")
        }

        val parsedAll = ReportExporter.parseCsvRows(csv, maxRows = 10)
        assertEquals(4, parsedAll.size)
        assertEquals(listOf("Header A", "Header B", "Header, C"), parsedAll[0])
        assertEquals(listOf("Roy, Ananya", "Note: \"VIP\" client", "12500.00"), parsedAll[1])
        assertEquals(listOf("Row 3", "Value", "300"), parsedAll[2])
        assertEquals(listOf("Row 4", "Skipped", "400"), parsedAll[3])

        val capped = ReportExporter.parseCsvRows(csv, maxRows = 2)
        assertEquals(2, capped.size)
    }

    @Test
    fun stockInventory_monthlySummaryAndQtyFormatting_behaveAccurately() {
        assertEquals("5", OperationsHelpers.formatStockQty(5.0))
        assertEquals("2.5", OperationsHelpers.formatStockQty(2.5))
        assertEquals("0.75", OperationsHelpers.formatStockQty(0.75))

        val novItem1 = com.example.data.model.StockItem(
            id = "st_1",
            dateKey = "2026-11-04",
            monthKey = "2026-11",
            itemName = "Surface Sanitizer 5L",
            quantity = 7.0,
            initialQuantity = 10.0,
            usedQuantity = 3.0,
            price = 450.0,
            assignedStaffUid = "staff_1",
            assignedStaffName = "Rahul Sen",
            remarks = "Kolkata depot"
        )
        val octCarryItemUsedInNov = com.example.data.model.StockItem(
            id = "st_2",
            dateKey = "2026-10-18",
            monthKey = "2026-10",
            itemName = "Mop Head Refill",
            quantity = 1.5,
            initialQuantity = 4.0,
            usedQuantity = 2.5,
            price = 200.0
        )
        val octUnusedItem = com.example.data.model.StockItem(
            id = "st_3",
            dateKey = "2026-10-05",
            monthKey = "2026-10",
            itemName = "Laser Toner",
            quantity = 5.0,
            initialQuantity = 5.0,
            usedQuantity = 0.0,
            price = 1200.0
        )

        val novUsage1 = com.example.data.model.StockUsageLog(
            id = "u_1",
            stockItemId = "st_1",
            itemName = "Surface Sanitizer 5L",
            dateKey = "2026-11-12",
            monthKey = "2026-11",
            usedQuantity = 3.0,
            remainingAfter = 7.0,
            unitPrice = 450.0,
            totalValue = 1350.0,
            taskId = "task_deep_clean_1",
            taskTitle = "Park Street Deep Clean",
            usedByUid = "staff_1",
            usedByName = "Rahul Sen"
        )
        val novUsage2 = com.example.data.model.StockUsageLog(
            id = "u_2",
            stockItemId = "st_2",
            itemName = "Mop Head Refill",
            dateKey = "2026-11-15",
            monthKey = "2026-11",
            usedQuantity = 2.5,
            remainingAfter = 1.5,
            unitPrice = 200.0,
            totalValue = 500.0,
            taskId = "task_deep_clean_1",
            taskTitle = "Park Street Deep Clean",
            usedByUid = "staff_2",
            usedByName = "Amit Das"
        )
        val stagedDeduction = com.example.data.model.TaskStockDeduction(
            stockItemId = "st_1",
            usedQuantity = 3.0,
            remarks = "Used while completing deep clean task"
        )
        assertEquals("st_1", stagedDeduction.stockItemId)
        assertEquals(3.0, stagedDeduction.usedQuantity, 0.001)

        val novSummary = OperationsHelpers.buildMonthlyStockSummary(
            stockItems = listOf(novItem1, octCarryItemUsedInNov, octUnusedItem),
            stockUsages = listOf(novUsage1, novUsage2),
            monthKey = "2026-11"
        )

        // Should include novItem1 + octCarryItemUsedInNov (used in 2026-11), excluding octUnusedItem
        assertEquals("2026-11", novSummary.monthKey)
        assertEquals(2, novSummary.itemCount)
        assertEquals(1, novSummary.lowOrOutCount) // Mop Head Refill = 1.5 <= 2.0
        assertEquals(8.5, novSummary.totalRemainingQty, 0.001)
        assertEquals(5.5, novSummary.totalUsedQtyInMonth, 0.001)
        // Remaining value = (7 * 450) + (1.5 * 200) = 3150 + 300 = 3450
        assertEquals(3450.0, novSummary.totalRemainingValueInr, 0.001)
        // Used value in Nov = 1350 + 500 = 1850
        assertEquals(1850.0, novSummary.totalUsedValueInMonthInr, 0.001)
        // Both usages remain linked to the completed task in monthly report
        assertEquals(2, novSummary.monthUsages.count { it.taskId == "task_deep_clean_1" })
        assertEquals("Park Street Deep Clean", novSummary.monthUsages.first().taskTitle)
    }

    @Test
    fun adminEditedWorkedHours_updatesAttendanceSummariesAndPayslip() {
        val baseInMs = 1_762_950_000_000L
        val openLog = AttendanceLog(
            id = "att_open",
            staffUid = "staff_1",
            staffName = "Rahul Sen",
            roleTitle = "Field Officer",
            dateKey = "2026-11-12",
            monthKey = "2026-11",
            checkInTimeMs = baseInMs,
            checkOutTimeMs = null,
            status = "checked_in"
        )
        assertEquals(0.0, openLog.workedHours(), 0.001)

        // Admin edits worked hours to 8.5 hours
        val editedLog = openLog.copy(
            checkOutTimeMs = baseInMs + (8.5 * 3_600_000.0).toLong(),
            status = "checked_out",
            hoursAdjustedByAdmin = true,
            hoursAdjustedNote = "Corrected missed check-out",
            hoursAdjustedByName = "Super Service Admin",
            hoursAdjustedAtMs = 1_762_985_000_000L
        )
        assertEquals(8.5, editedLog.workedHours(), 0.001)
        assertTrue(editedLog.hoursAdjustedByAdmin)

        val summaries = ReportExporter.computeAttendanceSummaries(listOf(editedLog))
        assertEquals(1, summaries.size)
        assertEquals(8.5, summaries.first().totalHoursWorked, 0.001)
        assertEquals(1, summaries.first().totalDutyDays)

        val profile = com.example.data.model.StaffSalaryProfile(
            staffUid = "staff_1",
            staffName = "Rahul Sen",
            basicSalary = 15000.0,
            monthlySalary = 30000.0,
            epfPercent = 12.0,
            esiPercent = 3.25,
            pTaxAmount = 130.0
        )
        val slip = OperationsHelpers.computeStaffPayslip(
            profile = profile,
            attendanceLogs = listOf(editedLog),
            monthKey = "2026-11",
            includeSundays = false
        )
        // 8.5h / 8.5 = 1.00 working day (A); B = 30000 / 30 = 1000; C = 1000.0
        assertEquals(8.5, slip.totalWorkingHours, 0.001)
        assertEquals(1.0, slip.workingDaysEquivalentA, 0.001)
        assertEquals(1000.0, slip.grossSalaryC, 0.001)
    }

    @Test
    fun istTimeHelper_alwaysFormatsInAsiaKolkataRegardlessOfDeviceTimezone() {
        val originalTz = java.util.TimeZone.getDefault()
        try {
            java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("America/Los_Angeles"))

            // 2026-11-12T20:15:30Z -> Pacific is 12:15:30 PM on Nov 12,
            // IST (UTC+05:30) is 01:45:30 AM on Nov 13.
            val utcCal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
                set(2026, java.util.Calendar.NOVEMBER, 12, 20, 15, 30)
                set(java.util.Calendar.MILLISECOND, 0)
            }
            val sampleMs = utcCal.timeInMillis

            assertEquals("2026-11-13", IstTimeHelper.formatDateKeyIst(sampleMs))
            assertEquals("2026-11", IstTimeHelper.formatMonthKeyIst(sampleMs))
            assertEquals("01:45:30 AM IST", IstTimeHelper.formatTimeSecondsIst(sampleMs))
            assertEquals("01:45 AM IST", IstTimeHelper.formatTimeShortIst(sampleMs))
            assertEquals("01:45", IstTimeHelper.formatTime24Ist(sampleMs))

            val editedInMs = IstTimeHelper.buildTimestampOnSameIstDate(sampleMs, 9, 30)
            assertEquals("2026-11-13", IstTimeHelper.formatDateKeyIst(editedInMs))
            assertEquals("09:30:00 AM IST", IstTimeHelper.formatTimeSecondsIst(editedInMs))
            assertEquals("09:30", IstTimeHelper.formatTime24Ist(editedInMs))

            assertEquals("08h 30m 05s", IstTimeHelper.formatElapsedDuration(0L, ((8 * 3600) + (30 * 60) + 5) * 1000L))
            assertEquals("Lat: 22.57260, Lng: 88.36390", IstTimeHelper.formatLatLng(22.5726, 88.3639))
        } finally {
            java.util.TimeZone.setDefault(originalTz)
        }
    }

    @Test
    fun internetTimeHelper_parsesHttpDateAndCloudflareTraceAndAdvancesElapsed() {
        val httpDateMs = InternetTimeHelper.parseHttpDateMillis("Sun, 29 Nov 2026 09:00:00 GMT")
        assertTrue(httpDateMs != null && httpDateMs > 1_700_000_000_000L)
        assertEquals("2026-11-29", IstTimeHelper.formatDateKeyIst(httpDateMs!!))
        assertEquals("02:30:00 PM IST", IstTimeHelper.formatTimeSecondsIst(httpDateMs))

        assertNull(InternetTimeHelper.parseHttpDateMillis(null))
        assertNull(InternetTimeHelper.parseHttpDateMillis("not-a-date"))

        val cfTrace = """
            fl=21f123
            h=1.1.1.1
            ts=1795942800.250
            visit_scheme=https
        """.trimIndent()
        val cfMs = InternetTimeHelper.parseCloudflareTraceMillis(cfTrace)
        assertEquals(1795942800250L, cfMs)
        assertNull(InternetTimeHelper.parseCloudflareTraceMillis("ts=invalid"))
        assertNull(InternetTimeHelper.parseCloudflareTraceMillis(null))

        val snapshot = VerifiedInternetTime(
            internetTimeMs = httpDateMs,
            elapsedRealtimeAtSyncMs = 10_000L,
            sourceEndpoint = "clients3.google.com"
        )
        assertEquals(httpDateMs + 5_000L, snapshot.currentVerifiedMs(nowElapsedMs = 15_000L))
        // Guard against clock/elapsed regression returning earlier than sync time
        assertEquals(httpDateMs, snapshot.currentVerifiedMs(nowElapsedMs = 9_000L))
    }

    @Test
    fun standardDutyRule_isEightAndHalfHoursWithThirtyMinuteRecess() {
        assertEquals(8.5, CompanyInfo.STANDARD_DUTY_HOURS, 0.0001)
        assertEquals(8.0, CompanyInfo.NET_DUTY_HOURS, 0.0001)
        assertEquals(30, CompanyInfo.RECESS_TIFFIN_MINUTES)
    }

    @Test
    fun contractHelpers_computeOneMonthReminderAndLiveOutstandingInvoices() {
        // Standard month & end-of-month clamping (including leap year Feb 2024 vs non-leap Feb 2026)
        assertEquals("2026-10-15", OperationsHelpers.computeOneMonthBeforeDateKey("2026-11-15"))
        assertEquals("2026-02-28", OperationsHelpers.computeOneMonthBeforeDateKey("2026-03-31"))
        assertEquals("2024-02-29", OperationsHelpers.computeOneMonthBeforeDateKey("2024-03-31"))
        assertEquals("", OperationsHelpers.computeOneMonthBeforeDateKey("bad-date"))

        val contract = ContractRecord(
            id = "con_1",
            contractNumber = "SS-CON-2026-001",
            title = "Annual Facility & Recovery Retainer",
            status = "active",
            linkedClientUid = "client_u1",
            buyerName = "Bengal Metro Towers",
            startDate = "2026-01-01",
            endDate = "2026-12-31",
            reminderDaysBefore = 30,
            reminderEnabled = true,
            contractValueInr = 240000.0,
            billingCycle = "monthly",
            linkedInvoiceIds = listOf("inv_explicit")
        )

        val invoices = listOf(
            // Matched by clientUid
            Invoice(
                id = "inv_uid",
                invoiceNumber = "INV-101",
                clientUid = "client_u1",
                clientName = "Bengal Metro Towers",
                totalAmount = 60000.0,
                paidAmount = 40000.0,
                dueDate = "2026-11-20",
                status = "partial"
            ),
            // Matched by case-insensitive buyerName
            Invoice(
                id = "inv_name",
                invoiceNumber = "INV-102",
                clientUid = "",
                clientName = "bengal metro towers",
                totalAmount = 50000.0,
                paidAmount = 50000.0,
                dueDate = "2026-10-15",
                status = "paid"
            ),
            // Matched by explicit linkedInvoiceIds
            Invoice(
                id = "inv_explicit",
                invoiceNumber = "INV-103",
                clientUid = "other_uid",
                clientName = "Subsidiary Entity",
                totalAmount = 30000.0,
                paidAmount = 0.0,
                dueDate = "2026-12-10",
                status = "unpaid"
            ),
            // Unrelated invoice must NOT be included
            Invoice(
                id = "inv_unrelated",
                invoiceNumber = "INV-999",
                clientUid = "client_u2",
                clientName = "Other Client Pvt Ltd",
                totalAmount = 95000.0,
                paidAmount = 0.0,
                dueDate = "2026-11-10",
                status = "unpaid"
            )
        )

        // Before 1-month window (Nov 29 < Nov 30)
        val beforeWindow = OperationsHelpers.computeContractSummary(contract, invoices, todayIso = "2026-11-29")
        assertEquals("2026-11-30", beforeWindow.reminderStartDateKey)
        assertEquals(32L, beforeWindow.daysUntilEnd)
        assertFalse(beforeWindow.isExpiringWithinOneMonth)
        assertFalse(beforeWindow.isExpired)

        // Inside 1-month window (Dec 01 >= Nov 30 and <= Dec 31)
        val insideWindow = OperationsHelpers.computeContractSummary(contract, invoices, todayIso = "2026-12-01")
        assertTrue(insideWindow.isExpiringWithinOneMonth)
        assertFalse(insideWindow.isExpired)
        assertEquals(30L, insideWindow.daysUntilEnd)
        assertEquals(3, insideWindow.matchedInvoices.size)
        assertEquals(140000.0, insideWindow.totalBilledInr, 0.01)
        assertEquals(90000.0, insideWindow.totalPaidInr, 0.01)
        assertEquals(50000.0, insideWindow.outstandingInr, 0.01)
        assertEquals(2, insideWindow.openOutstandingCount)
        assertEquals(1, insideWindow.overdueInvoiceCount) // INV-101 due 2026-11-20 < 2026-12-01
        assertEquals(100000.0, insideWindow.unbilledContractValueInr, 0.01)

        // Past end date
        val pastEnd = OperationsHelpers.computeContractSummary(contract, invoices, todayIso = "2027-01-02")
        assertFalse(pastEnd.isExpiringWithinOneMonth)
        assertTrue(pastEnd.isExpired)
        assertEquals(-2L, pastEnd.daysUntilEnd)

        // Disabled reminder suppresses 1-month alert even inside window
        val disabledReminder = OperationsHelpers.computeContractSummary(
            contract.copy(reminderEnabled = false),
            invoices,
            todayIso = "2026-12-01"
        )
        assertFalse(disabledReminder.isExpiringWithinOneMonth)
    }

    @Test
    fun attendanceAlerts_routeToStaffAndAreAllowedForAdminOnly() {
        val adminUid = "admin_u1"
        val staffUid = "staff_u1"
        val guestUid = "guest_u1"
        val checkInAlertForAdmin = com.example.data.model.AppNotification(
            id = "att_in_admin",
            recipientUid = adminUid,
            title = "Attendance Checked In: Rahul Sen",
            body = "Rahul Sen Checked In at 09:05:00 AM IST",
            type = "attendance_alert",
            isRead = false,
            relatedId = "log_1"
        )
        val checkInAlertForStaff = checkInAlertForAdmin.copy(id = "att_in_staff", recipientUid = staffUid)
        val checkInAlertForGuest = checkInAlertForAdmin.copy(id = "att_in_guest", recipientUid = guestUid)

        assertTrue(
            com.example.util.NotificationScopeHelper.isPersonalNotificationAllowedForPortal(
                notification = checkInAlertForAdmin,
                currentUserId = adminUid,
                isGuestPortal = false,
                isAdminUser = true
            )
        )
        assertFalse(
            com.example.util.NotificationScopeHelper.isPersonalNotificationAllowedForPortal(
                notification = checkInAlertForStaff,
                currentUserId = staffUid,
                isGuestPortal = false,
                isAdminUser = false
            )
        )
        assertFalse(
            com.example.util.NotificationScopeHelper.isPersonalNotificationAllowedForPortal(
                notification = checkInAlertForGuest,
                currentUserId = guestUid,
                isGuestPortal = true,
                isAdminUser = false
            )
        )
        assertEquals(
            NotificationAlertHelper.ROUTE_STAFF,
            NotificationAlertHelper.targetRouteForNotificationType("attendance_alert")
        )
    }
}



