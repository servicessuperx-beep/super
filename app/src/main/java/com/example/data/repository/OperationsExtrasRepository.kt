package com.example.data.repository

import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.AttendanceLog
import com.example.data.model.CompanyInfo
import com.example.data.model.Department
import com.example.data.model.InternalMessage
import com.example.data.model.RecycleBinItem
import com.example.data.model.StockItem
import com.example.data.model.StockUsageLog
import com.example.data.model.WorkContact
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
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
import org.json.JSONArray
import org.json.JSONObject

class OperationsExtrasRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    // --- Editable Departments (Admin CRUD, Signed-in Read) ---
    fun observeDepartments(): Flow<List<Department>> = flow {
        val uid = requireUserId()
        val path = "departments"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Department::class.java, ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.name.lowercase() }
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

    suspend fun seedDefaultDepartmentsIfEmpty(): Result<Int> = runCatching {
        val uid = requireUserId()
        val existing = db.collection("departments").limit(1).get().await()
        if (!existing.isEmpty) return@runCatching 0
        val defaults = listOf(
            Department(
                id = "dept_debt_management",
                name = "Debt Management",
                code = "DEBT",
                headName = "Recovery Desk",
                description = "Commercial & corporate debt recovery, field follow-up, and legal settlements.",
                isActive = true
            ),
            Department(
                id = "dept_facility_management",
                name = "Facility Management",
                code = "FAC",
                headName = "Operations Lead",
                description = "Preventive HVAC/electrical maintenance, deep cleaning, and security staffing.",
                isActive = true
            ),
            Department(
                id = "dept_operations_billing",
                name = "Operations & Billing",
                code = "OPS",
                headName = "Super Service Admin",
                description = "GST invoicing, payment reconciliation, compliance audits, and client oversight.",
                isActive = true
            )
        )
        defaults.forEach { dept ->
            db.collection("departments").document(dept.id).set(
                mapOf(
                    "name" to dept.name,
                    "code" to dept.code,
                    "headName" to dept.headName,
                    "description" to dept.description,
                    "isActive" to dept.isActive,
                    "createdByUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
        defaults.size
    }

    suspend fun createDepartment(dept: Department): Result<String> = runCatching {
        val uid = requireUserId()
        val docRef = db.collection("departments").document()
        val payload = mapOf(
            "name" to dept.name.trim(),
            "code" to dept.code.trim().uppercase(),
            "headName" to dept.headName.trim(),
            "description" to dept.description.trim(),
            "isActive" to dept.isActive,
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

    suspend fun updateDepartment(dept: Department): Result<Unit> = runCatching {
        requireUserId()
        require(dept.id.isNotBlank()) { "Department ID must not be blank" }
        val docRef = db.collection("departments").document(dept.id)
        val updates = mapOf(
            "name" to dept.name.trim(),
            "code" to dept.code.trim().uppercase(),
            "headName" to dept.headName.trim(),
            "description" to dept.description.trim(),
            "isActive" to dept.isActive,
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

    suspend fun deleteDepartment(deptId: String): Result<Unit> = runCatching {
        requireUserId()
        require(deptId.isNotBlank()) { "Department ID must not be blank" }
        val docRef = db.collection("departments").document(deptId)
        try {
            docRef.delete().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            throw e
        }
    }

    // --- Internal Work Contacts & Messaging (Staff/Admin see directory; Guest User Portal sees Admin only) ---
    fun observeWorkContacts(isPrivileged: Boolean): Flow<List<WorkContact>> = flow {
        val uid = requireUserId()
        val path = "work_contacts"
        val query = if (isPrivileged) {
            db.collection(path)
        } else {
            db.collection(path).whereEqualTo("role", "admin")
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(WorkContact::class.java, ServerTimestampBehavior.ESTIMATE)
                        .let { list ->
                            if (isPrivileged) list else list.filter { it.role == "admin" }
                        }
                        .sortedWith(compareBy<WorkContact> {
                            when (it.role) {
                                "admin" -> 0
                                "staff" -> 1
                                else -> 2
                            }
                        }.thenBy { it.displayName.lowercase() })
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

    suspend fun fetchAdminContactUids(): List<String> = runCatching {
        requireUserId()
        val snap = db.collection("work_contacts")
            .whereEqualTo("role", "admin")
            .get()
            .await()
        snap.documents.mapNotNull { doc ->
            doc.getString("uid")?.trim()?.takeIf(String::isNotBlank) ?: doc.id.takeIf(String::isNotBlank)
        }.distinct()
    }.getOrElse { emptyList() }

    suspend fun upsertMyWorkContact(contact: WorkContact): Result<Unit> = runCatching {
        val uid = requireUserId()
        val targetUid = contact.uid.ifBlank { uid }
        val docRef = db.collection("work_contacts").document(targetUid)
        val payload = mapOf(
            "uid" to targetUid,
            "displayName" to contact.displayName.trim().ifBlank { "Super Service User" }.take(80),
            "email" to contact.email.trim().take(120),
            "phone" to contact.phone.trim().take(20),
            "role" to contact.role,
            "roleTitle" to contact.roleTitle.trim().take(80),
            "department" to contact.department.trim().take(60),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        try {
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(payload).await()
            } else {
                docRef.set(payload).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            throw e
        }
    }

    fun observeMyInternalMessages(): Flow<List<InternalMessage>> = flow {
        val uid = requireUserId()
        val path = "internal_messages"
        emitAll(
            db.collection(path)
                .whereArrayContains("participantUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(InternalMessage::class.java, ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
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

    suspend fun sendInternalMessage(message: InternalMessage): Result<String> = runCatching {
        val uid = requireUserId()
        val docRef = db.collection("internal_messages").document()
        val convId = listOf(uid, message.recipientUid).sorted().joinToString("__")
        val payload = mapOf(
            "conversationId" to convId,
            "participantUids" to listOf(uid, message.recipientUid),
            "senderUid" to uid,
            "senderName" to message.senderName.trim().ifBlank { "User" }.take(80),
            "senderRole" to message.senderRole,
            "recipientUid" to message.recipientUid,
            "recipientName" to message.recipientName.trim().ifBlank { "User" }.take(80),
            "recipientRole" to message.recipientRole,
            "body" to message.body.trim().take(1000),
            "messageType" to message.messageType,
            "isRead" to false,
            "createdAt" to FieldValue.serverTimestamp()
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

    suspend fun markInternalMessageRead(messageId: String): Result<Unit> = runCatching {
        requireUserId()
        val docRef = db.collection("internal_messages").document(messageId)
        try {
            docRef.update("isRead", true).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            throw e
        }
    }

    // --- Recycle Bin & 60-Day Max Auto-Delete / Recovery (Admin Only) ---
    fun observeRecycleBin(): Flow<List<RecycleBinItem>> = flow {
        val uid = requireUserId()
        val path = "recycle_bin"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snap ->
                    snap.toObjects(RecycleBinItem::class.java, ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.deletedAtMs }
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

    suspend fun archiveAndDeleteDocument(
        entityType: String,
        originalCollection: String,
        originalDocId: String,
        displayTitle: String,
        displaySubtitle: String
    ): Result<Unit> = runCatching {
        val adminUid = requireUserId()
        val adminEmail = auth.currentUser?.email ?: CompanyInfo.ADMIN_EMAIL
        val targetRef = db.collection(originalCollection).document(originalDocId)
        try {
            val snap = targetRef.get().await()
            if (snap.exists()) {
                val dataMap = snap.data ?: emptyMap()
                val jsonObj = mapToJsonObject(dataMap)
                var jsonStr = jsonObj.toString()
                if (jsonStr.length > 19500) {
                    // Trim long text fields cleanly instead of breaking JSON syntax
                    listOf("bodyContent", "description", "notes", "message", "remarks", "workSummary")
                        .forEach { key ->
                            if (jsonStr.length > 19500 && jsonObj.has(key)) {
                                val raw = jsonObj.optString(key, "")
                                if (raw.length > 500) {
                                    jsonObj.put(key, raw.take(500))
                                    jsonStr = jsonObj.toString()
                                }
                            }
                        }
                }
                if (jsonStr.length > 19500) {
                    jsonStr = "{}"
                }
                val nowMs = System.currentTimeMillis()
                val binRef = db.collection("recycle_bin").document()
                val binPayload = mapOf(
                    "entityType" to entityType.take(40),
                    "originalCollection" to originalCollection.take(40),
                    "originalDocId" to originalDocId.take(128),
                    "displayTitle" to displayTitle.trim().ifBlank { originalDocId }.take(160),
                    "displaySubtitle" to displaySubtitle.trim().take(250),
                    "payloadJson" to jsonStr,
                    "deletedByUid" to adminUid,
                    "deletedByEmail" to adminEmail.take(120),
                    "deletedAtMs" to nowMs,
                    "expiresAtMs" to (nowMs + CompanyInfo.RECYCLE_BIN_RETENTION_MS),
                    "createdAt" to FieldValue.serverTimestamp()
                )
                binRef.set(binPayload).await()
                targetRef.delete().await()
            } else {
                targetRef.delete().await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, targetRef.path)
            throw e
        }
    }

    suspend fun restoreFromRecycleBin(item: RecycleBinItem): Result<Unit> = runCatching {
        val uid = requireUserId()
        val nowMs = System.currentTimeMillis()
        val isExpiredByTimestamp = item.expiresAtMs in 1..nowMs
        val isExpiredBy60DayCap = item.deletedAtMs > 0L &&
            nowMs >= item.deletedAtMs + CompanyInfo.RECYCLE_BIN_RETENTION_MS
        if (isExpiredByTimestamp || isExpiredBy60DayCap) {
            if (item.id.isNotBlank()) {
                runCatching { db.collection("recycle_bin").document(item.id).delete().await() }
            }
            throw IllegalStateException(
                "Record exceeded the 60-day Recycle Bin retention limit and was permanently removed."
            )
        }
        require(item.originalCollection.isNotBlank() && item.originalDocId.isNotBlank()) {
            "Invalid Recycle Bin record reference."
        }
        val json = runCatching { JSONObject(item.payloadJson) }
            .getOrElse { throw IllegalStateException("Archived backup payload could not be parsed.") }
        val restored = jsonToFirestoreMap(json)
        require(restored.isNotEmpty()) { "Archived backup payload is empty and cannot be restored." }
        restored.remove("id")
        restored.remove("createdAt")
        restored.remove("updatedAt")
        when (item.originalCollection) {
            "services", "service_subcategories", "clients", "departments", "task_follow_ups",
            "official_documents", "debt_cases", "tasks", "invoices", "expenditures",
            "broadcast_notifications" -> {
                restored["createdByUid"] = uid
            }
            "company_profile" -> {
                restored["updatedByUid"] = uid
            }
            "app_config" -> {
                restored["publishedByUid"] = uid
            }
            "admin_calendar_notes", "staff_salaries", "paid_holidays", "stock_items", "contracts" -> {
                restored["createdByUid"] = uid
                restored["updatedByUid"] = uid
            }
        }
        val collectionsWithoutCreatedAt = setOf("work_contacts")
        val collectionsWithoutUpdatedAt = setOf(
            "client_messages",
            "client_feedback",
            "internal_messages",
            "notifications",
            "broadcast_notifications",
            "stock_usages"
        )
        if (item.originalCollection !in collectionsWithoutCreatedAt) {
            restored["createdAt"] = FieldValue.serverTimestamp()
        }
        if (item.originalCollection !in collectionsWithoutUpdatedAt) {
            restored["updatedAt"] = FieldValue.serverTimestamp()
        }

        val targetRef = db.collection(item.originalCollection).document(item.originalDocId)
        val binRef = db.collection("recycle_bin").document(item.id)
        try {
            if (item.entityType == "attendance_remark" && item.originalCollection == "attendance_logs") {
                val existingLog = targetRef.get().await()
                if (!existingLog.exists()) {
                    throw IllegalStateException(
                        "Parent attendance log is not present. Restore the attendance log first before restoring its remark."
                    )
                }
                val remarkUpdates = mapOf(
                    "adminRemarks" to (restored["adminRemarks"]?.toString() ?: "").take(500),
                    "remarkCategory" to (restored["remarkCategory"]?.toString() ?: ""),
                    "remarkUpdatedByName" to (restored["remarkUpdatedByName"]?.toString() ?: "Super Service Admin").take(80),
                    "remarkUpdatedAtMs" to ((restored["remarkUpdatedAtMs"] as? Number)?.toLong() ?: System.currentTimeMillis()),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                targetRef.update(remarkUpdates).await()
                binRef.delete().await()
            } else {
                targetRef.set(restored).await()
                binRef.delete().await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, targetRef.path)
            throw e
        }
    }

    suspend fun archiveAndClearAttendanceRemark(log: AttendanceLog): Result<Unit> = runCatching {
        val adminUid = requireUserId()
        require(log.id.isNotBlank()) { "Attendance log ID must not be blank" }
        val adminEmail = auth.currentUser?.email ?: CompanyInfo.ADMIN_EMAIL
        val targetRef = db.collection("attendance_logs").document(log.id)
        val nowMs = System.currentTimeMillis()
        val payloadObj = JSONObject().apply {
            put("adminRemarks", log.adminRemarks.take(500))
            put("remarkCategory", log.remarkCategory)
            put("remarkUpdatedByName", log.remarkUpdatedByName.ifBlank { "Super Service Admin" }.take(80))
            put("remarkUpdatedAtMs", log.remarkUpdatedAtMs.takeIf { it > 0L } ?: nowMs)
        }
        val binRef = db.collection("recycle_bin").document()
        val binPayload = mapOf(
            "entityType" to "attendance_remark",
            "originalCollection" to "attendance_logs",
            "originalDocId" to log.id.take(128),
            "displayTitle" to "${log.staffName} (${log.dateKey}) — Attendance Remark".take(160),
            "displaySubtitle" to log.adminRemarks.ifBlank { log.remarkCategory.replace("_", " ") }.take(250),
            "payloadJson" to payloadObj.toString(),
            "deletedByUid" to adminUid,
            "deletedByEmail" to adminEmail.take(120),
            "deletedAtMs" to nowMs,
            "expiresAtMs" to (nowMs + CompanyInfo.RECYCLE_BIN_RETENTION_MS),
            "createdAt" to FieldValue.serverTimestamp()
        )
        try {
            binRef.set(binPayload).await()
            targetRef.update(
                mapOf(
                    "adminRemarks" to "",
                    "remarkCategory" to "",
                    "remarkUpdatedByName" to "",
                    "remarkUpdatedAtMs" to 0L,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, targetRef.path)
            throw e
        }
    }

    suspend fun purgeExpiredRecycleBinItems(nowMs: Long = System.currentTimeMillis()): Result<Int> = runCatching {
        requireUserId()
        val path = "recycle_bin"
        try {
            val snap = db.collection(path).get().await()
            val expiredDocs = snap.documents.filter { doc ->
                val deletedAtMs = doc.getLong("deletedAtMs") ?: 0L
                val expiresAtMs = doc.getLong("expiresAtMs") ?: 0L
                (expiresAtMs in 1..nowMs) ||
                    (deletedAtMs > 0L && nowMs >= deletedAtMs + CompanyInfo.RECYCLE_BIN_RETENTION_MS)
            }
            expiredDocs.forEach { doc ->
                doc.reference.delete().await()
            }
            expiredDocs.size
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            throw e
        }
    }

    suspend fun permanentlyDeleteFromRecycleBin(binId: String): Result<Unit> = runCatching {
        requireUserId()
        val binRef = db.collection("recycle_bin").document(binId)
        try {
            binRef.delete().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, binRef.path)
            throw e
        }
    }

    private fun mapToJsonObject(map: Map<String, Any?>): JSONObject {
        val obj = JSONObject()
        map.forEach { (key, value) ->
            if (key != "createdAt" && key != "updatedAt") {
                obj.put(key, toJsonValue(value))
            }
        }
        return obj
    }

    private fun toJsonValue(value: Any?): Any = when (value) {
        null -> JSONObject.NULL
        is Timestamp -> value.seconds * 1000L
        is List<*> -> JSONArray().apply { value.forEach { put(toJsonValue(it)) } }
        is Map<*, *> -> JSONObject().apply {
            value.forEach { (k, v) -> if (k != null) put(k.toString(), toJsonValue(v)) }
        }
        else -> value
    }

    private fun jsonToFirestoreMap(obj: JSONObject): MutableMap<String, Any?> {
        val result = mutableMapOf<String, Any?>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val value = obj.get(key)
            result[key] = fromJsonValue(value)
        }
        return result
    }

    private fun fromJsonValue(value: Any?): Any? = when (value) {
        null, JSONObject.NULL -> null
        is JSONArray -> (0 until value.length()).map { idx -> fromJsonValue(value.get(idx)) }
        is JSONObject -> jsonToFirestoreMap(value)
        is Int -> value.toLong()
        else -> value
    }

    // --- Stock & Inventory Register (Staff Edit/Manage/Delete/Use & Admin Edit/Manage/Delete/Restore) ---
    fun observeStockItems(): Flow<List<StockItem>> = flow {
        val uid = requireUserId()
        val path = "stock_items"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snap ->
                    snap.toObjects(StockItem::class.java, ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareByDescending<StockItem> { it.dateKey }
                                .thenBy { it.itemName.lowercase() }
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

    fun observeStockUsages(): Flow<List<StockUsageLog>> = flow {
        val uid = requireUserId()
        val path = "stock_usages"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snap ->
                    snap.toObjects(StockUsageLog::class.java, ServerTimestampBehavior.ESTIMATE)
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

    suspend fun createStockItem(
        item: StockItem,
        creatorName: String
    ): Result<String> = runCatching {
        val uid = requireUserId()
        val cleanDate = item.dateKey.trim()
        require(cleanDate.matches(Regex("""^\d{4}-\d{2}-\d{2}$"""))) { "Date must be YYYY-MM-DD" }
        val cleanMonth = cleanDate.take(7)
        val cleanQty = item.quantity.coerceIn(0.0, 10_000_000.0)
        val cleanPrice = item.price.coerceIn(0.0, 10_000_000.0)
        val docRef = db.collection("stock_items").document()
        val payload = hashMapOf<String, Any>(
            "dateKey" to cleanDate,
            "monthKey" to cleanMonth,
            "itemName" to item.itemName.trim().take(140),
            "quantity" to cleanQty,
            "initialQuantity" to cleanQty,
            "usedQuantity" to 0.0,
            "price" to cleanPrice,
            "remarks" to item.remarks.trim().take(500),
            "assignedStaffUid" to item.assignedStaffUid.trim().take(128),
            "assignedStaffName" to item.assignedStaffName.trim().take(80),
            "lastUsedByUid" to "",
            "lastUsedByName" to "",
            "lastUsedAtMs" to 0L,
            "createdByUid" to uid,
            "createdByName" to creatorName.trim().ifBlank { "Staff" }.take(80),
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

    suspend fun updateStockItem(item: StockItem): Result<Unit> = runCatching {
        val uid = requireUserId()
        require(item.id.isNotBlank()) { "Missing stock item ID" }
        val cleanDate = item.dateKey.trim()
        require(cleanDate.matches(Regex("""^\d{4}-\d{2}-\d{2}$"""))) { "Date must be YYYY-MM-DD" }
        val cleanMonth = cleanDate.take(7)
        val cleanQty = item.quantity.coerceIn(0.0, 10_000_000.0)
        val cleanUsed = item.usedQuantity.coerceIn(0.0, 10_000_000.0)
        val cleanInitial = item.initialQuantity.coerceAtLeast(cleanQty + cleanUsed).coerceIn(0.0, 10_000_000.0)
        val docRef = db.collection("stock_items").document(item.id)
        val updates = mapOf(
            "dateKey" to cleanDate,
            "monthKey" to cleanMonth,
            "itemName" to item.itemName.trim().take(140),
            "quantity" to cleanQty,
            "initialQuantity" to cleanInitial,
            "price" to item.price.coerceIn(0.0, 10_000_000.0),
            "remarks" to item.remarks.trim().take(500),
            "assignedStaffUid" to item.assignedStaffUid.trim().take(128),
            "assignedStaffName" to item.assignedStaffName.trim().take(80),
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

    /**
     * Atomically reduces available StockItem quantity when used by assigned staff / admin
     * and creates a corresponding StockUsageLog entry in one Firestore transaction.
     */
    suspend fun useStockItem(
        stockItemId: String,
        usedQuantity: Double,
        usedByName: String,
        dateKey: String,
        taskId: String = "",
        taskTitle: String = "",
        remarks: String = "",
        isAdmin: Boolean = false
    ): Result<Double> = runCatching {
        val uid = requireUserId()
        require(stockItemId.isNotBlank()) { "Stock item ID missing" }
        require(usedQuantity > 0.0 && usedQuantity <= 10_000_000.0) { "Used quantity must be greater than 0" }
        require(dateKey.matches(Regex("""^\d{4}-\d{2}-\d{2}$"""))) { "Usage date must be YYYY-MM-DD" }
        val stockRef = db.collection("stock_items").document(stockItemId)
        val usageRef = db.collection("stock_usages").document()
        val nowMs = System.currentTimeMillis()
        val cleanMonth = dateKey.take(7)

        try {
            db.runTransaction { tx ->
                val snap = tx.get(stockRef)
                if (!snap.exists()) throw IllegalStateException("Stock item not found or was deleted.")
                val assignedUid = snap.getString("assignedStaffUid").orEmpty().trim()
                if (!isAdmin && assignedUid.isNotBlank() && assignedUid != uid) {
                    val assignedName = snap.getString("assignedStaffName").orEmpty().ifBlank { "assigned staff" }
                    throw IllegalStateException("This stock batch is assigned specifically to $assignedName.")
                }
                val currentQty = (snap.getDouble("quantity") ?: 0.0).coerceAtLeast(0.0)
                if (usedQuantity > currentQty + 1e-6) {
                    throw IllegalStateException("Insufficient stock: available quantity is ${"%.2f".format(java.util.Locale.US, currentQty)}.")
                }
                val remainingAfter = (currentQty - usedQuantity).coerceAtLeast(0.0)
                val newUsedTotal = ((snap.getDouble("usedQuantity") ?: 0.0) + usedQuantity).coerceAtMost(10_000_000.0)
                val unitPrice = (snap.getDouble("price") ?: 0.0).coerceAtLeast(0.0)
                val itemName = snap.getString("itemName").orEmpty().ifBlank { "Stock Item" }

                tx.update(
                    stockRef,
                    mapOf(
                        "quantity" to remainingAfter,
                        "usedQuantity" to newUsedTotal,
                        "lastUsedByUid" to uid,
                        "lastUsedByName" to usedByName.trim().ifBlank { "Staff" }.take(80),
                        "lastUsedAtMs" to nowMs,
                        "updatedByUid" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                val usagePayload = hashMapOf<String, Any>(
                    "stockItemId" to stockItemId,
                    "itemName" to itemName.take(140),
                    "dateKey" to dateKey,
                    "monthKey" to cleanMonth,
                    "usedQuantity" to usedQuantity,
                    "remainingAfter" to remainingAfter,
                    "unitPrice" to unitPrice,
                    "totalValue" to (usedQuantity * unitPrice),
                    "taskId" to taskId.trim().take(128),
                    "taskTitle" to taskTitle.trim().take(140),
                    "remarks" to remarks.trim().take(500),
                    "usedByUid" to uid,
                    "usedByName" to usedByName.trim().ifBlank { "Staff" }.take(80),
                    "createdAt" to FieldValue.serverTimestamp()
                )
                tx.set(usageRef, usagePayload)
                remainingAfter
            }.await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, stockRef.path)
            throw e
        }
    }
}
