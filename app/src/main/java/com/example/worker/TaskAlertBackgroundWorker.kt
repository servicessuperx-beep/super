package com.example.worker

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.R
import com.example.data.model.AppNotification
import com.example.data.model.BroadcastNotification
import com.example.data.model.BroadcastReceipt
import com.example.data.model.CompanyInfo
import com.example.data.model.InternalMessage
import com.example.data.model.OperationalTask
import com.example.data.model.ServiceRequest
import com.example.data.model.StaffMember
import com.example.util.NotificationAlertHelper
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.TimeUnit

class TaskAlertBackgroundWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        NotificationAlertHelper.init(applicationContext)
        val user = Firebase.auth.currentUser ?: return Result.success()
        val cpuWakeLock = NotificationAlertHelper.acquireCpuWakeLock(
            applicationContext,
            "SuperService:WorkerSyncWake",
            45_000L
        )
        try {
            val uid = user.uid
            val dbId = applicationContext.getString(R.string.firestore_database_id)
            val db = FirebaseFirestore.getInstance(dbId)

            val isAdmin = user.email.equals(CompanyInfo.ADMIN_EMAIL, ignoreCase = true) && user.isEmailVerified
            val isApprovedStaff = if (isAdmin) {
                true
            } else {
                runCatching {
                    db.collection("staff_members").document(uid).get().await()
                        .toObject(StaffMember::class.java)?.status == "approved"
                }.getOrDefault(false)
            }
            val storedPortal = NotificationAlertHelper.getActivePortalMode(applicationContext)
            val isGuestPortal = com.example.util.NotificationScopeHelper.isGuestPortalName(storedPortal) ||
                (storedPortal == null && !isAdmin && !isApprovedStaff)

            val specificTaskId = inputData.getString(KEY_REMINDER_TASK_ID)
            if (!isGuestPortal && !specificTaskId.isNullOrBlank()) {
                runCatching {
                    val taskSnap = db.collection("tasks").document(specificTaskId).get().await()
                    val task = taskSnap.toObject(OperationalTask::class.java)
                    if (task == null || task.status == "completed") {
                        NotificationAlertHelper.cancelTaskNotifications(applicationContext, specificTaskId)
                    } else {
                        NotificationAlertHelper.showTaskNotification(
                            context = applicationContext,
                            title = "Task Due: ${task.title}",
                            body = "Scheduled ${task.dueDate} at ${task.dueTime} (${task.priority.uppercase(Locale.US)})",
                            notificationId = NotificationAlertHelper.notificationIdForTask(specificTaskId),
                            taskId = specificTaskId
                        )
                    }
                }
            }

            // Sync unread notifications so pop-up alerts and custom tunes fire even when screen is off
            val notifications = runCatching {
                db.collection("notifications")
                    .whereEqualTo("recipientUid", uid)
                    .get()
                    .await()
                    .toObjects(AppNotification::class.java)
                    .filter {
                        com.example.util.NotificationScopeHelper.isPersonalNotificationAllowedForPortal(
                            notification = it,
                            currentUserId = uid,
                            isGuestPortal = isGuestPortal,
                            isAdminUser = isAdmin && !isGuestPortal && storedPortal != "STAFF"
                        )
                    }
            }.getOrDefault(emptyList())

            // Sync unread internal messages only in Admin/Staff portals
            if (!isGuestPortal) {
                runCatching {
                    val internalMsgs = db.collection("internal_messages")
                        .whereArrayContains("participantUids", uid)
                        .get()
                        .await()
                        .toObjects(InternalMessage::class.java)
                    internalMsgs.forEach { m ->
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
                }
            }

            val completedTaskIds = mutableSetOf<String>()
            val resolvedRequestIds = mutableSetOf<String>()

            if (!isGuestPortal && (isAdmin || isApprovedStaff)) {
                // Completed tasks remove notification bar alerts; newly assigned open tasks pop alerts
                runCatching {
                    val allTasks = db.collection("tasks").get().await().toObjects(OperationalTask::class.java)
                    allTasks.forEach { task ->
                        if (task.status == "completed") {
                            completedTaskIds.add(task.id)
                            scheduleTaskDueReminder(applicationContext, task)
                            val matchingNotifIds = notifications
                                .filter { it.relatedId == task.id }
                                .map { it.id }
                            NotificationAlertHelper.cancelTaskNotifications(applicationContext, task.id, matchingNotifIds)
                        } else if (task.assignedStaffUid == uid) {
                            scheduleTaskDueReminder(applicationContext, task)
                            if (task.createdByUid != uid) {
                                val key = "bg_task_${task.id}"
                                if (NotificationAlertHelper.tryMarkAlerted(applicationContext, key)) {
                                    NotificationAlertHelper.showTaskNotification(
                                        context = applicationContext,
                                        title = "Assigned Task: ${task.title}",
                                        body = "Due ${task.dueDate} at ${task.dueTime} (${task.priority.uppercase(Locale.US)})",
                                        notificationId = NotificationAlertHelper.notificationIdForTask(task.id),
                                        taskId = task.id
                                    )
                                }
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
                }

                // Resolved requests remove notification bar alerts; open assigned/new requests pop alerts
                runCatching {
                    val allRequests = db.collection("service_requests").get().await().toObjects(ServiceRequest::class.java)
                    allRequests.forEach { req ->
                        if (req.status == "resolved") {
                            resolvedRequestIds.add(req.id)
                            val matchingNotifIds = notifications
                                .filter { it.relatedId == req.id }
                                .map { it.id }
                            NotificationAlertHelper.cancelRequestNotifications(applicationContext, req.id, matchingNotifIds)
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
                }
            }

            // Sync targeted broadcast alerts so mobile alerts ring even when app is closed / screen off
            val audienceKeys = com.example.util.NotificationScopeHelper.broadcastAudiencesForPortalName(
                portalModeName = storedPortal,
                isPrivilegedUser = isAdmin || isApprovedStaff
            )
            val broadcasts = runCatching {
                db.collection("broadcast_notifications")
                    .whereIn("targetAudience", audienceKeys)
                    .get()
                    .await()
                    .toObjects(BroadcastNotification::class.java)
            }.getOrDefault(emptyList())
            val broadcastReceipts = runCatching {
                db.collection("users")
                    .document(uid)
                    .collection("broadcast_receipts")
                    .get()
                    .await()
                    .toObjects(BroadcastReceipt::class.java)
                    .associateBy { it.id }
            }.getOrDefault(emptyMap())

            val combinedAlerts = notifications + broadcasts
                .filter { b -> broadcastReceipts[b.id]?.isRemoved != true }
                .map { b ->
                    AppNotification(
                        id = b.id,
                        recipientUid = uid,
                        title = b.title,
                        body = b.body,
                        type = "broadcast",
                        isRead = broadcastReceipts[b.id]?.isRead == true,
                        relatedId = b.id,
                        createdByUid = b.createdByUid,
                        createdAt = b.createdAt,
                        isBroadcast = true,
                        targetAudience = b.targetAudience
                    )
                }

            val unreadCount = combinedAlerts.count { n ->
                !n.isRead &&
                    !(n.type == "task_alert" && n.relatedId in completedTaskIds) &&
                    !(n.type == "request_update" && n.relatedId in resolvedRequestIds)
            }

            combinedAlerts.forEach { n ->
                val isLinkedDone = (n.type == "task_alert" && n.relatedId in completedTaskIds) ||
                    (n.type == "request_update" && n.relatedId in resolvedRequestIds)
                if (n.isRead || isLinkedDone) {
                    NotificationAlertHelper.cancelNotificationForRecord(applicationContext, n)
                } else {
                    val key = "notif_${n.id}"
                    if (NotificationAlertHelper.tryMarkAlerted(applicationContext, key)) {
                        NotificationAlertHelper.showNotificationForRecord(applicationContext, n, unreadCount)
                    }
                }
            }

            return Result.success()
        } finally {
            runCatching { if (cpuWakeLock?.isHeld == true) cpuWakeLock.release() }
        }
    }

    companion object {
        private const val PERIODIC_WORK_NAME = "ss_periodic_task_alert_sync"
        private const val TASK_REMINDER_PREFIX = "ss_task_due_"
        private const val KEY_REMINDER_TASK_ID = "reminder_task_id"

        fun schedulePeriodicSync(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = PeriodicWorkRequestBuilder<TaskAlertBackgroundWorker>(15, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }

        fun scheduleTaskDueReminder(context: Context, task: OperationalTask) {
            if (task.id.isBlank()) return
            val workName = "$TASK_REMINDER_PREFIX${task.id}"
            if (task.status == "completed") {
                WorkManager.getInstance(context).cancelUniqueWork(workName)
                return
            }
            val targetMs = parseDueTimestampMs(task.dueDate, task.dueTime) ?: return
            val delayMs = targetMs - System.currentTimeMillis()
            if (delayMs <= 0L) return

            val input = Data.Builder()
                .putString(KEY_REMINDER_TASK_ID, task.id)
                .build()
            val req = OneTimeWorkRequestBuilder<TaskAlertBackgroundWorker>()
                .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                .setInputData(input)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                workName,
                ExistingWorkPolicy.REPLACE,
                req
            )
        }

        private fun parseDueTimestampMs(dueDate: String, dueTime: String): Long? {
            val combined = "${dueDate.trim()} ${dueTime.trim()}"
            val patterns = listOf("yyyy-MM-dd hh:mm a", "yyyy-MM-dd h:mm a", "yyyy-MM-dd HH:mm")
            for (pattern in patterns) {
                val parsed = runCatching {
                    SimpleDateFormat(pattern, Locale.US).apply { isLenient = true }.parse(combined)?.time
                }.getOrNull()
                if (parsed != null) return parsed
            }
            return null
        }
    }
}
