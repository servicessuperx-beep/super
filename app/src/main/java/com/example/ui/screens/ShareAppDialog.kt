package com.example.ui.screens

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import com.example.ui.icons.Chat
import androidx.compose.material.icons.filled.Close
import com.example.ui.icons.ContentCopy
import androidx.compose.material.icons.filled.Email
import com.example.ui.icons.QrCode2
import androidx.compose.material.icons.filled.Share
import com.example.ui.icons.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.BuildConfig
import com.example.R
import com.example.data.model.AppReleaseConfig
import com.example.data.model.CompanyInfo
import com.example.data.model.CompanyProfile
import com.example.util.AppShareHelper
import com.example.util.QrCodeGenerator

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ShareAppDialog(
    companyProfile: CompanyProfile = CompanyProfile(),
    releaseConfig: AppReleaseConfig = AppReleaseConfig(),
    isAdmin: Boolean = false,
    onSaveShareUrl: (String) -> Unit = {},
    onFeedbackMessage: (String) -> Unit = {},
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var personalNote by remember { mutableStateOf("") }
    var adminShareUrlInput by remember(releaseConfig.appShareUrl) { mutableStateOf(releaseConfig.appShareUrl) }
    val effectiveReleaseConfig = remember(releaseConfig, isAdmin, adminShareUrlInput) {
        if (isAdmin) {
            releaseConfig.copy(appShareUrl = adminShareUrlInput.trim())
        } else {
            releaseConfig
        }
    }
    val shareUrl = remember(effectiveReleaseConfig, context.packageName) {
        AppShareHelper.resolveShareUrl(context, effectiveReleaseConfig)
    }
    val qrBitmap = remember(shareUrl) {
        QrCodeGenerator.generateQrBitmap(shareUrl, 520)
    }
    val companyName = companyProfile.companyName.ifBlank { CompanyInfo.NAME }
    val tagline = companyProfile.tagline.ifBlank { CompanyInfo.TAGLINE }
    val previewMessage = remember(companyProfile, effectiveReleaseConfig, personalNote) {
        AppShareHelper.buildShareMessage(context, companyProfile, effectiveReleaseConfig, personalNote)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = { Text("Share $companyName App", fontWeight = FontWeight.Bold) },
                        navigationIcon = {
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.testTag("close_share_app_dialog")
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Close Share App")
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
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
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
                                Image(
                                    painter = painterResource(id = R.drawable.logo_super_service),
                                    contentDescription = "Super Service Logo",
                                    modifier = Modifier.height(44.dp),
                                    contentScale = ContentScale.Fit
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(companyName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                    Text(
                                        "$tagline • v${releaseConfig.latestVersionName.ifBlank { BuildConfig.VERSION_NAME }}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }

                            if (qrBitmap != null) {
                                Box(
                                    modifier = Modifier
                                        .background(Color.White, RoundedCornerShape(16.dp))
                                        .padding(12.dp)
                                        .testTag("share_app_qr_image")
                                ) {
                                    Image(
                                        bitmap = qrBitmap.asImageBitmap(),
                                        contentDescription = "Super Service App Download QR Code",
                                        modifier = Modifier.size(190.dp)
                                    )
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.QrCode2, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Scan QR or share app link with colleagues or guest users",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = shareUrl,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                        .testTag("share_app_active_url_text")
                                )
                            }

                            if (isAdmin) {
                                Card(
                                    shape = RoundedCornerShape(14.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "Official App Share Link & QR (Admin Only)",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        OutlinedTextField(
                                            value = adminShareUrlInput,
                                            onValueChange = { adminShareUrlInput = it },
                                            label = { Text("App Sharing URL (auto-updates QR)") },
                                            placeholder = { Text("https://play.google.com/store/apps/details?id=${context.packageName}") },
                                            singleLine = true,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("admin_app_share_url_input")
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            OutlinedButton(
                                                onClick = {
                                                    adminShareUrlInput = ""
                                                    onSaveShareUrl("")
                                                    onFeedbackMessage("Reset app share link to default")
                                                },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(48.dp)
                                                    .testTag("reset_app_share_link_button")
                                            ) {
                                                Text("Reset Default")
                                            }
                                            Button(
                                                onClick = {
                                                    val trimmed = adminShareUrlInput.trim()
                                                    onSaveShareUrl(trimmed)
                                                    onFeedbackMessage("Saved Official App Share Link & QR")
                                                },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(48.dp)
                                                    .testTag("save_app_share_link_button")
                                            ) {
                                                Text("Save Link & QR")
                                            }
                                        }
                                    }
                                }
                            } else {
                                Text(
                                    text = "Official App Share Link & QR code are managed by Admin.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Share App & Invite Details", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            OutlinedTextField(
                                value = personalNote,
                                onValueChange = { personalNote = it },
                                label = { Text("Optional Note (e.g. Install and request services)") },
                                minLines = 2,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("share_app_note_input")
                            )

                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = previewMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }

                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        if (!AppShareHelper.shareAppInvite(context, companyProfile, effectiveReleaseConfig, personalNote)) {
                                            onFeedbackMessage("No sharing app available on device")
                                        }
                                    },
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("share_app_system_button")
                                ) {
                                    Icon(Icons.Default.Share, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Share App")
                                }

                                OutlinedButton(
                                    onClick = {
                                        AppShareHelper.shareAppViaWhatsApp(context, companyProfile, effectiveReleaseConfig, personalNote)
                                    },
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("share_app_whatsapp_button")
                                ) {
                                    Icon(Icons.Default.Chat, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("WhatsApp")
                                }

                                OutlinedButton(
                                    onClick = {
                                        if (!AppShareHelper.shareAppQrCode(context, qrBitmap, companyProfile, effectiveReleaseConfig, personalNote)) {
                                            onFeedbackMessage("Unable to export app QR image")
                                        }
                                    },
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("share_app_qr_button")
                                ) {
                                    Icon(Icons.Default.QrCode2, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Share QR")
                                }

                                OutlinedButton(
                                    onClick = {
                                        if (!AppShareHelper.shareAppViaSms(context, companyProfile, effectiveReleaseConfig, personalNote)) {
                                            onFeedbackMessage("Unable to open SMS app")
                                        }
                                    },
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("share_app_sms_button")
                                ) {
                                    Icon(Icons.Default.Sms, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("SMS")
                                }

                                OutlinedButton(
                                    onClick = {
                                        if (!AppShareHelper.shareAppViaEmail(context, companyProfile, effectiveReleaseConfig, personalNote)) {
                                            onFeedbackMessage("No email app available")
                                        }
                                    },
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("share_app_email_button")
                                ) {
                                    Icon(Icons.Default.Email, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Email")
                                }

                                OutlinedButton(
                                    onClick = {
                                        AppShareHelper.copyShareInvite(context, companyProfile, effectiveReleaseConfig, personalNote)
                                        onFeedbackMessage("Copied app link & invitation to clipboard")
                                    },
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("copy_app_invite_button")
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Copy Link")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
