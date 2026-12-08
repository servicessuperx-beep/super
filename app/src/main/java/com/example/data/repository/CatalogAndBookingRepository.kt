package com.example.data.repository

import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.Booking
import com.example.data.model.ClientFeedback
import com.example.data.model.ServiceItem
import com.example.data.model.ServiceRequest
import com.example.data.model.ServiceSubCategory
import com.example.data.model.ServiceSuggestion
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

class CatalogAndBookingRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    // --- Service Catalog ---
    fun observeServices(): Flow<List<ServiceItem>> = flow {
        val uid = requireUserId()
        val path = "services"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ServiceItem::class.java, ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.category + it.title }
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

    suspend fun createService(service: ServiceItem): Result<String> = runCatching {
        val uid = requireUserId()
        val docRef = db.collection("services").document()
        val payload = mapOf(
            "title" to service.title.trim(),
            "category" to service.category,
            "subCategoryId" to service.subCategoryId.trim().take(128),
            "subCategoryName" to service.subCategoryName.trim().take(80),
            "description" to service.description.trim(),
            "estimatedDuration" to service.estimatedDuration.trim(),
            "priceInr" to service.priceInr,
            "pricingUnit" to service.pricingUnit.trim(),
            "isAvailable" to service.isAvailable,
            "availableSlots" to service.availableSlots,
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

    suspend fun updateServiceAvailability(
        serviceId: String,
        isAvailable: Boolean,
        availableSlots: List<String>
    ): Result<Unit> = runCatching {
        requireUserId()
        val docRef = db.collection("services").document(serviceId)
        val updates = mapOf(
            "isAvailable" to isAvailable,
            "availableSlots" to availableSlots,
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

    suspend fun updateService(service: ServiceItem): Result<Unit> = runCatching {
        requireUserId()
        require(service.id.isNotBlank()) { "Service ID must not be blank for update" }
        val docRef = db.collection("services").document(service.id)
        val updates = mapOf(
            "title" to service.title.trim(),
            "category" to service.category,
            "subCategoryId" to service.subCategoryId.trim().take(128),
            "subCategoryName" to service.subCategoryName.trim().take(80),
            "description" to service.description.trim(),
            "estimatedDuration" to service.estimatedDuration.trim(),
            "priceInr" to service.priceInr,
            "pricingUnit" to service.pricingUnit.trim(),
            "isAvailable" to service.isAvailable,
            "availableSlots" to service.availableSlots.map { it.trim() }.filter { it.isNotEmpty() }.take(12),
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

    suspend fun deleteService(serviceId: String): Result<Unit> = runCatching {
        requireUserId()
        require(serviceId.isNotBlank()) { "Service ID must not be blank for delete" }
        val docRef = db.collection("services").document(serviceId)
        try {
            docRef.delete().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            throw e
        }
    }

    suspend fun seedDefaultServicesIfEmpty(): Result<Int> = runCatching {
        val uid = requireUserId()
        val existing = db.collection("services").limit(1).get().await()
        if (!existing.isEmpty) return@runCatching 0

        val defaults = listOf(
            ServiceItem(
                title = "Commercial Debt Recovery",
                category = "debt_management",
                description = "Structured B2B & commercial overdue recovery with field verification, demand notices, and settlement negotiation.",
                estimatedDuration = "2–4 Weeks",
                priceInr = 12500.0,
                pricingUnit = "base retainer + recovery %",
                isAvailable = true,
                availableSlots = listOf("09:30 AM", "11:30 AM", "03:00 PM")
            ),
            ServiceItem(
                title = "Retail & Loan Default Mediation",
                category = "debt_management",
                description = "Compliant soft-collection outreach, borrower tracing, and EMI restructuring across Kolkata & Howrah.",
                estimatedDuration = "1–3 Weeks",
                priceInr = 6500.0,
                pricingUnit = "per portfolio batch",
                isAvailable = true,
                availableSlots = listOf("10:00 AM", "02:00 PM", "04:30 PM")
            ),
            ServiceItem(
                title = "Legal Notice & Pre-Litigation Audit",
                category = "debt_management",
                description = "Due diligence, debtor asset verification, and documented demand notice preparation for chronic defaults.",
                estimatedDuration = "5–7 Days",
                priceInr = 8500.0,
                pricingUnit = "per case file",
                isAvailable = true,
                availableSlots = listOf("11:00 AM", "03:30 PM")
            ),
            ServiceItem(
                title = "Corporate Facility & Deep Sanitization",
                category = "facility_management",
                description = "Full-premises janitorial upkeep, industrial sanitization, pantry & washroom hygiene management.",
                estimatedDuration = "4–6 Hours",
                priceInr = 4800.0,
                pricingUnit = "per visit",
                isAvailable = true,
                availableSlots = listOf("08:00 AM", "12:00 PM", "04:00 PM")
            ),
            ServiceItem(
                title = "MEP, Electrical & HVAC Preventive Maintenance",
                category = "facility_management",
                description = "Scheduled inspection and servicing of transformers, DG sets, HVAC chillers, and commercial plumbing.",
                estimatedDuration = "3–5 Hours",
                priceInr = 5500.0,
                pricingUnit = "per inspection",
                isAvailable = true,
                availableSlots = listOf("09:00 AM", "01:30 PM", "05:00 PM")
            ),
            ServiceItem(
                title = "24x7 Security & Society Caretaker Staffing",
                category = "facility_management",
                description = "Trained, background-verified facility supervisors, guards, and front-desk caretakers for commercial & residential complexes.",
                estimatedDuration = "Monthly Contract",
                priceInr = 18500.0,
                pricingUnit = "per personnel / month",
                isAvailable = true,
                availableSlots = listOf("10:00 AM", "02:30 PM")
            )
        )

        var count = 0
        for (item in defaults) {
            createService(item.copy(createdByUid = uid)).getOrThrow()
            count++
        }
        count
    }

    // --- Service Sub-Catalogues (Admin-Only Create / Edit / Delete / Restore) ---
    fun observeServiceSubCategories(): Flow<List<ServiceSubCategory>> = flow {
        val uid = requireUserId()
        val path = "service_subcategories"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ServiceSubCategory::class.java, ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareBy<ServiceSubCategory> { it.parentCategory }
                                .thenBy { it.displayOrder }
                                .thenBy { it.name.lowercase() }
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

    suspend fun createServiceSubCategory(subCategory: ServiceSubCategory): Result<String> = runCatching {
        val uid = requireUserId()
        val docRef = db.collection("service_subcategories").document()
        val payload = mapOf(
            "name" to subCategory.name.trim().take(80),
            "parentCategory" to if (subCategory.parentCategory == "debt_management") "debt_management" else "facility_management",
            "description" to subCategory.description.trim().take(250),
            "isActive" to subCategory.isActive,
            "displayOrder" to subCategory.displayOrder.coerceIn(0, 1000),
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

    suspend fun updateServiceSubCategory(subCategory: ServiceSubCategory): Result<Unit> = runCatching {
        requireUserId()
        require(subCategory.id.isNotBlank()) { "Sub-catalogue ID must not be blank" }
        val docRef = db.collection("service_subcategories").document(subCategory.id)
        val updates = mapOf(
            "name" to subCategory.name.trim().take(80),
            "parentCategory" to if (subCategory.parentCategory == "debt_management") "debt_management" else "facility_management",
            "description" to subCategory.description.trim().take(250),
            "isActive" to subCategory.isActive,
            "displayOrder" to subCategory.displayOrder.coerceIn(0, 1000),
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

    suspend fun deleteServiceSubCategory(subCategoryId: String): Result<Unit> = runCatching {
        requireUserId()
        require(subCategoryId.isNotBlank()) { "Sub-catalogue ID must not be blank" }
        val docRef = db.collection("service_subcategories").document(subCategoryId)
        try {
            docRef.delete().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            throw e
        }
    }

    suspend fun seedDefaultServiceSubCategoriesIfEmpty(): Result<Int> = runCatching {
        val uid = requireUserId()
        val existing = db.collection("service_subcategories").limit(1).get().await()
        if (!existing.isEmpty) return@runCatching 0
        val defaults = listOf(
            ServiceSubCategory(
                id = "sub_debt_commercial",
                name = "Commercial Recovery",
                parentCategory = "debt_management",
                description = "B2B invoices, overdue retainers & field verification.",
                isActive = true,
                displayOrder = 1
            ),
            ServiceSubCategory(
                id = "sub_debt_mediation",
                name = "Pre-Legal & Mediation",
                parentCategory = "debt_management",
                description = "Demand notices, borrower tracing & settlement talks.",
                isActive = true,
                displayOrder = 2
            ),
            ServiceSubCategory(
                id = "sub_fac_cleaning",
                name = "Deep Cleaning & Hygiene",
                parentCategory = "facility_management",
                description = "Sanitization, housekeeping & pantry upkeep.",
                isActive = true,
                displayOrder = 1
            ),
            ServiceSubCategory(
                id = "sub_fac_mep_staffing",
                name = "MEP, HVAC & Staffing",
                parentCategory = "facility_management",
                description = "Preventive electrical/HVAC & trained caretakers.",
                isActive = true,
                displayOrder = 2
            )
        )
        defaults.forEach { sub ->
            db.collection("service_subcategories").document(sub.id).set(
                mapOf(
                    "name" to sub.name,
                    "parentCategory" to sub.parentCategory,
                    "description" to sub.description,
                    "isActive" to sub.isActive,
                    "displayOrder" to sub.displayOrder,
                    "createdByUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
        defaults.size
    }

    // --- Bookings ---
    fun observeBookings(isPrivileged: Boolean): Flow<List<Booking>> = flow {
        val uid = requireUserId()
        val path = "bookings"
        val query = if (isPrivileged) {
            db.collection(path)
        } else {
            db.collection(path).whereEqualTo("clientUid", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(Booking::class.java, ServerTimestampBehavior.ESTIMATE)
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

    suspend fun createBooking(booking: Booking): Result<String> = runCatching {
        val uid = requireUserId()
        val docRef = db.collection("bookings").document()
        val payload = mapOf(
            "clientUid" to uid,
            "clientName" to booking.clientName.trim(),
            "clientEmail" to booking.clientEmail.trim(),
            "clientPhone" to booking.clientPhone.trim(),
            "serviceId" to booking.serviceId,
            "serviceTitle" to booking.serviceTitle,
            "category" to booking.category,
            "scheduledDate" to booking.scheduledDate,
            "scheduledSlot" to booking.scheduledSlot,
            "address" to booking.address.trim(),
            "notes" to booking.notes.trim(),
            "estimatedAmount" to booking.estimatedAmount,
            "status" to "pending",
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

    suspend fun updateBookingStatus(
        bookingId: String,
        status: String,
        assignedStaffUid: String? = null,
        assignedStaffName: String? = null
    ): Result<Unit> = runCatching {
        requireUserId()
        val docRef = db.collection("bookings").document(bookingId)
        val updates = mutableMapOf<String, Any>(
            "status" to status,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (!assignedStaffUid.isNullOrBlank()) updates["assignedStaffUid"] = assignedStaffUid
        if (!assignedStaffName.isNullOrBlank()) updates["assignedStaffName"] = assignedStaffName
        try {
            docRef.update(updates).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            throw e
        }
    }

    suspend fun cancelBooking(bookingId: String): Result<Unit> = runCatching {
        requireUserId()
        val docRef = db.collection("bookings").document(bookingId)
        try {
            docRef.update(
                mapOf(
                    "status" to "cancelled",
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

    suspend fun updateBookingDetails(booking: Booking): Result<Unit> = runCatching {
        requireUserId()
        require(booking.id.isNotBlank()) { "Booking ID must not be blank" }
        val docRef = db.collection("bookings").document(booking.id)
        val updates = mutableMapOf<String, Any>(
            "clientName" to booking.clientName.trim(),
            "clientEmail" to booking.clientEmail.trim(),
            "clientPhone" to booking.clientPhone.trim(),
            "serviceTitle" to booking.serviceTitle.trim(),
            "category" to booking.category,
            "scheduledDate" to booking.scheduledDate.trim(),
            "scheduledSlot" to booking.scheduledSlot.trim(),
            "address" to booking.address.trim(),
            "notes" to booking.notes.trim(),
            "estimatedAmount" to booking.estimatedAmount,
            "status" to booking.status,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (!booking.assignedStaffUid.isNullOrBlank()) {
            updates["assignedStaffUid"] = booking.assignedStaffUid
        }
        if (!booking.assignedStaffName.isNullOrBlank()) {
            updates["assignedStaffName"] = booking.assignedStaffName.trim()
        }
        try {
            docRef.update(updates).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            throw e
        }
    }

    suspend fun deleteBooking(bookingId: String): Result<Unit> = runCatching {
        requireUserId()
        require(bookingId.isNotBlank()) { "Booking ID must not be blank" }
        val docRef = db.collection("bookings").document(bookingId)
        try {
            docRef.delete().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            throw e
        }
    }

    // --- Guest & Client Service Requests ---
    fun observeServiceRequests(isPrivileged: Boolean): Flow<List<ServiceRequest>> = flow {
        val uid = requireUserId()
        val path = "service_requests"
        val query = if (isPrivileged) {
            db.collection(path)
        } else {
            db.collection(path).whereEqualTo("requesterUid", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(ServiceRequest::class.java, ServerTimestampBehavior.ESTIMATE)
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

    suspend fun submitServiceRequest(request: ServiceRequest): Result<String> = runCatching {
        val uid = requireUserId()
        val docRef = db.collection("service_requests").document()
        val payload = mapOf(
            "requesterUid" to uid,
            "requesterName" to request.requesterName.trim(),
            "requesterPhone" to request.requesterPhone.trim(),
            "requesterEmail" to request.requesterEmail.trim(),
            "requesterRole" to request.requesterRole,
            "requestType" to request.requestType,
            "subject" to request.subject.trim(),
            "description" to request.description.trim(),
            "location" to request.location.trim(),
            "priority" to request.priority,
            "status" to "new",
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

    suspend fun updateServiceRequest(
        requestId: String,
        status: String,
        assignedStaffUid: String?,
        assignedStaffName: String?,
        staffRemarks: String?
    ): Result<Unit> = runCatching {
        requireUserId()
        val docRef = db.collection("service_requests").document(requestId)
        val updates = mutableMapOf<String, Any>(
            "status" to status,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (!assignedStaffUid.isNullOrBlank()) updates["assignedStaffUid"] = assignedStaffUid
        if (!assignedStaffName.isNullOrBlank()) updates["assignedStaffName"] = assignedStaffName
        if (!staffRemarks.isNullOrBlank()) updates["staffRemarks"] = staffRemarks.trim()
        try {
            docRef.update(updates).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            throw e
        }
    }

    suspend fun updateServiceRequestDetails(request: ServiceRequest): Result<Unit> = runCatching {
        requireUserId()
        require(request.id.isNotBlank()) { "Request ID must not be blank" }
        val docRef = db.collection("service_requests").document(request.id)
        val updates = mutableMapOf<String, Any>(
            "requesterName" to request.requesterName.trim(),
            "requesterPhone" to request.requesterPhone.trim(),
            "requesterEmail" to request.requesterEmail.trim(),
            "requestType" to request.requestType,
            "subject" to request.subject.trim(),
            "description" to request.description.trim(),
            "location" to request.location.trim(),
            "priority" to request.priority,
            "status" to request.status,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (!request.assignedStaffUid.isNullOrBlank()) updates["assignedStaffUid"] = request.assignedStaffUid
        if (!request.assignedStaffName.isNullOrBlank()) updates["assignedStaffName"] = request.assignedStaffName.trim()
        if (!request.staffRemarks.isNullOrBlank()) updates["staffRemarks"] = request.staffRemarks.trim()
        try {
            docRef.update(updates).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            throw e
        }
    }

    suspend fun deleteServiceRequest(requestId: String): Result<Unit> = runCatching {
        requireUserId()
        require(requestId.isNotBlank()) { "Request ID must not be blank" }
        val docRef = db.collection("service_requests").document(requestId)
        try {
            docRef.delete().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            throw e
        }
    }

    // --- Client Satisfaction Feedback ---
    fun observeFeedback(isPrivileged: Boolean): Flow<List<ClientFeedback>> = flow {
        val uid = requireUserId()
        val path = "client_feedback"
        val query = if (isPrivileged) {
            db.collection(path)
        } else {
            db.collection(path).whereEqualTo("clientUid", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(ClientFeedback::class.java, ServerTimestampBehavior.ESTIMATE)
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

    suspend fun submitFeedback(feedback: ClientFeedback): Result<String> = runCatching {
        val uid = requireUserId()
        val docRef = db.collection("client_feedback").document()
        val payload = mapOf(
            "clientUid" to uid,
            "clientName" to feedback.clientName.trim(),
            "serviceTitle" to feedback.serviceTitle.trim(),
            "department" to feedback.department,
            "rating" to feedback.rating.coerceIn(1, 5),
            "comment" to feedback.comment.trim(),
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

    // --- Guest & Client Service Suggestions for Catalogue ---
    fun observeServiceSuggestions(isAdmin: Boolean): Flow<List<ServiceSuggestion>> = flow {
        val uid = requireUserId()
        val path = "service_suggestions"
        val query = if (isAdmin) {
            db.collection(path)
        } else {
            db.collection(path).whereEqualTo("requesterUid", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(ServiceSuggestion::class.java, ServerTimestampBehavior.ESTIMATE)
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

    suspend fun submitServiceSuggestion(suggestion: ServiceSuggestion): Result<String> = runCatching {
        val uid = requireUserId()
        val docRef = db.collection("service_suggestions").document()
        val payload = mapOf(
            "requesterUid" to uid,
            "requesterName" to suggestion.requesterName.trim().ifBlank { "Super Service User" }.take(80),
            "requesterEmail" to suggestion.requesterEmail.trim().take(120),
            "requesterPhone" to suggestion.requesterPhone.trim().take(20),
            "requesterRole" to if (suggestion.requesterRole == "client") "client" else "guest",
            "suggestedTitle" to suggestion.suggestedTitle.trim().take(100),
            "category" to suggestion.category,
            "description" to suggestion.description.trim().take(600),
            "expectedBudgetInr" to suggestion.expectedBudgetInr.coerceAtLeast(0.0),
            "preferredUnit" to suggestion.preferredUnit.trim().ifBlank { "per visit" }.take(60),
            "status" to "pending",
            "adminNotes" to "",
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

    suspend fun updateServiceSuggestionStatus(
        suggestionId: String,
        status: String,
        adminNotes: String
    ): Result<Unit> = runCatching {
        requireUserId()
        require(suggestionId.isNotBlank()) { "Suggestion ID must not be blank" }
        val docRef = db.collection("service_suggestions").document(suggestionId)
        val updates = mapOf(
            "status" to status,
            "adminNotes" to adminNotes.trim().take(400),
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
}
