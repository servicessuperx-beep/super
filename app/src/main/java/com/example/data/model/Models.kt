package com.example.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp

object CompanyInfo {
    const val NAME = "Super Service"
    const val TAGLINE = "Debt & Facility Management"
    const val ADDRESS = "2/H/26, Bipra Das Street, Kolkata-700009"
    const val GSTIN = "19GOAPS4314R1Z7"
    const val MOBILE = "6290242480"
    const val ADMIN_EMAIL = "superservice.kolkata@gmail.com"
    const val RECYCLE_BIN_RETENTION_DAYS = 60
    const val RECYCLE_BIN_RETENTION_MS = 60L * 24L * 60L * 60L * 1000L
    const val STANDARD_DUTY_HOURS = 8.5
    const val NET_DUTY_HOURS = 8.0
    const val RECESS_TIFFIN_HOURS = 0.5
    const val RECESS_TIFFIN_MINUTES = 30
    const val BANK_NAME = "SBI"
    const val BANK_ACCOUNT_NO = "38375173941"
    const val BANK_IFSC = "SBIN0006788"
    const val BANK_HOLDER_NAME = "Super Service"
    const val PAYMENT_MODES_NOTE = "NEFT / RTGS / Bank QR Code"
}

object StaffPermission {
    const val MANAGE_BOOKINGS = "manage_bookings"
    const val MANAGE_REQUESTS = "manage_requests"
    const val MANAGE_TASKS = "manage_tasks"
    const val MANAGE_DEBT = "manage_debt"
    const val MANAGE_BILLING = "manage_billing"
    const val CLIENT_COMMS = "client_comms"
    const val VIEW_ANALYTICS = "view_analytics"

    val ALL = listOf(
        MANAGE_BOOKINGS to "Manage Bookings & Slots",
        MANAGE_REQUESTS to "Handle Service Requests",
        MANAGE_TASKS to "Task & Calendar Access",
        MANAGE_DEBT to "Debt Recovery Cases",
        MANAGE_BILLING to "Billing & Payment Desk",
        CLIENT_COMMS to "Client Communication",
        VIEW_ANALYTICS to "Reports & Analytics"
    )
}

enum class PortalMode {
    ADMIN,
    STAFF,
    GUEST_USER;

