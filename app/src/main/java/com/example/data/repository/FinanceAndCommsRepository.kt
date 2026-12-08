package com.example.data.repository

import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.AppNotification
import com.example.data.model.BroadcastNotification
import com.example.data.model.BroadcastReceipt
import com.example.data.model.ClientMessage
import com.example.data.model.ClientProfile
import com.example.data.model.CompanyInfo
import com.example.data.model.DebtCase
import com.example.data.model.Invoice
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

class FinanceAndCommsRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    // --- Debt Management Cases ---
    fun observeDebtCases(isPrivileged: Boolean): Flow<List<DebtCase>> = flow {
        val uid = requireUserId()
        val path = "debt_cases"
        val query = if (isPrivileged) {
            db.collection(path)
        } else {
            db.collection(path).whereEqualTo("clientUid", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(DebtCase::class.java, ServerTimestampBehavior.ESTIMATE)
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

    suspend fun createDebtCase(debtCase: DebtCase): Result<String> = runCatching {
        val uid = requireUserId()
        val docRef = db.collection("debt_cases").document()
        val payload = mapOf(
            "caseNumber" to debtCase.caseNumber.trim(),
            "clientUid" to debtCase.clientUid.ifBlank { uid },
            "clientName" to debtCase.clientName.trim(),
            "debtorName" to debtCase.debtorName.trim(),
            "debtorPhone" to debtCase.debtorPhone.trim(),
            "debtorAddress" to debtCase.debtorAddress.trim(),
            "principalAmount" to debtCase.principalAmount,
            "recoveredAmount" to debtCase.recoveredAmount,
            "stage" to debtCase.stage,
            "dueDate" to debtCase.dueDate,
            "assignedStaffUid" to debtCase.assignedStaffUid,
            "assignedStaffName" to debtCase.assignedStaffName.trim(),
            "lastFollowUpNote" to debtCase.lastFollowUpNote.trim(),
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

    suspend fun updateDebtRecovery(
        caseId: String,
        recoveredAmount: Double,
        stage: String,
        followUpNote: String
    ): Result<Unit> = runCatching {
        requireUserId()
        val docRef = db.collection("debt_cases").document(caseId)
        try {
            docRef.update(
                mapOf(
                    "recoveredAmount" to recoveredAmount,
                    "stage" to stage,
                    "lastFollowUpNote" to followUpNote.trim(),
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

    suspend fun updateDebtCaseDetails(debtCase: DebtCase): Result<Unit> = runCatching {
        requireUserId()
        require(debtCase.id.isNotBlank()) { "Debt case ID must not be blank" }
        val docRef = db.collection("debt_cases").document(debtCase.id)
        val updates = mapOf(
            "caseNumber" to debtCase.caseNumber.trim(),
            "clientName" to debtCase.clientName.trim(),
            "debtorName" to debtCase.debtorName.trim(),
            "debtorPhone" to debtCase.debtorPhone.trim(),
            "debtorAddress" to debtCase.debtorAddress.trim(),
            "principalAmount" to debtCase.principalAmount,
            "recoveredAmount" to debtCase.recoveredAmount,
            "stage" to debtCase.stage,
            "dueDate" to debtCase.dueDate.trim(),
            "assignedStaffUid" to debtCase.assignedStaffUid,
            "assignedStaffName" to debtCase.assignedStaffName.trim(),
            "lastFollowUpNote" to debtCase.lastFollowUpNote.trim(),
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

    suspend fun deleteDebtCase(caseId: String): Result<Unit> = runCatching {
        requireUserId()
        require(caseId.isNotBlank()) { "Debt case ID must not be blank" }
        val docRef = db.collection("debt_cases").document(caseId)
        try {
            docRef.delete().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            throw e
        }
    }

    // --- Billing & Invoices ---
    fun observeInvoices(isPrivileged: Boolean): Flow<List<Invoice>> = flow {
        val uid = requireUserId()
        val path = "invoices"
        val query = if (isPrivileged) {
            db.collection(path)
        } else {
            db.collection(path).whereEqualTo("clientUid", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(Invoice::class.java, ServerTimestampBehavior.ESTIMATE)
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

    suspend fun createInvoice(invoice: Invoice): Result<String> = runCatching {
        val uid = requireUserId()
        val docRef = db.collection("invoices").document()
        val gstAmount = invoice.subtotal * (invoice.gstRate / 100.0)
        val total = invoice.subtotal + gstAmount
        val payload = mapOf(
            "invoiceNumber" to invoice.invoiceNumber.trim(),
            "clientUid" to invoice.clientUid.ifBlank { uid },
            "clientName" to invoice.clientName.trim(),
            "clientEmail" to invoice.clientEmail.trim(),
            "clientGstin" to invoice.clientGstin.trim(),
            "companyGstin" to CompanyInfo.GSTIN,
            "serviceTitle" to invoice.serviceTitle.trim(),
            "subtotal" to invoice.subtotal,
            "gstRate" to invoice.gstRate,
            "gstAmount" to gstAmount,
            "totalAmount" to total,
            "dueDate" to invoice.dueDate,
            "status" to "unpaid",
            "paidAmount" to 0.0,
            "paymentMethod" to "",
            "transactionRef" to "",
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

    suspend fun recordInvoicePayment(
        invoiceId: String,
        paidAmount: Double,
        totalAmount: Double,
        paymentMethod: String,
        transactionRef: String
    ): Result<Unit> = runCatching {
        requireUserId()
        val docRef = db.collection("invoices").document(invoiceId)
        val newStatus = if (paidAmount >= totalAmount - 0.01) "paid" else "partial"
        val updates = mapOf(
            "status" to newStatus,
            "paidAmount" to paidAmount,
            "paymentMethod" to paymentMethod.trim(),
            "transactionRef" to transactionRef.trim(),
            "paidAtMs" to System.currentTimeMillis(),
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

    suspend fun markInvoiceOverdue(invoiceId: String): Result<Unit> = runCatching {
        requireUserId()
        require(invoiceId.isNotBlank()) { "Invoice ID must not be blank" }
        val docRef = db.collection("invoices").document(invoiceId)
        try {
            docRef.update(
                mapOf(
                    "status" to "overdue",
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

    suspend fun updateInvoiceDetails(invoice: Invoice): Result<Unit> = runCatching {
        requireUserId()
        require(invoice.id.isNotBlank()) { "Invoice ID must not be blank" }
        val docRef = db.collection("invoices").document(invoice.id)
        val gstAmount = invoice.subtotal * (invoice.gstRate / 100.0)
        val total = invoice.subtotal + gstAmount
        val updates = mapOf(
            "invoiceNumber" to invoice.invoiceNumber.trim(),
            "clientName" to invoice.clientName.trim(),
            "clientEmail" to invoice.clientEmail.trim(),
            "clientGstin" to invoice.clientGstin.trim(),
            "serviceTitle" to invoice.serviceTitle.trim(),
            "subtotal" to invoice.subtotal,
            "gstRate" to invoice.gstRate,
            "gstAmount" to gstAmount,
            "totalAmount" to total,
            "dueDate" to invoice.dueDate.trim(),
            "status" to invoice.status,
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

    suspend fun deleteInvoice(invoiceId: String): Result<Unit> = runCatching {
        requireUserId()
        require(invoiceId.isNotBlank()) { "Invoice ID must not be blank" }
        val docRef = db.collection("invoices").document(invoiceId)
        try {
            docRef.delete().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            throw e
        }
    }

    // --- Managed Client Directory ---
    fun observeClients(): Flow<List<ClientProfile>> = flow {
        val uid = requireUserId()
        val path = "clients"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ClientProfile::class.java, ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.clientName.lowercase() }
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

    suspend fun createClient(client: ClientProfile): Result<String> = runCatching {
        val uid = requireUserId()
        val docRef = db.collection("clients").document()
        val payload = mapOf(
            "clientName" to client.clientName.trim(),
            "contactPerson" to client.contactPerson.trim(),
            "email" to client.email.trim(),
            "phone" to client.phone.trim(),
            "gstin" to client.gstin.trim(),
            "address" to client.address.trim(),
            "serviceScope" to client.serviceScope,
            "status" to client.status,
            "notes" to client.notes.trim(),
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

    suspend fun updateClient(client: ClientProfile): Result<Unit> = runCatching {
        requireUserId()
        require(client.id.isNotBlank()) { "Client ID must not be blank" }
        val docRef = db.collection("clients").document(client.id)
        val updates = mapOf(
            "clientName" to client.clientName.trim(),
            "contactPerson" to client.contactPerson.trim(),
            "email" to client.email.trim(),
            "phone" to client.phone.trim(),
            "gstin" to client.gstin.trim(),
            "address" to client.address.trim(),
            "serviceScope" to client.serviceScope,
            "status" to client.status,
            "notes" to client.notes.trim(),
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

    suspend fun deleteClient(clientId: String): Result<Unit> = runCatching {
        requireUserId()
        require(clientId.isNotBlank()) { "Client ID must not be blank" }
        val docRef = db.collection("clients").document(clientId)
        try {
            docRef.delete().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            throw e
        }
    }

    // --- Client Communication ---
    fun observeClientMessages(isPrivileged: Boolean): Flow<List<ClientMessage>> = flow {
        val uid = requireUserId()
        val path = "client_messages"
        val query = if (isPrivileged) {
            db.collection(path)
        } else {
            db.collection(path).whereEqualTo("clientUid", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(ClientMessage::class.java, ServerTimestampBehavior.ESTIMATE)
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

    suspend fun sendClientMessage(message: ClientMessage): Result<String> = runCatching {
        val uid = requireUserId()
        val docRef = db.collection("client_messages").document()
        val payload = mapOf(
            "clientUid" to message.clientUid.ifBlank { uid },
            "clientName" to message.clientName.trim(),
            "senderUid" to uid,
            "senderName" to message.senderName.trim(),
            "senderRole" to message.senderRole,
            "subject" to message.subject.trim(),
            "message" to message.message.trim(),
            "projectRef" to message.projectRef.trim(),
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

    // --- Real-Time Notifications ---
    fun observeMyNotifications(): Flow<List<AppNotification>> = flow {
        val uid = requireUserId()
        val path = "notifications"
        emitAll(
            db.collection(path)
                .whereEqualTo("recipientUid", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(AppNotification::class.java, ServerTimestampBehavior.ESTIMATE)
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

    suspend fun sendNotification(
        recipientUid: String,
        title: String,
        body: String,
        type: String,
        relatedId: String = ""
    ): Result<String> = runCatching {
        val uid = requireUserId()
        val docRef = db.collection("notifications").document()
        val payload = mapOf(
            "recipientUid" to recipientUid,
            "title" to title.trim().take(120),
            "body" to body.trim().take(400),
            "type" to type,
            "isRead" to false,
            "relatedId" to relatedId.trim().take(128),
            "createdByUid" to uid,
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

    suspend fun markNotificationRead(notificationId: String): Result<Unit> = runCatching {
        requireUserId()
        val docRef = db.collection("notifications").document(notificationId)
        try {
            docRef.update(mapOf("isRead" to true)).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            throw e
        }
    }

    suspend fun deleteNotification(notificationId: String): Result<Unit> = runCatching {
        requireUserId()
        require(notificationId.isNotBlank()) { "Notification ID must not be blank" }
        val docRef = db.collection("notifications").document(notificationId)
        try {
            docRef.delete().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            throw e
        }
    }

    // --- Admin Broadcast Notifications & Per-User Receipts ---
    fun observeBroadcastNotifications(audienceKeys: List<String>?): Flow<List<BroadcastNotification>> = flow {
        val uid = requireUserId()
        val path = "broadcast_notifications"
        val query = if (audienceKeys == null) {
            db.collection(path)
        } else {
            db.collection(path).whereIn("targetAudience", audienceKeys.take(10))
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(BroadcastNotification::class.java, ServerTimestampBehavior.ESTIMATE)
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

    fun observeMyBroadcastReceipts(): Flow<Map<String, BroadcastReceipt>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/broadcast_receipts"
        emitAll(
            db.collection("users")
                .document(uid)
                .collection("broadcast_receipts")
                .snapshots()
                .map { snap ->
                    snap.toObjects(BroadcastReceipt::class.java, ServerTimestampBehavior.ESTIMATE)
                        .associateBy { it.id }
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

    suspend fun sendBroadcastNotification(
        title: String,
        body: String,
        targetAudience: String,
        senderName: String
    ): Result<String> = runCatching {
        val uid = requireUserId()
        val docRef = db.collection("broadcast_notifications").document()
        val payload = mapOf(
            "title" to title.trim(),
            "body" to body.trim(),
            "targetAudience" to targetAudience,
            "createdByUid" to uid,
            "createdByName" to senderName.trim().ifBlank { "Super Service Admin" }.take(80),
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

    suspend fun markBroadcastRead(broadcastId: String): Result<Unit> = runCatching {
        val uid = requireUserId()
        require(broadcastId.isNotBlank()) { "Broadcast ID must not be blank" }
        val docRef = db.collection("users").document(uid).collection("broadcast_receipts").document(broadcastId)
        try {
            val snap = docRef.get().await()
            val alreadyRemoved = snap.getBoolean("isRemoved") == true
            val payload = mapOf(
                "isRead" to true,
                "isRemoved" to alreadyRemoved,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (snap.exists()) {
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

    suspend fun removeBroadcastAfterRead(broadcastId: String): Result<Unit> = runCatching {
        val uid = requireUserId()
        require(broadcastId.isNotBlank()) { "Broadcast ID must not be blank" }
        val docRef = db.collection("users").document(uid).collection("broadcast_receipts").document(broadcastId)
        try {
            val payload = mapOf(
                "isRead" to true,
                "isRemoved" to true,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val snap = docRef.get().await()
            if (snap.exists()) {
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
}
