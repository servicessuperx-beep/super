package com.example.data.repository

import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.AdminMfaConfig
import com.example.data.model.AttendanceLog
import com.example.data.model.CompanyInfo
import com.example.data.model.OperationalTask
import com.example.data.model.PaidHoliday
import com.example.data.model.StaffMember
import com.example.data.model.StaffSalaryProfile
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

class StaffAndAttendanceRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    // --- Staff Profile & Directory ---
    fun observeMyStaffProfile(): Flow<StaffMember?> = flow {
        val uid = requireUserId()
        val path = "staff_members/$uid"
        emitAll(
            db.collection("staff_members").document(uid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(StaffMember::class.java, ServerTimestampBehavior.ESTIMATE)
                    } else null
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

    fun observeAllStaffMembers(): Flow<List<StaffMember>> = flow {
        val uid = requireUserId()
        val path = "staff_members"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snap ->
                    snap.toObjects(StaffMember::class.java, ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.fullName }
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

    suspend fun registerAsStaff(
        fullName: String,
        email: String,
        phone: String,
        roleTitle: String,
        department: String
    ): Result<Unit> = runCatching {
        val uid = requireUserId()
        val docRef = db.collection("staff_members").document(uid)
        val payload = mapOf(
            "uid" to uid,
            "fullName" to fullName.trim(),
            "email" to email.trim(),
            "phone" to phone.trim(),
            "roleTitle" to roleTitle.trim(),
            "department" to department,
            "status" to "pending",
            "permissions" to emptyList<String>(),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        try {
            docRef.set(payload).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            throw e
        }
    }

    suspend fun updateStaffApprovalAndPermissions(
        staffUid: String,
        status: String,
        roleTitle: String,
        department: String,
        permissions: List<String>
    ): Result<Unit> = runCatching {
        val adminUid = requireUserId()
        val docRef = db.collection("staff_members").document(staffUid)
        val updates = mapOf(
            "status" to status,
            "roleTitle" to roleTitle.trim(),
            "department" to department,
            "permissions" to permissions,
            "approvedByUid" to adminUid,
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

    suspend fun updateStaffMemberByAdmin(staff: StaffMember): Result<Unit> = runCatching {
        val adminUid = requireUserId()
        require(staff.uid.isNotBlank()) { "Staff UID must not be blank" }
        val docRef = db.collection("staff_members").document(staff.uid)
        val updates = mapOf(
            "fullName" to staff.fullName.trim(),
            "email" to staff.email.trim(),
            "phone" to staff.phone.trim(),
            "roleTitle" to staff.roleTitle.trim(),
            "department" to staff.department,
            "status" to staff.status,
            "permissions" to staff.permissions,
            "approvedByUid" to adminUid,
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

    suspend fun deleteStaffMember(staffUid: String): Result<Unit> = runCatching {
        requireUserId()
        require(staffUid.isNotBlank()) { "Staff UID must not be blank" }
        val docRef = db.collection("staff_members").document(staffUid)
        try {
            docRef.delete().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            throw e
        }
    }

    // --- Admin MFA ---
    suspend fun getAdminMfaConfig(): Result<AdminMfaConfig?> = runCatching {
        val uid = requireUserId()
        val docRef = db.collection("admin_mfa").document(uid)
        try {
            val snap = docRef.get().await()
            if (snap.exists()) {
                snap.toObject(AdminMfaConfig::class.java, ServerTimestampBehavior.ESTIMATE)
            } else null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docRef.path)
            throw e
        }
    }

    suspend fun saveAdminMfaConfig(
        totpSecretBase32: String,
        pinHashSha256: String,
        biometricEnabled: Boolean
    ): Result<Unit> = runCatching {
        val uid = requireUserId()
        val docRef = db.collection("admin_mfa").document(uid)
        val existing = docRef.get().await()
        try {
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "totpSecretBase32" to totpSecretBase32,
                        "pinHashSha256" to pinHashSha256,
                        "biometricEnabled" to biometricEnabled,
                        "mfaEnabled" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "adminUid" to uid,
                        "adminEmail" to CompanyInfo.ADMIN_EMAIL,
                        "totpSecretBase32" to totpSecretBase32,
                        "pinHashSha256" to pinHashSha256,
                        "biometricEnabled" to biometricEnabled,
                        "mfaEnabled" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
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

    // --- Staff Attendance with GPS ---
    fun observeAttendanceLogs(isAdmin: Boolean): Flow<List<AttendanceLog>> = flow {
        val uid = requireUserId()
        val path = "attendance_logs"
        val query = if (isAdmin) {
            db.collection(path)
        } else {
            db.collection(path).whereEqualTo("staffUid", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(AttendanceLog::class.java, ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.checkInTimeMs }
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

    suspend fun checkInAttendance(
        staffName: String,
        roleTitle: String,
        dateKey: String,
        monthKey: String,
        lat: Double,
        lng: Double,
        address: String,
        workSummary: String,
        recordedTimeMs: Long = System.currentTimeMillis(),
        timeSource: String = "internet_verified"
    ): Result<String> = runCatching {
        val uid = requireUserId()
        val effectiveTimeMs = if (recordedTimeMs > 0L) recordedTimeMs else System.currentTimeMillis()
        val istDateKey = dateKey.ifBlank { com.example.util.IstTimeHelper.formatDateKeyIst(effectiveTimeMs) }
        val istMonthKey = monthKey.ifBlank { com.example.util.IstTimeHelper.formatMonthKeyIst(effectiveTimeMs) }
        val cleanSource = timeSource.takeIf { it in setOf("internet_verified", "admin_adjusted") } ?: "internet_verified"
        val docRef = db.collection("attendance_logs").document()
        val payload = mapOf(
            "staffUid" to uid,
            "staffName" to staffName.trim(),
            "roleTitle" to roleTitle.trim(),
            "dateKey" to istDateKey,
            "monthKey" to istMonthKey,
            "checkInTimeMs" to effectiveTimeMs,
            "checkInLat" to lat,
            "checkInLng" to lng,
            "checkInAddress" to address.trim(),
            "status" to "checked_in",
            "workSummary" to workSummary.trim(),
            "checkInTimeSource" to cleanSource,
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

    suspend fun checkOutAttendance(
        logId: String,
        lat: Double,
        lng: Double,
        address: String,
        workSummary: String,
        recordedTimeMs: Long = System.currentTimeMillis(),
        timeSource: String = "internet_verified"
    ): Result<Unit> = runCatching {
        requireUserId()
        val effectiveTimeMs = if (recordedTimeMs > 0L) recordedTimeMs else System.currentTimeMillis()
        val cleanSource = timeSource.takeIf { it in setOf("internet_verified", "admin_adjusted") } ?: "internet_verified"
        val docRef = db.collection("attendance_logs").document(logId)
        val updates = mapOf(
            "checkOutTimeMs" to effectiveTimeMs,
            "checkOutLat" to lat,
            "checkOutLng" to lng,
            "checkOutAddress" to address.trim(),
            "status" to "checked_out",
            "workSummary" to workSummary.trim(),
            "checkOutTimeSource" to cleanSource,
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

    suspend fun deleteAttendanceLog(logId: String): Result<Unit> = runCatching {
        requireUserId()
        require(logId.isNotBlank()) { "Attendance log ID must not be blank" }
        val docRef = db.collection("attendance_logs").document(logId)
        try {
            docRef.delete().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            throw e
        }
    }

    suspend fun updateAttendanceRemark(
        logId: String,
        remark: String,
        remarkCategory: String,
        adminName: String
    ): Result<Unit> = runCatching {
        requireUserId()
        require(logId.isNotBlank()) { "Attendance log ID must not be blank" }
        val docRef = db.collection("attendance_logs").document(logId)
        val cleanRemark = remark.trim().take(500)
        val cleanCategory = if (cleanRemark.isBlank() && remarkCategory.isBlank()) {
            ""
        } else {
            remarkCategory.takeIf {
                it in setOf("false_attendance", "location_mismatch", "late_entry", "general_note")
            } ?: "general_note"
        }
        val cleanAdmin = if (cleanRemark.isBlank() && cleanCategory.isBlank()) {
            ""
        } else {
            adminName.trim().ifBlank { "Super Service Admin" }.take(80)
        }
        val updatedAtMs = if (cleanRemark.isBlank() && cleanCategory.isBlank()) 0L else System.currentTimeMillis()
        val updates = mapOf(
            "adminRemarks" to cleanRemark,
            "remarkCategory" to cleanCategory,
            "remarkUpdatedByName" to cleanAdmin,
            "remarkUpdatedAtMs" to updatedAtMs,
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

    suspend fun updateAttendanceWorkedHours(
        logId: String,
        checkInTimeMs: Long,
        checkOutTimeMs: Long,
        currentCheckOutAddress: String?,
        adminName: String,
        note: String
    ): Result<Unit> = runCatching {
        requireUserId()
        require(logId.isNotBlank()) { "Attendance log ID must not be blank" }
        require(checkInTimeMs > 0L) { "Invalid check-in timestamp" }
        require(checkOutTimeMs >= checkInTimeMs) { "Check-out time must be after check-in time" }
        val docRef = db.collection("attendance_logs").document(logId)
        val cleanAdmin = adminName.trim().ifBlank { "Super Service Admin" }.take(80)
        val cleanNote = note.trim().take(300)
        val resolvedOutAddress = currentCheckOutAddress?.trim()?.takeIf { it.isNotBlank() }
            ?: "Admin Updated Hours"
        val updates = mapOf(
            "checkInTimeMs" to checkInTimeMs,
            "checkOutTimeMs" to checkOutTimeMs,
            "checkOutAddress" to resolvedOutAddress.take(250),
            "status" to "checked_out",
            "checkOutTimeSource" to "admin_adjusted",
            "hoursAdjustedByAdmin" to true,
            "hoursAdjustedNote" to cleanNote,
            "hoursAdjustedByName" to cleanAdmin,
            "hoursAdjustedAtMs" to System.currentTimeMillis(),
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

    // --- Operational Tasks & Calendar ---
    fun observeTasks(): Flow<List<OperationalTask>> = flow {
        val uid = requireUserId()
        val path = "tasks"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snap ->
                    snap.toObjects(OperationalTask::class.java, ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.dueDate + it.dueTime }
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

    suspend fun createTask(task: OperationalTask): Result<String> = runCatching {
        val uid = requireUserId()
        val docRef = db.collection("tasks").document()
        val payload = mapOf(
            "title" to task.title.trim(),
            "description" to task.description.trim(),
            "category" to task.category,
            "priority" to task.priority,
            "dueDate" to task.dueDate,
            "dueTime" to task.dueTime,
            "assignedStaffUid" to task.assignedStaffUid,
            "assignedStaffName" to task.assignedStaffName.trim(),
            "createdByUid" to uid,
            "relatedBookingId" to task.relatedBookingId,
            "status" to "todo",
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

    suspend fun updateTaskStatus(taskId: String, status: String): Result<Unit> = runCatching {
        requireUserId()
        val docRef = db.collection("tasks").document(taskId)
        try {
            docRef.update(
                mapOf(
                    "status" to status,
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

    suspend fun updateTask(task: OperationalTask): Result<Unit> = runCatching {
        requireUserId()
        require(task.id.isNotBlank()) { "Task ID must not be blank" }
        val docRef = db.collection("tasks").document(task.id)
        val updates = mapOf(
            "title" to task.title.trim(),
            "description" to task.description.trim(),
            "category" to task.category,
            "priority" to task.priority,
            "dueDate" to task.dueDate.trim(),
            "dueTime" to task.dueTime.trim(),
            "assignedStaffUid" to task.assignedStaffUid,
            "assignedStaffName" to task.assignedStaffName.trim(),
            "status" to task.status,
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

    suspend fun deleteTask(taskId: String): Result<Unit> = runCatching {
        requireUserId()
        require(taskId.isNotBlank()) { "Task ID must not be blank" }
        val docRef = db.collection("tasks").document(taskId)
        try {
            docRef.delete().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            throw e
        }
    }

    // --- Staff Statutory IDs (UAN, IP), Salary Structure & Deductions ---
    fun observeStaffSalaries(isAdmin: Boolean): Flow<List<StaffSalaryProfile>> = flow {
        val uid = requireUserId()
        val path = "staff_salaries"
        val query = if (isAdmin) {
            db.collection(path)
        } else {
            db.collection(path).whereEqualTo("staffUid", uid)
        }
        emitAll(
            query.snapshots(com.google.firebase.firestore.MetadataChanges.INCLUDE)
                .map { snap ->
                    snap.documents.mapNotNull { doc ->
                        doc.toObject(StaffSalaryProfile::class.java)
                    }.sortedBy { it.staffName.lowercase() }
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

    suspend fun createStaffSalaryProfile(profile: StaffSalaryProfile): Result<String> = runCatching {
        val uid = requireUserId()
        require(profile.staffUid.isNotBlank()) { "Staff member must be selected." }
        val docRef = if (profile.id.isNotBlank()) {
            db.collection("staff_salaries").document(profile.id)
        } else {
            db.collection("staff_salaries").document()
        }
        val effectiveMonthly = profile.effectiveMonthlySalary()
        val payload = mapOf(
            "staffUid" to profile.staffUid.trim(),
            "staffName" to profile.staffName.trim(),
            "roleTitle" to profile.roleTitle.trim(),
            "department" to profile.department.trim(),
            "uanNumber" to profile.uanNumber.trim(),
            "ipNumber" to profile.ipNumber.trim(),
            "basicSalary" to profile.basicSalary.coerceAtLeast(0.0),
            "allowanceAmount" to profile.allowanceAmount.coerceAtLeast(0.0),
            "monthlySalary" to effectiveMonthly,
            "epfPercent" to profile.epfPercent.coerceIn(0.0, 100.0),
            "esiPercent" to profile.esiPercent.coerceIn(0.0, 100.0),
            "pTaxAmount" to profile.pTaxAmount.coerceAtLeast(0.0),
            "otherDeduction" to profile.otherDeduction.coerceAtLeast(0.0),
            "otherDeductionNote" to profile.otherDeductionNote.trim(),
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

    suspend fun updateStaffSalaryProfile(profile: StaffSalaryProfile): Result<Unit> = runCatching {
        val uid = requireUserId()
        require(profile.id.isNotBlank()) { "Salary record ID must not be blank" }
        val docRef = db.collection("staff_salaries").document(profile.id)
        val effectiveMonthly = profile.effectiveMonthlySalary()
        val updates = mapOf(
            "staffName" to profile.staffName.trim(),
            "roleTitle" to profile.roleTitle.trim(),
            "department" to profile.department.trim(),
            "uanNumber" to profile.uanNumber.trim(),
            "ipNumber" to profile.ipNumber.trim(),
            "basicSalary" to profile.basicSalary.coerceAtLeast(0.0),
            "allowanceAmount" to profile.allowanceAmount.coerceAtLeast(0.0),
            "monthlySalary" to effectiveMonthly,
            "epfPercent" to profile.epfPercent.coerceIn(0.0, 100.0),
            "esiPercent" to profile.esiPercent.coerceIn(0.0, 100.0),
            "pTaxAmount" to profile.pTaxAmount.coerceAtLeast(0.0),
            "otherDeduction" to profile.otherDeduction.coerceAtLeast(0.0),
            "otherDeductionNote" to profile.otherDeductionNote.trim(),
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

    suspend fun deleteStaffSalaryProfile(salaryId: String): Result<Unit> = runCatching {
        requireUserId()
        require(salaryId.isNotBlank()) { "Salary record ID must not be blank" }
        val docRef = db.collection("staff_salaries").document(salaryId)
        try {
            docRef.delete().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            throw e
        }
    }

    // --- Paid Holidays (Sundays & Admin-Marked National Holidays) ---
    fun observePaidHolidays(): Flow<List<PaidHoliday>> = flow {
        val uid = requireUserId()
        val path = "paid_holidays"
        emitAll(
            db.collection(path)
                .snapshots(com.google.firebase.firestore.MetadataChanges.INCLUDE)
                .map { snap ->
                    snap.documents.mapNotNull { doc ->
                        doc.toObject(PaidHoliday::class.java)
                    }.sortedBy { it.dateKey }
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

    suspend fun createPaidHoliday(holiday: PaidHoliday): Result<String> = runCatching {
        val uid = requireUserId()
        require(holiday.dateKey.trim().length == 10) { "Valid date (YYYY-MM-DD) required." }
        val normalizedDate = holiday.dateKey.trim()
        val normalizedMonth = holiday.monthKey.trim().ifBlank { normalizedDate.take(7) }
        val docRef = if (holiday.id.isNotBlank()) {
            db.collection("paid_holidays").document(holiday.id)
        } else {
            db.collection("paid_holidays").document()
        }
        val payload = mapOf(
            "dateKey" to normalizedDate,
            "monthKey" to normalizedMonth,
            "title" to holiday.title.trim().take(120),
            "holidayType" to holiday.holidayType,
            "paidHours" to holiday.paidHours.coerceIn(0.0, 24.0),
            "notes" to holiday.notes.trim().take(300),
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

    suspend fun updatePaidHoliday(holiday: PaidHoliday): Result<Unit> = runCatching {
        val uid = requireUserId()
        require(holiday.id.isNotBlank()) { "Holiday record ID must not be blank" }
        val normalizedDate = holiday.dateKey.trim()
        val normalizedMonth = holiday.monthKey.trim().ifBlank { normalizedDate.take(7) }
        val docRef = db.collection("paid_holidays").document(holiday.id)
        val updates = mapOf(
            "dateKey" to normalizedDate,
            "monthKey" to normalizedMonth,
            "title" to holiday.title.trim().take(120),
            "holidayType" to holiday.holidayType,
            "paidHours" to holiday.paidHours.coerceIn(0.0, 24.0),
            "notes" to holiday.notes.trim().take(300),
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

    suspend fun deletePaidHoliday(holidayId: String): Result<Unit> = runCatching {
        requireUserId()
        require(holidayId.isNotBlank()) { "Holiday record ID must not be blank" }
        val docRef = db.collection("paid_holidays").document(holidayId)
        try {
            docRef.delete().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            throw e
        }
    }
}
