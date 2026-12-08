package com.example.ui.auth

import android.app.KeyguardManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import com.example.ui.icons.ContentCopy
import com.example.ui.icons.Fingerprint
import androidx.compose.material.icons.filled.Lock
import com.example.ui.icons.Security
import com.example.ui.icons.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AdminMfaConfig
import com.example.data.model.CompanyInfo
import com.example.ui.theme.IndigoNavy
import com.example.ui.theme.LotusBlue
import com.example.util.TotpMfaHelper
import kotlinx.coroutines.delay

@Composable
fun AdminMfaScreen(
    existingConfig: AdminMfaConfig?,
    isLoaded: Boolean,
    isBusy: Boolean,
    onSetupComplete: (secret: String, pinHash: String, biometricEnabled: Boolean) -> Unit,
    onVerifySuccess: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    var codeInput by remember { mutableStateOf("") }
    var pinInput by remember { mutableStateOf("") }
    var confirmPinInput by remember { mutableStateOf("") }
    var usePinFallback by remember { mutableStateOf(false) }
    var biometricEnabled by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val setupSecret = remember { TotpMfaHelper.generateBase32Secret() }
    var remainingSec by remember { mutableIntStateOf(TotpMfaHelper.remainingSecondsInWindow()) }
    var liveTotpPreview by remember { mutableStateOf(TotpMfaHelper.generateTotpCode(setupSecret)) }

    LaunchedEffect(existingConfig, setupSecret) {
        while (true) {
            remainingSec = TotpMfaHelper.remainingSecondsInWindow()
            liveTotpPreview = TotpMfaHelper.generateTotpCode(setupSecret)
            delay(1000L)
        }
    }

    @Suppress("DEPRECATION")
    val deviceLockLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            onVerifySuccess()
        } else {
            errorMsg = "Device credential verification cancelled."
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(IndigoNavy, Color(0xFF0E2954), LotusBlue))
            )
            .systemBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 500.dp)
                .padding(20.dp),
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 10.dp
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Image(
                    painter = painterResource(id = R.drawable.logo_super_service),
                    contentDescription = "Super Service Logo",
                    modifier = Modifier.height(54.dp),
                    contentScale = ContentScale.Fit
                )
                Spacer(modifier = Modifier.height(12.dp))
                Icon(
                    imageVector = Icons.Default.Security,
                    contentDescription = "Admin MFA",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(40.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Admin Multi-Factor Security",
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Verified Admin: ${CompanyInfo.ADMIN_EMAIL}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
                Spacer(modifier = Modifier.height(16.dp))

                if (!isLoaded) {
                    CircularProgressIndicator()
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Loading security vault...", style = MaterialTheme.typography.bodySmall)
                } else if (existingConfig == null) {
                    // First-time MFA Enrollment
                    Text(
                        text = "Configure your 2nd-factor Authenticator (RFC 6238 TOTP) & 6-digit Security PIN to protect system oversight.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "Authenticator Setup Key (Base32)",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = setupSecret,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(
                                            ClipData.newPlainText(
                                                "SuperService TOTP Key",
                                                TotpMfaHelper.buildOtpAuthUri(CompanyInfo.ADMIN_EMAIL, setupSecret)
                                            )
                                        )
                                        Toast.makeText(context, "OTPAuth URI copied", Toast.LENGTH_SHORT).show()
                                    },
                                    modifier = Modifier.testTag("copy_totp_secret")
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy Setup Key")
                                }
                            }
                            Text(
                                text = "Current 6-digit TOTP: $liveTotpPreview (refreshes in ${remainingSec}s)",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    OutlinedTextField(
                        value = codeInput,
                        onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) codeInput = it },
                        label = { Text("Enter 6-Digit Authenticator Code") },
                        leadingIcon = { Icon(Icons.Default.Shield, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("mfa_setup_totp_input")
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) pinInput = it },
                        label = { Text("Create 6-Digit Backup MFA PIN") },
                        leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("mfa_setup_pin_input")
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = confirmPinInput,
                        onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) confirmPinInput = it },
                        label = { Text("Confirm 6-Digit MFA PIN") },
                        leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("mfa_setup_confirm_pin_input")
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Enable Device Lock / Biometric MFA",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Switch(
                            checked = biometricEnabled,
                            onCheckedChange = { biometricEnabled = it }
                        )
                    }

                    if (errorMsg != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = errorMsg ?: "",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Button(
                        onClick = {
                            errorMsg = null
                            if (!TotpMfaHelper.verifyTotpCode(setupSecret, codeInput)) {
                                errorMsg = "Authenticator code mismatch. Enter the 6-digit TOTP shown above."
                            } else if (pinInput.length != 6 || pinInput != confirmPinInput) {
                                errorMsg = "Backup MFA PIN must be 6 matching digits."
                            } else {
                                onSetupComplete(
                                    setupSecret,
                                    TotpMfaHelper.sha256Hex(pinInput),
                                    biometricEnabled
                                )
                            }
                        },
                        enabled = !isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("mfa_enable_button")
                    ) {
                        Text(if (isBusy) "Activating MFA..." else "Activate Admin MFA & Enter")
                    }
                } else {
                    // Existing MFA Challenge
                    Text(
                        text = if (usePinFallback) {
                            "Enter your 6-digit Admin MFA PIN to unlock oversight."
                        } else {
                            "Enter the 6-digit TOTP code from your Authenticator app."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(16.dp))

                    OutlinedTextField(
                        value = codeInput,
                        onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) codeInput = it },
                        label = {
                            Text(if (usePinFallback) "6-Digit Admin MFA PIN" else "6-Digit Authenticator TOTP")
                        },
                        leadingIcon = {
                            Icon(
                                if (usePinFallback) Icons.Default.Lock else Icons.Default.Shield,
                                contentDescription = null
                            )
                        },
                        visualTransformation = if (usePinFallback) {
                            PasswordVisualTransformation()
                        } else {
                            androidx.compose.ui.text.input.VisualTransformation.None
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("mfa_verify_input")
                    )

                    if (errorMsg != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = errorMsg ?: "",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Button(
                        onClick = {
                            errorMsg = null
                            val verified = if (usePinFallback) {
                                TotpMfaHelper.sha256Hex(codeInput) == existingConfig.pinHashSha256
                            } else {
                                TotpMfaHelper.verifyTotpCode(existingConfig.totpSecretBase32, codeInput)
                            }
                            if (verified) {
                                onVerifySuccess()
                            } else {
                                errorMsg = "Verification failed. Please check your code and try again."
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("mfa_verify_button")
                    ) {
                        Text("Verify & Unlock Admin Portal")
                    }

                    if (existingConfig.biometricEnabled) {
                        Spacer(modifier = Modifier.height(10.dp))
                        @Suppress("DEPRECATION")
                        OutlinedButton(
                            onClick = {
                                val km = context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
                                val intent = km.createConfirmDeviceCredentialIntent(
                                    "Super Service Admin MFA",
                                    "Confirm device lock to unlock Admin Oversight"
                                )
                                if (intent != null) {
                                    deviceLockLauncher.launch(intent)
                                } else {
                                    errorMsg = "Device screen lock is not configured on this device. Use TOTP or PIN."
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("mfa_device_lock_button")
                        ) {
                            Icon(Icons.Default.Fingerprint, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Verify with Device Biometric / Lock")
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    TextButton(
                        onClick = {
                            usePinFallback = !usePinFallback
                            codeInput = ""
                            errorMsg = null
                        },
                        modifier = Modifier.testTag("mfa_switch_method_button")
                    ) {
                        Text(
                            if (usePinFallback) "Use Authenticator TOTP Code instead"
                            else "Use 6-Digit Backup MFA PIN instead"
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                TextButton(onClick = onSignOut) {
                    Text("Sign Out", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}
