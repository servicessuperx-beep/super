package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.model.PortalMode
import com.example.data.model.UiState
import com.example.data.repository.AdminDocumentsRepository
import com.example.data.repository.CatalogAndBookingRepository
import com.example.data.repository.FinanceAndCommsRepository
import com.example.data.repository.OperationsExtrasRepository
import com.example.data.repository.StaffAndAttendanceRepository
import com.example.ui.auth.AdminMfaScreen
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.PortalGateScreen
import com.example.ui.auth.attemptAutoSignIn
import com.example.ui.auth.authStateFlow
import com.example.ui.auth.signOutUser
import com.example.ui.screens.CompulsoryUpdateBlockingScreen
import com.example.ui.screens.MainAppShell
import com.example.ui.theme.SuperServiceTheme
import com.example.ui.viewmodel.SuperServiceViewModel
import com.example.util.AppShareHelper
import com.example.util.NotificationAlertHelper
import com.example.worker.TaskAlertBackgroundWorker
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

data class NotificationDeepLink(
    val targetRoute: String,
    val targetId: String = "",
    val notificationDocId: String = "",
    val isBroadcast: Boolean = false,
    val eventToken: Long = System.currentTimeMillis()
)

class MainActivity : ComponentActivity() {
    private val pendingDeepLinkState = mutableStateOf<NotificationDeepLink?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        NotificationAlertHelper.init(this)
        TaskAlertBackgroundWorker.schedulePeriodicSync(this)
        extractDeepLink(intent)
        enableEdgeToEdge()
        setContent {
            SuperServiceTheme {
                AppNavigation(
                    deepLink = pendingDeepLinkState.value,
                    onConsumeDeepLink = { pendingDeepLinkState.value = null }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        NotificationAlertHelper.syncScreenOffMonitorService(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractDeepLink(intent)
    }

    private fun extractDeepLink(intent: Intent?) {
        val route = intent?.getStringExtra(NotificationAlertHelper.EXTRA_TARGET_ROUTE) ?: return
        val targetId = intent.getStringExtra(NotificationAlertHelper.EXTRA_TARGET_ID).orEmpty()
        val notifDocId = intent.getStringExtra(NotificationAlertHelper.EXTRA_NOTIFICATION_DOC_ID).orEmpty()
        val isBroadcast = intent.getBooleanExtra(NotificationAlertHelper.EXTRA_IS_BROADCAST, false)
        pendingDeepLinkState.value = NotificationDeepLink(
            targetRoute = route,
            targetId = targetId,
            notificationDocId = notifDocId,
            isBroadcast = isBroadcast
        )
    }
}

@Composable
fun AppNavigation(
    auth: FirebaseAuth = Firebase.auth,
    deepLink: NotificationDeepLink? = null,
    onConsumeDeepLink: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)

    LaunchedEffect(Unit) {
        if (auth.currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {},
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    val user = currentUser
    LaunchedEffect(user?.uid) {
        if (user == null) {
            NotificationAlertHelper.stopScreenOffMonitorService(context)
        } else {
            NotificationAlertHelper.syncScreenOffMonitorService(context)
        }
    }

    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            AuthenticatedSessionHost(
                user = user,
                deepLink = deepLink,
                onConsumeDeepLink = onConsumeDeepLink,
                onSignOut = {
                    NotificationAlertHelper.clearActivePortalMode(context)
                    NotificationAlertHelper.stopScreenOffMonitorService(context)
                    signOutUser(credentialManager = credentialManager, scope = scope)
                }
            )
        }
    }
}

@Composable
private fun AuthenticatedSessionHost(
    user: FirebaseUser,
    deepLink: NotificationDeepLink?,
    onConsumeDeepLink: () -> Unit,
    onSignOut: () -> Unit
) {
    val viewModel: SuperServiceViewModel = viewModel(
        key = user.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                SuperServiceViewModel(
                    catalogRepo = CatalogAndBookingRepository(db),
                    staffRepo = StaffAndAttendanceRepository(db),
                    financeRepo = FinanceAndCommsRepository(db),
                    extrasRepo = OperationsExtrasRepository(db),
                    adminDocsRepo = AdminDocumentsRepository(db),
                    currentUserId = user.uid,
                    userEmail = user.email ?: "",
                    userDisplayName = user.displayName ?: (user.email?.substringBefore("@") ?: "User"),
                    isEmailVerified = user.isEmailVerified
                )
            }
        }
    )