    fun displayTitle(): String = when (this) {
        ADMIN -> "Admin"
        STAFF -> "Staff"
        GUEST_USER -> "Guest User"
    }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@IgnoreExtraProperties
data class ServiceItem(
    @DocumentId val id: String = "",
    val title: String = "",
    val category: String = "debt_management",
    val subCategoryId: String = "",
    val subCategoryName: String = "",
    val description: String = "",
    val estimatedDuration: String = "",
    val priceInr: Double = 0.0,
    val pricingUnit: String = "",
    @get:PropertyName("isAvailable")
    @field:PropertyName("isAvailable")
    val isAvailable: Boolean = true,
    val availableSlots: List<String> = emptyList(),
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class ServiceSubCategory(
    @DocumentId val id: String = "",
    val name: String = "",
    val parentCategory: String = "facility_management",
    val description: String = "",
    @get:PropertyName("isActive")
    @field:PropertyName("isActive")
    val isActive: Boolean = true,
    val displayOrder: Int = 0,
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class StaffMember(
    @DocumentId val id: String = "",
    val uid: String = "",
    val fullName: String = "",
    val email: String = "",
    val phone: String = "",
    val roleTitle: String = "",
    val department: String = "Debt Management",
    val status: String = "pending",
    val permissions: List<String> = emptyList(),
    val approvedByUid: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class AdminMfaConfig(
    @DocumentId val id: String = "",
    val adminUid: String = "",
    val adminEmail: String = "",
    val totpSecretBase32: String = "",
    val pinHashSha256: String = "",
    val biometricEnabled: Boolean = false,
    val mfaEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class Booking(
    @DocumentId val id: String = "",
    val clientUid: String = "",
    val clientName: String = "",
    val clientEmail: String = "",
    val clientPhone: String = "",
    val serviceId: String = "",
    val serviceTitle: String = "",
    val category: String = "facility_management",
    val scheduledDate: String = "",
    val scheduledSlot: String = "",
    val address: String = "",
    val notes: String = "",
    val estimatedAmount: Double = 0.0,
    val status: String = "pending",
    val assignedStaffUid: String? = null,
    val assignedStaffName: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class ServiceRequest(
    @DocumentId val id: String = "",
    val requesterUid: String = "",
    val requesterName: String = "",
    val requesterPhone: String = "",
    val requesterEmail: String = "",
    val requesterRole: String = "guest",
    val requestType: String = "facility_maintenance",
    val subject: String = "",
    val description: String = "",
    val location: String = "",
    val priority: String = "normal",
    val status: String = "new",
    val assignedStaffUid: String? = null,
    val assignedStaffName: String? = null,
    val staffRemarks: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class AttendanceLog(
    @DocumentId val id: String = "",
    val staffUid: String = "",
    val staffName: String = "",
    val roleTitle: String = "",
    val dateKey: String = "",
    val monthKey: String = "",
    val checkInTimeMs: Long = 0L,
    val checkOutTimeMs: Long? = null,
    val checkInLat: Double = 0.0,
    val checkInLng: Double = 0.0,
    val checkInAddress: String = "",
    val checkOutLat: Double? = null,
    val checkOutLng: Double? = null,
    val checkOutAddress: String? = null,
    val status: String = "checked_in",
    val workSummary: String = "",
    val adminRemarks: String = "",
    val remarkCategory: String = "",
    val remarkUpdatedByName: String = "",
    val remarkUpdatedAtMs: Long = 0L,
    val hoursAdjustedByAdmin: Boolean = false,
    val hoursAdjustedNote: String = "",
    val hoursAdjustedByName: String = "",
    val hoursAdjustedAtMs: Long = 0L,
    val checkInTimeSource: String = "",
    val checkOutTimeSource: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun hasAdminRemark(): Boolean = adminRemarks.isNotBlank() || remarkCategory.isNotBlank()
    fun isFalseAttendanceFlagged(): Boolean = remarkCategory == "false_attendance"
    fun workedHours(): Double = checkOutTimeMs?.let {
        (it - checkInTimeMs).coerceAtLeast(0L) / 3_600_000.0
    } ?: 0.0
}

@IgnoreExtraProperties
data class DebtCase(
    @DocumentId val id: String = "",
    val caseNumber: String = "",
    val clientUid: String = "",
    val clientName: String = "",
    val debtorName: String = "",
    val debtorPhone: String = "",
    val debtorAddress: String = "",
    val principalAmount: Double = 0.0,
    val recoveredAmount: Double = 0.0,
    val stage: String = "assigned",
    val dueDate: String = "",
    val assignedStaffUid: String = "",
    val assignedStaffName: String = "",
    val lastFollowUpNote: String = "",
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class OperationalTask(
    @DocumentId val id: String = "",
    val title: String = "",
    val description: String = "",
    val category: String = "debt_recovery",
    val priority: String = "medium",
    val dueDate: String = "",
    val dueTime: String = "",
    val assignedStaffUid: String = "",
    val assignedStaffName: String = "",
    val createdByUid: String = "",
    val relatedBookingId: String = "",
    val status: String = "todo",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class Invoice(
    @DocumentId val id: String = "",
    val invoiceNumber: String = "",
    val clientUid: String = "",
    val clientName: String = "",
    val clientEmail: String = "",
    val clientGstin: String = "",
    val companyGstin: String = CompanyInfo.GSTIN,
    val serviceTitle: String = "",
    val subtotal: Double = 0.0,
    val gstRate: Double = 18.0,
    val gstAmount: Double = 0.0,
    val totalAmount: Double = 0.0,
    val dueDate: String = "",
    val status: String = "unpaid",
    val paidAmount: Double = 0.0,
    val paymentMethod: String = "",
    val transactionRef: String = "",
    val paidAtMs: Long? = null,
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class ClientMessage(
    @DocumentId val id: String = "",
    val clientUid: String = "",
    val clientName: String = "",
    val senderUid: String = "",
    val senderName: String = "",
    val senderRole: String = "client",
    val subject: String = "",
    val message: String = "",
    val projectRef: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val recipientUid: String = "",
    val title: String = "",
    val body: String = "",
    val type: String = "booking_update",
    @get:PropertyName("isRead")
    @field:PropertyName("isRead")
    val isRead: Boolean = false,
    val relatedId: String = "",
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    val isBroadcast: Boolean = false,
    val targetAudience: String = ""
)

@IgnoreExtraProperties
data class ClientFeedback(
    @DocumentId val id: String = "",
    val clientUid: String = "",
    val clientName: String = "",
    val serviceTitle: String = "",
    val department: String = "Facility Management",
    val rating: Int = 5,
    val comment: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@IgnoreExtraProperties
data class ClientProfile(
    @DocumentId val id: String = "",
    val clientName: String = "",
    val contactPerson: String = "",
    val email: String = "",
    val phone: String = "",
    val gstin: String = "",
    val address: String = "",
    val serviceScope: String = "both",
    val status: String = "active",
    val notes: String = "",
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class Department(
    @DocumentId val id: String = "",
    val name: String = "",
    val code: String = "",
    val headName: String = "",
    val description: String = "",
    @get:PropertyName("isActive")
    @field:PropertyName("isActive")
    val isActive: Boolean = true,
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class WorkContact(
    @DocumentId val id: String = "",
    val uid: String = "",
    val displayName: String = "",
    val email: String = "",
    val phone: String = "",
    val role: String = "client",
    val roleTitle: String = "",
    val department: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class InternalMessage(
    @DocumentId val id: String = "",
    val conversationId: String = "",
    val participantUids: List<String> = emptyList(),
    val senderUid: String = "",
    val senderName: String = "",
    val senderRole: String = "staff",
    val recipientUid: String = "",
    val recipientName: String = "",
    val recipientRole: String = "staff",
    val body: String = "",
    val messageType: String = "text",
    @get:PropertyName("isRead")
    @field:PropertyName("isRead")
    val isRead: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@IgnoreExtraProperties
data class RecycleBinItem(
    @DocumentId val id: String = "",
    val entityType: String = "",
    val originalCollection: String = "",
    val originalDocId: String = "",
    val displayTitle: String = "",
    val displaySubtitle: String = "",
    val payloadJson: String = "{}",
    val deletedByUid: String = "",
    val deletedByEmail: String = "",
    val deletedAtMs: Long = 0L,
    val expiresAtMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@IgnoreExtraProperties
data class CompanyProfile(
    @DocumentId val id: String = "primary",
    val companyName: String = CompanyInfo.NAME,
    val tagline: String = CompanyInfo.TAGLINE,
    val registeredOffice: String = CompanyInfo.ADDRESS,
    val gstin: String = CompanyInfo.GSTIN,
    val mobile: String = CompanyInfo.MOBILE,
    val email: String = CompanyInfo.ADMIN_EMAIL,
    val bankName: String = CompanyInfo.BANK_NAME,
    val accountNumber: String = CompanyInfo.BANK_ACCOUNT_NO,
    val ifscCode: String = CompanyInfo.BANK_IFSC,
    val accountHolderName: String = CompanyInfo.BANK_HOLDER_NAME,
    val upiId: String = "",
    val paymentModesNote: String = CompanyInfo.PAYMENT_MODES_NOTE,
    val updatedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun buildBankQrUri(amountInr: Double? = null, note: String = "Super Service Payment"): String {
        val payeeAddr = upiId.trim().ifBlank { "${accountNumber.trim()}@${ifscCode.trim().uppercase()}.ifsc.npci" }
        val encodedName = java.net.URLEncoder.encode(accountHolderName.ifBlank { companyName }, "UTF-8")
        val encodedNote = java.net.URLEncoder.encode(note, "UTF-8")
        val amtPart = if (amountInr != null && amountInr > 0.0) "&am=${"%.2f".format(java.util.Locale.US, amountInr)}" else ""
        return "upi://pay?pa=$payeeAddr&pn=$encodedName&tn=$encodedNote$amtPart&cu=INR"
    }
}

@IgnoreExtraProperties
data class AppReleaseConfig(
    @DocumentId val id: String = "release",
    val latestVersionCode: Int = 1,
    val latestVersionName: String = "1.0",
    val featureTitle: String = "Super Service Latest Release",
    val releaseNotes: String = "Core debt & facility management modules active.",
    val updateUrl: String = "",
    val appShareUrl: String = "",
    @get:PropertyName("isMandatory")
    @field:PropertyName("isMandatory")
    val isMandatory: Boolean = false,
    val publishedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun hasAvailableUpdate(installedVersionCode: Int): Boolean = latestVersionCode > installedVersionCode

    /**
     * Any published version higher than the installed build is compulsory for all users
     * before continuing to run the app.
     */
    fun requiresCompulsoryUpdate(installedVersionCode: Int): Boolean = hasAvailableUpdate(installedVersionCode)
}

@IgnoreExtraProperties
data class TaskFollowUp(
    @DocumentId val id: String = "",
    val taskId: String = "",
    val taskTitle: String = "",
    val followUpDate: String = "",
    val nextFollowUpDate: String = "",
    val status: String = "in_progress",
    val remarks: String = "",
    val staffUid: String = "",
    val staffName: String = "",
    val contactPhone: String = "",
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class OfficialDocument(
    @DocumentId val id: String = "",
    val docNumber: String = "",
    val docType: String = "letter",
    val recipientName: String = "",
    val recipientEmail: String = "",
    val recipientPhone: String = "",
    val recipientAddress: String = "",
    val subject: String = "",
    val bodyContent: String = "",
    val amountInr: Double = 0.0,
    val includeBankDetails: Boolean = true,
    val includeSeal: Boolean = true,
    val referenceImageMode: String = "both", // "one", "two", "both", "none"
    val stampSizePercent: Int = 100, // 50..160
    val issueDate: String = "",
    val validUntil: String = "",
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class ExpenditureEntry(
    @DocumentId val id: String = "",
    val expenseHead: String = "", // Head / Subject / Title
    val purpose: String = "",
    val category: String = "Operations",
    val expenseDate: String = "", // YYYY-MM-DD
    val monthKey: String = "",    // YYYY-MM
    val amountInr: Double = 0.0,
    val paymentMode: String = "Cash",
    val notes: String = "",
    val createdByUid: String = "",
    val createdByRole: String = "admin", // "admin" or "staff"
    val createdByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedHead(): String = expenseHead.trim().ifBlank { category.trim().ifBlank { "General Expense" } }
}

@IgnoreExtraProperties
data class ServiceSuggestion(
    @DocumentId val id: String = "",
    val requesterUid: String = "",
    val requesterName: String = "",
    val requesterEmail: String = "",
    val requesterPhone: String = "",
    val requesterRole: String = "guest", // "guest" or "client"
    val suggestedTitle: String = "",
    val category: String = "facility_management", // "debt_management" or "facility_management"
    val description: String = "",
    val expectedBudgetInr: Double = 0.0,
    val preferredUnit: String = "per visit",
    val status: String = "pending", // "pending", "approved", "declined"
    val adminNotes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class AdminCalendarNote(
    @DocumentId val id: String = "",
    val dateKey: String = "",        // "yyyy-MM-dd"
    val noteType: String = "daily_note", // "meeting" or "daily_note"
    val title: String = "",
    val content: String = "",
    val meetingTime: String = "",
    val participants: String = "",
    val location: String = "",
    val priority: String = "normal", // "low", "normal", "high", "urgent"
    val createdByUid: String = "",
    val updatedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)


@IgnoreExtraProperties
data class BroadcastNotification(
    @DocumentId val id: String = "",
    val title: String = "",
    val body: String = "",
    val targetAudience: String = "all", // "staff", "client", "guest", "all"
    val createdByUid: String = "",
    val createdByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@IgnoreExtraProperties
data class BroadcastReceipt(
    @DocumentId val id: String = "",
    @get:PropertyName("isRead")
    @field:PropertyName("isRead")
    val isRead: Boolean = false,
    @get:PropertyName("isRemoved")
    @field:PropertyName("isRemoved")
    val isRemoved: Boolean = false,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class StaffSalaryProfile(
    @DocumentId val id: String = "",
    val staffUid: String = "",
    val staffName: String = "",
    val roleTitle: String = "",
    val department: String = "",
    val uanNumber: String = "",
    val ipNumber: String = "",
    val basicSalary: Double = 0.0,
    val allowanceAmount: Double = 0.0,
    val monthlySalary: Double = 0.0,
    val epfPercent: Double = 12.0,
    val esiPercent: Double = 3.25,
    val pTaxAmount: Double = 130.0,
    val otherDeduction: Double = 0.0,
    val otherDeductionNote: String = "",
    val createdByUid: String = "",
    val updatedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun effectiveMonthlySalary(): Double =
        if (monthlySalary > 0.0) monthlySalary else (basicSalary + allowanceAmount).coerceAtLeast(0.0)
}

@IgnoreExtraProperties
data class PaidHoliday(
    @DocumentId val id: String = "",
    val dateKey: String = "",       // "yyyy-MM-dd"
    val monthKey: String = "",      // "yyyy-MM"
    val title: String = "",         // e.g., "Republic Day", "Sunday Weekly Off"
    val holidayType: String = "national_holiday", // "sunday", "national_holiday", "company_holiday", "working_sunday"
    val paidHours: Double = CompanyInfo.STANDARD_DUTY_HOURS, // 8.5 hours = 1 working day
    val notes: String = "",
    val createdByUid: String = "",
    val updatedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun isExcludedSunday(): Boolean = holidayType == "working_sunday"
    fun workingDaysEquivalent(): Double = if (isExcludedSunday()) 0.0 else (paidHours.coerceAtLeast(0.0) / CompanyInfo.STANDARD_DUTY_HOURS)
}

@IgnoreExtraProperties
data class StockItem(
    @DocumentId val id: String = "",
    val dateKey: String = "",          // "yyyy-MM-dd"
    val monthKey: String = "",         // "yyyy-MM"
    val itemName: String = "",
    val quantity: Double = 0.0,        // Current remaining stock count
    val initialQuantity: Double = 0.0, // Opening / initial quantity recorded
    val usedQuantity: Double = 0.0,    // Cumulative quantity used by staff/admin
    val price: Double = 0.0,           // Unit price in INR
    val remarks: String = "",
    val assignedStaffUid: String = "", // Optional specific staff assignment (empty = any approved staff)
    val assignedStaffName: String = "",
    val lastUsedByUid: String = "",
    val lastUsedByName: String = "",
    val lastUsedAtMs: Long = 0L,
    val createdByUid: String = "",
    val createdByName: String = "",
    val updatedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun totalRemainingValue(): Double = quantity.coerceAtLeast(0.0) * price.coerceAtLeast(0.0)
    fun totalConsumedValue(): Double = usedQuantity.coerceAtLeast(0.0) * price.coerceAtLeast(0.0)
}

@IgnoreExtraProperties
data class StockUsageLog(
    @DocumentId val id: String = "",
    val stockItemId: String = "",
    val itemName: String = "",
    val dateKey: String = "",          // Usage date "yyyy-MM-dd"
    val monthKey: String = "",         // Usage month "yyyy-MM"
    val usedQuantity: Double = 0.0,
    val remainingAfter: Double = 0.0,
    val unitPrice: Double = 0.0,
    val totalValue: Double = 0.0,
    val taskId: String = "",
    val taskTitle: String = "",
    val remarks: String = "",
    val usedByUid: String = "",
    val usedByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class TaskStockDeduction(
    val stockItemId: String,
    val usedQuantity: Double,
    val remarks: String = ""
)

@IgnoreExtraProperties
data class ContractRecord(
    @DocumentId val id: String = "",
    val contractNumber: String = "",
    val title: String = "",
    val serviceScope: String = "both", // "debt_management", "facility_management", "both", "general"
    val description: String = "",
    val status: String = "active",      // "active", "renewed", "expired", "terminated"
    val linkedClientUid: String = "",
    val buyerName: String = "",
    val buyerContactPerson: String = "",
    val buyerPhone: String = "",
    val buyerEmail: String = "",
    val buyerGstin: String = "",
    val buyerAddress: String = "",
    val startDate: String = "",         // "yyyy-MM-dd"
    val endDate: String = "",           // "yyyy-MM-dd"
    val reminderDaysBefore: Int = 30,   // Default 01 month before contract end date
    @get:PropertyName("reminderEnabled")
    @field:PropertyName("reminderEnabled")
    val reminderEnabled: Boolean = true,
    val lastReminderSentDateKey: String = "",
    val contractValueInr: Double = 0.0,
    val billingCycle: String = "monthly", // "monthly", "quarterly", "annual", "milestone", "one_time"
    val securityDepositInr: Double = 0.0,
    val billingNotes: String = "",
    val linkedInvoiceIds: List<String> = emptyList(),
    val createdByUid: String = "",
    val updatedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

