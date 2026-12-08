package com.example.data.repository

import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.AdminCalendarNote
import com.example.data.model.AppReleaseConfig
import com.example.data.model.ClientFeedback
import com.example.data.model.ClientMessage
import com.example.data.model.CompanyInfo
import com.example.data.model.CompanyProfile
import com.example.data.model.ContractRecord
import com.example.data.model.ExpenditureEntry
import com.example.data.model.OfficialDocument
import com.example.data.model.OperationalTask
import com.example.data.model.TaskFollowUp
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AdminDocumentsRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    // --- Company Profile & SBI Bank Details (Signed-in Read, Admin-Only Write) ---
    fun observeCompanyProfile(): Flow<CompanyProfile> = flow {
        val uid = requireUserId()
        val path = "company_profile/primary"
        emitAll(
            db.collection("company_profile").document("primary")
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(CompanyProfile::class.java, ServerTimestampBehavior.ESTIMATE)
                            ?: CompanyProfile()
                    } else {
                        CompanyProfile()
                    }
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fe ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun seedCompanyProfileIfEmpty(): Result<Boolean> = runCatching {
        val uid = requireUserId()
        val docRef = db.collection("company_profile").document("primary")
        val existing = docRef.get().await()
        if (existing.exists()) return@runCatching false
        val payload = mapOf(
            "companyName" to CompanyInfo.NAME,
            "tagline" to CompanyInfo.TAGLINE,
            "registeredOffice" to CompanyInfo.ADDRESS,
            "gstin" to CompanyInfo.GSTIN,
            "mobile" to CompanyInfo.MOBILE,
            "email" to CompanyInfo.ADMIN_EMAIL,
            "bankName" to CompanyInfo.BANK_NAME,
            "accountNumber" to CompanyInfo.BANK_ACCOUNT_NO,
            "ifscCode" to CompanyInfo.BANK_IFSC,
            "accountHolderName" to CompanyInfo.BANK_HOLDER_NAME,
            "upiId" to "",
            "paymentModesNote" to CompanyInfo.PAYMENT_MODES_NOTE,
            "updatedByUid" to uid,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        docRef.set(payload).await()
        true
    }

    suspend fun saveCompanyProfile(profile: CompanyProfile): Result<Unit> = runCatching {
        val uid = requireUserId()
        val docRef = db.collection("company_profile").document("primary")
        val existing = docRef.get().await()
        try {
            if (!existing.exists()) {
                val payload = mapOf(
                    "companyName" to profile.companyName.trim(),
                    "tagline" to profile.tagline.trim(),
                    "registeredOffice" to profile.registeredOffice.trim(),
                    "gstin" to profile.gstin.trim().uppercase(),
                    "mobile" to profile.mobile.trim(),
                    "email" to profile.email.trim(),
                    "bankName" to profile.bankName.trim(),
                    "accountNumber" to profile.accountNumber.trim(),
                    "ifscCode" to profile.ifscCode.trim().uppercase(),
                    "accountHolderName" to profile.accountHolderName.trim(),
                    "upiId" to profile.upiId.trim(),
                    "paymentModesNote" to profile.paymentModesNote.trim(),
                    "updatedByUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                val updates = mapOf(
                    "companyName" to profile.companyName.trim(),
                    "tagline" to profile.tagline.trim(),
                    "registeredOffice" to profile.registeredOffice.trim(),
                    "gstin" to profile.gstin.trim().uppercase(),
                    "mobile" to profile.mobile.trim(),
                    "email" to profile.email.trim(),
                    "bankName" to profile.bankName.trim(),
                    "accountNumber" to profile.accountNumber.trim(),
                    "ifscCode" to profile.ifscCode.trim().uppercase(),
                    "accountHolderName" to profile.accountHolderName.trim(),
                    "upiId" to profile.upiId.trim(),
                    "paymentModesNote" to profile.paymentModesNote.trim(),
                    "updatedByUid" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updates).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            throw e
        }
    }

    // --- App Release & Feature Update Bulletin ---
    fun observeAppReleaseConfig(): Flow<AppReleaseConfig> = flow {
        val uid = requireUserId()
        val path = "app_config/release"
        emitAll(
            db.collection("app_config").document("release")
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(AppReleaseConfig::class.java, ServerTimestampBehavior.ESTIMATE)
                            ?: AppReleaseConfig()
                    } else {
                        AppReleaseConfig()
                    }
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fe ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun publishAppReleaseConfig(config: AppReleaseConfig): Result<Unit> = runCatching {
        val uid = requireUserId()
        val docRef = db.collection("app_config").document("release")
        val existing = docRef.get().await()
        val cleanShareUrl = config.appShareUrl.trim().take(500)
        try {
            if (!existing.exists()) {
                val payload = mapOf(
                    "latestVersionCode" to config.latestVersionCode,
                    "latestVersionName" to config.latestVersionName.trim(),
                    "featureTitle" to config.featureTitle.trim(),
                    "releaseNotes" to config.releaseNotes.trim(),
                    "updateUrl" to config.updateUrl.trim(),
                    "appShareUrl" to cleanShareUrl,
                    "isMandatory" to config.isMandatory,
                    "publishedByUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                val resolvedShareUrl = cleanShareUrl.ifBlank {
                    existing.getString("appShareUrl")?.trim().orEmpty().take(500)
                }
                val updates = mapOf(
                    "latestVersionCode" to config.latestVersionCode,
                    "latestVersionName" to config.latestVersionName.trim(),
                    "featureTitle" to config.featureTitle.trim(),
                    "releaseNotes" to config.releaseNotes.trim(),
                    "updateUrl" to config.updateUrl.trim(),
                    "appShareUrl" to resolvedShareUrl,
                    "isMandatory" to config.isMandatory,
                    "publishedByUid" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updates).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            throw e
        }
    }

    suspend fun saveAppShareUrl(shareUrl: String): Result<Unit> = runCatching {
        val uid = requireUserId()
        val cleanUrl = shareUrl.trim().take(500)
        val docRef = db.collection("app_config").document("release")
        val existing = docRef.get().await()
        try {
            if (!existing.exists()) {
                val defaults = AppReleaseConfig(appShareUrl = cleanUrl)
                val payload = mapOf(
                    "latestVersionCode" to defaults.latestVersionCode,
                    "latestVersionName" to defaults.latestVersionName,
                    "featureTitle" to defaults.featureTitle,
                    "releaseNotes" to defaults.releaseNotes,
                    "updateUrl" to defaults.updateUrl,
                    "appShareUrl" to cleanUrl,
                    "isMandatory" to defaults.isMandatory,
                    "publishedByUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                docRef.update(
                    mapOf(
                        "appShareUrl" to cleanUrl,
                        "publishedByUid" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            throw e
        }
    }

    // --- Work & Task Follow-Up Directory ---
    fun observeTaskFollowUps(): Flow<List<TaskFollowUp>> = flow {
        val uid = requireUserId()
        val path = "task_follow_ups"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snap ->
                    snap.toObjects(TaskFollowUp::class.java, ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.followUpDate }
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createTaskFollowUp(followUp: TaskFollowUp): Result<String> = runCatching {
        val uid = requireUserId()
        val docRef = db.collection("task_follow_ups").document()
        val payload = mapOf(
            "taskId" to followUp.taskId,
            "taskTitle" to followUp.taskTitle.trim(),
            "followUpDate" to followUp.followUpDate.trim(),
            "nextFollowUpDate" to followUp.nextFollowUpDate.trim(),
            "status" to followUp.status,
            "remarks" to followUp.remarks.trim(),
            "staffUid" to followUp.staffUid,
            "staffName" to followUp.staffName.trim(),
            "contactPhone" to followUp.contactPhone.trim(),
            "createdByUid" to uid,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        try {
            docRef.set(payload).await()
            docRef.id
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            throw e
        }
    }

    suspend fun updateTaskFollowUp(followUp: TaskFollowUp): Result<Unit> = runCatching {
        requireUserId()
        require(followUp.id.isNotBlank()) { "Follow-up ID must not be blank" }
        val docRef = db.collection("task_follow_ups").document(followUp.id)
        val updates = mapOf(
            "followUpDate" to followUp.followUpDate.trim(),
            "nextFollowUpDate" to followUp.nextFollowUpDate.trim(),
            "status" to followUp.status,
            "remarks" to followUp.remarks.trim(),
            "staffUid" to followUp.staffUid,
            "staffName" to followUp.staffName.trim(),
            "contactPhone" to followUp.contactPhone.trim(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        try {
            docRef.update(updates).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            throw e
        }
    }

    /**
     * Automatically shifts pending ("todo"/"pending") or "in_progress" tasks into the
     * Work & Task Follow-Up Directory, and closes auto-created follow-ups when completed.
     */
    suspend fun upsertAutoFollowUpForTask(
        taskId: String,
        task: OperationalTask,
        contactPhone: String = ""
    ): Result<Unit> = runCatching {
        val uid = requireUserId()
        if (taskId.isBlank()) return@runCatching
        val safeDocId = "auto_task_${taskId.take(100)}"
        val docRef = db.collection("task_follow_ups").document(safeDocId)
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val mappedStatus = when (task.status) {
            "in_progress" -> "in_progress"
            "completed" -> "closed"
            else -> "pending"
        }
        val followDate = if (task.dueDate.trim().length == 10) task.dueDate.trim() else today
        val title = task.title.trim().ifBlank { "Operational Task" }.take(140)
        val defaultRemarks = if (task.description.isNotBlank()) {
            "Auto-shifted from Task (${task.priority.uppercase(Locale.US)}): ${task.description.trim()}".take(700)
        } else {
            "Auto-shifted ${task.status.replace("_", " ")} task due $followDate (${task.dueTime}).".take(700)
        }

        try {
            val snap = docRef.get().await()
            if (!snap.exists()) {
                if (mappedStatus == "closed") return@runCatching
                val payload = mapOf(
                    "taskId" to taskId,
                    "taskTitle" to title,
                    "followUpDate" to followDate,
                    "nextFollowUpDate" to followDate,
                    "status" to mappedStatus,
                    "remarks" to defaultRemarks,
                    "staffUid" to task.assignedStaffUid,
                    "staffName" to task.assignedStaffName.trim(),
                    "contactPhone" to contactPhone.trim().take(20),
                    "createdByUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                val existingStatus = snap.getString("status") ?: "pending"
                if (existingStatus != mappedStatus) {
                    docRef.update(
                        mapOf(
                            "followUpDate" to followDate,
                            "nextFollowUpDate" to followDate,
                            "status" to mappedStatus,
                            "remarks" to (snap.getString("remarks") ?: defaultRemarks),
                            "staffUid" to task.assignedStaffUid,
                            "staffName" to task.assignedStaffName.trim(),
                            "contactPhone" to (snap.getString("contactPhone")?.ifBlank { contactPhone.trim() } ?: contactPhone.trim()).take(20),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            throw e
        }
    }

    // --- Official Letters, Notices & Quotations (Admin Only) ---
    fun observeOfficialDocuments(): Flow<List<OfficialDocument>> = flow {
        val uid = requireUserId()
        val path = "official_documents"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snap ->
                    snap.toObjects(OfficialDocument::class.java, ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createOfficialDocument(doc: OfficialDocument): Result<String> = runCatching {
        val uid = requireUserId()
        val docRef = db.collection("official_documents").document()
        val payload = mapOf(
            "docNumber" to doc.docNumber.trim(),
            "docType" to doc.docType,
            "recipientName" to doc.recipientName.trim(),
            "recipientEmail" to doc.recipientEmail.trim(),
            "recipientPhone" to doc.recipientPhone.trim(),
            "recipientAddress" to doc.recipientAddress.trim(),
            "subject" to doc.subject.trim(),
            "bodyContent" to doc.bodyContent.trim(),
            "amountInr" to doc.amountInr,
            "includeBankDetails" to doc.includeBankDetails,
            "includeSeal" to doc.includeSeal,
            "referenceImageMode" to doc.referenceImageMode,
            "stampSizePercent" to doc.stampSizePercent.coerceIn(50, 160),
            "issueDate" to doc.issueDate.trim(),
            "validUntil" to doc.validUntil.trim(),
            "createdByUid" to uid,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        try {
            docRef.set(payload).await()
            docRef.id
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            throw e
        }
    }

    suspend fun updateOfficialDocument(doc: OfficialDocument): Result<Unit> = runCatching {
        requireUserId()
        require(doc.id.isNotBlank()) { "Document ID must not be blank" }
        val docRef = db.collection("official_documents").document(doc.id)
        val updates = mapOf(
            "docNumber" to doc.docNumber.trim(),
            "docType" to doc.docType,
            "recipientName" to doc.recipientName.trim(),
            "recipientEmail" to doc.recipientEmail.trim(),
            "recipientPhone" to doc.recipientPhone.trim(),
            "recipientAddress" to doc.recipientAddress.trim(),
            "subject" to doc.subject.trim(),
            "bodyContent" to doc.bodyContent.trim(),
            "amountInr" to doc.amountInr,
            "includeBankDetails" to doc.includeBankDetails,
            "includeSeal" to doc.includeSeal,
            "referenceImageMode" to doc.referenceImageMode,
            "stampSizePercent" to doc.stampSizePercent.coerceIn(50, 160),
            "issueDate" to doc.issueDate.trim(),
            "validUntil" to doc.validUntil.trim(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        try {
            docRef.update(updates).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            throw e
        }
    }

    // --- Universal Admin Edit for Client Messages & Feedback ---
    suspend fun updateClientMessageByAdmin(msg: ClientMessage): Result<Unit> = runCatching {
        requireUserId()
        require(msg.id.isNotBlank()) { "Message ID must not be blank" }
        val docRef = db.collection("client_messages").document(msg.id)
        val updates = mapOf(
            "subject" to msg.subject.trim(),
            "message" to msg.message.trim(),
            "projectRef" to msg.projectRef.trim()
        )
        try {
            docRef.update(updates).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            throw e
        }
    }

    suspend fun updateClientFeedbackByAdmin(fb: ClientFeedback): Result<Unit> = runCatching {
        requireUserId()
        require(fb.id.isNotBlank()) { "Feedback ID must not be blank" }
        val docRef = db.collection("client_feedback").document(fb.id)
        val updates = mapOf(
            "serviceTitle" to fb.serviceTitle.trim(),
            "department" to fb.department.trim(),
            "rating" to fb.rating.coerceIn(1, 5),
            "comment" to fb.comment.trim()
        )
        try {
            docRef.update(updates).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            throw e
        }
    }

    // --- Individual Expenditure Book (Staff & Admin Per-Owner Isolation) ---
    fun observeExpenditures(): Flow<List<ExpenditureEntry>> = flow {
        val uid = requireUserId()
        val path = "expenditures"
        emitAll(
            db.collection(path)
                .whereEqualTo("createdByUid", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ExpenditureEntry::class.java, ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareByDescending<ExpenditureEntry> { it.expenseDate }
                                .thenByDescending { it.createdAt?.seconds ?: 0L }
                        )
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createExpenditure(
        entry: ExpenditureEntry,
        createdByRole: String = entry.createdByRole.ifBlank { "admin" },
        createdByName: String = entry.createdByName
    ): Result<String> = runCatching {
        val uid = requireUserId()
        val docRef = db.collection("expenditures").document()
        val cleanDate = entry.expenseDate.trim().take(10)
        val derivedMonth = cleanDate.take(7)
        val cleanRole = if (createdByRole == "staff") "staff" else "admin"
        val payload = mapOf(
            "expenseHead" to entry.resolvedHead().take(120),
            "purpose" to entry.purpose.trim().take(160),
            "category" to entry.category.trim().ifBlank { "Operations" }.take(40),
            "expenseDate" to cleanDate,
            "monthKey" to derivedMonth,
            "amountInr" to entry.amountInr,
            "paymentMode" to entry.paymentMode.trim().ifBlank { "Cash" }.take(30),
            "notes" to entry.notes.trim().take(400),
            "createdByUid" to uid,
            "createdByRole" to cleanRole,
            "createdByName" to createdByName.trim().take(80),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        try {
            docRef.set(payload).await()
            docRef.id
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            throw e
        }
    }

    suspend fun updateExpenditure(entry: ExpenditureEntry): Result<Unit> = runCatching {
        requireUserId()
        require(entry.id.isNotBlank()) { "Expenditure ID must not be blank" }
        val docRef = db.collection("expenditures").document(entry.id)
        val cleanDate = entry.expenseDate.trim().take(10)
        val derivedMonth = cleanDate.take(7)
        val updates = mapOf(
            "expenseHead" to entry.resolvedHead().take(120),
            "purpose" to entry.purpose.trim().take(160),
            "category" to entry.category.trim().ifBlank { "Operations" }.take(40),
            "expenseDate" to cleanDate,
            "monthKey" to derivedMonth,
            "amountInr" to entry.amountInr,
            "paymentMode" to entry.paymentMode.trim().ifBlank { "Cash" }.take(30),
            "notes" to entry.notes.trim().take(400),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        try {
            docRef.update(updates).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            throw e
        }
    }

    suspend fun deleteExpenditure(expenseId: String): Result<Unit> = runCatching {
        requireUserId()
        require(expenseId.isNotBlank()) { "Expenditure ID must not be blank" }
        val docRef = db.collection("expenditures").document(expenseId)
        try {
            docRef.delete().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            throw e
        }
    }

    // --- Admin-Only Calendar Notebook (Meeting & Daily Notes) ---
    fun observeAdminCalendarNotes(): Flow<List<AdminCalendarNote>> = flow {
        val uid = requireUserId()
        val path = "admin_calendar_notes"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snap ->
                    snap.toObjects(AdminCalendarNote::class.java, ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareByDescending<AdminCalendarNote> { it.dateKey }
                                .thenByDescending { it.updatedAt?.seconds ?: 0L }
                        )
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createAdminCalendarNote(note: AdminCalendarNote): Result<String> = runCatching {
        val uid = requireUserId()
        val docRef = db.collection("admin_calendar_notes").document()
        val cleanDate = note.dateKey.trim().take(10)
        val cleanType = if (note.noteType == "meeting") "meeting" else "daily_note"
        val cleanPriority = if (note.priority in setOf("low", "normal", "high", "urgent")) note.priority else "normal"
        val payload = mapOf(
            "dateKey" to cleanDate,
            "noteType" to cleanType,
            "title" to note.title.trim().take(140),
            "content" to note.content.trim().take(3000),
            "meetingTime" to note.meetingTime.trim().take(30),
            "participants" to note.participants.trim().take(300),
            "location" to note.location.trim().take(200),
            "priority" to cleanPriority,
            "createdByUid" to uid,
            "updatedByUid" to uid,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        try {
            docRef.set(payload).await()
            docRef.id
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            throw e
        }
    }

    suspend fun updateAdminCalendarNote(note: AdminCalendarNote): Result<Unit> = runCatching {
        val uid = requireUserId()
        require(note.id.isNotBlank()) { "Note ID must not be blank" }
        val docRef = db.collection("admin_calendar_notes").document(note.id)
        val cleanDate = note.dateKey.trim().take(10)
        val cleanType = if (note.noteType == "meeting") "meeting" else "daily_note"
        val cleanPriority = if (note.priority in setOf("low", "normal", "high", "urgent")) note.priority else "normal"
        val updates = mapOf(
            "dateKey" to cleanDate,
            "noteType" to cleanType,
            "title" to note.title.trim().take(140),
            "content" to note.content.trim().take(3000),
            "meetingTime" to note.meetingTime.trim().take(30),
            "participants" to note.participants.trim().take(300),
            "location" to note.location.trim().take(200),
            "priority" to cleanPriority,
            "updatedByUid" to uid,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        try {
            docRef.update(updates).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            throw e
        }
    }

    // --- Admin-Only Contract Track & Expiry Reminders ---
    fun observeContracts(): Flow<List<ContractRecord>> = flow {
        val uid = requireUserId()
        val path = "contracts"
        emitAll(
            db.collection(path)
                .snapshots(com.google.firebase.firestore.MetadataChanges.INCLUDE)
                .map { snap ->
                    snap.documents.mapNotNull { doc ->
                        doc.toObject(ContractRecord::class.java)
                    }.sortedWith(
                        compareBy<ContractRecord> { it.endDate.ifBlank { "9999-99-99" } }
                            .thenBy { it.buyerName.lowercase(Locale.US) }
                    )
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createContract(contract: ContractRecord): Result<String> = runCatching {
        val uid = requireUserId()
        val cleanNumber = contract.contractNumber.trim().ifBlank {
            "SS-CON-${SimpleDateFormat("yyMMdd-HHmm", Locale.US).format(Date())}"
        }.take(50)
        val cleanTitle = contract.title.trim().take(140)
        val cleanBuyer = contract.buyerName.trim().take(120)
        val cleanStart = contract.startDate.trim().take(10)
        val cleanEnd = contract.endDate.trim().take(10)
        require(cleanTitle.length >= 2) { "Contract title is required." }
        require(cleanBuyer.length >= 2) { "Buyer name is required." }
        require(cleanStart.length == 10 && cleanEnd.length == 10) {
            "Start Date and End Date (YYYY-MM-DD) are required."
        }
        val cleanScope = contract.serviceScope.takeIf {
            it in setOf("debt_management", "facility_management", "both", "general")
        } ?: "both"
        val cleanStatus = contract.status.takeIf {
            it in setOf("active", "renewed", "expired", "terminated")
        } ?: "active"
        val cleanCycle = contract.billingCycle.takeIf {
            it in setOf("monthly", "quarterly", "annual", "milestone", "one_time")
        } ?: "monthly"
        val docRef = db.collection("contracts").document()
        val payload = mapOf(
            "contractNumber" to cleanNumber,
            "title" to cleanTitle,
            "serviceScope" to cleanScope,
            "description" to contract.description.trim().take(1200),
            "status" to cleanStatus,
            "linkedClientUid" to contract.linkedClientUid.trim().take(128),
            "buyerName" to cleanBuyer,
            "buyerContactPerson" to contract.buyerContactPerson.trim().take(80),
            "buyerPhone" to contract.buyerPhone.trim().take(25),
            "buyerEmail" to contract.buyerEmail.trim().take(120),
            "buyerGstin" to contract.buyerGstin.trim().take(25),
            "buyerAddress" to contract.buyerAddress.trim().take(300),
            "startDate" to cleanStart,
            "endDate" to cleanEnd,
            "reminderDaysBefore" to contract.reminderDaysBefore.coerceIn(1, 180),
            "reminderEnabled" to contract.reminderEnabled,
            "lastReminderSentDateKey" to contract.lastReminderSentDateKey.trim().take(10),
            "contractValueInr" to contract.contractValueInr.coerceAtLeast(0.0),
            "billingCycle" to cleanCycle,
            "securityDepositInr" to contract.securityDepositInr.coerceAtLeast(0.0),
            "billingNotes" to contract.billingNotes.trim().take(600),
            "linkedInvoiceIds" to contract.linkedInvoiceIds.filter { it.isNotBlank() }.distinct().take(100),
            "createdByUid" to uid,
            "updatedByUid" to uid,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        try {
            docRef.set(payload).await()
            docRef.id
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            throw e
        }
    }

    suspend fun updateContract(contract: ContractRecord): Result<Unit> = runCatching {
        val uid = requireUserId()
        require(contract.id.isNotBlank()) { "Contract ID must not be blank" }
        val cleanTitle = contract.title.trim().take(140)
        val cleanBuyer = contract.buyerName.trim().take(120)
        val cleanStart = contract.startDate.trim().take(10)
        val cleanEnd = contract.endDate.trim().take(10)
        require(cleanTitle.length >= 2) { "Contract title is required." }
        require(cleanBuyer.length >= 2) { "Buyer name is required." }
        require(cleanStart.length == 10 && cleanEnd.length == 10) {
            "Start Date and End Date (YYYY-MM-DD) are required."
        }
        val cleanScope = contract.serviceScope.takeIf {
            it in setOf("debt_management", "facility_management", "both", "general")
        } ?: "both"
        val cleanStatus = contract.status.takeIf {
            it in setOf("active", "renewed", "expired", "terminated")
        } ?: "active"
        val cleanCycle = contract.billingCycle.takeIf {
            it in setOf("monthly", "quarterly", "annual", "milestone", "one_time")
        } ?: "monthly"
        val docRef = db.collection("contracts").document(contract.id)
        val updates = mapOf(
            "contractNumber" to contract.contractNumber.trim().take(50),
            "title" to cleanTitle,
            "serviceScope" to cleanScope,
            "description" to contract.description.trim().take(1200),
            "status" to cleanStatus,
            "linkedClientUid" to contract.linkedClientUid.trim().take(128),
            "buyerName" to cleanBuyer,
            "buyerContactPerson" to contract.buyerContactPerson.trim().take(80),
            "buyerPhone" to contract.buyerPhone.trim().take(25),
            "buyerEmail" to contract.buyerEmail.trim().take(120),
            "buyerGstin" to contract.buyerGstin.trim().take(25),
            "buyerAddress" to contract.buyerAddress.trim().take(300),
            "startDate" to cleanStart,
            "endDate" to cleanEnd,
            "reminderDaysBefore" to contract.reminderDaysBefore.coerceIn(1, 180),
            "reminderEnabled" to contract.reminderEnabled,
            "lastReminderSentDateKey" to contract.lastReminderSentDateKey.trim().take(10),
            "contractValueInr" to contract.contractValueInr.coerceAtLeast(0.0),
            "billingCycle" to cleanCycle,
            "securityDepositInr" to contract.securityDepositInr.coerceAtLeast(0.0),
            "billingNotes" to contract.billingNotes.trim().take(600),
            "linkedInvoiceIds" to contract.linkedInvoiceIds.filter { it.isNotBlank() }.distinct().take(100),
            "updatedByUid" to uid,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        try {
            docRef.update(updates).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            throw e
        }
    }

    suspend fun markContractReminderSent(contractId: String, sentDateKey: String): Result<Unit> = runCatching {
        val uid = requireUserId()
        require(contractId.isNotBlank()) { "Contract ID must not be blank" }
        val docRef = db.collection("contracts").document(contractId)
        try {
            docRef.update(
                mapOf(
                    "lastReminderSentDateKey" to sentDateKey.trim().take(10),
                    "updatedByUid" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            throw e
        }
    }
}
