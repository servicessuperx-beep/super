package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import com.example.ui.icons.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import com.example.ui.icons.EditCalendar
import com.example.ui.icons.Lightbulb
import com.example.ui.icons.MiscellaneousServices
import com.example.ui.icons.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import com.example.data.model.Booking
import com.example.data.model.ServiceItem
import com.example.data.model.ServiceSubCategory
import com.example.data.model.ServiceSuggestion
import com.example.data.model.StaffMember
import com.example.data.model.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.components.UiStateContent

@Composable
fun CatalogAndBookingScreen(
    servicesState: UiState<List<ServiceItem>>,
    subCategoriesState: UiState<List<ServiceSubCategory>> = UiState.Success(emptyList()),
    bookingsState: UiState<List<Booking>>,
    suggestionsState: UiState<List<ServiceSuggestion>> = UiState.Success(emptyList()),
    staffList: List<StaffMember>,
    isAdmin: Boolean,
    isStaff: Boolean,
    isGuest: Boolean = false,
    currentUserUid: String,
    currentUserName: String,
    currentUserEmail: String,
    onSeedDefaults: () -> Unit,
    onAddService: (ServiceItem) -> Unit,
    onUpdateService: (ServiceItem) -> Unit,
    onDeleteService: (String) -> Unit,
    onAddSubCategory: (ServiceSubCategory) -> Unit = {},
    onUpdateSubCategory: (ServiceSubCategory) -> Unit = {},
    onDeleteSubCategory: (String) -> Unit = {},
    onUpdateServiceAvailability: (serviceId: String, available: Boolean, slots: List<String>) -> Unit,
    onCreateBooking: (Booking) -> Unit,
    onUpdateBookingStatus: (Booking, String, String?, String?) -> Unit,
    onUpdateBookingDetails: (Booking) -> Unit,
    onDeleteBooking: (String) -> Unit,
    onCancelBooking: (String) -> Unit,
    onSubmitSuggestion: (ServiceSuggestion) -> Unit = {},
    onReviewSuggestion: (ServiceSuggestion, String, String) -> Unit = { _, _, _ -> },
    onApproveSuggestionAndAddService: (ServiceSuggestion, ServiceItem, String) -> Unit = { _, _, _ -> },
    onDeleteSuggestion: (String) -> Unit = {}
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var categoryFilter by remember { mutableStateOf("all") }
    var subCategoryFilter by remember { mutableStateOf("all") }
    var searchQuery by remember { mutableStateOf("") }
    var showSubCategoriesManager by remember { mutableStateOf(false) }
    var bookingTargetService by remember { mutableStateOf<ServiceItem?>(null) }
    var availabilityEditService by remember { mutableStateOf<ServiceItem?>(null) }
    var editingService by remember { mutableStateOf<ServiceItem?>(null) }
    var showAddServiceDialog by remember { mutableStateOf(false) }
    var deletingService by remember { mutableStateOf<ServiceItem?>(null) }
    var editingBooking by remember { mutableStateOf<Booking?>(null) }
    var deletingBooking by remember { mutableStateOf<Booking?>(null) }

    val subCategoriesList = remember(subCategoriesState) {
        (subCategoriesState as? UiState.Success)?.data ?: emptyList()
    }

    var showSuggestDialog by remember { mutableStateOf(false) }
    var suggestionFilter by remember { mutableStateOf("all") }
    var approvingSuggestion by remember { mutableStateOf<ServiceSuggestion?>(null) }
    var decliningSuggestion by remember { mutableStateOf<ServiceSuggestion?>(null) }
    var deletingSuggestion by remember { mutableStateOf<ServiceSuggestion?>(null) }

    val pendingSuggestionsCount = remember(suggestionsState) {
        ((suggestionsState as? UiState.Success)?.data ?: emptyList()).count { it.status == "pending" }
    }

    Scaffold(
        floatingActionButton = {
            if (isAdmin && selectedTab == 0) {
                FloatingActionButton(
                    onClick = { showAddServiceDialog = true },
                    modifier = Modifier.testTag("add_service_fab")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add Service")
                }
            } else if (!isAdmin && !isStaff && (selectedTab == 0 || selectedTab == 2)) {
                FloatingActionButton(
                    onClick = { showSuggestDialog = true },
                    modifier = Modifier.testTag("suggest_service_fab")
                ) {
                    Icon(Icons.Default.Lightbulb, contentDescription = "Suggest New Service")
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Catalog") }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text(if (isAdmin || isStaff) "Bookings" else "My Bookings") }
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    modifier = Modifier.testTag("catalog_suggestions_tab"),
                    text = {
                        Text(
                            if (isAdmin && pendingSuggestionsCount > 0) {
                                "Suggestions ($pendingSuggestionsCount)"
                            } else {
                                "Suggestions"
                            }
                        )
                    }
                )
            }

            if (selectedTab == 0) {
                UiStateContent(servicesState) { services ->
                    val visibleSubCategories = remember(subCategoriesList, categoryFilter) {
                        subCategoriesList.filter { sub ->
                            sub.isActive && (
                                categoryFilter == "all" ||
                                    categoryFilter == "paused" ||
                                    sub.parentCategory == categoryFilter
                                )
                        }
                    }
                    val filtered = remember(services, categoryFilter, subCategoryFilter, searchQuery) {
                        services.filter { svc ->
                            val matchesCat = when (categoryFilter) {
                                "all" -> true
                                "paused" -> !svc.isAvailable
                                else -> svc.category == categoryFilter
                            }
                            val matchesSub = subCategoryFilter == "all" || svc.subCategoryId == subCategoryFilter
                            val q = searchQuery.trim()
                            val matchesSearch = q.isEmpty() ||
                                svc.title.contains(q, ignoreCase = true) ||
                                svc.description.contains(q, ignoreCase = true) ||
                                svc.subCategoryName.contains(q, ignoreCase = true) ||
                                svc.pricingUnit.contains(q, ignoreCase = true)
                            matchesCat && matchesSub && matchesSearch
                        }
                    }

                    Column(modifier = Modifier.fillMaxSize()) {
                        if (isAdmin) {
                            AdminCatalogManagerHeader(
                                totalCount = services.size,
                                activeCount = services.count { it.isAvailable },
                                pausedCount = services.count { !it.isAvailable },
                                subCategoriesCount = subCategoriesList.count { it.isActive },
                                onManageSubCategoriesClick = { showSubCategoriesManager = true },
                                onAddNewClick = { showAddServiceDialog = true }
                            )
                        } else if (!isStaff) {
                            GuestClientSuggestBanner(
                                onSuggestClick = { showSuggestDialog = true }
                            )
                        }

                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search services, sub-catalogues, units...") },
                            leadingIcon = {
                                Icon(Icons.Default.Search, contentDescription = null)
                            },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Default.Close, contentDescription = "Clear search")
                                    }
                                }
                            },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                                .testTag("catalog_search_input")
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = categoryFilter == "all",
                                onClick = {
                                    categoryFilter = "all"
                                    subCategoryFilter = "all"
                                },
                                label = { Text("All") }
                            )
                            FilterChip(
                                selected = categoryFilter == "debt_management",
                                onClick = {
                                    categoryFilter = "debt_management"
                                    subCategoryFilter = "all"
                                },
                                label = { Text("Debt") }
                            )
                            FilterChip(
                                selected = categoryFilter == "facility_management",
                                onClick = {
                                    categoryFilter = "facility_management"
                                    subCategoryFilter = "all"
                                },
                                label = { Text("Facility") }
                            )
                            if (isAdmin) {
                                FilterChip(
                                    selected = categoryFilter == "paused",
                                    onClick = {
                                        categoryFilter = "paused"
                                        subCategoryFilter = "all"
                                    },
                                    label = { Text("Paused") }
                                )
                            }
                        }

                        if (visibleSubCategories.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 16.dp, vertical = 2.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = subCategoryFilter == "all",
                                    onClick = { subCategoryFilter = "all" },
                                    label = { Text("All Sub-Catalogues") },
                                    modifier = Modifier.testTag("filter_subcat_all")
                                )
                                visibleSubCategories.forEach { sub ->
                                    FilterChip(
                                        selected = subCategoryFilter == sub.id,
                                        onClick = { subCategoryFilter = sub.id },
                                        label = { Text(sub.name) },
                                        modifier = Modifier.testTag("filter_subcat_${sub.id}")
                                    )
                                }
                            }
                        }

                        if (services.isEmpty()) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                EmptyStateCard(
                                    icon = Icons.Default.MiscellaneousServices,
                                    title = "Service Catalog Empty",
                                    subtitle = if (isAdmin) {
                                        "Tap Publish Default Catalog to load Super Service's 6 core offerings, or add a custom service."
                                    } else {
                                        "Super Service catalog is being updated by Admin."
                                    }
                                )
                                if (isAdmin) {
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Button(
                                        onClick = onSeedDefaults,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("seed_catalog_button")
                                    ) {
                                        Text("Publish Default Catalog")
                                    }
                                }
                            }
                        } else if (filtered.isEmpty()) {
                            EmptyStateCard(
                                icon = Icons.Default.Search,
                                title = "No Matching Services",
                                subtitle = "Try clearing the search query or switching category filters.",
                                modifier = Modifier.padding(16.dp)
                            )
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = 8.dp,
                                    bottom = if (isAdmin) 88.dp else 16.dp
                                ),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(filtered, key = { it.id }) { service ->
                                    ServiceCatalogCard(
                                        service = service,
                                        isAdmin = isAdmin,
                                        canManageAvailability = isAdmin || isStaff,
                                        onBookClick = { bookingTargetService = service },
                                        onEditClick = { editingService = service },
                                        onDeleteClick = { deletingService = service },
                                        onToggleAvailability = { active ->
                                            onUpdateServiceAvailability(
                                                service.id,
                                                active,
                                                service.availableSlots
                                            )
                                        },
                                        onManageSlotsClick = { availabilityEditService = service }
                                    )
                                }
                            }
                        }
                    }
                }
            } else if (selectedTab == 1) {
                UiStateContent(bookingsState) { bookings ->
                    if (bookings.isEmpty()) {
                        EmptyStateCard(
                            icon = Icons.Default.CalendarMonth,
                            title = "No Bookings Scheduled",
                            subtitle = "Select any available service from the Service Catalog to schedule a visit or consultation.",
                            modifier = Modifier.padding(16.dp)
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(bookings, key = { it.id }) { booking ->
                                BookingCard(
                                    booking = booking,
                                    isAdmin = isAdmin,
                                    isPrivileged = isAdmin || isStaff,
                                    staffList = staffList.filter { it.status == "approved" },
                                    onUpdateStatus = { status, sUid, sName ->
                                        onUpdateBookingStatus(booking, status, sUid, sName)
                                    },
                                    onEditBooking = { editingBooking = booking },
                                    onDeleteBooking = { deletingBooking = booking },
                                    onCancel = { onCancelBooking(booking.id) }
                                )
                            }
                        }
                    }
                }
            } else {
                UiStateContent(suggestionsState) { suggestions ->
                    val filteredSuggestions = remember(suggestions, suggestionFilter) {
                        if (suggestionFilter == "all") suggestions else suggestions.filter { it.status == suggestionFilter }
                    }
                    Column(modifier = Modifier.fillMaxSize()) {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isAdmin) "Catalogue Service Suggestions" else "Request a New Catalogue Service",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (isAdmin) {
                                            "Approve suggestions to publish directly into the live Super Service Catalog."
                                        } else {
                                            "Need a service not yet listed? Suggest it here for Admin approval."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                                    )
                                }
                                if (!isAdmin) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Button(
                                        onClick = { showSuggestDialog = true },
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("suggest_new_service_button")
                                    ) {
                                        Icon(Icons.Default.Lightbulb, contentDescription = null)
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Suggest")
                                    }
                                }
                            }
                        }

                        if (isAdmin) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf("all" to "All", "pending" to "Pending", "approved" to "Approved", "declined" to "Declined").forEach { (key, label) ->
                                    FilterChip(
                                        selected = suggestionFilter == key,
                                        onClick = { suggestionFilter = key },
                                        label = { Text(label) }
                                    )
                                }
                            }
                        }

                        if (filteredSuggestions.isEmpty()) {
                            EmptyStateCard(
                                icon = Icons.Default.Lightbulb,
                                title = "No Service Suggestions Yet",
                                subtitle = if (isAdmin) {
                                    "Suggestions submitted by Guests and Clients will appear here."
                                } else {
                                    "Tap Suggest to recommend a new Debt or Facility service for our catalogue."
                                },
                                modifier = Modifier.padding(16.dp)
                            )
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = 8.dp,
                                    bottom = 88.dp
                                ),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(filteredSuggestions, key = { it.id }) { suggestion ->
                                    ServiceSuggestionCard(
                                        suggestion = suggestion,
                                        isAdmin = isAdmin,
                                        onApproveAndAdd = { approvingSuggestion = suggestion },
                                        onDecline = { decliningSuggestion = suggestion },
                                        onDelete = { deletingSuggestion = suggestion }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    bookingTargetService?.let { service ->
        BookServiceDialog(
            service = service,
            defaultName = currentUserName,
            defaultEmail = currentUserEmail,
            onDismiss = { bookingTargetService = null },
            onConfirm = { name, phone, date, slot, address, notes ->
                onCreateBooking(
                    Booking(
                        clientUid = currentUserUid,
                        clientName = name,
                        clientEmail = currentUserEmail,
                        clientPhone = phone,
                        serviceId = service.id,
                        serviceTitle = service.title,
                        category = service.category,
                        scheduledDate = date,
                        scheduledSlot = slot,
                        address = address,
                        notes = notes,
                        estimatedAmount = service.priceInr
                    )
                )
                bookingTargetService = null
                selectedTab = 1
            }
        )
    }

    availabilityEditService?.let { service ->
        ManageServiceAvailabilityDialog(
            service = service,
            onDismiss = { availabilityEditService = null },
            onSave = { avail, slots ->
                onUpdateServiceAvailability(service.id, avail, slots)
                availabilityEditService = null
            }
        )
    }

    if (showAddServiceDialog) {
        ServiceEditorDialog(
            existingService = null,
            subCategories = subCategoriesList,
            onDismiss = { showAddServiceDialog = false },
            onSave = { item ->
                onAddService(item)
                showAddServiceDialog = false
            }
        )
    }

    editingService?.let { target ->
        ServiceEditorDialog(
            existingService = target,
            subCategories = subCategoriesList,
            onDismiss = { editingService = null },
            onSave = { updated ->
                onUpdateService(updated)
                editingService = null
            }
        )
    }

    deletingService?.let { target ->
        DeleteServiceConfirmDialog(
            service = target,
            onDismiss = { deletingService = null },
            onConfirmDelete = {
                onDeleteService(target.id)
                deletingService = null
            }
        )
    }

    editingBooking?.let { bk ->
        EditBookingDialog(
            booking = bk,
            staffList = staffList.filter { it.status == "approved" },
            onDismiss = { editingBooking = null },
            onSave = { updated ->
                onUpdateBookingDetails(updated)
                editingBooking = null
            }
        )
    }

    deletingBooking?.let { bk ->
        AdminDeleteConfirmDialog(
            title = "Delete Booking?",
            message = "Delete booking for ${bk.clientName} (${bk.serviceTitle} on ${bk.scheduledDate})?",
            confirmTag = "confirm_delete_booking_button",
            onDismiss = { deletingBooking = null },
            onConfirm = {
                onDeleteBooking(bk.id)
                deletingBooking = null
            }
        )
    }

    if (showSuggestDialog) {
        ServiceSuggestionDialog(
            defaultName = currentUserName,
            defaultEmail = currentUserEmail,
            isClient = !isGuest && !isAdmin && !isStaff,
            onDismiss = { showSuggestDialog = false },
            onSubmit = { suggestion ->
                onSubmitSuggestion(suggestion)
                showSuggestDialog = false
                selectedTab = 2
            }
        )
    }

    approvingSuggestion?.let { suggestion ->
        ServiceEditorDialog(
            existingService = ServiceItem(
                title = suggestion.suggestedTitle,
                category = suggestion.category,
                description = suggestion.description,
                estimatedDuration = "4 Hours",
                priceInr = suggestion.expectedBudgetInr,
                pricingUnit = suggestion.preferredUnit.ifBlank { "per visit" },
                isAvailable = true
            ),
            subCategories = subCategoriesList,
            isEdit = false,
            onDismiss = { approvingSuggestion = null },
            onSave = { newService ->
                onApproveSuggestionAndAddService(
                    suggestion,
                    newService,
                    "Published to Super Service Catalog"
                )
                approvingSuggestion = null
            }
        )
    }

    if (showSubCategoriesManager && isAdmin) {
        SubCategoriesManagerDialog(
            subCategoriesState = subCategoriesState,
            onAddSubCategory = onAddSubCategory,
            onUpdateSubCategory = onUpdateSubCategory,
            onDeleteSubCategory = onDeleteSubCategory,
            onDismiss = { showSubCategoriesManager = false }
        )
    }

    decliningSuggestion?.let { suggestion ->
        var declineReason by remember(suggestion) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { decliningSuggestion = null },
            title = { Text("Decline Suggestion?", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Suggestion: ${suggestion.suggestedTitle}", style = MaterialTheme.typography.bodyMedium)
                    OutlinedTextField(
                        value = declineReason,
                        onValueChange = { declineReason = it },
                        label = { Text("Reason / Admin Notes (optional)") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onReviewSuggestion(
                            suggestion,
                            "declined",
                            declineReason.trim().ifBlank { "Not added to catalogue at this time." }
                        )
                        decliningSuggestion = null
                    },
                    modifier = Modifier.height(48.dp)
                ) { Text("Decline") }
            },
            dismissButton = {
                TextButton(onClick = { decliningSuggestion = null }) { Text("Cancel") }
            }
        )
    }

    deletingSuggestion?.let { suggestion ->
        AdminDeleteConfirmDialog(
            title = "Move Suggestion to Recycle Bin?",
            message = "Move '${suggestion.suggestedTitle}' to the 60-day Recycle Bin?",
            confirmTag = "confirm_delete_suggestion_button",
            onDismiss = { deletingSuggestion = null },
            onConfirm = {
                onDeleteSuggestion(suggestion.id)
                deletingSuggestion = null
            }
        )
    }
}

@Composable
private fun GuestClientSuggestBanner(
    onSuggestClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Need a Custom Service?",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
                Text(
                    text = "Suggest a new service to add to our catalogue.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            OutlinedButton(
                onClick = onSuggestClick,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("open_suggest_service_banner_button")
            ) {
                Icon(Icons.Default.Lightbulb, contentDescription = null)
                Spacer(modifier = Modifier.width(4.dp))
                Text("Suggest")
            }
        }
    }
}