    val myStaffState by viewModel.myStaffProfile.collectAsStateWithLifecycle()
    val departmentsState by viewModel.departmentsState.collectAsStateWithLifecycle()
    val companyProfile by viewModel.companyProfileState.collectAsStateWithLifecycle()
    val appReleaseConfig by viewModel.appReleaseState.collectAsStateWithLifecycle()
    val portalOverride by viewModel.selectedPortalOverride.collectAsStateWithLifecycle()
    val mfaVerified by viewModel.adminMfaVerified.collectAsStateWithLifecycle()
    val mfaConfig by viewModel.adminMfaConfig.collectAsStateWithLifecycle()
    val mfaLoaded by viewModel.adminMfaLoaded.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(appReleaseConfig.latestVersionCode) {
        if (appReleaseConfig.requiresCompulsoryUpdate(BuildConfig.VERSION_CODE) &&
            NotificationAlertHelper.tryMarkAlerted(
                context,
                "app_update_v${appReleaseConfig.latestVersionCode}"
            )
        ) {
            val url = appReleaseConfig.updateUrl.trim().ifBlank {
                AppShareHelper.resolveShareUrl(context, appReleaseConfig)
            }
            NotificationAlertHelper.showAppUpdateNotification(
                context = context,
                config = appReleaseConfig,
                resolvedUpdateUrl = url
            )
        }
    }

    if (appReleaseConfig.requiresCompulsoryUpdate(BuildConfig.VERSION_CODE)) {
        CompulsoryUpdateBlockingScreen(
            releaseConfig = appReleaseConfig,
            companyProfile = companyProfile,
            onSignOut = onSignOut
        )
    } else if (viewModel.isAdminAccount) {
        if (!mfaVerified) {
            AdminMfaScreen(
                existingConfig = mfaConfig,
                isLoaded = mfaLoaded,
                isBusy = isBusy,
                onSetupComplete = viewModel::completeAdminMfaSetup,
                onVerifySuccess = viewModel::markAdminMfaVerified,
                onSignOut = onSignOut
            )
        } else {
            MainAppShell(
                viewModel = viewModel,
                portalMode = PortalMode.ADMIN,
                deepLink = deepLink,
                onConsumeDeepLink = onConsumeDeepLink,
                onSwitchWorkspace = null,
                onSignOut = onSignOut
            )
        }
    } else {
        when (val staff = myStaffState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            else -> {
                val staffProfile = (staff as? UiState.Success)?.data
                if (staffProfile?.status == "approved") {
                    MainAppShell(
                        viewModel = viewModel,
                        portalMode = PortalMode.STAFF,
                        deepLink = deepLink,
                        onConsumeDeepLink = onConsumeDeepLink,
                        onSwitchWorkspace = null,
                        onSignOut = onSignOut
                    )
                } else {
                    val chosenPortal = portalOverride
                    if (chosenPortal == null) {
                        PortalGateScreen(
                            userEmail = viewModel.userEmail,
                            userName = viewModel.userDisplayName,
                            staffProfile = staffProfile,
                            liveDepartments = (departmentsState as? UiState.Success)?.data ?: emptyList(),
                            companyProfile = companyProfile,
                            releaseConfig = appReleaseConfig,
                            isBusy = isBusy,
                            onSelectPortal = { mode -> viewModel.selectPortalMode(mode) },
                            onRegisterStaff = viewModel::registerAsStaff,
                            onSignOut = onSignOut
                        )
                    } else {
                        MainAppShell(
                            viewModel = viewModel,
                            portalMode = chosenPortal,
                            deepLink = deepLink,
                            onConsumeDeepLink = onConsumeDeepLink,
                            onSwitchWorkspace = { viewModel.selectPortalMode(null) },
                            onSignOut = onSignOut
                        )
                    }
                }
            }
        }
    }
}
