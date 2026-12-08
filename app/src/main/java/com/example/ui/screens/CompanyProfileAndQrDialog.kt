package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import com.example.ui.icons.AccountBalance
import com.example.ui.icons.Business
import androidx.compose.material.icons.filled.Close
import com.example.ui.icons.ContentCopy
import androidx.compose.material.icons.filled.Edit
import com.example.ui.icons.QrCode2
import com.example.ui.icons.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.model.AppReleaseConfig
import com.example.data.model.CompanyProfile
import com.example.util.QrCodeGenerator
import com.example.util.ReportExporter
import java.io.File
import java.io.FileOutputStream

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CompanyProfileAndQrDialog(
    profile: CompanyProfile,
    releaseConfig: AppReleaseConfig = AppReleaseConfig(),
    signedInEmail: String,
    isAdmin: Boolean,
    onSaveProfile: (CompanyProfile) -> Unit,
    onSaveShareUrl: (String) -> Unit = {},
    onFeedbackMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var showShareAppDialog by remember { mutableStateOf(false) }
    var isEditing by remember(profile) { mutableStateOf(false) }

    var companyName by remember(profile) { mutableStateOf(profile.companyName) }
    var tagline by remember(profile) { mutableStateOf(profile.tagline) }
    var registeredOffice by remember(profile) { mutableStateOf(profile.registeredOffice) }
    var gstin by remember(profile) { mutableStateOf(profile.gstin) }
    var mobile by remember(profile) { mutableStateOf(profile.mobile) }
    var email by remember(profile) { mutableStateOf(profile.email) }
    var bankName by remember(profile) { mutableStateOf(profile.bankName) }
    var accountNumber by remember(profile) { mutableStateOf(profile.accountNumber) }
    var ifscCode by remember(profile) { mutableStateOf(profile.ifscCode) }
    var accountHolderName by remember(profile) { mutableStateOf(profile.accountHolderName) }
    var upiId by remember(profile) { mutableStateOf(profile.upiId) }
    var paymentModesNote by remember(profile) { mutableStateOf(profile.paymentModesNote) }
    var errorText by remember { mutableStateOf<String?>(null) }

    var qrAmountInput by remember { mutableStateOf("") }
    val qrAmount = qrAmountInput.toDoubleOrNull()?.takeIf { it > 0.0 }
    val qrBitmap = remember(profile, qrAmount) {
        QrCodeGenerator.generateBankQrBitmap(
            profile = profile,
            amountInr = qrAmount,
            note = "${profile.companyName} Payment",
            sizePx = 560
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = { Text("Company Profile & Bank QR", fontWeight = FontWeight.Bold) },
                        navigationIcon = {
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.testTag("close_company_profile_dialog")
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Close")
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = { showShareAppDialog = true },
                                modifier = Modifier.testTag("share_app_from_company_button")
                            ) {
                                Icon(Icons.Default.Share, contentDescription = "Share App")
                            }
                            if (isAdmin) {
                                TextButton(
                                    onClick = { isEditing = !isEditing },
                                    modifier = Modifier.testTag("toggle_edit_company_profile_button")
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = null)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(if (isEditing) "View" else "Edit")
                                }
                            }
                        }
                    )
                }
            ) { padding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (isEditing && isAdmin) {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    "Edit Company & Bank Profile (Admin Only)",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                OutlinedTextField(
                                    value = companyName,
                                    onValueChange = { companyName = it; errorText = null },
                                    label = { Text("Company Name *") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("edit_company_name_input")
                                )
                                OutlinedTextField(
                                    value = tagline,
                                    onValueChange = { tagline = it },
                                    label = { Text("Tagline") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = registeredOffice,
                                    onValueChange = { registeredOffice = it; errorText = null },
                                    label = { Text("Registered Office Address *") },
                                    minLines = 2,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = gstin,
                                    onValueChange = { gstin = it.uppercase() },
                                    label = { Text("GSTIN") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = mobile,
                                    onValueChange = { mobile = it; errorText = null },
                                    label = { Text("Official Mobile *") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = email,
                                    onValueChange = { email = it; errorText = null },
                                    label = { Text("Official Email *") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                HorizontalDivider()
                                Text("Bank Account Details (NEFT / QR)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                OutlinedTextField(
                                    value = bankName,
                                    onValueChange = { bankName = it; errorText = null },
                                    label = { Text("Bank Name * (e.g. SBI)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = accountHolderName,
                                    onValueChange = { accountHolderName = it; errorText = null },
                                    label = { Text("Account Holder Name *") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = accountNumber,
                                    onValueChange = { accountNumber = it; errorText = null },
                                    label = { Text("Account Number *") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("edit_bank_account_input")
                                )
                                OutlinedTextField(
                                    value = ifscCode,
                                    onValueChange = { ifscCode = it.uppercase(); errorText = null },
                                    label = { Text("IFSC Code *") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("edit_bank_ifsc_input")
                                )
                                OutlinedTextField(
                                    value = upiId,
                                    onValueChange = { upiId = it },
                                    label = { Text("UPI / Bank VPA ID (optional; defaults to IFSC QR)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = paymentModesNote,
                                    onValueChange = { paymentModesNote = it },
                                    label = { Text("Accepted Payment Modes Note") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                if (errorText != null) {
                                    Text(errorText ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = { isEditing = false },
                                        modifier = Modifier.weight(1f).height(48.dp)
                                    ) {
                                        Text("Cancel")
                                    }
                                    Button(
                                        onClick = {
                                            when {
                                                companyName.trim().length < 2 -> errorText = "Enter company name."
                                                registeredOffice.trim().length < 5 -> errorText = "Enter registered office address."
                                                bankName.trim().length < 2 -> errorText = "Enter bank name."
                                                accountNumber.trim().length < 6 -> errorText = "Enter valid bank account number."
                                                ifscCode.trim().length < 6 -> errorText = "Enter valid IFSC code."
                                                else -> {
                                                    onSaveProfile(
                                                        profile.copy(
                                                            companyName = companyName.trim(),
                                                            tagline = tagline.trim(),
                                                            registeredOffice = registeredOffice.trim(),
                                                            gstin = gstin.trim().uppercase(),
                                                            mobile = mobile.trim(),
                                                            email = email.trim(),
                                                            bankName = bankName.trim(),
                                                            accountNumber = accountNumber.trim(),
                                                            ifscCode = ifscCode.trim().uppercase(),
                                                            accountHolderName = accountHolderName.trim().ifBlank { companyName.trim() },
                                                            upiId = upiId.trim(),
                                                            paymentModesNote = paymentModesNote.trim()
                                                        )
                                                    )
                                                    isEditing = false
                                                }
                                            }
                                        },
                                        modifier = Modifier.weight(1f).height(48.dp).testTag("save_company_profile_button")
                                    ) {
                                        Icon(Icons.Default.Save, contentDescription = null)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Save")
                                    }
                                }
                            }
                        }
                    } else {
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Image(
                                        painter = painterResource(id = R.drawable.logo_super_service),
                                        contentDescription = "Super Service Logo",
                                        modifier = Modifier.height(42.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(profile.companyName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                        Text(profile.tagline, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary)
                                    }
                                }
                                HorizontalDivider()
                                Row(verticalAlignment = Alignment.Top) {
                                    Icon(Icons.Default.Business, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text("Registered Office: ${profile.registeredOffice}", style = MaterialTheme.typography.bodyMedium)
                                        Text("GSTIN: ${profile.gstin}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                        Text("Mobile: ${profile.mobile}", style = MaterialTheme.typography.bodyMedium)
                                        Text("Official Email: ${profile.email}", style = MaterialTheme.typography.bodyMedium)
                                        Text("Signed-in Account: $signedInEmail", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }

                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.AccountBalance, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column {
                                        Text("Company Bank Account & QR Payment", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Text(profile.paymentModesNote, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text("Bank Name: ${profile.bankName}", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
                                        Text("Account Holder: ${profile.accountHolderName}", style = MaterialTheme.typography.bodyMedium)
                                        Text("Account Number: ${profile.accountNumber}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                        Text("IFSC Code: ${profile.ifscCode}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        if (profile.upiId.isNotBlank()) {
                                            Text("UPI ID: ${profile.upiId}", style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }

                                OutlinedTextField(
                                    value = qrAmountInput,
                                    onValueChange = { qrAmountInput = it },
                                    label = { Text("Optional Payment Amount (INR) for QR") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                if (qrBitmap != null) {
                                    Box(
                                        modifier = Modifier
                                            .background(Color.White, RoundedCornerShape(16.dp))
                                            .padding(14.dp)
                                            .testTag("company_bank_qr_image")
                                    ) {
                                        Image(
                                            bitmap = qrBitmap.asImageBitmap(),
                                            contentDescription = "Super Service SBI Bank Payment QR Code",
                                            modifier = Modifier.size(210.dp)
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.QrCode2, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (qrAmount != null) {
                                                "Scan to Pay ₹${"%,.2f".format(qrAmount)} to ${profile.bankName} A/c ${profile.accountNumber}"
                                            } else {
                                                "Scan Bank QR • ${profile.bankName} A/c ${profile.accountNumber}"
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }

                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            val bankText = buildString {
                                                appendLine("${profile.companyName} - Bank Payment Details")
                                                appendLine("Bank: ${profile.bankName}")
                                                appendLine("Account Holder: ${profile.accountHolderName}")
                                                appendLine("Account No: ${profile.accountNumber}")
                                                appendLine("IFSC Code: ${profile.ifscCode}")
                                                appendLine("Modes: ${profile.paymentModesNote}")
                                            }
                                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            cm.setPrimaryClip(ClipData.newPlainText("Bank Details", bankText))
                                            onFeedbackMessage("Copied SBI bank & NEFT details")
                                        },
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = null)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Copy NEFT")
                                    }

                                    Button(
                                        onClick = {
                                            if (qrBitmap != null) {
                                                runCatching {
                                                    val dir = File(context.cacheDir, "exports").apply { mkdirs() }
                                                    val qrFile = File(dir, "SuperService_Bank_QR.png")
                                                    FileOutputStream(qrFile).use { out ->
                                                        qrBitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                                                    }
                                                    ReportExporter.shareExportedFile(
                                                        context = context,
                                                        file = qrFile,
                                                        mimeType = "image/png",
                                                        subject = "${profile.companyName} Bank Payment QR (${profile.bankName})",
                                                        bodyText = "Pay via NEFT/QR:\nBank: ${profile.bankName}\nA/c: ${profile.accountNumber}\nIFSC: ${profile.ifscCode}"
                                                    )
                                                }.onFailure {
                                                    onFeedbackMessage(it.localizedMessage ?: "Failed to share QR code")
                                                }
                                            }
                                        },
                                        modifier = Modifier.height(48.dp).testTag("share_bank_qr_button")
                                    ) {
                                        Icon(Icons.Default.Share, contentDescription = null)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Share Bank QR")
                                    }
                                }

                                if (!isAdmin) {
                                    Text(
                                        "Company Profile & Bank Details can be modified by Admin only.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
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
            companyProfile = profile,
            releaseConfig = releaseConfig,
            isAdmin = isAdmin,
            onSaveShareUrl = onSaveShareUrl,
            onFeedbackMessage = onFeedbackMessage,
            onDismiss = { showShareAppDialog = false }
        )
    }
}