@Composable
private fun ServiceSuggestionCard(
    suggestion: ServiceSuggestion,
    isAdmin: Boolean,
    onApproveAndAdd: () -> Unit,
    onDecline: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (suggestion.category == "debt_management") "DEBT MANAGEMENT" else "FACILITY MANAGEMENT",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(suggestion.suggestedTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                StatusPill(suggestion.status)
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                suggestion.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            val budgetLabel = if (suggestion.expectedBudgetInr > 0.0) {
                "Est. ₹${"%,.0f".format(suggestion.expectedBudgetInr)} ${suggestion.preferredUnit}"
            } else {
                "Preferred Unit: ${suggestion.preferredUnit}"
            }
            Text(budgetLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            Text(
                text = "By: ${suggestion.requesterName} (${suggestion.requesterRole.uppercase()})${if (suggestion.requesterPhone.isNotBlank()) " • ${suggestion.requesterPhone}" else ""}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (suggestion.adminNotes.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Admin Note: ${suggestion.adminNotes}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            if (isAdmin) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (suggestion.status != "approved") {
                        Button(
                            onClick = onApproveAndAdd,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("approve_suggestion_${suggestion.id}")
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Approve & Add")
                        }
                    }
                    if (suggestion.status == "pending") {
                        OutlinedButton(
                            onClick = onDecline,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("decline_suggestion_${suggestion.id}")
                        ) {
                            Text("Decline")
                        }
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("delete_suggestion_${suggestion.id}")
                    ) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = "Move Suggestion to Recycle Bin",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminCatalogManagerHeader(
    totalCount: Int,
    activeCount: Int,
    pausedCount: Int,
    subCategoriesCount: Int,
    onManageSubCategoriesClick: () -> Unit,
    onAddNewClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 4.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Admin Catalog Manager",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = "$totalCount Services • $activeCount Active • $pausedCount Paused • $subCategoriesCount Sub-Catalogues",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                    )
                }
                Button(
                    onClick = onAddNewClick,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("admin_add_service_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add")
                }
            }
            OutlinedButton(
                onClick = onManageSubCategoriesClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("admin_manage_subcategories_button")
            ) {
                Text("Manage Sub-Catalogues ($subCategoriesCount)")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ServiceCatalogCard(
    service: ServiceItem,
    isAdmin: Boolean,
    canManageAvailability: Boolean,
    onBookClick: () -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onToggleAvailability: (Boolean) -> Unit,
    onManageSlotsClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    val catHeader = if (service.category == "debt_management") "DEBT MANAGEMENT" else "FACILITY MANAGEMENT"
                    val fullHeader = if (service.subCategoryName.isNotBlank()) {
                        "$catHeader • ${service.subCategoryName.uppercase()}"
                    } else {
                        catHeader
                    }
                    Text(
                        text = fullHeader,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(service.title, style = MaterialTheme.typography.titleMedium)
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatusPill(if (service.isAvailable) "available" else "unavailable")
                    if (isAdmin) {
                        Switch(
                            checked = service.isAvailable,
                            onCheckedChange = onToggleAvailability,
                            modifier = Modifier.testTag("toggle_service_${service.id}")
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = service.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(end = 4.dp)
                    )
                    Text(service.estimatedDuration, style = MaterialTheme.typography.labelMedium)
                }
                Text(
                    text = "₹${"%,.0f".format(service.priceInr)} ${service.pricingUnit}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }

            if (service.availableSlots.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    service.availableSlots.forEach { slot ->
                        FilterChip(
                            selected = false,
                            onClick = onBookClick,
                            label = { Text(slot, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onBookClick,
                    enabled = service.isAvailable && service.availableSlots.isNotEmpty(),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("book_service_${service.id}")
                ) {
                    Text(if (service.isAvailable) "Book Service" else "Currently Paused")
                }
                if (isAdmin) {
                    OutlinedButton(
                        onClick = onEditClick,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("edit_service_${service.id}")
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit Service")
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Edit")
                    }
                }
                if (canManageAvailability) {
                    OutlinedButton(
                        onClick = onManageSlotsClick,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("manage_slots_${service.id}")
                    ) {
                        Icon(Icons.Default.EditCalendar, contentDescription = "Manage Slots")
                    }
                }
                if (isAdmin) {
                    IconButton(
                        onClick = onDeleteClick,
                        modifier = Modifier.testTag("delete_service_${service.id}")
                    ) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = "Delete Service",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BookingCard(
    booking: Booking,
    isAdmin: Boolean,
    isPrivileged: Boolean,
    staffList: List<StaffMember>,
    onUpdateStatus: (status: String, staffUid: String?, staffName: String?) -> Unit,
    onEditBooking: () -> Unit,
    onDeleteBooking: () -> Unit,
    onCancel: () -> Unit
) {
    val selectedStaff by remember(staffList) { mutableStateOf(staffList.firstOrNull()) }
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    booking.serviceTitle,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                StatusPill(booking.status)
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Date: ${booking.scheduledDate} at ${booking.scheduledSlot} • Est. ₹${"%,.0f".format(booking.estimatedAmount)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "Client: ${booking.clientName} (${booking.clientPhone})",
                style = MaterialTheme.typography.bodySmall
            )
            Text(
                text = "Site: ${booking.address}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!booking.assignedStaffName.isNullOrBlank()) {
                Text(
                    text = "Assigned Staff: ${booking.assignedStaffName}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isPrivileged && booking.status !in listOf("completed", "cancelled")) {
                    if (booking.status == "pending") {
                        Button(
                            onClick = {
                                onUpdateStatus("confirmed", selectedStaff?.uid, selectedStaff?.fullName)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) { Text("Confirm") }
                    }
                    if (booking.status == "confirmed") {
                        Button(
                            onClick = {
                                onUpdateStatus("in_progress", booking.assignedStaffUid, booking.assignedStaffName)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) { Text("Start Work") }
                    }
                    if (booking.status == "in_progress") {
                        Button(
                            onClick = {
                                onUpdateStatus("completed", booking.assignedStaffUid, booking.assignedStaffName)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) { Text("Complete") }
                    }
                } else if (!isPrivileged && booking.status == "pending") {
                    OutlinedButton(
                        onClick = onCancel,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text("Cancel Booking")
                    }
                }
                if (isAdmin) {
                    OutlinedButton(
                        onClick = onEditBooking,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("edit_booking_${booking.id}")
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit Booking")
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Edit")
                    }
                    IconButton(
                        onClick = onDeleteBooking,
                        modifier = Modifier.testTag("delete_booking_${booking.id}")
                    ) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = "Delete Booking",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}
