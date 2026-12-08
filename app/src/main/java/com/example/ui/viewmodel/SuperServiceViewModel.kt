package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.firebase.unwrapFirestoreThrowable
import com.example.data.model.AdminCalendarNote
import com.example.data.model.AdminMfaConfig
import com.example.data.model.AppNotification
import com.example.data.model.AppReleaseConfig
import com.example.data.model.AttendanceLog
import com.example.data.model.Booking
import com.example.data.model.BroadcastNotification
import com.example.data.model.ClientFeedback
import com.example.data.model.ClientMessage
import com.example.data.model.ClientProfile
import com.example.data.model.CompanyInfo
import com.example.data.model.CompanyProfile
import com.example.data.model.ContractRecord
import com.example.data.model.DebtCase
import com.example.data.model.Department
import com.example.data.model.ExpenditureEntry
import com.example.data.model.InternalMessage
import com.example.data.model.Invoice
import com.example.data.model.OfficialDocument
import com.example.data.model.OperationalTask
import com.example.data.model.PaidHoliday
import com.example.data.model.PortalMode
import com.example.data.model.RecycleBinItem
import com.example.data.model.ServiceItem
import com.example.data.model.ServiceRequest
import com.example.data.model.ServiceSubCategory
import com.example.data.model.ServiceSuggestion
import com.example.data.model.StaffMember
import com.example.data.model.StaffSalaryProfile
import com.example.data.model.StockItem
import com.example.data.model.StockUsageLog
import com.example.data.model.TaskFollowUp
import com.example.data.model.UiState
import com.example.data.model.WorkContact
import com.example.data.repository.AdminDocumentsRepository
import com.example.data.repository.CatalogAndBookingRepository
import com.example.data.repository.FinanceAndCommsRepository
import com.example.data.repository.OperationsExtrasRepository
import com.example.data.repository.StaffAndAttendanceRepository
import com.example.util.IstTimeHelper
import com.example.util.NotificationScopeHelper
import com.example.util.OperationsHelpers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalCoroutinesApi::class)
class SuperServiceViewModel(
    private val catalogRepo: CatalogAndBookingRepository,
    private val staffRepo: StaffAndAttendanceRepository,
    private val financeRepo: FinanceAndCommsRepository,
    private val extrasRepo: OperationsExtrasRepository,
    private val adminDocsRepo: AdminDocumentsRepository,
    val currentUserId: String,
    val userEmail: String,
    val userDisplayName: String,
    val isEmailVerified: Boolean
) : ViewModel() {

    val isAdminAccount: Boolean =
        userEmail.equals(CompanyInfo.ADMIN_EMAIL, ignoreCase = true) && isEmailVerified

    private val _selectedPortalOverride = MutableStateFlow<PortalMode?>(null)
    val selectedPortalOverride: StateFlow<PortalMode?> = _selectedPortalOverride.asStateFlow()

    private val _adminMfaVerified = MutableStateFlow(false)
    val adminMfaVerified: StateFlow<Boolean> = _adminMfaVerified.asStateFlow()

    private val _adminMfaConfig = MutableStateFlow<AdminMfaConfig?>(null)
    val adminMfaConfig: StateFlow<AdminMfaConfig?> = _adminMfaConfig.asStateFlow()

    private val _adminMfaLoaded = MutableStateFlow(false)
    val adminMfaLoaded: StateFlow<Boolean> = _adminMfaLoaded.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    val myStaffProfile: StateFlow<UiState<StaffMember?>> = staffRepo.observeMyStaffProfile()
        .toUiState("staff profile")

    private val isApprovedStaffFlow: Flow<Boolean> = myStaffProfile.map { state ->
        (state as? UiState.Success)?.data?.status == "approved"
    }

    private val isPrivilegedFlow: Flow<Boolean> = isApprovedStaffFlow.map { approved ->
        isAdminAccount || approved
    }

    val servicesState: StateFlow<UiState<List<ServiceItem>>> = catalogRepo.observeServices()
        .toUiState("services")

    val serviceSubCategoriesState: StateFlow<UiState<List<ServiceSubCategory>>> =
        catalogRepo.observeServiceSubCategories()
            .toUiState("service sub-catalogues")

    val bookingsState: StateFlow<UiState<List<Booking>>> = isPrivilegedFlow
        .flatMapLatest { privileged -> catalogRepo.observeBookings(privileged) }
        .toUiState("bookings")

    val serviceRequestsState: StateFlow<UiState<List<ServiceRequest>>> = isPrivilegedFlow
        .flatMapLatest { privileged -> catalogRepo.observeServiceRequests(privileged) }
        .toUiState("service requests")

    val feedbackState: StateFlow<UiState<List<ClientFeedback>>> = isPrivilegedFlow
        .flatMapLatest { privileged -> catalogRepo.observeFeedback(privileged) }
        .toUiState("feedback")

    // Staff directory contains staff details/PII/permissions and is strictly Admin-only.
    val allStaffState: StateFlow<UiState<List<StaffMember>>> =
        if (isAdminAccount) {
            staffRepo.observeAllStaffMembers().toUiState("staff directory")
        } else {
            MutableStateFlow(UiState.Success(emptyList()))
        }

    val attendanceState: StateFlow<UiState<List<AttendanceLog>>> = isPrivilegedFlow
        .flatMapLatest { privileged ->
            if (privileged) staffRepo.observeAttendanceLogs(isAdminAccount) else flowOf(emptyList())
        }
        .toUiState("attendance logs")

    val tasksState: StateFlow<UiState<List<OperationalTask>>> = isPrivilegedFlow
        .flatMapLatest { privileged ->
            if (privileged) staffRepo.observeTasks() else flowOf(emptyList())
        }
        .toUiState("tasks")

    val debtCasesState: StateFlow<UiState<List<DebtCase>>> = isPrivilegedFlow
        .flatMapLatest { privileged -> financeRepo.observeDebtCases(privileged) }
        .toUiState("debt cases")

    val invoicesState: StateFlow<UiState<List<Invoice>>> = isPrivilegedFlow
        .flatMapLatest { privileged -> financeRepo.observeInvoices(privileged) }
        .toUiState("invoices")

    val clientsState: StateFlow<UiState<List<ClientProfile>>> = isPrivilegedFlow
        .flatMapLatest { privileged ->
            if (privileged) financeRepo.observeClients() else flowOf(emptyList())
        }
        .toUiState("clients")

    val messagesState: StateFlow<UiState<List<ClientMessage>>> = isPrivilegedFlow
        .flatMapLatest { privileged -> financeRepo.observeClientMessages(privileged) }
        .toUiState("messages")

    private val _activePortalMode = MutableStateFlow<PortalMode?>(null)

    private val broadcastAudienceKeysFlow: Flow<List<String>> =
        combine(_activePortalMode, isApprovedStaffFlow) { mode, approvedStaff ->
            NotificationScopeHelper.broadcastAudiencesForPortal(
                portalMode = mode,
                isPrivilegedUser = isAdminAccount || approvedStaff
            )
        }

    private val targetedBroadcastsFlow: Flow<List<BroadcastNotification>> =
        broadcastAudienceKeysFlow.flatMapLatest { keys ->
            financeRepo.observeBroadcastNotifications(keys)
        }

    val notificationsState: StateFlow<UiState<List<AppNotification>>> =
        combine(
            financeRepo.observeMyNotifications(),
            targetedBroadcastsFlow,
            financeRepo.observeMyBroadcastReceipts(),
            _activePortalMode
        ) { personal, broadcasts, receipts, portalMode ->
            NotificationScopeHelper.filterNotificationsForUserAndPortal(
                personal = personal,
                broadcasts = broadcasts,
                receipts = receipts,
                currentUserId = currentUserId,
                portalMode = portalMode,
                isAdminUser = isAdminAccount
            )
        }.toUiState("notifications")

    val broadcastNotificationsState: StateFlow<UiState<List<BroadcastNotification>>> =
        if (isAdminAccount) {
            financeRepo.observeBroadcastNotifications(null).toUiState("broadcast notifications")
        } else {
            MutableStateFlow(UiState.Success(emptyList()))
        }

    val serviceSuggestionsState: StateFlow<UiState<List<ServiceSuggestion>>> =
        catalogRepo.observeServiceSuggestions(isAdminAccount)
            .toUiState("service suggestions")

    val expendituresState: StateFlow<UiState<List<ExpenditureEntry>>> =
        combine(isPrivilegedFlow, _activePortalMode) { privileged, mode ->
            privileged to mode
        }.flatMapLatest { (privileged, mode) ->
            if (!privileged) {
                flowOf(emptyList())
            } else {
                adminDocsRepo.observeExpenditures().map { entries ->
                    when (mode) {
                        PortalMode.ADMIN -> if (isAdminAccount) {
                            entries.filter { it.createdByRole != "staff" }
                        } else {
                            emptyList()
                        }
                        PortalMode.STAFF -> entries.filter {
                            it.createdByRole == "staff" || !isAdminAccount
                        }
                        else -> entries
                    }
                }
            }
        }.toUiState("expenditures")

    val departmentsState: StateFlow<UiState<List<Department>>> =
        extrasRepo.observeDepartments()
            .toUiState("departments")

    val workContactsState: StateFlow<UiState<List<WorkContact>>> =
        combine(isPrivilegedFlow, _activePortalMode) { privileged, mode ->
            privileged && mode != PortalMode.GUEST_USER
        }
            .flatMapLatest { showDirectory -> extrasRepo.observeWorkContacts(showDirectory) }
            .toUiState("work contacts")

    val internalMessagesState: StateFlow<UiState<List<InternalMessage>>> =
        extrasRepo.observeMyInternalMessages()
            .toUiState("internal messages")

    val recycleBinState: StateFlow<UiState<List<RecycleBinItem>>> =
        if (isAdminAccount) {
            extrasRepo.observeRecycleBin().toUiState("recycle bin")
        } else {
            MutableStateFlow(UiState.Success(emptyList()))
        }

    val companyProfileState: StateFlow<CompanyProfile> =
        adminDocsRepo.observeCompanyProfile()
            .catch { error ->
                Log.w(TAG, "Error observing company profile", unwrapFirestoreThrowable(error))
                emit(CompanyProfile())
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = CompanyProfile()
            )

    val appReleaseState: StateFlow<AppReleaseConfig> =
        adminDocsRepo.observeAppReleaseConfig()
            .catch { error ->
                if (error is CancellationException && unwrapFirestoreThrowable(error) == null) {
                    throw error
                }
                Log.w(TAG, "Error observing app release config", unwrapFirestoreThrowable(error) ?: error)
                emit(AppReleaseConfig())
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = AppReleaseConfig()
            )

    val taskFollowUpsState: StateFlow<UiState<List<TaskFollowUp>>> = isPrivilegedFlow
        .flatMapLatest { privileged ->
            if (privileged) adminDocsRepo.observeTaskFollowUps() else flowOf(emptyList())
        }
        .toUiState("task follow-ups")

    val officialDocumentsState: StateFlow<UiState<List<OfficialDocument>>> =
        if (isAdminAccount) {
            adminDocsRepo.observeOfficialDocuments().toUiState("official documents")
        } else {
            MutableStateFlow(UiState.Success(emptyList()))
        }

    val adminCalendarNotesState: StateFlow<UiState<List<AdminCalendarNote>>> =
        if (isAdminAccount) {
            adminDocsRepo.observeAdminCalendarNotes().toUiState("admin calendar notebook")
        } else {
            MutableStateFlow(UiState.Success(emptyList()))
        }

    val staffSalariesState: StateFlow<UiState<List<StaffSalaryProfile>>> = isPrivilegedFlow
        .flatMapLatest { privileged ->
            if (privileged) staffRepo.observeStaffSalaries(isAdminAccount) else flowOf(emptyList())
        }
        .toUiState("staff salaries")

    val paidHolidaysState: StateFlow<UiState<List<PaidHoliday>>> = isPrivilegedFlow
        .flatMapLatest { privileged ->
            if (privileged) staffRepo.observePaidHolidays() else flowOf(emptyList())
        }
        .toUiState("paid holidays")

    val stockItemsState: StateFlow<UiState<List<StockItem>>> = isPrivilegedFlow
        .flatMapLatest { privileged ->
            if (privileged) extrasRepo.observeStockItems() else flowOf(emptyList())
        }
        .toUiState("stock & inventory register")

    val stockUsagesState: StateFlow<UiState<List<StockUsageLog>>> = isPrivilegedFlow
        .flatMapLatest { privileged ->
            if (privileged) extrasRepo.observeStockUsages() else flowOf(emptyList())
        }
        .toUiState("stock usage logs")

    val contractsState: StateFlow<UiState<List<ContractRecord>>> =
        if (isAdminAccount) {
            adminDocsRepo.observeContracts().toUiState("contracts")
        } else {
            MutableStateFlow(UiState.Success(emptyList()))
        }

    private val purgedBinIds = mutableSetOf<String>()
    private val autoFollowUpSyncKeys = mutableSetOf<String>()
    private val autoContractReminderKeys = mutableSetOf<String>()

    init {
        if (isAdminAccount) {
            loadAdminMfaConfig()
        }
        observeWorkContactSync()
        observePendingTasksFollowUpSync()
        if (isAdminAccount) {
            observeRecycleBinAutoPurge()
            observeContractExpiryReminders()
        }
    }

    private fun observeContractExpiryReminders() {
        viewModelScope.launch {
            combine(contractsState, invoicesState) { cState, iState ->
                val contracts = (cState as? UiState.Success)?.data ?: return@combine null
                val invoices = (iState as? UiState.Success)?.data ?: emptyList()
                contracts to invoices
            }.collect { pair ->
                val (contracts, invoices) = pair ?: return@collect
                val todayIst = IstTimeHelper.formatDateKeyIst()
                contracts.forEach { contract ->
                    if (!contract.reminderEnabled || contract.id.isBlank()) return@forEach
                    val summary = OperationsHelpers.computeContractSummary(
                        contract = contract,
                        invoices = invoices,
                        todayIso = todayIst
                    )
                    if (summary.isExpiringWithinOneMonth &&
                        contract.lastReminderSentDateKey != todayIst &&
                        autoContractReminderKeys.add("${contract.id}_$todayIst")
                    ) {
                        val outstandingText = if (summary.outstandingInr > 0.0) {
                            " Outstanding: Rs ${"%,.0f".format(java.util.Locale.US, summary.outstandingInr)}."
                        } else {
                            ""
                        }
                        val daysMsg = if (summary.daysUntilEnd == 0L) {
                            "ends TODAY (${contract.endDate})"
                        } else {
                            "ends in ${summary.daysUntilEnd} day(s) on ${contract.endDate}"
                        }
                        financeRepo.sendNotification(
                            recipientUid = currentUserId,
                            title = "Contract End Reminder: ${contract.buyerName}",
                            body = "${contract.contractNumber} (${contract.title}) $daysMsg.$outstandingText",
                            type = "contract_expiry",
                            relatedId = contract.id
                        )
                        adminDocsRepo.markContractReminderSent(contract.id, todayIst)
                    }
                }
            }
        }
    }

    private fun observeWorkContactSync() {
        if (isAdminAccount) {
            viewModelScope.launch {
                extrasRepo.upsertMyWorkContact(
                    WorkContact(
                        uid = currentUserId,
                        displayName = "${CompanyInfo.NAME} Admin",
                        email = userEmail,
                        phone = CompanyInfo.MOBILE,
                        role = "admin",
                        roleTitle = "System Admin",
                        department = "Administration"
                    )
                )
            }
        }
        viewModelScope.launch {
            myStaffProfile.collect { staffState ->
                if (staffState is UiState.Loading) return@collect
                val staff = (staffState as? UiState.Success)?.data
                val contact = when {
                    isAdminAccount -> WorkContact(
                        uid = currentUserId,
                        displayName = "${CompanyInfo.NAME} Admin",
                        email = userEmail,
                        phone = CompanyInfo.MOBILE,
                        role = "admin",
                        roleTitle = "System Admin",
                        department = "Administration"
                    )
                    staff?.status == "approved" -> WorkContact(
                        uid = currentUserId,
                        displayName = staff.fullName.ifBlank { userDisplayName },
                        email = staff.email.ifBlank { userEmail },
                        phone = staff.phone,
                        role = "staff",
                        roleTitle = staff.roleTitle,
                        department = staff.department
                    )
                    else -> WorkContact(
                        uid = currentUserId,
                        displayName = userDisplayName.ifBlank { userEmail.substringBefore("@") }.ifBlank { "Client" },
                        email = userEmail,
                        phone = "",
                        role = "client",
                        roleTitle = "Client / Guest",
                        department = "Client Account"
                    )
                }
                extrasRepo.upsertMyWorkContact(contact)
            }
        }
    }

    private fun observePendingTasksFollowUpSync() {
        viewModelScope.launch {
            tasksState.collect { state ->
                val tasks = (state as? UiState.Success)?.data ?: return@collect
                val staffList = (allStaffState.value as? UiState.Success)?.data ?: emptyList()
                val existingFollowUps = (taskFollowUpsState.value as? UiState.Success)?.data ?: emptyList()
                tasks.forEach { task ->
                    val shouldSync = task.status in listOf("todo", "pending", "in_progress") ||
                        existingFollowUps.any { it.id == "auto_task_${task.id}" && it.status != "closed" }
                    if (shouldSync && autoFollowUpSyncKeys.add("${task.id}|${task.status}")) {
                        val staffPhone = staffList.firstOrNull { it.uid == task.assignedStaffUid }?.phone.orEmpty()
                        adminDocsRepo.upsertAutoFollowUpForTask(task.id, task, staffPhone)
                    }
                }
            }
        }
    }

    private fun observeRecycleBinAutoPurge() {
        viewModelScope.launch {
            extrasRepo.purgeExpiredRecycleBinItems()
        }
        viewModelScope.launch {
            recycleBinState.collect { state ->
                val items = (state as? UiState.Success)?.data ?: return@collect
                val nowMs = System.currentTimeMillis()
                items.filter { item ->
                    (item.expiresAtMs in 1..nowMs) ||
                        (item.deletedAtMs > 0L && nowMs >= item.deletedAtMs + CompanyInfo.RECYCLE_BIN_RETENTION_MS)
                }.forEach { expired ->
                    if (purgedBinIds.add(expired.id)) {
                        extrasRepo.permanentlyDeleteFromRecycleBin(expired.id)
                            .onFailure { purgedBinIds.remove(expired.id) }
                    }
                }
            }
        }
        viewModelScope.launch {
            while (isActive) {
                delay(900_000L)
                extrasRepo.purgeExpiredRecycleBinItems()
            }
        }
    }

    private fun <T> Flow<T>.toUiState(label: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val root = unwrapFirestoreThrowable(error)
                Log.w(TAG, "Error observing $label", root)
                emit(UiState.Error(root.message ?: "Failed to load $label"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    fun clearMessage() {
        _actionMessage.value = null
    }

    fun showMessage(msg: String) {
        _actionMessage.value = msg
    }

    fun selectPortalMode(mode: PortalMode?) {
        _selectedPortalOverride.value = mode
    }

    fun setActivePortalMode(mode: PortalMode) {
        _activePortalMode.value = mode
    }

    fun loadAdminMfaConfig() {
        viewModelScope.launch {
            val res = staffRepo.getAdminMfaConfig()
            res.onSuccess { config ->
                _adminMfaConfig.value = config
                _adminMfaLoaded.value = true
            }.onFailure { err ->
                _adminMfaLoaded.value = true
                _actionMessage.value = err.message ?: "Unable to verify MFA configuration"
            }
        }
    }

    fun completeAdminMfaSetup(
        totpSecretBase32: String,
        pinHashSha256: String,
        biometricEnabled: Boolean
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            staffRepo.saveAdminMfaConfig(totpSecretBase32, pinHashSha256, biometricEnabled)
                .onSuccess {
                    _adminMfaConfig.value = AdminMfaConfig(
                        adminUid = currentUserId,
                        adminEmail = CompanyInfo.ADMIN_EMAIL,
                        totpSecretBase32 = totpSecretBase32,
                        pinHashSha256 = pinHashSha256,
                        biometricEnabled = biometricEnabled,
                        mfaEnabled = true
                    )
                    _adminMfaVerified.value = true
                    seedCatalogIfNeeded()
                    seedSubCategoriesIfNeeded()
                    seedDepartmentsIfNeeded()
                    seedCompanyProfileIfNeeded()
                }
                .onFailure { _actionMessage.value = it.message ?: "Failed to save MFA setup" }
            _isBusy.value = false
        }
    }

    fun markAdminMfaVerified() {
        _adminMfaVerified.value = true
        seedCatalogIfNeeded()
        seedSubCategoriesIfNeeded()
        seedDepartmentsIfNeeded()
        seedCompanyProfileIfNeeded()
    }

    fun seedCatalogIfNeeded() {
        if (!isAdminAccount) return
        viewModelScope.launch {
            catalogRepo.seedDefaultServicesIfEmpty()
                .onSuccess { added ->
                    if (added > 0) {
                        _actionMessage.value = "Published $added Super Service catalog offerings"
                    }
                }
        }
    }

    fun seedSubCategoriesIfNeeded() {
        if (!isAdminAccount) return
        viewModelScope.launch {
            catalogRepo.seedDefaultServiceSubCategoriesIfEmpty()
        }
    }

    fun seedDepartmentsIfNeeded() {
        if (!isAdminAccount) return
        viewModelScope.launch {
            extrasRepo.seedDefaultDepartmentsIfEmpty()
        }
    }

    fun seedCompanyProfileIfNeeded() {
        if (!isAdminAccount) return
        viewModelScope.launch {
            adminDocsRepo.seedCompanyProfileIfEmpty()
        }
    }

    // --- Service Catalog & Booking Actions ---
    fun addService(item: ServiceItem) {
        runAction("Service added to catalog") {
            catalogRepo.createService(item).getOrThrow()
        }
    }

    fun updateServiceAvailability(serviceId: String, isAvailable: Boolean, slots: List<String>) {
        runAction("Service availability updated") {
            catalogRepo.updateServiceAvailability(serviceId, isAvailable, slots).getOrThrow()
        }
    }

    fun updateService(item: ServiceItem) {
        if (!isAdminAccount) {
            _actionMessage.value = "Only Admin can edit catalog services"
            return
        }
        runAction("Catalog service updated") {
            catalogRepo.updateService(item).getOrThrow()
        }
    }

    fun deleteService(serviceId: String) {
        if (!isAdminAccount) {
            _actionMessage.value = "Only Admin can remove catalog services"
            return
        }
        val svc = ((servicesState.value as? UiState.Success)?.data ?: emptyList()).firstOrNull { it.id == serviceId }
        runAction("Service moved to Recycle Bin (60 days)") {
            extrasRepo.archiveAndDeleteDocument(
                entityType = "service",
                originalCollection = "services",
                originalDocId = serviceId,
                displayTitle = svc?.title ?: "Catalog Service",
                displaySubtitle = svc?.let { "${it.category} • Rs ${it.priceInr.toInt()}" } ?: serviceId
            ).getOrThrow()
        }
    }

    // --- Service Sub-Catalogues (Admin Only Create / Edit / Delete / Restore) ---
    fun createServiceSubCategory(subCategory: ServiceSubCategory) {
        if (!isAdminAccount) {
            _actionMessage.value = "Only Admin can create sub-catalogues"
            return
        }
        runAction("Sub-catalogue '${subCategory.name}' added") {
            catalogRepo.createServiceSubCategory(subCategory).getOrThrow()
        }
    }

    fun updateServiceSubCategory(subCategory: ServiceSubCategory) {
        if (!isAdminAccount) {
            _actionMessage.value = "Only Admin can edit sub-catalogues"
            return
        }
        runAction("Sub-catalogue '${subCategory.name}' updated") {
            catalogRepo.updateServiceSubCategory(subCategory).getOrThrow()
        }
    }

    fun deleteServiceSubCategory(subCategoryId: String) {
        if (!isAdminAccount) {
            _actionMessage.value = "Only Admin can delete sub-catalogues"
            return
        }
        val sub = ((serviceSubCategoriesState.value as? UiState.Success)?.data ?: emptyList())
            .firstOrNull { it.id == subCategoryId }
        runAction("Sub-catalogue moved to Recycle Bin (60 days)") {
            extrasRepo.archiveAndDeleteDocument(
                entityType = "service_subcategory",
                originalCollection = "service_subcategories",
                originalDocId = subCategoryId,
                displayTitle = sub?.name ?: "Sub-Catalogue",
                displaySubtitle = sub?.let { "${it.parentCategory} • ${it.description.ifBlank { "Catalogue Sub-Category" }}" }
                    ?: subCategoryId
            ).getOrThrow()
        }
    }

    fun createBooking(booking: Booking) {
        runAction("Booking confirmed and sent to Super Service desk") {
            catalogRepo.createBooking(booking).getOrThrow()
        }
    }

    fun updateBookingStatus(
        booking: Booking,
        newStatus: String,
        staffUid: String? = null,
        staffName: String? = null
    ) {
        runAction("Booking updated to $newStatus") {
            catalogRepo.updateBookingStatus(booking.id, newStatus, staffUid, staffName).getOrThrow()
            financeRepo.sendNotification(
                recipientUid = booking.clientUid,
                title = "Booking Update: ${booking.serviceTitle}",
                body = "Your booking on ${booking.scheduledDate} (${booking.scheduledSlot}) is now $newStatus.",
                type = "booking_update",
                relatedId = booking.id
            )
        }
    }

    fun cancelBooking(bookingId: String) {
        runAction("Booking cancelled") {
            catalogRepo.cancelBooking(bookingId).getOrThrow()
        }
    }

    fun updateBookingDetails(booking: Booking) {
        if (!isAdminAccount) {
            _actionMessage.value = "Only Admin can edit booking details"
            return
        }
        runAction("Booking details updated") {
            catalogRepo.updateBookingDetails(booking).getOrThrow()
        }
    }

    fun deleteBooking(bookingId: String) {
        if (!isAdminAccount) {
            _actionMessage.value = "Only Admin can delete bookings"
            return
        }
        val bk = ((bookingsState.value as? UiState.Success)?.data ?: emptyList()).firstOrNull { it.id == bookingId }
        runAction("Booking moved to Recycle Bin (60 days)") {
            extrasRepo.archiveAndDeleteDocument(
                entityType = "booking",
                originalCollection = "bookings",
                originalDocId = bookingId,
                displayTitle = bk?.serviceTitle ?: "Booking",
                displaySubtitle = bk?.let { "${it.clientName} • ${it.scheduledDate}" } ?: bookingId
            ).getOrThrow()
        }
    }

    // --- Guest & Client Service Requests ---
    fun submitServiceRequest(request: ServiceRequest) {
        runAction("Service request submitted to Admin & Staff portal") {
            catalogRepo.submitServiceRequest(request).getOrThrow()
        }
    }

    fun updateServiceRequest(
        req: ServiceRequest,
        newStatus: String,
        staffUid: String?,
        staffName: String?,
        remarks: String?
    ) {
        runAction("Request updated to $newStatus") {
            catalogRepo.updateServiceRequest(req.id, newStatus, staffUid, staffName, remarks).getOrThrow()
            if (newStatus == "resolved") {
                val matchingUnread = ((notificationsState.value as? UiState.Success)?.data ?: emptyList())
                    .filter { !it.isRead && it.relatedId == req.id && it.recipientUid == currentUserId }
                matchingUnread.forEach { financeRepo.markNotificationRead(it.id) }
            }
            if (req.requesterUid.isNotBlank() && req.requesterUid != currentUserId) {
                financeRepo.sendNotification(
                    recipientUid = req.requesterUid,
                    title = "Service Request Update: ${req.subject}",
                    body = "Status changed to $newStatus${if (!remarks.isNullOrBlank()) " — $remarks" else "."}",
                    type = "request_update",
                    relatedId = req.id
                )
            }
            if (!staffUid.isNullOrBlank() && staffUid != currentUserId && newStatus != "resolved") {
                financeRepo.sendNotification(
                    recipientUid = staffUid,
                    title = "Assigned Request: ${req.subject}",
                    body = "${req.priority.uppercase()} • ${req.location} (${req.requesterName})",
                    type = "request_update",
                    relatedId = req.id
                )
            }
        }
    }

    fun updateServiceRequestDetails(req: ServiceRequest) {
        if (!isAdminAccount) {
            _actionMessage.value = "Only Admin can edit service requests"
            return
        }
        runAction("Service request updated") {
            catalogRepo.updateServiceRequestDetails(req).getOrThrow()
            if (req.status == "resolved") {
                val matchingUnread = ((notificationsState.value as? UiState.Success)?.data ?: emptyList())
                    .filter { !it.isRead && it.relatedId == req.id && it.recipientUid == currentUserId }
                matchingUnread.forEach { financeRepo.markNotificationRead(it.id) }
            }
        }
    }

    fun deleteServiceRequest(requestId: String) {
        if (!isAdminAccount) {
            _actionMessage.value = "Only Admin can delete service requests"
            return
        }
        val req = ((serviceRequestsState.value as? UiState.Success)?.data ?: emptyList()).firstOrNull { it.id == requestId }
        runAction("Service request moved to Recycle Bin (60 days)") {
            extrasRepo.archiveAndDeleteDocument(
                entityType = "service_request",
                originalCollection = "service_requests",
                originalDocId = requestId,
                displayTitle = req?.subject ?: "Service Request",
                displaySubtitle = req?.let { "${it.requesterName} • ${it.status}" } ?: requestId
            ).getOrThrow()
        }
    }

    // --- Staff Registration, Approval, Admin Edit/Delete & GPS Attendance ---
    fun registerAsStaff(fullName: String, phone: String, roleTitle: String, department: String) {
        runAction("Staff registration submitted for Admin approval") {
            staffRepo.registerAsStaff(fullName, userEmail, phone, roleTitle, department).getOrThrow()
        }
    }

    fun updateStaffApproval(
        staff: StaffMember,
        status: String,
        roleTitle: String,
        department: String,
        permissions: List<String>
    ) {
        runAction("Staff ${staff.fullName} updated ($status)") {
            staffRepo.updateStaffApprovalAndPermissions(staff.uid, status, roleTitle, department, permissions).getOrThrow()
            if (status == "approved") {
                extrasRepo.upsertMyWorkContact(
                    WorkContact(
                        uid = staff.uid,
                        displayName = staff.fullName.ifBlank { staff.email.substringBefore("@") },
                        email = staff.email,
                        phone = staff.phone,
                        role = "staff",
                        roleTitle = roleTitle.ifBlank { staff.roleTitle },
                        department = department.ifBlank { staff.department }
                    )
                )
            }
            financeRepo.sendNotification(
                recipientUid = staff.uid,
                title = "Staff Portal Status: ${status.uppercase()}",
                body = "Admin updated your role to $roleTitle ($department) with ${permissions.size} permissions.",
                type = "staff_approval",
                relatedId = staff.uid
            )
        }
    }

    fun updateStaffMemberByAdmin(staff: StaffMember) {
        if (!isAdminAccount) {
            _actionMessage.value = "Only Admin can edit staff details"
            return
        }
        runAction("Staff details updated for ${staff.fullName}") {
            staffRepo.updateStaffMemberByAdmin(staff).getOrThrow()
            if (staff.status == "approved") {
                extrasRepo.upsertMyWorkContact(
                    WorkContact(
                        uid = staff.uid,
                        displayName = staff.fullName.ifBlank { staff.email.substringBefore("@") },
                        email = staff.email,
                        phone = staff.phone,
                        role = "staff",
                        roleTitle = staff.roleTitle,
                        department = staff.department
                    )
                )
            }
            financeRepo.sendNotification(
                recipientUid = staff.uid,
                title = "Staff Profile Updated (${staff.status.uppercase()})",
                body = "Admin updated your details: ${staff.roleTitle} (${staff.department}), ${staff.permissions.size} permissions.",
                type = "staff_approval",
                relatedId = staff.uid
            )
        }
    }

    fun deleteStaffMember(staffUid: String) {
        if (!isAdminAccount) {
            _actionMessage.value = "Only Admin can remove staff records"
            return
        }
        val staff = ((allStaffState.value as? UiState.Success)?.data ?: emptyList()).firstOrNull { it.uid == staffUid }
        runAction("Staff record moved to Recycle Bin (60 days)") {
            extrasRepo.archiveAndDeleteDocument(
                entityType = "staff_member",
                originalCollection = "staff_members",
                originalDocId = staffUid,
                displayTitle = staff?.fullName ?: "Staff Member",
                displaySubtitle = staff?.let { "${it.roleTitle} • ${it.department}" } ?: staffUid
            ).getOrThrow()
        }
    }

    fun deleteAttendanceLog(logId: String) {
        if (!isAdminAccount) {
            _actionMessage.value = "Only Admin can delete attendance logs"
            return
        }
        val log = ((attendanceState.value as? UiState.Success)?.data ?: emptyList()).firstOrNull { it.id == logId }
        runAction("Attendance log moved to Recycle Bin (60 days)") {
            extrasRepo.archiveAndDeleteDocument(
                entityType = "attendance_log",
                originalCollection = "attendance_logs",
                originalDocId = logId,
                displayTitle = log?.let { "${it.staffName} (${it.dateKey})" } ?: "Attendance Log",
                displaySubtitle = log?.checkInAddress ?: logId
            ).getOrThrow()
        }
    }

    fun saveAttendanceRemark(logId: String, remark: String, remarkCategory: String) {
        if (!isAdminAccount) {
            _actionMessage.value = "Only Admin can add or manage attendance remarks"
            return
        }
        if (remark.trim().isBlank() && remarkCategory.isBlank()) {
            _actionMessage.value = "Enter a remark or choose a flag category"
            return
        }
        val adminName = userDisplayName.ifBlank { "Super Service Admin" }
        val statusMsg = if (remarkCategory == "false_attendance") {
            "False attendance remark saved"
        } else {
            "Attendance remark saved"
        }
        runAction(statusMsg) {
            staffRepo.updateAttendanceRemark(
                logId = logId,
                remark = remark,
                remarkCategory = remarkCategory,
                adminName = adminName
            ).getOrThrow()
        }
    }

    fun deleteAttendanceRemark(log: AttendanceLog) {
        if (!isAdminAccount) {
            _actionMessage.value = "Only Admin can delete attendance remarks"
            return
        }
        if (!log.hasAdminRemark()) {
            _actionMessage.value = "No admin remark present on this record"
            return
        }
        runAction("Attendance remark moved to Recycle Bin (60 days)") {
            extrasRepo.archiveAndClearAttendanceRemark(log).getOrThrow()
        }
    }

    fun updateAttendanceWorkedHours(
        logId: String,
        checkInTimeMs: Long,
        checkOutTimeMs: Long,
        note: String
    ) {
        if (!isAdminAccount) {
            _actionMessage.value = "Only Admin can edit staff worked hours"
            return
        }
        if (checkInTimeMs <= 0L || checkOutTimeMs < checkInTimeMs) {
            _actionMessage.value = "Worked hours / check-out time must be valid and after check-in"
            return
        }
        val existing = ((attendanceState.value as? UiState.Success)?.data ?: emptyList())
            .firstOrNull { it.id == logId }
        val adminName = userDisplayName.ifBlank { "Super Service Admin" }
        val editedHours = (checkOutTimeMs - checkInTimeMs) / 3_600_000.0
        runAction("Worked hours updated to ${"%.2f".format(java.util.Locale.US, editedHours)} hrs") {
            staffRepo.updateAttendanceWorkedHours(
                logId = logId,
                checkInTimeMs = checkInTimeMs,
                checkOutTimeMs = checkOutTimeMs,
                currentCheckOutAddress = existing?.checkOutAddress,
                adminName = adminName,
                note = note
            ).getOrThrow()
        }
    }

    // --- Editable Departments (Admin Only) ---
    fun createDepartment(dept: Department) {
        if (!isAdminAccount) {
            _actionMessage.value = "Only Admin can create departments"
            return
        }
        runAction("Department ${dept.name} created") {
            extrasRepo.createDepartment(dept).getOrThrow()
        }
    }

    fun updateDepartment(dept: Department) {
        if (!isAdminAccount) {
            _actionMessage.value = "Only Admin can edit departments"
            return
        }
        runAction("Department ${dept.name} updated") {
            extrasRepo.updateDepartment(dept).getOrThrow()
        }
    }

    fun deleteDepartment(deptId: String) {
        if (!isAdminAccount) {
            _actionMessage.value = "Only Admin can delete departments"
            return
        }
        val dept = ((departmentsState.value as? UiState.Success)?.data ?: emptyList()).firstOrNull { it.id == deptId }
        runAction("Department moved to Recycle Bin (60 days)") {
            extrasRepo.archiveAndDeleteDocument(
                entityType = "department",
                originalCollection = "departments",
                originalDocId = deptId,
                displayTitle = dept?.name ?: "Department",
                displaySubtitle = dept?.let { "${it.code} • Head: ${it.headName}" } ?: deptId
            ).getOrThrow()
        }
    }

    // --- Managed Client Directory (Admin CRUD) ---
    fun createClient(client: ClientProfile) {
        if (!isAdminAccount) {
            _actionMessage.value = "Only Admin can add clients"
            return
        }
        runAction("Client ${client.clientName} added to directory") {
            financeRepo.createClient(client).getOrThrow()
        }
    }

    fun updateClient(client: ClientProfile) {
        if (!isAdminAccount) {
            _actionMessage.value = "Only Admin can edit client details"
            return
        }
        runAction("Client ${client.clientName} updated") {
            financeRepo.updateClient(client).getOrThrow()
        }
    }

    fun deleteClient(clientId: String) {
        if (!isAdminAccount) {
            _actionMessage.value = "Only Admin can delete clients"
            return
        }
        val client = ((clientsState.value as? UiState.Success)?.data ?: emptyList()).firstOrNull { it.id == clientId }
        runAction("Client moved to Recycle Bin (60 days)") {
            extrasRepo.archiveAndDeleteDocument(
                entityType = "client",
                originalCollection = "clients",
                originalDocId = clientId,
                displayTitle = client?.clientName ?: "Client",
                displaySubtitle = client?.let { "${it.phone} • ${it.status}" } ?: clientId
            ).getOrThrow()
        }
    }

    fun checkInAttendance(
        staffName: String,
        roleTitle: String,
        dateKey: String,
        monthKey: String,
        lat: Double,
        lng: Double,
        address: String,
        summary: String,
        capturedTimeMs: Long = System.currentTimeMillis(),
        timeSource: String = "internet_verified"
    ) {
        val effectiveTimeMs = if (capturedTimeMs > 0L) capturedTimeMs else System.currentTimeMillis()
        val istDateKey = IstTimeHelper.formatDateKeyIst(effectiveTimeMs)
        val istMonthKey = IstTimeHelper.formatMonthKeyIst(effectiveTimeMs)
        val timeLabel = IstTimeHelper.formatTimeSecondsIst(effectiveTimeMs)
        val coordsLabel = IstTimeHelper.formatLatLng(lat, lng)
        runAction("Verified IST Check-In at $timeLabel ($coordsLabel) • Notified Admin") {
            val logId = staffRepo.checkInAttendance(
                staffName = staffName,
                roleTitle = roleTitle,
                dateKey = istDateKey,
                monthKey = istMonthKey,
                lat = lat,
                lng = lng,
                address = address,
                workSummary = summary,
                recordedTimeMs = effectiveTimeMs,
                timeSource = timeSource
            ).getOrThrow()
            notifyAdminAttendance(
                logId = logId,
                staffName = staffName,
                actionLabel = "Checked In",
                timeLabel = timeLabel,
                address = address,
                coordsLabel = coordsLabel
            )
        }
    }

    fun checkOutAttendance(
        logId: String,
        lat: Double,
        lng: Double,
        address: String,
        summary: String,
        capturedTimeMs: Long = System.currentTimeMillis(),
        timeSource: String = "internet_verified"
    ) {
        val effectiveTimeMs = if (capturedTimeMs > 0L) capturedTimeMs else System.currentTimeMillis()
        val timeLabel = IstTimeHelper.formatTimeSecondsIst(effectiveTimeMs)
        val coordsLabel = IstTimeHelper.formatLatLng(lat, lng)
        val existingLog = ((attendanceState.value as? UiState.Success)?.data ?: emptyList())
            .firstOrNull { it.id == logId }
        val staffName = existingLog?.staffName?.takeIf { it.isNotBlank() }
            ?: ((myStaffProfile.value as? UiState.Success)?.data?.fullName?.takeIf { it.isNotBlank() })
            ?: userDisplayName.ifBlank { "Staff Member" }
        val workedNote = if (existingLog != null && existingLog.checkInTimeMs > 0L && effectiveTimeMs >= existingLog.checkInTimeMs) {
            val hrs = (effectiveTimeMs - existingLog.checkInTimeMs) / 3_600_000.0
            "Worked: %.2f hrs".format(Locale.US, hrs)
        } else {
            ""
        }
        runAction("Verified IST Check-Out at $timeLabel ($coordsLabel) • Notified Admin") {
            staffRepo.checkOutAttendance(
                logId = logId,
                lat = lat,
                lng = lng,
                address = address,
                workSummary = summary,
                recordedTimeMs = effectiveTimeMs,
                timeSource = timeSource
            ).getOrThrow()
            notifyAdminAttendance(
                logId = logId,
                staffName = staffName,
                actionLabel = "Checked Out",
                timeLabel = timeLabel,
                address = address,
                coordsLabel = coordsLabel,
                extraDetail = workedNote
            )
        }
    }

    private suspend fun resolveAdminRecipientUids(): List<String> {
        val cachedAdminUids = ((workContactsState.value as? UiState.Success)?.data ?: emptyList())
            .filter { it.role == "admin" }
            .mapNotNull { it.uid.trim().takeIf(String::isNotBlank) }
        val remoteAdminUids = extrasRepo.fetchAdminContactUids()
        val selfIfAdmin = if (isAdminAccount) listOf(currentUserId) else emptyList()
        return (cachedAdminUids + remoteAdminUids + selfIfAdmin)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
    }

    private suspend fun notifyAdminAttendance(
        logId: String,
        staffName: String,
        actionLabel: String,
        timeLabel: String,
        address: String,
        coordsLabel: String,
        extraDetail: String = ""
    ) {
        val recipients = resolveAdminRecipientUids()
        if (recipients.isEmpty()) {
            Log.w(TAG, "No Admin recipient UID found in work_contacts for attendance_alert ($logId)")
            return
        }
        val displayStaff = staffName.ifBlank { userDisplayName.ifBlank { "Staff Member" } }
        val title = "Attendance $actionLabel: $displayStaff".take(120)
        val detailSuffix = if (extraDetail.isNotBlank()) " • $extraDetail" else ""
        val locationText = address.trim().ifBlank { "GPS Verified" }
        val body = "$displayStaff $actionLabel at $timeLabel ($coordsLabel) • Location: $locationText$detailSuffix"
            .take(400)
        coroutineScope {
            recipients.map { recipientUid ->
                async {
                    financeRepo.sendNotification(
                        recipientUid = recipientUid,
                        title = title,
                        body = body,
                        type = "attendance_alert",
                        relatedId = logId
                    ).onFailure { err ->
                        Log.w(TAG, "Failed to deliver attendance_alert to Admin ($recipientUid)", err)
                    }
                }
            }.awaitAll()
        }
    }

    private fun resolveStaffPhone(staffUid: String): String {
        if (staffUid.isBlank()) return ""
        val fromStaffDir = ((allStaffState.value as? UiState.Success)?.data ?: emptyList())
            .firstOrNull { it.uid == staffUid }?.phone
            ?.takeIf { it.isNotBlank() }
        if (fromStaffDir != null) return fromStaffDir
        return ((workContactsState.value as? UiState.Success)?.data ?: emptyList())
            .firstOrNull { it.uid == staffUid }?.phone
            .orEmpty()
    }

    // --- Tasks & Calendar ---
    fun createTask(task: OperationalTask) {
        val creatorName = currentOperatorName()
        val msg = if (task.assignedStaffUid.isNotBlank() && task.assignedStaffName.isNotBlank()) {
            "Task assigned to ${task.assignedStaffName} & added to Follow-Up Directory"
        } else {
            "Task scheduled & added to Follow-Up Directory"
        }
        runAction(msg) {
            val taskId = staffRepo.createTask(task).getOrThrow()
            val staffPhone = resolveStaffPhone(task.assignedStaffUid)
            adminDocsRepo.upsertAutoFollowUpForTask(
                taskId = taskId,
                task = task.copy(id = taskId, status = "todo"),
                contactPhone = staffPhone
            )
            if (task.assignedStaffUid.isNotBlank() && task.assignedStaffUid != currentUserId) {
                financeRepo.sendNotification(
                    recipientUid = task.assignedStaffUid,
                    title = "New Task Assigned: ${task.title}",
                    body = "Assigned by $creatorName • Due ${task.dueDate} at ${task.dueTime} (${task.priority.uppercase()} priority).",
                    type = "task_alert",
                    relatedId = taskId
                )
            }
        }
    }

    fun updateTaskStatus(taskId: String, status: String) {
        val task = ((tasksState.value as? UiState.Success)?.data ?: emptyList()).firstOrNull { it.id == taskId }
        if (status == "completed" && !isAdminAccount && task?.assignedStaffUid != currentUserId) {
            _actionMessage.value = "Only the assigned staff member or Admin can mark this task completed."
            return
        }
        runAction("Task marked $status") {
            staffRepo.updateTaskStatus(taskId, status).getOrThrow()
            if (task != null) {
                val staffPhone = resolveStaffPhone(task.assignedStaffUid)
                adminDocsRepo.upsertAutoFollowUpForTask(taskId, task.copy(status = status), staffPhone)
            }
            if (status == "completed") {
                val matchingUnread = ((notificationsState.value as? UiState.Success)?.data ?: emptyList())
                    .filter { !it.isRead && it.relatedId == taskId && it.recipientUid == currentUserId }
                matchingUnread.forEach { financeRepo.markNotificationRead(it.id) }
            }
        }
    }

    fun updateTask(task: OperationalTask) {
        if (!isAdminAccount) {
            _actionMessage.value = "Only Admin can edit task details"
            return
        }
        runAction("Task updated") {
            staffRepo.updateTask(task).getOrThrow()
            val staffPhone = resolveStaffPhone(task.assignedStaffUid)
            adminDocsRepo.upsertAutoFollowUpForTask(task.id, task, staffPhone)
            if (task.status == "completed") {
                val matchingUnread = ((notificationsState.value as? UiState.Success)?.data ?: emptyList())
                    .filter { !it.isRead && it.relatedId == task.id && it.recipientUid == currentUserId }
                matchingUnread.forEach { financeRepo.markNotificationRead(it.id) }
            }
            if (task.assignedStaffUid.isNotBlank() && task.assignedStaffUid != currentUserId && task.status != "completed") {
                financeRepo.sendNotification(
                    recipientUid = task.assignedStaffUid,
                    title = "Task Updated: ${task.title}",
                    body = "Schedule: ${task.dueDate} at ${task.dueTime} • Status: ${task.status}.",
                    type = "task_alert",
                    relatedId = task.id
                )
            }
        }
    }

    fun deleteTask(taskId: String) {
        if (!isAdminAccount) {
            _actionMessage.value = "Only Admin can delete tasks"
            return
        }
        val task = ((tasksState.value as? UiState.Success)?.data ?: emptyList()).firstOrNull { it.id == taskId }
        runAction("Task moved to Recycle Bin (60 days)") {
            extrasRepo.archiveAndDeleteDocument(
                entityType = "task",
                originalCollection = "tasks",
                originalDocId = taskId,
                displayTitle = task?.title ?: "Operational Task",
                displaySubtitle = task?.let { "${it.dueDate} • ${it.assignedStaffName}" } ?: taskId
            ).getOrThrow()
        }
    }

    fun sendPendingTaskReminder(task: OperationalTask) {
        if (!isAdminAccount && task.createdByUid != currentUserId) {
            _actionMessage.value = "Only Admin or the task creator can send reminders"
            return
        }
        if (task.status == "completed") {
            _actionMessage.value = "Task is already completed"
            return
        }
        if (task.assignedStaffUid.isBlank()) {
            _actionMessage.value = "Assign a staff member before sending a reminder"
            return
        }
        val recipientName = task.assignedStaffName.ifBlank { "Assigned Staff" }
        val statusLabel = task.status.replace("_", " ").uppercase()
        runAction("Reminder sent to $recipientName") {
            financeRepo.sendNotification(
                recipientUid = task.assignedStaffUid,
                title = "Reminder: Pending Task - ${task.title}",
                body = "Status: $statusLabel • Due ${task.dueDate} at ${task.dueTime} (${task.priority.uppercase()} priority).",
                type = "task_alert",
                relatedId = task.id
            ).getOrThrow()
        }
    }

    // --- Admin-Only Calendar Notebook (Meeting & Daily Notes) ---
    fun createAdminCalendarNote(note: AdminCalendarNote) {
        if (!isAdminAccount) {
            _actionMessage.value = "Only Admin can access the Calendar Notebook"
            return
        }
        val label = if (note.noteType == "meeting") "Meeting note" else "Daily note"
        runAction("$label saved for ${note.dateKey}") {
            adminDocsRepo.createAdminCalendarNote(note).getOrThrow()
        }
    }

    fun updateAdminCalendarNote(note: AdminCalendarNote) {
        if (!isAdminAccount) {
            _actionMessage.value = "Only Admin can edit Calendar Notebook entries"
            return
        }
        runAction("Notebook entry updated") {
            adminDocsRepo.updateAdminCalendarNote(note).getOrThrow()
        }
    }

    fun deleteAdminCalendarNote(noteId: String) {
        if (!isAdminAccount) {
            _actionMessage.value = "Only Admin can delete Calendar Notebook entries"
            return
        }
        val note = ((adminCalendarNotesState.value as? UiState.Success)?.data ?: emptyList())
            .firstOrNull { it.id == noteId }
        runAction("Notebook entry moved to Recycle Bin (60 days)") {
            extrasRepo.archiveAndDeleteDocument(
                entityType = "admin_calendar_note",
                originalCollection = "admin_calendar_notes",
                originalDocId = noteId,
                displayTitle = note?.title ?: "Calendar Note",
                displaySubtitle = note?.let {
                    val kind = if (it.noteType == "meeting") "Meeting" else "Daily Note"
                    "$kind • ${it.dateKey}${if (it.meetingTime.isNotBlank()) " (${it.meetingTime})" else ""}"
                } ?: noteId
            ).getOrThrow()
        }
    }

    // --- Debt Management & Billing ---
    fun createDebtCase(debtCase: DebtCase) {
        runAction("Debt case created") {
            val id = financeRepo.createDebtCase(debtCase).getOrThrow()
            if (debtCase.clientUid.isNotBlank()) {
                financeRepo.sendNotification(
                    recipientUid = debtCase.clientUid,
                    title = "Debt Case Opened: ${debtCase.caseNumber}",
                    body = "Case against ${debtCase.debtorName} for Rs ${debtCase.principalAmount.toInt()} is active.",
                    type = "debt_update",
                    relatedId = id
                )
            }
        }
    }

    fun updateDebtCase(debtCase: DebtCase, recoveredAmount: Double, stage: String, note: String) {
        runAction("Debt recovery updated") {
            financeRepo.updateDebtRecovery(debtCase.id, recoveredAmount, stage, note).getOrThrow()
            if (debtCase.clientUid.isNotBlank()) {
                financeRepo.sendNotification(
                    recipientUid = debtCase.clientUid,
                    title = "Debt Recovery Update: ${debtCase.caseNumber}",
                    body = "Stage: $stage | Recovered: Rs ${recoveredAmount.toInt()}",
                    type = "debt_update",
                    relatedId = debtCase.id
                )
            }
        }
    }

    fun updateDebtCaseDetails(debtCase: DebtCase) {
        if (!isAdminAccount) {
            _actionMessage.value = "Only Admin can edit debt case details"
            return
        }
        runAction("Debt case ${debtCase.caseNumber} updated") {
            financeRepo.updateDebtCaseDetails(debtCase).getOrThrow()
        }
    }

    fun deleteDebtCase(caseId: String) {
        if (!isAdminAccount) {
            _actionMessage.value = "Only Admin can delete debt cases"
            return
        }
        val dc = ((debtCasesState.value as? UiState.Success)?.data ?: emptyList()).firstOrNull { it.id == caseId }
        runAction("Debt case moved to Recycle Bin (60 days)") {
            extrasRepo.archiveAndDeleteDocument(
                entityType = "debt_case",
                originalCollection = "debt_cases",
                originalDocId = caseId,
                displayTitle = dc?.let { "${it.caseNumber} • ${it.debtorName}" } ?: "Debt Case",
                displaySubtitle = dc?.let { "Rs ${it.principalAmount.toInt()} • ${it.stage}" } ?: caseId
            ).getOrThrow()
        }
    }

    fun createInvoice(invoice: Invoice) {
        runAction("GST Invoice generated") {
            val id = financeRepo.createInvoice(invoice).getOrThrow()
            if (invoice.clientUid.isNotBlank()) {
                financeRepo.sendNotification(
                    recipientUid = invoice.clientUid,
                    title = "New Invoice ${invoice.invoiceNumber}",
                    body = "Amount Rs ${"%.2f".format(invoice.subtotal * (1 + invoice.gstRate / 100.0))} due ${invoice.dueDate}.",
                    type = "invoice",
                    relatedId = id
                )
            }
        }
    }

    fun payInvoice(invoice: Invoice, amount: Double, method: String, reference: String) {
        runAction("Payment recorded successfully") {
            financeRepo.recordInvoicePayment(invoice.id, amount, invoice.totalAmount, method, reference).getOrThrow()
        }
    }

    fun updateInvoiceDetails(invoice: Invoice) {
        if (!isAdminAccount) {
            _actionMessage.value = "Only Admin can edit invoice details"
            return
        }
        runAction("Invoice ${invoice.invoiceNumber} updated") {
            financeRepo.updateInvoiceDetails(invoice).getOrThrow()
        }
    }

    fun deleteInvoice(invoiceId: String) {
        if (!isAdminAccount) {
            _actionMessage.value = "Only Admin can delete invoices"
            return
        }
        val inv = ((invoicesState.value as? UiState.Success)?.data ?: emptyList()).firstOrNull { it.id == invoiceId }
        runAction("Invoice moved to Recycle Bin (60 days)") {
            extrasRepo.archiveAndDeleteDocument(
                entityType = "invoice",
                originalCollection = "invoices",
                originalDocId = invoiceId,
                displayTitle = inv?.invoiceNumber ?: "Invoice",
                displaySubtitle = inv?.let { "${it.clientName} • Rs ${it.totalAmount.toInt()}" } ?: invoiceId
            ).getOrThrow()
        }
    }

    // --- Recycle Bin Recovery Actions (Admin Only: superservice.kolkata@gmail.com) ---
    fun restoreRecycleBinItem(item: RecycleBinItem) {
        if (!isAdminAccount) {
            _actionMessage.value = "Only Admin (${CompanyInfo.ADMIN_EMAIL}) can restore deleted records"
            return
        }
        runAction("Restored '${item.displayTitle}' to ${item.originalCollection}") {
            extrasRepo.restoreFromRecycleBin(item).getOrThrow()
        }
    }

    fun permanentlyDeleteRecycleBinItem(binId: String) {
        if (!isAdminAccount) {
            _actionMessage.value = "Only Admin (${CompanyInfo.ADMIN_EMAIL}) can permanently purge records"
            return
        }
        runAction("Record permanently deleted") {
            extrasRepo.permanentlyDeleteFromRecycleBin(binId).getOrThrow()
        }
    }

    fun purgeExpiredRecycleBinItems() {
        if (!isAdminAccount) {
            _actionMessage.value = "Only Admin (${CompanyInfo.ADMIN_EMAIL}) can purge Recycle Bin records"
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val purged = extrasRepo.purgeExpiredRecycleBinItems().getOrThrow()
                _actionMessage.value = if (purged > 0) {
                    "Purged $purged expired records (60-day cap)"
                } else {
                    "No expired Recycle Bin records to purge."
                }
            } catch (e: Exception) {
                _actionMessage.value = e.localizedMessage ?: "Failed to purge expired Recycle Bin items"
            } finally {
                _isBusy.value = false
            }
        }
    }

    // --- Internal Call & Message Hub (Staff/Admin directory; Guest User Portal -> Admin only) ---
    fun sendInternalMessage(
        recipient: WorkContact,
        body: String,
        messageType: String = "text"
    ) {
        val trimmed = body.trim()
        if (trimmed.isEmpty() || recipient.uid.isBlank()) return
        val myStaff = (myStaffProfile.value as? UiState.Success)?.data
        val isGuestSession = _activePortalMode.value == PortalMode.GUEST_USER ||
            (!isAdminAccount && myStaff?.status != "approved")
        if (isGuestSession && recipient.role != "admin") {
            _actionMessage.value = "Guest User Portal can only call or message Super Service Admin"
            return
        }
        val myRole = when {
            isAdminAccount && _activePortalMode.value != PortalMode.GUEST_USER -> "admin"
            myStaff?.status == "approved" && _activePortalMode.value != PortalMode.GUEST_USER -> "staff"
            else -> "client"
        }
        val myName = when {
            isAdminAccount && _activePortalMode.value != PortalMode.GUEST_USER -> "${CompanyInfo.NAME} Admin"
            myStaff != null && _activePortalMode.value != PortalMode.GUEST_USER -> myStaff.fullName.ifBlank { userDisplayName }
            else -> userDisplayName.ifBlank { userEmail }
        }
        runAction(if (messageType == "call_log") "Call note logged" else "Message sent to ${recipient.displayName}") {
            val msgId = extrasRepo.sendInternalMessage(
                InternalMessage(
                    senderUid = currentUserId,
                    senderName = myName,
                    senderRole = myRole,
                    recipientUid = recipient.uid,
                    recipientName = recipient.displayName,
                    recipientRole = recipient.role,
                    body = trimmed,
                    messageType = messageType
                )
            ).getOrThrow()
            financeRepo.sendNotification(
                recipientUid = recipient.uid,
                title = if (messageType == "call_log") "Call Log from $myName" else "Message from $myName",
                body = trimmed.take(160),
                type = "internal_message",
                relatedId = msgId
            )
        }
    }

    fun markInternalMessageRead(messageId: String) {
        viewModelScope.launch {
            extrasRepo.markInternalMessageRead(messageId)
        }
    }

    // --- Client Messaging, Notifications & Feedback ---
    fun sendClientMessage(
        clientUid: String,
        clientName: String,
        senderRole: String,
        subject: String,
        body: String,
        projectRef: String
    ) {
        runAction("Message sent") {
            val msgId = financeRepo.sendClientMessage(
                ClientMessage(
                    clientUid = clientUid,
                    clientName = clientName,
                    senderUid = currentUserId,
                    senderName = userDisplayName.ifBlank { userEmail },
                    senderRole = senderRole,
                    subject = subject,
                    message = body,
                    projectRef = projectRef
                )
            ).getOrThrow()
            if (senderRole != "client" && clientUid.isNotBlank()) {
                financeRepo.sendNotification(
                    recipientUid = clientUid,
                    title = "New Message: $subject",
                    body = body.take(160),
                    type = "message",
                    relatedId = msgId
                )
            }
        }
    }

    fun markNotificationRead(id: String, isBroadcastHint: Boolean? = null) {
        if (id.isBlank()) return
        val alert = ((notificationsState.value as? UiState.Success)?.data ?: emptyList()).firstOrNull { it.id == id }
        val isBroadcast = isBroadcastHint ?: (alert?.isBroadcast == true)
        viewModelScope.launch {
            if (isBroadcast) {
                financeRepo.markBroadcastRead(id)
            } else {
                val res = financeRepo.markNotificationRead(id)
                if (res.isFailure && isBroadcastHint == null && alert == null) {
                    financeRepo.markBroadcastRead(id)
                }
            }
        }
    }

    fun markAllNotificationsRead() {
        val unread = ((notificationsState.value as? UiState.Success)?.data ?: emptyList())
            .filter { !it.isRead && it.recipientUid == currentUserId }
        if (unread.isEmpty()) return
        viewModelScope.launch {
            unread.forEach { alert ->
                if (alert.isBroadcast) {
                    financeRepo.markBroadcastRead(alert.id)
                } else {
                    financeRepo.markNotificationRead(alert.id)
                }
            }
        }
    }

    fun removeNotification(alert: AppNotification) {
        if (!NotificationScopeHelper.canRemoveNotification(alert)) {
            _actionMessage.value = "Mark notification as read before removing"
            return
        }
        runAction("Notification removed") {
            if (alert.isBroadcast) {
                financeRepo.removeBroadcastAfterRead(alert.id).getOrThrow()
            } else {
                financeRepo.deleteNotification(alert.id).getOrThrow()
            }
        }
    }

    fun clearReadNotifications() {
        val readAlerts = ((notificationsState.value as? UiState.Success)?.data ?: emptyList())
            .filter { NotificationScopeHelper.canRemoveNotification(it) && it.recipientUid == currentUserId }
        if (readAlerts.isEmpty()) return
        runAction("Cleared ${readAlerts.size} read notification(s)") {
            readAlerts.forEach { alert ->
                if (alert.isBroadcast) {
                    financeRepo.removeBroadcastAfterRead(alert.id).getOrThrow()
                } else {
                    financeRepo.deleteNotification(alert.id).getOrThrow()
                }
            }
        }
    }

    // --- Admin Broadcast Notifications (Staff / Client / Guest / All Three) ---
    fun sendBroadcastNotification(title: String, body: String, targetAudience: String) {
        if (!isAdminAccount) {
            _actionMessage.value = "Only Admin can send broadcast notifications"
            return
        }
        val audienceLabel = when (targetAudience) {
            "staff" -> "Staff"
            "client" -> "Clients"
            "guest" -> "Guests"
            else -> "Staff, Clients & Guests"
        }
        runAction("Broadcast sent to $audienceLabel") {
            financeRepo.sendBroadcastNotification(
                title = title,
                body = body,
                targetAudience = targetAudience,
                senderName = "${CompanyInfo.NAME} Admin"
            ).getOrThrow()
        }
    }

    fun deleteBroadcastNotification(broadcastId: String) {
        if (!isAdminAccount) {
            _actionMessage.value = "Only Admin can delete broadcast notifications"
            return
        }
        val b = ((broadcastNotificationsState.value as? UiState.Success)?.data ?: emptyList())
            .firstOrNull { it.id == broadcastId }
        runAction("Broadcast moved to Recycle Bin (60 days)") {
            extrasRepo.archiveAndDeleteDocument(
                entityType = "broadcast_notification",
                originalCollection = "broadcast_notifications",
                originalDocId = broadcastId,
                displayTitle = b?.title ?: "Broadcast Alert",
                displaySubtitle = b?.let { "Audience: ${it.targetAudience.uppercase()} • ${it.body.take(60)}" } ?: broadcastId
            ).getOrThrow()
        }
    }

    // --- Guest & Client Service Suggestions for Catalogue ---
    fun submitServiceSuggestion(suggestion: ServiceSuggestion) {
        val resolvedRole = if (_activePortalMode.value == PortalMode.GUEST_USER) "guest" else "client"
        runAction("Service suggestion sent to Super Service Admin") {
            catalogRepo.submitServiceSuggestion(
                suggestion.copy(
                    requesterUid = currentUserId,
                    requesterRole = resolvedRole
                )
            ).getOrThrow()
        }
    }

    fun reviewServiceSuggestion(
        suggestion: ServiceSuggestion,
        newStatus: String,
        adminNotes: String
    ) {
        if (!isAdminAccount) {
            _actionMessage.value = "Only Admin can review service suggestions"
            return
        }
        runAction("Suggestion marked ${newStatus.uppercase()}") {
            catalogRepo.updateServiceSuggestionStatus(suggestion.id, newStatus, adminNotes).getOrThrow()
            if (suggestion.requesterUid.isNotBlank() && suggestion.requesterUid != currentUserId) {
                financeRepo.sendNotification(
                    recipientUid = suggestion.requesterUid,
                    title = "Service Suggestion ${newStatus.replaceFirstChar { it.uppercase() }}: ${suggestion.suggestedTitle}",
                    body = adminNotes.ifBlank { "Super Service Admin reviewed your catalogue suggestion." },
                    type = "catalog_suggestion",
                    relatedId = suggestion.id
                )
            }
        }
    }

    fun approveSuggestionAndAddService(
        suggestion: ServiceSuggestion,
        newService: ServiceItem,
        adminNotes: String = "Published to Super Service Catalog"
    ) {
        if (!isAdminAccount) {
            _actionMessage.value = "Only Admin can publish suggested services"
            return
        }
        runAction("Approved & added '${newService.title}' to Catalog") {
            val svcId = catalogRepo.createService(newService).getOrThrow()
            catalogRepo.updateServiceSuggestionStatus(suggestion.id, "approved", adminNotes).getOrThrow()
            if (suggestion.requesterUid.isNotBlank() && suggestion.requesterUid != currentUserId) {
                financeRepo.sendNotification(
                    recipientUid = suggestion.requesterUid,
                    title = "Suggested Service Added: ${newService.title}",
                    body = "Your catalogue suggestion is now live and open for booking!",
                    type = "catalog_suggestion",
                    relatedId = svcId
                )
            }
        }
    }

    fun deleteServiceSuggestion(suggestionId: String) {
        if (!isAdminAccount) {
            _actionMessage.value = "Only Admin can delete service suggestions"
            return
        }
        val item = ((serviceSuggestionsState.value as? UiState.Success)?.data ?: emptyList())
            .firstOrNull { it.id == suggestionId }
        runAction("Suggestion moved to Recycle Bin (60 days)") {
            extrasRepo.archiveAndDeleteDocument(
                entityType = "service_suggestion",
                originalCollection = "service_suggestions",
                originalDocId = suggestionId,
                displayTitle = item?.suggestedTitle ?: "Service Suggestion",
                displaySubtitle = item?.let { "${it.requesterName} (${it.requesterRole}) • ${it.status}" } ?: suggestionId
            ).getOrThrow()
        }
    }

    private fun isApprovedStaffAccount(): Boolean =
        (myStaffProfile.value as? UiState.Success)?.data?.status == "approved"

    // --- Individual Expenditure Book (Staff & Admin) ---
    fun createExpenditure(entry: ExpenditureEntry) {
        val approvedStaff = isApprovedStaffAccount()
        if (!isAdminAccount && !approvedStaff) {
            _actionMessage.value = "Only approved Staff or Admin can record expenditures"
            return
        }
        val role = if (isAdminAccount && _activePortalMode.value != PortalMode.STAFF) "admin" else "staff"
        val creatorName = if (role == "admin") {
            "${CompanyInfo.NAME} Admin"
        } else {
            ((myStaffProfile.value as? UiState.Success)?.data?.fullName?.ifBlank { userDisplayName }
                ?: userDisplayName).ifBlank { userEmail }
        }
        runAction("Expense recorded in Expenditure Book") {
            adminDocsRepo.createExpenditure(
                entry = entry,
                createdByRole = role,
                createdByName = creatorName
            ).getOrThrow()
        }
    }

    fun updateExpenditure(entry: ExpenditureEntry) {
        val approvedStaff = isApprovedStaffAccount()
        if (!isAdminAccount && !approvedStaff) {
            _actionMessage.value = "Only approved Staff or Admin can edit expenditures"
            return
        }
        if (entry.createdByUid.isNotBlank() && entry.createdByUid != currentUserId) {
            _actionMessage.value = "You can only edit your own expenditure records"
            return
        }
        runAction("Expenditure updated") {
            adminDocsRepo.updateExpenditure(entry).getOrThrow()
        }
    }

    fun deleteExpenditure(expenseId: String) {
        val approvedStaff = isApprovedStaffAccount()
        if (!isAdminAccount && !approvedStaff) {
            _actionMessage.value = "Only approved Staff or Admin can delete expenditures"
            return
        }
        val item = ((expendituresState.value as? UiState.Success)?.data ?: emptyList())
            .firstOrNull { it.id == expenseId }
        val isAdminDelete = isAdminAccount && _activePortalMode.value != PortalMode.STAFF
        if (isAdminDelete) {
            runAction("Expense moved to Recycle Bin (60 days)") {
                val headTitle = item?.resolvedHead()?.let { "$it: ${item.purpose}" } ?: "Expense Record"
                extrasRepo.archiveAndDeleteDocument(
                    entityType = "expenditure",
                    originalCollection = "expenditures",
                    originalDocId = expenseId,
                    displayTitle = headTitle,
                    displaySubtitle = item?.let { "${it.expenseDate} • Rs ${it.amountInr.toInt()} • ${it.paymentMode}" } ?: expenseId
                ).getOrThrow()
            }
        } else {
            runAction("Expense deleted") {
                adminDocsRepo.deleteExpenditure(expenseId).getOrThrow()
            }
        }
    }

    fun submitClientFeedback(serviceTitle: String, department: String, rating: Int, comment: String) {
        runAction("Thank you for your feedback!") {
            catalogRepo.submitFeedback(
                ClientFeedback(
                    clientUid = currentUserId,
                    clientName = userDisplayName.ifBlank { userEmail },
                    serviceTitle = serviceTitle,
                    department = department,
                    rating = rating,
                    comment = comment
                )
            ).getOrThrow()
        }
    }

    // --- Company Profile & SBI Bank Details (Admin Only Edit) ---
    fun saveCompanyProfile(profile: CompanyProfile) {
        if (!isAdminAccount) {
            _actionMessage.value = "Only Admin can edit Company Profile and Bank Details"
            return
        }
        runAction("Company Profile & SBI Bank details updated") {
            adminDocsRepo.saveCompanyProfile(profile).getOrThrow()
        }
    }

    // --- Staff Statutory IDs (UAN, IP), Salary Structure & Deductions (Admin-Only Manage/Delete/Restore) ---
    fun createStaffSalary(profile: StaffSalaryProfile) {
        if (!isAdminAccount) {
            _actionMessage.value = "Only Admin can create staff salary & statutory records"
            return
        }
        val duplicate = ((staffSalariesState.value as? UiState.Success)?.data ?: emptyList())
            .any { it.staffUid == profile.staffUid }
        if (duplicate) {
            _actionMessage.value = "Salary record already exists for ${profile.staffName}. Edit the existing record instead."
            return
        }
        runAction("Saved salary & statutory profile for ${profile.staffName}") {
            staffRepo.createStaffSalaryProfile(profile).getOrThrow()
        }
    }

    fun updateStaffSalary(profile: StaffSalaryProfile) {
        if (!isAdminAccount) {
            _actionMessage.value = "Only Admin can edit staff salary & deductions"
            return
        }
        runAction("Updated salary & deductions for ${profile.staffName}") {
            staffRepo.updateStaffSalaryProfile(profile).getOrThrow()
        }
    }

    fun deleteStaffSalary(salaryId: String) {
        if (!isAdminAccount) {
            _actionMessage.value = "Only Admin can delete staff salary records"
            return
        }
        val item = ((staffSalariesState.value as? UiState.Success)?.data ?: emptyList())
            .firstOrNull { it.id == salaryId }
        runAction("Salary record moved to Recycle Bin (60 days)") {
            extrasRepo.archiveAndDeleteDocument(
                entityType = "staff_salary",
                originalCollection = "staff_salaries",
                originalDocId = salaryId,
                displayTitle = item?.let { "${it.staffName} • Salary Profile" } ?: "Staff Salary Profile",
                displaySubtitle = item?.let {
                    "UAN: ${it.uanNumber.ifBlank { "-" }} • IP: ${it.ipNumber.ifBlank { "-" }} • Rs ${it.effectiveMonthlySalary().toInt()}/mo"
                } ?: salaryId
            ).getOrThrow()
        }
    }

    // --- Paid Holidays: Sundays & Admin-Marked National Holidays (Admin Manage/Edit/Delete/Restore) ---
    fun createPaidHoliday(holiday: PaidHoliday) {
        if (!isAdminAccount) {
            _actionMessage.value = "Only Admin can add or manage Paid Holidays"
            return
        }
        val cleanDate = holiday.dateKey.trim()
        val existing = ((paidHolidaysState.value as? UiState.Success)?.data ?: emptyList())
            .firstOrNull { it.dateKey == cleanDate }
        if (existing != null) {
            runAction("Updated Paid Holiday for $cleanDate") {
                staffRepo.updatePaidHoliday(holiday.copy(id = existing.id)).getOrThrow()
            }
        } else {
            runAction("Marked Paid Holiday: ${holiday.title} ($cleanDate = 1 day / 8.50 hrs)") {
                staffRepo.createPaidHoliday(holiday).getOrThrow()
            }
        }
    }

    fun updatePaidHoliday(holiday: PaidHoliday) {
        if (!isAdminAccount) {
            _actionMessage.value = "Only Admin can edit Paid Holidays"
            return
        }
        runAction("Updated Paid Holiday: ${holiday.title}") {
            staffRepo.updatePaidHoliday(holiday).getOrThrow()
        }
    }

    fun deletePaidHoliday(holidayId: String) {
        if (!isAdminAccount) {
            _actionMessage.value = "Only Admin can delete Paid Holidays"
            return
        }
        val item = ((paidHolidaysState.value as? UiState.Success)?.data ?: emptyList())
            .firstOrNull { it.id == holidayId }
        runAction("Paid Holiday moved to Recycle Bin (60 days)") {
            extrasRepo.archiveAndDeleteDocument(
                entityType = "paid_holiday",
                originalCollection = "paid_holidays",
                originalDocId = holidayId,
                displayTitle = item?.let { "${it.title} (${it.dateKey})" } ?: "Paid Holiday",
                displaySubtitle = item?.let { "${it.holidayType.replace("_", " ")} • ${it.paidHours} hrs" } ?: holidayId
            ).getOrThrow()
        }
    }

    fun toggleSundayPaidHoliday(monthKey: String, dateKey: String, markAsWorkingSunday: Boolean) {
        if (!isAdminAccount) {
            _actionMessage.value = "Only Admin can modify Sunday Paid Holiday status"
            return
        }
        val existing = ((paidHolidaysState.value as? UiState.Success)?.data ?: emptyList())
            .firstOrNull { it.dateKey == dateKey }
        if (markAsWorkingSunday) {
            val overrideItem = PaidHoliday(
                id = existing?.id ?: "",
                dateKey = dateKey,
                monthKey = monthKey,
                title = "Working Sunday (Excluded)",
                holidayType = "working_sunday",
                paidHours = 0.0,
                notes = "Excluded from paid Sunday off by Admin"
            )
            runAction("Marked $dateKey as Working Sunday (excluded from X)") {
                if (existing != null) {
                    staffRepo.updatePaidHoliday(overrideItem).getOrThrow()
                } else {
                    staffRepo.createPaidHoliday(overrideItem).getOrThrow()
                }
            }
        } else if (existing != null && existing.isExcludedSunday()) {
            runAction("Restored $dateKey as Sunday Paid Holiday (1 day / 8.50 hrs)") {
                staffRepo.deletePaidHoliday(existing.id).getOrThrow()
            }
        }
    }

    // --- Stock & Inventory Register (Staff Edit/Manage/Delete/Use & Admin Edit/Manage/Delete/Restore) ---
    private fun currentOperatorName(): String {
        val isAdminRole = isAdminAccount && _activePortalMode.value != PortalMode.STAFF
        return if (isAdminRole) {
            "${CompanyInfo.NAME} Admin"
        } else {
            ((myStaffProfile.value as? UiState.Success)?.data?.fullName?.ifBlank { userDisplayName }
                ?: userDisplayName).ifBlank { userEmail }
        }
    }

    fun createStockItem(item: StockItem) {
        if (!isAdminAccount && !isApprovedStaffAccount()) {
            _actionMessage.value = "Only approved Staff or Admin can add stock items"
            return
        }
        runAction("Added '${item.itemName}' to Stock & Inventory Register") {
            extrasRepo.createStockItem(item, currentOperatorName()).getOrThrow()
        }
    }

    fun updateStockItem(item: StockItem) {
        if (!isAdminAccount && !isApprovedStaffAccount()) {
            _actionMessage.value = "Only approved Staff or Admin can edit stock items"
            return
        }
        runAction("Updated stock item '${item.itemName}'") {
            extrasRepo.updateStockItem(item).getOrThrow()
        }
    }

    fun deleteStockItem(stockId: String) {
        if (!isAdminAccount && !isApprovedStaffAccount()) {
            _actionMessage.value = "Only approved Staff or Admin can delete stock items"
            return
        }
        val item = ((stockItemsState.value as? UiState.Success)?.data ?: emptyList())
            .firstOrNull { it.id == stockId }
        val isAdminRole = isAdminAccount && _activePortalMode.value != PortalMode.STAFF
        val successMsg = if (isAdminRole) {
            "Stock item moved to Recycle Bin (60 days)"
        } else {
            "Stock item removed from register (archived for Admin recovery)"
        }
        runAction(successMsg) {
            extrasRepo.archiveAndDeleteDocument(
                entityType = "stock_item",
                originalCollection = "stock_items",
                originalDocId = stockId,
                displayTitle = item?.itemName ?: "Stock Item",
                displaySubtitle = item?.let {
                    "${it.dateKey} • Qty: ${com.example.util.OperationsHelpers.formatStockQty(it.quantity)} • Rs ${it.price.toInt()}"
                } ?: stockId
            ).getOrThrow()
        }
    }

    fun useStockItem(
        stockItemId: String,
        usedQuantity: Double,
        dateKey: String,
        taskId: String = "",
        taskTitle: String = "",
        remarks: String = ""
    ) {
        if (!isAdminAccount && !isApprovedStaffAccount()) {
            _actionMessage.value = "Only approved Staff or Admin can consume stock items"
            return
        }
        val isAdminRole = isAdminAccount && _activePortalMode.value != PortalMode.STAFF
        val itemName = ((stockItemsState.value as? UiState.Success)?.data ?: emptyList())
            .firstOrNull { it.id == stockItemId }?.itemName ?: "Stock item"
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val remaining = extrasRepo.useStockItem(
                    stockItemId = stockItemId,
                    usedQuantity = usedQuantity,
                    usedByName = currentOperatorName(),
                    dateKey = dateKey,
                    taskId = taskId,
                    taskTitle = taskTitle,
                    remarks = remarks,
                    isAdmin = isAdminRole
                ).getOrThrow()
                _actionMessage.value =
                    "Used ${com.example.util.OperationsHelpers.formatStockQty(usedQuantity)} of $itemName (Remaining: ${com.example.util.OperationsHelpers.formatStockQty(remaining)})"
            } catch (e: Exception) {
                _actionMessage.value = e.localizedMessage ?: "Failed to record stock usage"
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun completeTaskWithStockUsage(
        taskId: String,
        deductions: List<com.example.data.model.TaskStockDeduction>,
        dateKey: String,
        remarks: String = ""
    ) {
        val task = ((tasksState.value as? UiState.Success)?.data ?: emptyList()).firstOrNull { it.id == taskId }
        if (!isAdminAccount && task?.assignedStaffUid != currentUserId) {
            _actionMessage.value = "Only the assigned staff member or Admin can mark this task completed."
            return
        }
        val cleanDeductions = deductions
            .filter { it.stockItemId.isNotBlank() && it.usedQuantity > 0.0 }
        if (cleanDeductions.isEmpty()) {
            updateTaskStatus(taskId, "completed")
            return
        }
        val isAdminRole = isAdminAccount && _activePortalMode.value != PortalMode.STAFF
        val operatorName = currentOperatorName()
        val stockMap = ((stockItemsState.value as? UiState.Success)?.data ?: emptyList()).associateBy { it.id }

        // Pre-validate requested deductions so partial failures are avoided before committing
        val groupedByItem = cleanDeductions.groupBy { it.stockItemId }
        for ((itemId, entries) in groupedByItem) {
            val stock = stockMap[itemId]
            val requestedTotal = entries.sumOf { it.usedQuantity }
            if (stock == null) {
                _actionMessage.value = "Selected stock item no longer exists."
                return
            }
            if (!isAdminRole && stock.assignedStaffUid.isNotBlank() && stock.assignedStaffUid != currentUserId) {
                _actionMessage.value = "Stock '${stock.itemName}' is assigned specifically to ${stock.assignedStaffName.ifBlank { "another staff member" }}."
                return
            }
            if (requestedTotal > stock.quantity + 1e-6) {
                _actionMessage.value = "Insufficient stock for '${stock.itemName}': available ${com.example.util.OperationsHelpers.formatStockQty(stock.quantity)}."
                return
            }
        }

        viewModelScope.launch {
            _isBusy.value = true
            try {
                cleanDeductions.forEach { entry ->
                    extrasRepo.useStockItem(
                        stockItemId = entry.stockItemId,
                        usedQuantity = entry.usedQuantity,
                        usedByName = operatorName,
                        dateKey = dateKey,
                        taskId = taskId,
                        taskTitle = task?.title.orEmpty(),
                        remarks = entry.remarks.trim().ifBlank { remarks.trim() },
                        isAdmin = isAdminRole
                    ).getOrThrow()
                }
                staffRepo.updateTaskStatus(taskId, "completed").getOrThrow()
                if (task != null) {
                    val staffPhone = resolveStaffPhone(task.assignedStaffUid)
                    adminDocsRepo.upsertAutoFollowUpForTask(taskId, task.copy(status = "completed"), staffPhone)
                }
                val matchingUnread = ((notificationsState.value as? UiState.Success)?.data ?: emptyList())
                    .filter { !it.isRead && it.relatedId == taskId && it.recipientUid == currentUserId }
                matchingUnread.forEach { financeRepo.markNotificationRead(it.id) }

                val totalUnits = cleanDeductions.sumOf { it.usedQuantity }
                _actionMessage.value =
                    "Task completed & ${cleanDeductions.size} item(s) (${com.example.util.OperationsHelpers.formatStockQty(totalUnits)} units) deducted from Stock Register"
            } catch (e: Exception) {
                _actionMessage.value = e.localizedMessage ?: "Failed to complete task with stock usage"
            } finally {
                _isBusy.value = false
            }
        }
    }

    // --- App Feature Updates & Share Link (Admin Only Edit/Publish) ---
    fun publishAppReleaseConfig(config: AppReleaseConfig) {
        if (!isAdminAccount) {
            _actionMessage.value = "Only Admin can publish application feature updates"
            return
        }
        val normalizedConfig = config.copy(
            isMandatory = config.isMandatory || config.latestVersionCode > BuildConfig.VERSION_CODE
        )
        runAction("Published compulsory app update v${normalizedConfig.latestVersionName} & notified all users") {
            adminDocsRepo.publishAppReleaseConfig(normalizedConfig).getOrThrow()
            financeRepo.sendBroadcastNotification(
                title = "App Update Available: v${normalizedConfig.latestVersionName}",
                body = "New version v${normalizedConfig.latestVersionName} (Build ${normalizedConfig.latestVersionCode}) published: ${normalizedConfig.featureTitle}. Download & update is compulsory for all users to run ${CompanyInfo.NAME}.",
                targetAudience = "all",
                senderName = "${CompanyInfo.NAME} Admin"
            ).getOrThrow()
        }
    }

    fun saveAppShareUrl(shareUrl: String) {
        if (!isAdminAccount) {
            _actionMessage.value = "Only Admin can edit the App Share Link and QR code"
            return
        }
        runAction(
            if (shareUrl.trim().isBlank()) {
                "App Share Link reset to default Play Store link"
            } else {
                "App Share Link & QR Code updated"
            }
        ) {
            adminDocsRepo.saveAppShareUrl(shareUrl).getOrThrow()
        }
    }

    // --- Work & Task Follow-Up Directory ---
    fun createTaskFollowUp(followUp: TaskFollowUp) {
        runAction("Follow-up logged in directory") {
            adminDocsRepo.createTaskFollowUp(followUp).getOrThrow()
        }
    }

    fun updateTaskFollowUp(followUp: TaskFollowUp) {
        runAction("Task follow-up updated") {
            adminDocsRepo.updateTaskFollowUp(followUp).getOrThrow()
        }
    }

    fun deleteTaskFollowUp(followUpId: String) {
        if (!isAdminAccount) {
            _actionMessage.value = "Only Admin can delete follow-ups"
            return
        }
        val item = ((taskFollowUpsState.value as? UiState.Success)?.data ?: emptyList()).firstOrNull { it.id == followUpId }
        runAction("Follow-up moved to Recycle Bin (60 days)") {
            extrasRepo.archiveAndDeleteDocument(
                entityType = "task_follow_up",
                originalCollection = "task_follow_ups",
                originalDocId = followUpId,
                displayTitle = item?.taskTitle ?: "Task Follow-Up",
                displaySubtitle = item?.let { "${it.followUpDate} • ${it.status}" } ?: followUpId
            ).getOrThrow()
        }
    }

    // --- Official Letters, Notices & Quotations (Admin Only + Recycle Bin) ---
    fun createOfficialDocument(doc: OfficialDocument) {
        if (!isAdminAccount) {
            _actionMessage.value = "Only Admin can generate letters, notices, or quotations"
            return
        }
        runAction("Generated ${doc.docType.uppercase()} ${doc.docNumber}") {
            adminDocsRepo.createOfficialDocument(doc).getOrThrow()
        }
    }

    fun updateOfficialDocument(doc: OfficialDocument) {
        if (!isAdminAccount) {
            _actionMessage.value = "Only Admin can edit letters, notices, or quotations"
            return
        }
        runAction("Updated ${doc.docType.uppercase()} ${doc.docNumber}") {
            adminDocsRepo.updateOfficialDocument(doc).getOrThrow()
        }
    }

    fun deleteOfficialDocument(docId: String) {
        if (!isAdminAccount) {
            _actionMessage.value = "Only Admin can delete letters, notices, or quotations"
            return
        }
        val doc = ((officialDocumentsState.value as? UiState.Success)?.data ?: emptyList()).firstOrNull { it.id == docId }
        runAction("Document moved to Recycle Bin (60 days)") {
            extrasRepo.archiveAndDeleteDocument(
                entityType = "official_document",
                originalCollection = "official_documents",
                originalDocId = docId,
                displayTitle = doc?.let { "${it.docType.uppercase()} • ${it.docNumber}" } ?: "Official Document",
                displaySubtitle = doc?.let { "${it.recipientName} • ${it.subject}" } ?: docId
            ).getOrThrow()
        }
    }

    // --- Admin-Only Contract Track Registry (Create / Edit / Delete / Restore & 1-Month Expiry Reminder) ---
    fun createContract(contract: ContractRecord) {
        if (!isAdminAccount) {
            _actionMessage.value = "Only Admin can create and manage contracts"
            return
        }
        runAction("Contract ${contract.contractNumber.ifBlank { contract.title }} saved") {
            adminDocsRepo.createContract(contract).getOrThrow()
        }
    }

    fun updateContract(contract: ContractRecord) {
        if (!isAdminAccount) {
            _actionMessage.value = "Only Admin can edit contracts"
            return
        }
        runAction("Contract ${contract.contractNumber.ifBlank { contract.title }} updated") {
            adminDocsRepo.updateContract(contract).getOrThrow()
        }
    }

    fun deleteContract(contractId: String) {
        if (!isAdminAccount) {
            _actionMessage.value = "Only Admin can delete contracts"
            return
        }
        val item = ((contractsState.value as? UiState.Success)?.data ?: emptyList())
            .firstOrNull { it.id == contractId }
        runAction("Contract moved to Recycle Bin (60 days)") {
            extrasRepo.archiveAndDeleteDocument(
                entityType = "contract",
                originalCollection = "contracts",
                originalDocId = contractId,
                displayTitle = item?.let { "${it.contractNumber} • ${it.buyerName}" } ?: "Contract",
                displaySubtitle = item?.let { "${it.title} (${it.startDate} to ${it.endDate})" } ?: contractId
            ).getOrThrow()
        }
    }

    // --- Universal Admin Edit & Soft-Delete on Client Messages, Internal Messages & Feedback ---
    fun updateClientMessageByAdmin(msg: ClientMessage) {
        if (!isAdminAccount) {
            _actionMessage.value = "Only Admin can edit client messages"
            return
        }
        runAction("Client message updated") {
            adminDocsRepo.updateClientMessageByAdmin(msg).getOrThrow()
        }
    }

    fun deleteClientMessage(messageId: String) {
        if (!isAdminAccount) {
            _actionMessage.value = "Only Admin can delete messages"
            return
        }
        val msg = ((messagesState.value as? UiState.Success)?.data ?: emptyList()).firstOrNull { it.id == messageId }
        runAction("Message moved to Recycle Bin (60 days)") {
            extrasRepo.archiveAndDeleteDocument(
                entityType = "client_message",
                originalCollection = "client_messages",
                originalDocId = messageId,
                displayTitle = msg?.subject ?: "Client Message",
                displaySubtitle = msg?.let { "${it.senderName} • ${it.message.take(60)}" } ?: messageId
            ).getOrThrow()
        }
    }

    fun updateClientFeedbackByAdmin(fb: ClientFeedback) {
        if (!isAdminAccount) {
            _actionMessage.value = "Only Admin can edit feedback"
            return
        }
        runAction("Client review updated") {
            adminDocsRepo.updateClientFeedbackByAdmin(fb).getOrThrow()
        }
    }

    fun deleteClientFeedback(feedbackId: String) {
        if (!isAdminAccount) {
            _actionMessage.value = "Only Admin can delete feedback"
            return
        }
        val fb = ((feedbackState.value as? UiState.Success)?.data ?: emptyList()).firstOrNull { it.id == feedbackId }
        runAction("Feedback moved to Recycle Bin (60 days)") {
            extrasRepo.archiveAndDeleteDocument(
                entityType = "client_feedback",
                originalCollection = "client_feedback",
                originalDocId = feedbackId,
                displayTitle = fb?.let { "${it.clientName} (${it.rating}★)" } ?: "Client Feedback",
                displaySubtitle = fb?.serviceTitle ?: feedbackId
            ).getOrThrow()
        }
    }

    fun deleteInternalMessage(messageId: String) {
        if (!isAdminAccount) {
            _actionMessage.value = "Only Admin can delete internal messages"
            return
        }
        val msg = ((internalMessagesState.value as? UiState.Success)?.data ?: emptyList()).firstOrNull { it.id == messageId }
        runAction("Internal message moved to Recycle Bin (60 days)") {
            extrasRepo.archiveAndDeleteDocument(
                entityType = "internal_message",
                originalCollection = "internal_messages",
                originalDocId = messageId,
                displayTitle = msg?.let { "${it.senderName} → ${it.recipientName}" } ?: "Internal Message",
                displaySubtitle = msg?.body?.take(80) ?: messageId
            ).getOrThrow()
        }
    }

    private fun runAction(successMessage: String, block: suspend () -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                block()
                _actionMessage.value = successMessage
            } catch (e: Exception) {
                _actionMessage.value = e.localizedMessage ?: "Operation failed"
            } finally {
                _isBusy.value = false
            }
        }
    }

    private companion object {
        const val TAG = "SuperServiceVM"
    }
}
