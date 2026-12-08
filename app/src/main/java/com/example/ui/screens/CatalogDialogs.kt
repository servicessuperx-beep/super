package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.TopAppBar
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.Booking
import com.example.data.model.ServiceItem
import com.example.data.model.ServiceSubCategory
import com.example.data.model.ServiceSuggestion
import com.example.data.model.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.components.UiStateContent
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val PRESET_SLOTS = listOf(
    "08:00 AM", "09:30 AM", "11:00 AM", "01:30 PM", "03:00 PM", "05:00 PM"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ServiceEditorDialog(
    existingService: ServiceItem?,
    subCategories: List<ServiceSubCategory> = emptyList(),
    isEdit: Boolean = existingService != null,
    onDismiss: () -> Unit,
    onSave: (ServiceItem) -> Unit
) {
    var title by remember(existingService) { mutableStateOf(existingService?.title ?: "") }
    var category by remember(existingService) {
        mutableStateOf(existingService?.category ?: "facility_management")
    }
    var subCategoryId by remember(existingService) {
        mutableStateOf(existingService?.subCategoryId ?: "")
    }
    var subCategoryName by remember(existingService) {
        mutableStateOf(existingService?.subCategoryName ?: "")
    }
    var description by remember(existingService) {
        mutableStateOf(existingService?.description ?: "")
    }
    var duration by remember(existingService) {
        mutableStateOf(existingService?.estimatedDuration ?: "4 Hours")
    }
    var price by remember(existingService) {
        mutableStateOf(
            if (existingService != null) {
                if (existingService.priceInr % 1.0 == 0.0) {
                    existingService.priceInr.toLong().toString()
                } else {
                    existingService.priceInr.toString()
                }
            } else {
                "5000"
            }
        )
    }
    var unit by remember(existingService) {
        mutableStateOf(existingService?.pricingUnit ?: "per visit")
    }
    var isAvailable by remember(existingService) {
        mutableStateOf(existingService?.isAvailable ?: true)
    }
    var slots by remember(existingService) {
        mutableStateOf(existingService?.availableSlots ?: listOf("09:00 AM", "02:00 PM", "05:00 PM"))
    }
    var newSlotInput by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isEdit) "Edit Catalog Service" else "Add Catalog Service",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        errorText = null
                    },
                    label = { Text("Service Title *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("service_title_input")
                )

                Text("Category", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = category == "debt_management",
                        onClick = {
                            if (category != "debt_management") {
                                category = "debt_management"
                                if (subCategories.none { it.id == subCategoryId && it.parentCategory == "debt_management" }) {
                                    subCategoryId = ""
                                    subCategoryName = ""
                                }
                            }
                        },
                        label = { Text("Debt Management") },
                        modifier = Modifier.testTag("category_debt_chip")
                    )
                    FilterChip(
                        selected = category == "facility_management",
                        onClick = {
                            if (category != "facility_management") {
                                category = "facility_management"
                                if (subCategories.none { it.id == subCategoryId && it.parentCategory == "facility_management" }) {
                                    subCategoryId = ""
                                    subCategoryName = ""
                                }
                            }
                        },
                        label = { Text("Facility Management") },
                        modifier = Modifier.testTag("category_facility_chip")
                    )
                }

                val matchingSubs = remember(subCategories, category) {
                    subCategories.filter { it.parentCategory == category && it.isActive }
                }
                if (matchingSubs.isNotEmpty() || subCategoryId.isNotBlank()) {
                    Text("Sub-Catalogue (Optional)", style = MaterialTheme.typography.labelMedium)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FilterChip(
                            selected = subCategoryId.isBlank(),
                            onClick = {
                                subCategoryId = ""
                                subCategoryName = ""
                            },
                            label = { Text("None") }
                        )
                        matchingSubs.forEach { sub ->
                            FilterChip(
                                selected = subCategoryId == sub.id,
                                onClick = {
                                    subCategoryId = sub.id
                                    subCategoryName = sub.name
                                },
                                label = { Text(sub.name) },
                                modifier = Modifier.testTag("service_subcat_chip_${sub.id}")
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = description,
                    onValueChange = {
                        description = it
                        errorText = null
                    },
                    label = { Text("Service Description *") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("service_description_input")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = duration,
                        onValueChange = {
                            duration = it
                            errorText = null
                        },
                        label = { Text("Est. Duration *") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("service_duration_input")
                    )
                    OutlinedTextField(
                        value = price,
                        onValueChange = {
                            price = it
                            errorText = null
                        },
                        label = { Text("Price (INR) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("service_price_input")
                    )
                }

                OutlinedTextField(
                    value = unit,
                    onValueChange = {
                        unit = it
                        errorText = null
                    },
                    label = { Text("Pricing Unit (e.g. per visit, per case) *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("service_unit_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Open for Client Booking", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = if (isAvailable) "Visible and bookable" else "Paused in catalog",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = isAvailable,
                        onCheckedChange = { isAvailable = it },
                        modifier = Modifier.testTag("service_available_switch")
                    )
                }

                Text(
                    text = "Available Time Slots (${slots.size}/12)",
                    style = MaterialTheme.typography.labelMedium
                )
                if (slots.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        slots.forEach { slot ->
                            InputChip(
                                selected = true,
                                onClick = { slots = slots - slot },
                                label = { Text(slot, style = MaterialTheme.typography.labelSmall) },
                                trailingIcon = {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Remove $slot",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = newSlotInput,
                        onValueChange = { newSlotInput = it },
                        label = { Text("Add slot (e.g. 06:00 PM)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = {
                            val trimmed = newSlotInput.trim()
                            if (trimmed.length >= 3 && !slots.contains(trimmed) && slots.size < 12) {
                                slots = slots + trimmed
                                newSlotInput = ""
                            }
                        },
                        enabled = slots.size < 12 && newSlotInput.trim().length >= 3,
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Add slot")
                    }
                }

                val remainingPresets = PRESET_SLOTS.filter { !slots.contains(it) }
                if (remainingPresets.isNotEmpty() && slots.size < 12) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        remainingPresets.forEach { preset ->
                            FilterChip(
                                selected = false,
                                onClick = {
                                    if (slots.size < 12) {
                                        slots = slots + preset
                                    }
                                },
                                label = { Text("+ $preset", style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }

                if (errorText != null) {
                    Text(
                        text = errorText ?: "",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmedTitle = title.trim()
                    val trimmedDesc = description.trim()
                    val trimmedDur = duration.trim()
                    val trimmedUnit = unit.trim()
                    val parsedPrice = price.trim().toDoubleOrNull()

                    when {
                        trimmedTitle.length !in 3..100 ->
                            errorText = "Title must be 3 to 100 characters."
                        trimmedDesc.length !in 5..600 ->
                            errorText = "Description must be 5 to 600 characters."
                        trimmedDur.length !in 2..60 ->
                            errorText = "Estimated duration must be 2 to 60 characters."
                        parsedPrice == null || parsedPrice < 0.0 ->
                            errorText = "Enter a valid price in INR (0 or more)."
                        trimmedUnit.length !in 2..60 ->
                            errorText = "Pricing unit must be 2 to 60 characters."
                        else -> {
                            val item = (existingService ?: ServiceItem()).copy(
                                title = trimmedTitle,
                                category = category,
                                subCategoryId = subCategoryId.trim(),
                                subCategoryName = subCategoryName.trim(),
                                description = trimmedDesc,
                                estimatedDuration = trimmedDur,
                                priceInr = parsedPrice,
                                pricingUnit = trimmedUnit,
                                isAvailable = isAvailable,
                                availableSlots = slots.take(12)
                            )
                            onSave(item)
                        }
                    }
                },
                modifier = Modifier
                    .height(48.dp)
                    .testTag("save_service_button")
            ) {
                Text(if (isEdit) "Save Changes" else "Publish Service")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun DeleteServiceConfirmDialog(
    service: ServiceItem,
    onDismiss: () -> Unit,
    onConfirmDelete: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete Service?") },
        text = {
            Text(
                "Remove \"${service.title}\" from the Super Service catalog? Existing client bookings will still remain in Bookings."
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirmDelete,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("confirm_delete_service_button")
            ) {
                Text("Delete")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BookServiceDialog(
    service: ServiceItem,
    defaultName: String,
    defaultEmail: String,
    onDismiss: () -> Unit,
    onConfirm: (name: String, phone: String, date: String, slot: String, address: String, notes: String) -> Unit
) {
    val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    var name by remember { mutableStateOf(defaultName.ifBlank { defaultEmail.substringBefore("@") }) }
    var phone by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(today) }
    var slot by remember { mutableStateOf(service.availableSlots.firstOrNull() ?: "10:00 AM") }
    var address by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Book ${service.title}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Client Name") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Contact Phone") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true
                )
                OutlinedTextField(
                    value = date,
                    onValueChange = { date = it },
                    label = { Text("Date (YYYY-MM-DD)") },
                    singleLine = true
                )
                Text("Select Available Slot:", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    service.availableSlots.forEach { s ->
                        FilterChip(
                            selected = slot == s,
                            onClick = { slot = s },
                            label = { Text(s) }
                        )
                    }
                }
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Premises / Office Address") }
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") }
                )
                if (err != null) {
                    Text(
                        err ?: "",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.trim().length < 2 || phone.trim().length < 7 || date.trim().length != 10 || address.trim().length < 3) {
                        err = "Enter valid name, phone, YYYY-MM-DD date, and address."
                    } else {
                        onConfirm(name, phone, date, slot, address, notes)
                    }
                },
                modifier = Modifier.testTag("confirm_booking_button")
            ) { Text("Confirm Booking") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun ManageServiceAvailabilityDialog(
    service: ServiceItem,
    onDismiss: () -> Unit,
    onSave: (Boolean, List<String>) -> Unit
) {
    var available by remember { mutableStateOf(service.isAvailable) }
    var slotsCsv by remember { mutableStateOf(service.availableSlots.joinToString(", ")) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Manage Availability") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(service.title, style = MaterialTheme.typography.titleSmall)
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Service Open for Booking")
                    Switch(checked = available, onCheckedChange = { available = it })
                }
                OutlinedTextField(
                    value = slotsCsv,
                    onValueChange = { slotsCsv = it },
                    label = { Text("Available Slots (comma-separated)") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsed = slotsCsv.split(",").map { it.trim() }.filter { it.length >= 3 }.take(12)
                    onSave(available, parsed)
                },
                modifier = Modifier.height(48.dp)
            ) {
                Spacer(modifier = Modifier.width(4.dp))
                Text("Save Slots")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditBookingDialog(
    booking: Booking,
    staffList: List<com.example.data.model.StaffMember>,
    onDismiss: () -> Unit,
    onSave: (Booking) -> Unit
) {
    var clientName by remember(booking) { mutableStateOf(booking.clientName) }
    var clientPhone by remember(booking) { mutableStateOf(booking.clientPhone) }
    var clientEmail by remember(booking) { mutableStateOf(booking.clientEmail) }
    var scheduledDate by remember(booking) { mutableStateOf(booking.scheduledDate) }
    var scheduledSlot by remember(booking) { mutableStateOf(booking.scheduledSlot) }
    var address by remember(booking) { mutableStateOf(booking.address) }
    var notes by remember(booking) { mutableStateOf(booking.notes) }
    var amountStr by remember(booking) { mutableStateOf(booking.estimatedAmount.toLong().toString()) }
    var status by remember(booking) { mutableStateOf(booking.status) }
    var selectedStaff by remember(booking, staffList) {
        mutableStateOf(staffList.firstOrNull { it.uid == booking.assignedStaffUid })
    }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Client Booking", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(booking.serviceTitle, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                OutlinedTextField(value = clientName, onValueChange = { clientName = it }, label = { Text("Client Name *") }, singleLine = true)
                OutlinedTextField(
                    value = clientPhone,
                    onValueChange = { clientPhone = it },
                    label = { Text("Client Phone *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true
                )
                OutlinedTextField(value = clientEmail, onValueChange = { clientEmail = it }, label = { Text("Client Email") }, singleLine = true)
                OutlinedTextField(value = scheduledDate, onValueChange = { scheduledDate = it }, label = { Text("Date (YYYY-MM-DD) *") }, singleLine = true)
                OutlinedTextField(value = scheduledSlot, onValueChange = { scheduledSlot = it }, label = { Text("Time Slot *") }, singleLine = true)
                OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Site Address *") })
                OutlinedTextField(
                    value = amountStr,
                    onValueChange = { amountStr = it },
                    label = { Text("Estimated Amount (INR)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") })
                Text("Status:", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("pending", "confirmed", "in_progress", "completed", "cancelled").forEach { st ->
                        FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st.replace("_", " ")) })
                    }
                }
                if (staffList.isNotEmpty()) {
                    Text("Assigned Staff:", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        staffList.forEach { s ->
                            FilterChip(
                                selected = selectedStaff?.uid == s.uid,
                                onClick = { selectedStaff = s },
                                label = { Text(s.fullName) }
                            )
                        }
                    }
                }
                if (errorText != null) {
                    Text(errorText ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountStr.trim().toDoubleOrNull()
                    when {
                        clientName.trim().length !in 2..80 -> errorText = "Client name must be 2 to 80 characters."
                        clientPhone.trim().length !in 7..20 -> errorText = "Phone must be 7 to 20 characters."
                        scheduledDate.trim().length != 10 -> errorText = "Date must use YYYY-MM-DD."
                        scheduledSlot.trim().length !in 3..30 -> errorText = "Enter valid slot."
                        address.trim().length !in 3..300 -> errorText = "Address must be 3 to 300 characters."
                        amt == null || amt < 0.0 -> errorText = "Enter valid estimated amount."
                        else -> onSave(
                            booking.copy(
                                clientName = clientName.trim(),
                                clientPhone = clientPhone.trim(),
                                clientEmail = clientEmail.trim(),
                                scheduledDate = scheduledDate.trim(),
                                scheduledSlot = scheduledSlot.trim(),
                                address = address.trim(),
                                notes = notes.trim(),
                                estimatedAmount = amt,
                                status = status,
                                assignedStaffUid = selectedStaff?.uid ?: booking.assignedStaffUid,
                                assignedStaffName = selectedStaff?.fullName ?: booking.assignedStaffName
                            )
                        )
                    }
                },
                modifier = Modifier.height(48.dp)
            ) { Text("Save Booking") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun ServiceSuggestionDialog(
    defaultName: String,
    defaultEmail: String,
    isClient: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (ServiceSuggestion) -> Unit
) {
    var suggestedTitle by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("facility_management") }
    var description by remember { mutableStateOf("") }
    var expectedBudgetStr by remember { mutableStateOf("") }
    var preferredUnit by remember { mutableStateOf("per visit") }
    var requesterName by remember { mutableStateOf(defaultName.ifBlank { defaultEmail.substringBefore("@") }) }
    var requesterPhone by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Suggest New Catalogue Service", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "Propose a service for Super Service Admin to add to the live catalogue.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = suggestedTitle,
                    onValueChange = { suggestedTitle = it; errorText = null },
                    label = { Text("Suggested Service Name *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("suggestion_title_input")
                )
                Text("Department / Category", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = category == "facility_management",
                        onClick = { category = "facility_management" },
                        label = { Text("Facility") }
                    )
                    FilterChip(
                        selected = category == "debt_management",
                        onClick = { category = "debt_management" },
                        label = { Text("Debt") }
                    )
                }
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it; errorText = null },
                    label = { Text("Scope & Details *") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("suggestion_description_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = expectedBudgetStr,
                        onValueChange = { expectedBudgetStr = it; errorText = null },
                        label = { Text("Est. Budget (INR)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("suggestion_budget_input")
                    )
                    OutlinedTextField(
                        value = preferredUnit,
                        onValueChange = { preferredUnit = it; errorText = null },
                        label = { Text("Unit *") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("suggestion_unit_input")
                    )
                }
                OutlinedTextField(
                    value = requesterName,
                    onValueChange = { requesterName = it; errorText = null },
                    label = { Text("Your Name *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("suggestion_name_input")
                )
                OutlinedTextField(
                    value = requesterPhone,
                    onValueChange = { requesterPhone = it; errorText = null },
                    label = { Text("Contact Phone (optional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("suggestion_phone_input")
                )
                if (errorText != null) {
                    Text(errorText ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmedTitle = suggestedTitle.trim()
                    val trimmedDesc = description.trim()
                    val trimmedUnit = preferredUnit.trim().ifBlank { "per visit" }
                    val trimmedName = requesterName.trim()
                    val budget = if (expectedBudgetStr.trim().isEmpty()) 0.0 else expectedBudgetStr.trim().toDoubleOrNull()
                    when {
                        trimmedTitle.length !in 3..100 -> errorText = "Service title must be 3 to 100 characters."
                        trimmedDesc.length !in 5..600 -> errorText = "Description must be 5 to 600 characters."
                        budget == null || budget < 0.0 -> errorText = "Enter a valid budget (0 or more)."
                        trimmedUnit.length !in 2..60 -> errorText = "Unit must be 2 to 60 characters."
                        trimmedName.length !in 2..80 -> errorText = "Name must be 2 to 80 characters."
                        else -> onSubmit(
                            ServiceSuggestion(
                                requesterName = trimmedName,
                                requesterEmail = defaultEmail,
                                requesterPhone = requesterPhone.trim(),
                                requesterRole = if (isClient) "client" else "guest",
                                suggestedTitle = trimmedTitle,
                                category = category,
                                description = trimmedDesc,
                                expectedBudgetInr = budget,
                                preferredUnit = trimmedUnit
                            )
                        )
                    }
                },
                modifier = Modifier
                    .height(48.dp)
                    .testTag("submit_suggestion_button")
            ) {
                Text("Submit Suggestion")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubCategoriesManagerDialog(
    subCategoriesState: UiState<List<ServiceSubCategory>>,
    onAddSubCategory: (ServiceSubCategory) -> Unit,
    onUpdateSubCategory: (ServiceSubCategory) -> Unit,
    onDeleteSubCategory: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var parentFilter by remember { mutableStateOf("all") }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingSubCategory by remember { mutableStateOf<ServiceSubCategory?>(null) }
    var deletingSubCategory by remember { mutableStateOf<ServiceSubCategory?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = { Text("Sub-Catalogues Manager", fontWeight = FontWeight.Bold) },
                        navigationIcon = {
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.testTag("close_subcategories_manager_dialog")
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Close Sub-Catalogues Manager")
                            }
                        }
                    )
                },
                floatingActionButton = {
                    Button(
                        onClick = { showAddDialog = true },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("add_subcategory_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("New Sub-Catalogue")
                    }
                }
            ) { padding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                ) {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                "Admin-Only Sub-Catalogue Control",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                "Create, edit, or delete sub-catalogues under Debt Management or Facility Management. Deleted sub-catalogues remain recoverable in Recycle Bin for 60 days.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            "all" to "All",
                            "debt_management" to "Debt",
                            "facility_management" to "Facility"
                        ).forEach { (key, label) ->
                            FilterChip(
                                selected = parentFilter == key,
                                onClick = { parentFilter = key },
                                label = { Text(label) }
                            )
                        }
                    }

                    UiStateContent(subCategoriesState) { list ->
                        val filtered = list.filter { parentFilter == "all" || it.parentCategory == parentFilter }
                        if (filtered.isEmpty()) {
                            EmptyStateCard(
                                icon = Icons.Default.Add,
                                title = "No Sub-Catalogues Yet",
                                subtitle = "Tap New Sub-Catalogue to organize services into structured groups.",
                                modifier = Modifier.padding(16.dp)
                            )
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 88.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(filtered, key = { it.id }) { sub ->
                                    Card(
                                        shape = RoundedCornerShape(16.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(14.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = if (sub.parentCategory == "debt_management") "DEBT MANAGEMENT" else "FACILITY MANAGEMENT",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.secondary,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                    Text(sub.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                                }
                                                StatusPill(if (sub.isActive) "active" else "inactive")
                                            }
                                            if (sub.description.isNotBlank()) {
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text(
                                                    sub.description,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(10.dp))
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                OutlinedButton(
                                                    onClick = { editingSubCategory = sub },
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(48.dp)
                                                        .testTag("edit_subcategory_${sub.id}")
                                                ) {
                                                    Icon(Icons.Default.Edit, contentDescription = null)
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text("Edit")
                                                }
                                                IconButton(
                                                    onClick = { deletingSubCategory = sub },
                                                    modifier = Modifier
                                                        .size(48.dp)
                                                        .testTag("delete_subcategory_${sub.id}")
                                                ) {
                                                    Icon(
                                                        Icons.Default.Delete,
                                                        contentDescription = "Delete Sub-Catalogue",
                                                        tint = MaterialTheme.colorScheme.error
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        SubCategoryEditorDialog(
            existing = null,
            onDismiss = { showAddDialog = false },
            onSave = { item ->
                onAddSubCategory(item)
                showAddDialog = false
            }
        )
    }

    editingSubCategory?.let { target ->
        SubCategoryEditorDialog(
            existing = target,
            onDismiss = { editingSubCategory = null },
            onSave = { updated ->
                onUpdateSubCategory(updated)
                editingSubCategory = null
            }
        )
    }

    deletingSubCategory?.let { target ->
        AdminDeleteConfirmDialog(
            title = "Move Sub-Catalogue to Recycle Bin?",
            message = "Remove '${target.name}' from catalogue filters? Recoverable in Recycle Bin for 60 days.",
            confirmTag = "confirm_delete_subcategory_button",
            onDismiss = { deletingSubCategory = null },
            onConfirm = {
                onDeleteSubCategory(target.id)
                deletingSubCategory = null
            }
        )
    }
}

@Composable
private fun SubCategoryEditorDialog(
    existing: ServiceSubCategory?,
    onDismiss: () -> Unit,
    onSave: (ServiceSubCategory) -> Unit
) {
    var name by remember(existing) { mutableStateOf(existing?.name ?: "") }
    var parentCategory by remember(existing) { mutableStateOf(existing?.parentCategory ?: "facility_management") }
    var description by remember(existing) { mutableStateOf(existing?.description ?: "") }
    var displayOrderStr by remember(existing) { mutableStateOf((existing?.displayOrder ?: 1).toString()) }
    var isActive by remember(existing) { mutableStateOf(existing?.isActive ?: true) }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (existing == null) "Create Sub-Catalogue" else "Edit Sub-Catalogue",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; errorText = null },
                    label = { Text("Sub-Catalogue Name *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("subcategory_name_input")
                )
                Text("Parent Catalogue Category *", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = parentCategory == "debt_management",
                        onClick = { parentCategory = "debt_management" },
                        label = { Text("Debt") },
                        modifier = Modifier.testTag("subcat_parent_debt_chip")
                    )
                    FilterChip(
                        selected = parentCategory == "facility_management",
                        onClick = { parentCategory = "facility_management" },
                        label = { Text("Facility") },
                        modifier = Modifier.testTag("subcat_parent_facility_chip")
                    )
                }
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description (optional)") },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("subcategory_description_input")
                )
                OutlinedTextField(
                    value = displayOrderStr,
                    onValueChange = { displayOrderStr = it },
                    label = { Text("Sort Order (0 - 1000)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Visible in Catalogue", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = isActive, onCheckedChange = { isActive = it })
                }
                if (errorText != null) {
                    Text(errorText ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanName = name.trim()
                    val order = displayOrderStr.trim().toIntOrNull() ?: 0
                    if (cleanName.length !in 2..80) {
                        errorText = "Sub-catalogue name must be 2 to 80 characters."
                    } else {
                        onSave(
                            (existing ?: ServiceSubCategory()).copy(
                                name = cleanName,
                                parentCategory = parentCategory,
                                description = description.trim().take(250),
                                displayOrder = order.coerceIn(0, 1000),
                                isActive = isActive
                            )
                        )
                    }
                },
                modifier = Modifier
                    .height(48.dp)
                    .testTag("save_subcategory_button")
            ) {
                Text(if (existing == null) "Create" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}


