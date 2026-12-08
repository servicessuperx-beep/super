package com.example.ui.auth

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import com.example.ui.icons.Logout
import com.example.ui.icons.Badge
import com.example.ui.icons.BusinessCenter
import com.example.ui.icons.HourglassTop
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AppReleaseConfig
import com.example.data.model.CompanyProfile
import com.example.data.model.Department
import com.example.data.model.PortalMode
import com.example.data.model.StaffMember
import com.example.ui.screens.ShareAppDialog

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PortalGateScreen(
    userEmail: String,
    userName: String,
    staffProfile: StaffMember?,
    liveDepartments: List<Department> = emptyList(),
    companyProfile: CompanyProfile = CompanyProfile(),
    releaseConfig: AppReleaseConfig = AppReleaseConfig(),
    isBusy: Boolean,
    onSelectPortal: (PortalMode) -> Unit,
    onRegisterStaff: (fullName: String, phone: String, roleTitle: String, department: String) -> Unit,
    onSignOut: () -> Unit
) {
    val departments = remember(liveDepartments) {
        liveDepartments.filter { it.isActive }.map { it.name }
            .ifEmpty { listOf("Debt Management", "Facility Management", "Operations & Billing") }
    }
    var showShareAppDialog by remember { mutableStateOf(false) }
    var showStaffRegForm by remember { mutableStateOf(false) }
    var fullName by remember { mutableStateOf(userName) }
    var phone by remember { mutableStateOf("") }
    var roleTitle by remember { mutableStateOf("Field Recovery Officer") }
    var department by remember(departments) { mutableStateOf(departments.first()) }
    var deptExpanded by remember { mutableStateOf(false) }
    var formError by remember { mutableStateOf<String?>(null) }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(id = R.drawable.logo_super_service),
                        contentDescription = "Super Service Logo",
                        modifier = Modifier.height(42.dp),
                        contentScale = ContentScale.Fit
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text("Welcome", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = userEmail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row {
                    IconButton(
                        onClick = { showShareAppDialog = true },
                        modifier = Modifier.testTag("portal_gate_share_app")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = "Share App")
                    }
                    IconButton(
                        onClick = onSignOut,
                        modifier = Modifier.testTag("portal_gate_sign_out")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign Out")
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Staff status card if already registered
            if (staffProfile != null && staffProfile.status == "pending") {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                    ),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.HourglassTop,
                            contentDescription = "Pending Approval",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(34.dp)
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column {
                            Text(
                                text = "Staff Registration Pending Approval",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${staffProfile.fullName} (${staffProfile.roleTitle} • ${staffProfile.department}) — awaiting Admin approval from superservice.kolkata@gmail.com. Your Staff Portal unlocks automatically once approved.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            } else if (staffProfile != null && staffProfile.status == "suspended") {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer
                    ),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Text(
                        text = "Staff account suspended by Admin. Contact Super Service Head Office (6290242480).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(16.dp)
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            Column(
                modifier = Modifier.widthIn(max = 600.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Choose Workspace",
                    style = MaterialTheme.typography.headlineSmall
                )

                // Unified Option 1: Guest User Portal (merged Client + Guest portals)
                PortalOptionCard(
                    icon = Icons.Default.BusinessCenter,
                    title = "Guest User Portal",
                    subtitle = "Browse service catalog & sub-catalogues, schedule bookings, submit service requests, suggest new services, track projects, pay GST invoices, and message staff.",
                    buttonText = "Open Guest User Portal",
                    testTag = "enter_guest_user_portal_button",
                    onClick = { onSelectPortal(PortalMode.GUEST_USER) }
                )

                // Option 3: Staff Self-Registration
                if (staffProfile == null) {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.Badge,
                                    contentDescription = "Staff Registration",
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(28.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Super Service Staff Registration", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "Field personnel & supervisors can register here and access the Staff Portal after Admin approval.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            if (!showStaffRegForm) {
                                Spacer(modifier = Modifier.height(12.dp))
                                OutlinedButton(
                                    onClick = { showStaffRegForm = true },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("open_staff_registration_button")
                                ) {
                                    Text("Register as Staff Member")
                                }
                            } else {
                                Spacer(modifier = Modifier.height(14.dp))
                                OutlinedTextField(
                                    value = fullName,
                                    onValueChange = { fullName = it },
                                    label = { Text("Full Name") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = phone,
                                    onValueChange = { phone = it },
                                    label = { Text("Mobile Number") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = roleTitle,
                                    onValueChange = { roleTitle = it },
                                    label = { Text("Assigned / Applied Role Title") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(modifier = Modifier.height(8.dp))

                                ExposedDropdownMenuBox(
                                    expanded = deptExpanded,
                                    onExpandedChange = { deptExpanded = !deptExpanded }
                                ) {
                                    OutlinedTextField(
                                        value = department,
                                        onValueChange = {},
                                        readOnly = true,
                                        label = { Text("Department") },
                                        trailingIcon = {
                                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = deptExpanded)
                                        },
                                        modifier = Modifier
                                            .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true)
                                            .fillMaxWidth()
                                    )
                                    ExposedDropdownMenu(
                                        expanded = deptExpanded,
                                        onDismissRequest = { deptExpanded = false }
                                    ) {
                                        departments.forEach { dept ->
                                            DropdownMenuItem(
                                                text = { Text(dept) },
                                                onClick = {
                                                    department = dept
                                                    deptExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }

                                if (formError != null) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = formError ?: "",
                                        color = MaterialTheme.colorScheme.error,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }

                                Spacer(modifier = Modifier.height(12.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedButton(
                                        onClick = { showStaffRegForm = false },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Cancel")
                                    }
                                    Button(
                                        onClick = {
                                            formError = null
                                            if (fullName.trim().length < 2 || phone.trim().length < 7 || roleTitle.trim().length < 2) {
                                                formError = "Please enter valid name, phone, and role."
                                            } else {
                                                onRegisterStaff(fullName, phone, roleTitle, department)
                                            }
                                        },
                                        enabled = !isBusy,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("submit_staff_registration_button")
                                    ) {
                                        Text(if (isBusy) "Submitting..." else "Submit")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showShareAppDialog) {
        ShareAppDialog(
            companyProfile = companyProfile,
            releaseConfig = releaseConfig,
            onDismiss = { showShareAppDialog = false }
        )
    }
}

@Composable
private fun PortalOptionCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    buttonText: String,
    testTag: String,
    onClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(46.dp)
                ) {
                    BoxCenter {
                        Icon(
                            imageVector = icon,
                            contentDescription = title,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            Button(
                onClick = onClick,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag(testTag)
            ) {
                Text(buttonText)
            }
        }
    }
}

@Composable
private fun BoxCenter(content: @Composable () -> Unit) {
    androidx.compose.foundation.layout.Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}
