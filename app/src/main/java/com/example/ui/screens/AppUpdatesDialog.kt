package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import com.example.ui.icons.Logout
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import com.example.ui.icons.ContentCopy
import androidx.compose.material.icons.filled.Edit
import com.example.ui.icons.NewReleases
import com.example.ui.icons.OpenInBrowser
import com.example.ui.icons.Security
import androidx.compose.material.icons.filled.Share
import com.example.ui.icons.SystemUpdate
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
import androidx.compose.material3.Switch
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.BuildConfig
import com.example.R
import com.example.data.model.AppReleaseConfig
import com.example.data.model.CompanyInfo
import com.example.data.model.CompanyProfile
import com.example.ui.components.StatusPill
import com.example.util.AppShareHelper
import com.example.util.NotificationAlertHelper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppUpdatesDialog(
    releaseConfig: AppReleaseConfig,
    companyProfile: CompanyProfile = CompanyProfile(),
    isAdmin: Boolean,
    onPublishRelease: (AppReleaseConfig) -> Unit,
    onSaveShareUrl: (String) -> Unit = {},
    onFeedbackMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var showShareAppDialog by remember { mutableStateOf(false) }
    val installedCode = BuildConfig.VERSION_CODE
    val installedName = BuildConfig.VERSION_NAME
    val hasNewUpdate = releaseConfig.latestVersionCode > installedCode

    var showEditor by remember(releaseConfig) { mutableStateOf(false) }
    var versionCodeInput by remember(releaseConfig) { mutableStateOf(releaseConfig.latestVersionCode.toString()) }
    var versionNameInput by remember(releaseConfig) { mutableStateOf(releaseConfig.latestVersionName) }
    var featureTitleInput by remember(releaseConfig) { mutableStateOf(releaseConfig.featureTitle) }
    var releaseNotesInput by remember(releaseConfig) { mutableStateOf(releaseConfig.releaseNotes) }
    var updateUrlInput by remember(releaseConfig) { mutableStateOf(releaseConfig.updateUrl) }
    var isMandatoryInput by remember(releaseConfig) { mutableStateOf(releaseConfig.isMandatory) }
    var errorText by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = { Text("App Updates & New Features", fontWeight = FontWeight.Bold) },
                        navigationIcon = {
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.testTag("close_app_updates_dialog")
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Close")
                            }
                        },
                        actions = {
                            if (isAdmin) {
                                TextButton(
                                    onClick = { showEditor = !showEditor },
                                    modifier = Modifier.testTag("toggle_publish_update_button")
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = null)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(if (showEditor) "View" else "Publish")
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
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (hasNewUpdate) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surface
                            }
                        ),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = if (hasNewUpdate) Icons.Default.SystemUpdate else Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (hasNewUpdate) "New Feature Update Available" else "Application Up to Date",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                StatusPill(if (hasNewUpdate) "update available" else "completed")
                            }

                            Text(
                                "Installed Version: v$installedName (Build $installedCode)",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                "Latest Release: v${releaseConfig.latestVersionName} (Build ${releaseConfig.latestVersionCode})",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (releaseConfig.isMandatory && hasNewUpdate) {
                                Text(
                                    "Mandatory feature & security release recommended by Admin.",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.error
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
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.NewReleases, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(releaseConfig.featureTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                            Text(releaseConfig.releaseNotes, style = MaterialTheme.typography.bodyMedium)

                            if (releaseConfig.updateUrl.isNotBlank()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Button(
                                    onClick = {
                                        if (!NotificationAlertHelper.openExternalUrl(context, releaseConfig.updateUrl)) {
                                            onFeedbackMessage("Unable to open release link: ${releaseConfig.updateUrl}")
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("open_update_url_button")
                                ) {
                                    Icon(Icons.Default.OpenInBrowser, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Open Update / Store Release Page")
                                }
                            } else {
                                Text(
                                    "Feature announcements sync live via cloud configuration. Admin can attach an official release/store URL above.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            OutlinedButton(
                                onClick = { showShareAppDialog = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("share_app_from_updates_button")
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Share Super Service App")
                            }
                        }
                    }

                    if (isAdmin && showEditor) {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    "Publish App Feature Update (Admin Only)",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "Set Build Code higher than $installedCode (e.g. ${installedCode + 1}) to alert all users with an App Update Available banner.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                OutlinedTextField(
                                    value = versionCodeInput,
                                    onValueChange = { versionCodeInput = it; errorText = null },
                                    label = { Text("Latest Build / Version Code *") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = versionNameInput,
                                    onValueChange = { versionNameInput = it; errorText = null },
                                    label = { Text("Version Name * (e.g. 2.0)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = featureTitleInput,
                                    onValueChange = { featureTitleInput = it; errorText = null },
                                    label = { Text("New Feature Title *") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("update_feature_title_input")
                                )
                                OutlinedTextField(
                                    value = releaseNotesInput,
                                    onValueChange = { releaseNotesInput = it; errorText = null },
                                    label = { Text("Release Notes / What's New *") },
                                    minLines = 3,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = updateUrlInput,
                                    onValueChange = { updateUrlInput = it },
                                    label = { Text("Official Update / Store URL (optional)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                val enteredBuildCode = versionCodeInput.toIntOrNull() ?: 0
                                val forcesCompulsory = enteredBuildCode > installedCode
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Compulsory Update for All Users", style = MaterialTheme.typography.bodyMedium)
                                        Text(
                                            if (forcesCompulsory) {
                                                "Automatically compulsory when Build > $installedCode so all users update before running the app."
                                            } else {
                                                "Require users to update whenever this build is newer than their installed app."
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Switch(
                                        checked = isMandatoryInput || forcesCompulsory,
                                        enabled = !forcesCompulsory,
                                        onCheckedChange = { isMandatoryInput = it }
                                    )
                                }
                                if (errorText != null) {
                                    Text(errorText ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = { showEditor = false },
                                        modifier = Modifier.weight(1f).height(48.dp)
                                    ) { Text("Cancel") }
                                    Button(
                                        onClick = {
                                            val code = versionCodeInput.toIntOrNull() ?: 0
                                            when {
                                                code < 1 -> errorText = "Version code must be 1 or greater."
                                                versionNameInput.trim().isBlank() -> errorText = "Enter version name."
                                                featureTitleInput.trim().length < 2 -> errorText = "Enter feature title."
                                                releaseNotesInput.trim().length < 3 -> errorText = "Enter release notes."
                                                else -> {
                                                    onPublishRelease(
                                                        releaseConfig.copy(
                                                            latestVersionCode = code,
                                                            latestVersionName = versionNameInput.trim(),
                                                            featureTitle = featureTitleInput.trim(),
                                                            releaseNotes = releaseNotesInput.trim(),
                                                            updateUrl = updateUrlInput.trim(),
                                                            isMandatory = isMandatoryInput || code > installedCode
                                                        )
                                                    )
                                                    showEditor = false
                                                }
                                            }
                                        },
                                        modifier = Modifier.weight(1f).height(48.dp).testTag("publish_update_button")
                                    ) {
                                        Text("Publish Update")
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
            isAdmin = isAdmin,
            onSaveShareUrl = onSaveShareUrl,
            onFeedbackMessage = onFeedbackMessage,
            onDismiss = { showShareAppDialog = false }
        )
    }
}

@Composable
fun CompulsoryUpdateBlockingScreen(
    releaseConfig: AppReleaseConfig,
    companyProfile: CompanyProfile = CompanyProfile(),
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    var actionNotice by remember { mutableStateOf<String?>(null) }

    // Non-dismissible compulsory update lock: consume hardware Back button presses
    BackHandler(enabled = true) {}

    val rawConfiguredUrl = releaseConfig.updateUrl.trim()
    val resolvedUpdateUrl = if (rawConfiguredUrl.isNotBlank()) {
        if (rawConfiguredUrl.startsWith("http://", ignoreCase = true) ||
            rawConfiguredUrl.startsWith("https://", ignoreCase = true)
        ) {
            rawConfiguredUrl
        } else {
            "https://$rawConfiguredUrl"
        }
    } else {
        AppShareHelper.resolveShareUrl(context, releaseConfig)
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .testTag("compulsory_update_blocking_screen"),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.logo_super_service),
                    contentDescription = "${companyProfile.companyName.ifBlank { CompanyInfo.NAME }} Logo",
                    modifier = Modifier.height(54.dp),
                    contentScale = ContentScale.Fit
                )

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(64.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.SystemUpdate,
                            contentDescription = "App Update Required",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }

                StatusPill("compulsory update")

                Text(
                    text = "Update Required to Continue",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "A newer version of ${companyProfile.companyName.ifBlank { CompanyInfo.NAME }} is available. Updating is compulsory for all users before running the application.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Installed Build", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                "v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Required Version", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                "v${releaseConfig.latestVersionName} (Build ${releaseConfig.latestVersionCode})",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.NewReleases, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = releaseConfig.featureTitle.ifBlank { "Mandatory Release" },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = releaseConfig.releaseNotes.ifBlank { "Please install the latest update to continue." },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = resolvedUpdateUrl,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                if (actionNotice != null) {
                    Text(
                        text = actionNotice ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center
                    )
                }

                Button(
                    onClick = {
                        if (!NotificationAlertHelper.openExternalUrl(context, resolvedUpdateUrl)) {
                            actionNotice = "Unable to launch browser. Use Copy Update Link below."
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("compulsory_update_now_button")
                ) {
                    Icon(Icons.Default.OpenInBrowser, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Download & Update App Now")
                }

                OutlinedButton(
                    onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        clipboard?.setPrimaryClip(ClipData.newPlainText("Super Service Update Link", resolvedUpdateUrl))
                        actionNotice = "Update link copied: $resolvedUpdateUrl"
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("compulsory_update_copy_button")
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Copy Update Link")
                }

                TextButton(
                    onClick = onSignOut,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("compulsory_update_sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Sign Out")
                }
            }
        }
    }
}
