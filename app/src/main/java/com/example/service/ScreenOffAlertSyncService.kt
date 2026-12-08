package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.example.BuildConfig
import com.example.MainActivity
import com.example.R
import com.example.data.model.AppNotification
import com.example.data.model.AppReleaseConfig
import com.example.data.model.BroadcastNotification
import com.example.data.model.BroadcastReceipt
import com.example.data.model.CompanyInfo
import com.example.data.model.InternalMessage
import com.example.data.model.OperationalTask
import com.example.data.model.ServiceRequest
import com.example.data.model.StaffMember
import com.example.util.AppShareHelper
import com.example.util.NotificationAlertHelper
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.Locale

/**
 * Play-compliant dataSync foreground service that maintains real-time Firestore listeners
 * while the app is backgrounded or the phone screen is turned off, ensuring task, request,
 * internal message, and broadcast alerts ring, vibrate, and wake the lockscreen immediately.
 */
class ScreenOffAlertSyncService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val registrations = mutableListOf<ListenerRegistration>()
    private var activeUid: String? = null
    private var activePortalMode: String? = null

    @Volatile
    private var latestBroadcasts: List<BroadcastNotification> = emptyList()

    @Volatile
    private var latestReceipts: Map<String, BroadcastReceipt> = emptyMap()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        NotificationAlertHelper.init(applicationContext)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        NotificationAlertHelper.init(applicationContext)
        val prefs = NotificationAlertHelper.prefsFlow.value
        val user = runCatching { Firebase.auth.currentUser }.getOrNull()
        if (user == null || !prefs.screenOffSyncServiceEnabled || !NotificationAlertHelper.hasNotificationPermission(applicationContext)) {
            stopSelf()
            return START_NOT_STICKY
        }

        ensureMonitorChannel()
        val monitorNotification = buildMonitorNotification()
        ServiceCompat.startForeground(
            this,
            MONITOR_NOTIFICATION_ID,
            monitorNotification,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            } else {
                0
            }
        )

        val storedPortal = NotificationAlertHelper.getActivePortalMode(applicationContext)
        if (activeUid != user.uid || activePortalMode != storedPortal) {
            attachRealtimeListeners(
                uid = user.uid,
                email = user.email,
                isEmailVerified = user.isEmailVerified,
                storedPortal = storedPortal
            )
        }
        return START_STICKY
    }

    override fun onDestroy() {
        clearRegistrations()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun clearRegistrations() {
        registrations.forEach { reg -> runCatching { reg.remove() } }
        registrations.clear()
        activeUid = null
        activePortalMode = null
        latestBroadcasts = emptyList()
        latestReceipts = emptyMap()
    }

    private fun attachRealtimeListeners(
        uid: String,
        email: String?,
        isEmailVerified: Boolean,
        storedPortal: String?
    ) {
        clearRegistrations()
        activeUid = uid
        activePortalMode = storedPortal
        val dbId = getString(R.string.firestore_database_id)
        val db = FirebaseFirestore.getInstance(dbId)

        serviceScope.launch {
            val isAdmin = email.equals(CompanyInfo.ADMIN_EMAIL, ignoreCase = true) && isEmailVerified
            val isApprovedStaff = if (isAdmin) {
                true
            } else {
                runCatching {
                    db.collection("staff_members").document(uid).get().await()
                        .toObject(StaffMember::class.java)?.status == "approved"
                }.getOrDefault(false)
            }
            val isGuestPortal = com.example.util.NotificationScopeHelper.isGuestPortalName(storedPortal) ||
                (storedPortal == null && !isAdmin && !isApprovedStaff)

            // 1. Direct AppNotifications made for this user
            val notifReg = db.collection("notifications")
                .whereEqualTo("recipientUid", uid)
                .addSnapshotListener { snap, _ ->
                    if (snap == null) return@addSnapshotListener
                    val wakeLock = NotificationAlertHelper.acquireCpuWakeLock(
                        applicationContext,
                        "SuperService:NotifSyncWake",
                        6_000L
                    )
                    try {
                        val list = snap.toObjects(AppNotification::class.java)
                            .filter {
                                com.example.util.NotificationScopeHelper.isPersonalNotificationAllowedForPortal(
                                    notification = it,
                                    currentUserId = uid,
                                    isGuestPortal = isGuestPortal,
                                    isAdminUser = isAdmin && !isGuestPortal && storedPortal != "STAFF"
                                )
                            }
                        val unreadCount = list.count { !it.isRead }
                        list.forEach { alert ->
                            if (alert.isRead) {
                                NotificationAlertHelper.cancelNotificationForRecord(applicationContext, alert)
                            } else if (NotificationAlertHelper.tryMarkAlerted(applicationContext, "notif_${alert.id}")) {
                                NotificationAlertHelper.showNotificationForRecord(applicationContext, alert, unreadCount)
                            }
                        }
                    } finally {
                        runCatching { if (wakeLock?.isHeld == true) wakeLock.release() }
                    }
                }
            registrations.add(notifReg)

            // 2. Internal messages (Admin / Staff portals only; Guest User receives personal notifications + broadcasts only)
            if (!isGuestPortal) {
                val msgReg = db.collection("internal_messages")
                    .whereArrayContains("participantUids", uid)
                    .addSnapshotListener { snap, _ ->
                        if (snap == null) return@addSnapshotListener
                        val wakeLock = NotificationAlertHelper.acquireCpuWakeLock(
                            applicationContext,
                            "SuperService:MsgSyncWake",
                            6_000L
                        )
                        try {
                            val msgs = snap.toObjects(InternalMessage::class.java)
                            msgs.forEach { m ->
                                if (m.recipientUid == uid) {
                                    if (m.isRead) {
                                        NotificationAlertHelper.cancelNotification(applicationContext, m.id.hashCode())
                                    } else if (NotificationAlertHelper.tryMarkAlerted(applicationContext, "msg_${m.id}")) {
                                        NotificationAlertHelper.showMessageNotification(
                                            context = applicationContext,
                                            title = "Message from ${m.senderName}",
                                            body = m.body,
                                            notificationId = m.id.hashCode(),
                                            targetRoute = NotificationAlertHelper.ROUTE_COMMS,
                                            targetId = m.id
                                        )
                                    }
                                }
                            }
                        } finally {
                            runCatching { if (wakeLock?.isHeld == true) wakeLock.release() }
                        }
                    }
                registrations.add(msgReg)
            }

            // 3. Targeted Broadcast Notifications + User Broadcast Receipts
            val audienceKeys = com.example.util.NotificationScopeHelper.broadcastAudiencesForPortalName(
                portalModeName = storedPortal,
                isPrivilegedUser = isAdmin || isApprovedStaff
            )

            val receiptReg = db.collection("users")
                .document(uid)
                .collection("broadcast_receipts")
                .addSnapshotListener { snap, _ ->
                    if (snap == null) return@addSnapshotListener
                    latestReceipts = snap.toObjects(BroadcastReceipt::class.java).associateBy { it.id }
                    reconcileBroadcastAlerts(uid)
                }
            registrations.add(receiptReg)

            val broadcastReg = db.collection("broadcast_notifications")
                .whereIn("targetAudience", audienceKeys)
                .addSnapshotListener { snap, _ ->
                    if (snap == null) return@addSnapshotListener
                    latestBroadcasts = snap.toObjects(BroadcastNotification::class.java)
                    reconcileBroadcastAlerts(uid)
                }
            registrations.add(broadcastReg)

            // 3b. Compulsory App Release Update listener for all signed-in users
            val releaseReg = db.collection("app_config").document("release")
                .addSnapshotListener { doc, _ ->
                    val cfg = doc?.toObject(AppReleaseConfig::class.java) ?: return@addSnapshotListener
                    if (cfg.requiresCompulsoryUpdate(BuildConfig.VERSION_CODE) &&
                        NotificationAlertHelper.tryMarkAlerted(
                            applicationContext,
                            "app_update_v${cfg.latestVersionCode}"
                        )
                    ) {
                        val url = cfg.updateUrl.trim().ifBlank {
                            AppShareHelper.resolveShareUrl(applicationContext, cfg)
                        }
                        NotificationAlertHelper.showAppUpdateNotification(
                            context = applicationContext,
                            config = cfg,
                            resolvedUpdateUrl = url
                        )
                    }
                }
            registrations.add(releaseReg)

            // 4. Tasks & Service Requests for Admin / Approved Staff when in Admin or Staff Portal
            if (!isGuestPortal && (isAdmin || isApprovedStaff)) {
                val taskReg = db.collection("tasks")
                    .addSnapshotListener { snap, _ ->
                        if (snap == null) return@addSnapshotListener
                        val wakeLock = NotificationAlertHelper.acquireCpuWakeLock(
                            applicationContext,
                            "SuperService:TaskSyncWake",
                            6_000L
                        )
                        try {
                            val tasks = snap.toObjects(OperationalTask::class.java)
                            tasks.forEach { task ->
                                if (task.status == "completed") {
                                    com.example.worker.TaskAlertBackgroundWorker.scheduleTaskDueReminder(applicationContext, task)
                                    NotificationAlertHelper.cancelTaskNotifications(applicationContext, task.id)
                                } else if (task.assignedStaffUid == uid) {
                                    com.example.worker.TaskAlertBackgroundWorker.scheduleTaskDueReminder(applicationContext, task)
                                    if (task.createdByUid != uid &&
                                        NotificationAlertHelper.tryMarkAlerted(applicationContext, "bg_task_${task.id}")
                                    ) {
                                        NotificationAlertHelper.showTaskNotification(
                                            context = applicationContext,
                                            title = "Assigned Task: ${task.title}",
                                            body = "Due ${task.dueDate} at ${task.dueTime} (${task.priority.uppercase(Locale.US)})",
                                            notificationId = NotificationAlertHelper.notificationIdForTask(task.id),
                                            taskId = task.id
                                        )
                                    }
                                    if (NotificationAlertHelper.shouldFirePendingTaskReminder(applicationContext, task)) {
                                        NotificationAlertHelper.showTaskNotification(
                                            context = applicationContext,
                                            title = "Pending Task Reminder: ${task.title}",
                                            body = NotificationAlertHelper.formatPendingTaskReminderBody(task),
                                            notificationId = NotificationAlertHelper.notificationIdForTask("rem_${task.id}"),
                                            taskId = task.id
                                        )
                                    }
                                }
                            }
                        } finally {
                            runCatching { if (wakeLock?.isHeld == true) wakeLock.release() }
                        }
                    }
                registrations.add(taskReg)

                val reqReg = db.collection("service_requests")
                    .addSnapshotListener { snap, _ ->
                        if (snap == null) return@addSnapshotListener
                        val wakeLock = NotificationAlertHelper.acquireCpuWakeLock(
                            applicationContext,
                            "SuperService:ReqSyncWake",
                            6_000L
                        )
                        try {
                            val requests = snap.toObjects(ServiceRequest::class.java)
                            requests.forEach { req ->
                                if (req.status == "resolved") {
                                    NotificationAlertHelper.cancelRequestNotifications(applicationContext, req.id)
                                } else if (req.requesterUid != uid && (req.assignedStaffUid == uid || (isAdmin && req.status == "new"))) {
                                    val key = "bg_req_${req.id}_${req.status}"
                                    if (NotificationAlertHelper.tryMarkAlerted(applicationContext, key)) {
                                        NotificationAlertHelper.showRequestNotification(
                                            context = applicationContext,
                                            title = "Service Request: ${req.subject}",
                                            body = "${req.requesterName} • ${req.priority.uppercase(Locale.US)} • ${req.location}",
                                            notificationId = NotificationAlertHelper.notificationIdForRequest(req.id),
                                            requestId = req.id
                                        )
                                    }
                                }
                            }
                        } finally {
                            runCatching { if (wakeLock?.isHeld == true) wakeLock.release() }
                        }
                    }
                registrations.add(reqReg)
            }
        }
    }

    private fun reconcileBroadcastAlerts(uid: String) {
        val wakeLock = NotificationAlertHelper.acquireCpuWakeLock(
            applicationContext,
            "SuperService:BroadcastSyncWake",
            5_000L
        )
        try {
            val receipts = latestReceipts
            latestBroadcasts.forEach { b ->
                val receipt = receipts[b.id]
                val isRead = receipt?.isRead == true
                val isRemoved = receipt?.isRemoved == true
                val alert = AppNotification(
                    id = b.id,
                    recipientUid = uid,
                    title = b.title,
                    body = b.body,
                    type = "broadcast",
                    isRead = isRead,
                    relatedId = b.id,
                    createdByUid = b.createdByUid,
                    createdAt = b.createdAt,
                    isBroadcast = true,
                    targetAudience = b.targetAudience
                )
                if (isRead || isRemoved) {
                    NotificationAlertHelper.cancelNotificationForRecord(applicationContext, alert)
                } else if (NotificationAlertHelper.tryMarkAlerted(applicationContext, "notif_${b.id}")) {
                    NotificationAlertHelper.showNotificationForRecord(applicationContext, alert)
                }
            }
        } finally {
            runCatching { if (wakeLock?.isHeld == true) wakeLock.release() }
        }
    }

    private fun ensureMonitorChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (manager.getNotificationChannel(MONITOR_CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                MONITOR_CHANNEL_ID,
                "Screen-Off Alert Monitor",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps real-time task, request, and message notifications active when phone screen is off"
                setShowBadge(false)
                setSound(null, null)
                enableVibration(false)
                lockscreenVisibility = NotificationCompat.VISIBILITY_PRIVATE
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildMonitorNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            MONITOR_NOTIFICATION_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, MONITOR_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("Super Service Screen-Off Alerts Active")
            .setContentText("Instant notification & wake alerts running even when screen is off")
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(pendingIntent)
            .build()
    }

    companion object {
        private const val MONITOR_CHANNEL_ID = "ss_screen_off_monitor"
        private const val MONITOR_NOTIFICATION_ID = 9001
    }
}
