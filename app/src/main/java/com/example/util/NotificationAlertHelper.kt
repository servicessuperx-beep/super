package com.example.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.OpenableColumns
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.BuildConfig
import com.example.data.model.AppNotification
import com.example.data.model.AppReleaseConfig
import com.example.data.model.OperationalTask
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class NotificationAlertPrefs(
    val taskTuneUri: String? = null,
    val taskTuneTitle: String = "Default Notification Sound",
    val messageTuneUri: String? = null,
    val messageTuneTitle: String = "Default Notification Sound",
    val autoSmsPromptForTasksAndMessages: Boolean = false,
    val wakeScreenOnAlert: Boolean = true,
    val screenOffSyncServiceEnabled: Boolean = true
)

object NotificationAlertHelper {
    private const val PREFS_NAME = "ss_alert_prefs"
    private const val KEY_TASK_URI = "task_tune_uri"
    private const val KEY_TASK_TITLE = "task_tune_title"
    private const val KEY_MSG_URI = "msg_tune_uri"
    private const val KEY_MSG_TITLE = "msg_tune_title"
    private const val KEY_AUTO_SMS_PROMPT = "auto_sms_prompt"
    private const val KEY_WAKE_SCREEN_ON_ALERT = "wake_screen_on_alert"
    private const val KEY_SCREEN_OFF_SYNC_SERVICE = "screen_off_sync_service"
    private const val KEY_BG_NOTIFIED_IDS = "bg_notified_ids"
    private const val KEY_TASK_NOTIF_PREFIX = "task_notif_ids_"
    private const val KEY_TASK_REMINDER_AT_PREFIX = "task_reminded_at_"
    private const val KEY_REQUEST_NOTIF_PREFIX = "req_notif_ids_"
    const val DEFAULT_PENDING_TASK_REMINDER_INTERVAL_MS = 4L * 60L * 60L * 1000L

    const val EXTRA_TARGET_ROUTE = "ss_extra_target_route"
    const val EXTRA_TARGET_ID = "ss_extra_target_id"
    const val EXTRA_NOTIFICATION_DOC_ID = "ss_extra_notif_doc_id"
    const val EXTRA_IS_BROADCAST = "ss_extra_is_broadcast"

    const val ROUTE_TASKS = "tasks"
    const val ROUTE_FINANCE = "finance"
    const val ROUTE_REQUESTS = "requests"
    const val ROUTE_CATALOG = "catalog"
    const val ROUTE_STAFF = "staff"
    const val ROUTE_CLIENT_HUB = "client"
    const val ROUTE_COMMS = "comms"
    const val ROUTE_CONTRACTS = "contracts"
    const val ROUTE_NOTIFICATIONS = "notifications"
    private const val KEY_ACTIVE_PORTAL_MODE = "active_portal_mode"

    const val SILENT_SENTINEL = "SILENT"
    private const val TASK_CHANNEL_PREFIX = "ss_task_alerts_"
    private const val MSG_CHANNEL_PREFIX = "ss_msg_alerts_"

    private val _prefsFlow = MutableStateFlow(NotificationAlertPrefs())
    val prefsFlow: StateFlow<NotificationAlertPrefs> = _prefsFlow.asStateFlow()

    private var activePreviewRingtone: Ringtone? = null

    fun init(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        _prefsFlow.value = NotificationAlertPrefs(
            taskTuneUri = prefs.getString(KEY_TASK_URI, null),
            taskTuneTitle = prefs.getString(KEY_TASK_TITLE, "Default Notification Sound")
                ?: "Default Notification Sound",
            messageTuneUri = prefs.getString(KEY_MSG_URI, null),
            messageTuneTitle = prefs.getString(KEY_MSG_TITLE, "Default Notification Sound")
                ?: "Default Notification Sound",
            autoSmsPromptForTasksAndMessages = prefs.getBoolean(KEY_AUTO_SMS_PROMPT, false),
            wakeScreenOnAlert = prefs.getBoolean(KEY_WAKE_SCREEN_ON_ALERT, true),
            screenOffSyncServiceEnabled = prefs.getBoolean(KEY_SCREEN_OFF_SYNC_SERVICE, true)
        )
        ensureChannel(context, isTask = true, uriString = _prefsFlow.value.taskTuneUri)
        ensureChannel(context, isTask = false, uriString = _prefsFlow.value.messageTuneUri)
    }

    fun hasNotificationPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    fun notificationIdForTask(taskId: String): Int = "task_$taskId".hashCode()

    fun notificationIdForRequest(requestId: String): Int = "req_$requestId".hashCode()

    fun targetRouteForNotificationType(type: String): String = when (type) {
        "task_alert" -> ROUTE_TASKS
        "invoice", "debt_update" -> ROUTE_FINANCE
        "booking_update", "catalog_suggestion" -> ROUTE_CATALOG
        "request_update" -> ROUTE_REQUESTS
        "staff_approval", "attendance_alert" -> ROUTE_STAFF
        "message" -> ROUTE_CLIENT_HUB
        "internal_message" -> ROUTE_COMMS
        "contract_expiry" -> ROUTE_CONTRACTS
        "broadcast" -> ROUTE_NOTIFICATIONS
        else -> ROUTE_NOTIFICATIONS
    }

    fun setActivePortalMode(context: Context, modeName: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ACTIVE_PORTAL_MODE, modeName)
            .apply()
    }

    fun clearActivePortalMode(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_ACTIVE_PORTAL_MODE)
            .apply()
    }

    fun getActivePortalMode(context: Context): String? =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_ACTIVE_PORTAL_MODE, null)

    fun setAutoSmsPrompt(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_AUTO_SMS_PROMPT, enabled)
            .apply()
        _prefsFlow.value = _prefsFlow.value.copy(autoSmsPromptForTasksAndMessages = enabled)
    }

    fun setWakeScreenOnAlert(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_WAKE_SCREEN_ON_ALERT, enabled)
            .apply()
        _prefsFlow.value = _prefsFlow.value.copy(wakeScreenOnAlert = enabled)
    }

    fun setScreenOffSyncServiceEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_SCREEN_OFF_SYNC_SERVICE, enabled)
            .apply()
        _prefsFlow.value = _prefsFlow.value.copy(screenOffSyncServiceEnabled = enabled)
        if (enabled) {
            syncScreenOffMonitorService(context)
        } else {
            stopScreenOffMonitorService(context)
        }
    }

    fun syncScreenOffMonitorService(context: Context) {
        initIfNeeded(context)
        val prefs = _prefsFlow.value
        val user = runCatching { Firebase.auth.currentUser }.getOrNull()
        if (user == null || !prefs.screenOffSyncServiceEnabled || !hasNotificationPermission(context)) {
            stopScreenOffMonitorService(context)
            return
        }
        val intent = Intent(context, com.example.service.ScreenOffAlertSyncService::class.java)
        runCatching {
            ContextCompat.startForegroundService(context, intent)
        }
    }

    fun stopScreenOffMonitorService(context: Context) {
        val intent = Intent(context, com.example.service.ScreenOffAlertSyncService::class.java)
        runCatching {
            context.stopService(intent)
        }
    }

    fun acquireCpuWakeLock(context: Context, tag: String, timeoutMs: Long = 10_000L): PowerManager.WakeLock? {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return null
        return runCatching {
            pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, tag).apply {
                setReferenceCounted(false)
                acquire(timeoutMs)
            }
        }.getOrNull()
    }

    fun wakeScreenForAlert(context: Context) {
        initIfNeeded(context)
        if (!_prefsFlow.value.wakeScreenOnAlert) return
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
        if (pm.isInteractive) return
        runCatching {
            @Suppress("DEPRECATION")
            val screenLock = pm.newWakeLock(
                PowerManager.SCREEN_DIM_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP or PowerManager.ON_AFTER_RELEASE,
                "SuperService:AlertScreenWake"
            )
            screenLock.setReferenceCounted(false)
            screenLock.acquire(4_500L)
        }
        acquireCpuWakeLock(context, "SuperService:AlertCpuWake", 3_000L)
    }

    fun setTaskTune(context: Context, uri: Uri?, customTitle: String? = null) {
        val uriString = uri?.toString()
        val title = customTitle ?: resolveTuneTitle(context, uriString)
        savePref(context, KEY_TASK_URI, KEY_TASK_TITLE, uriString, title)
        _prefsFlow.value = _prefsFlow.value.copy(taskTuneUri = uriString, taskTuneTitle = title)
        ensureChannel(context, isTask = true, uriString = uriString)
    }

    fun setTaskSilent(context: Context) {
        savePref(context, KEY_TASK_URI, KEY_TASK_TITLE, SILENT_SENTINEL, "Silent")
        _prefsFlow.value = _prefsFlow.value.copy(taskTuneUri = SILENT_SENTINEL, taskTuneTitle = "Silent")
        ensureChannel(context, isTask = true, uriString = SILENT_SENTINEL)
    }

    fun setMessageTune(context: Context, uri: Uri?, customTitle: String? = null) {
        val uriString = uri?.toString()
        val title = customTitle ?: resolveTuneTitle(context, uriString)
        savePref(context, KEY_MSG_URI, KEY_MSG_TITLE, uriString, title)
        _prefsFlow.value = _prefsFlow.value.copy(messageTuneUri = uriString, messageTuneTitle = title)
        ensureChannel(context, isTask = false, uriString = uriString)
    }

    fun setMessageSilent(context: Context) {
        savePref(context, KEY_MSG_URI, KEY_MSG_TITLE, SILENT_SENTINEL, "Silent")
        _prefsFlow.value = _prefsFlow.value.copy(messageTuneUri = SILENT_SENTINEL, messageTuneTitle = "Silent")
        ensureChannel(context, isTask = false, uriString = SILENT_SENTINEL)
    }

    fun previewTune(context: Context, uriString: String?) {
        stopPreview()
        if (uriString == SILENT_SENTINEL) return
        runCatching {
            val uri = if (uriString.isNullOrBlank()) {
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            } else {
                Uri.parse(uriString)
            }
            val ringtone = RingtoneManager.getRingtone(context, uri)
            activePreviewRingtone = ringtone
            ringtone?.play()
        }
    }

    fun stopPreview() {
        runCatching {
            activePreviewRingtone?.stop()
        }
        activePreviewRingtone = null
    }

    fun resolveTuneTitle(context: Context, uriString: String?): String {
        if (uriString == SILENT_SENTINEL) return "Silent"
        if (uriString.isNullOrBlank()) return "Default Notification Sound"
        val uri = Uri.parse(uriString)
        runCatching {
            RingtoneManager.getRingtone(context, uri)?.getTitle(context)?.let { title ->
                if (title.isNotBlank()) return title
            }
        }
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) {
                            val name = cursor.getString(idx)
                            if (!name.isNullOrBlank()) return name
                        }
                    }
                }
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "Custom Mobile Audio"
    }

    fun showTaskNotification(
        context: Context,
        title: String,
        body: String,
        notificationId: Int,
        taskId: String = "",
        notificationDocId: String = "",
        unreadCount: Int = 0
    ) {
        initIfNeeded(context)
        val channelId = ensureChannel(context, isTask = true, uriString = _prefsFlow.value.taskTuneUri)
        if (taskId.isNotBlank()) {
            trackRelatedNotificationId(context, KEY_TASK_NOTIF_PREFIX, taskId, notificationId)
        }
        postNotification(
            context = context,
            channelId = channelId,
            iconRes = android.R.drawable.ic_popup_reminder,
            title = title,
            body = body,
            notificationId = notificationId,
            isTask = true,
            tuneUriString = _prefsFlow.value.taskTuneUri,
            targetRoute = ROUTE_TASKS,
            targetId = taskId,
            notificationDocId = notificationDocId,
            unreadCount = unreadCount
        )
    }

    fun showRequestNotification(
        context: Context,
        title: String,
        body: String,
        notificationId: Int,
        requestId: String = "",
        notificationDocId: String = "",
        unreadCount: Int = 0
    ) {
        initIfNeeded(context)
        val channelId = ensureChannel(context, isTask = true, uriString = _prefsFlow.value.taskTuneUri)
        if (requestId.isNotBlank()) {
            trackRelatedNotificationId(context, KEY_REQUEST_NOTIF_PREFIX, requestId, notificationId)
        }
        postNotification(
            context = context,
            channelId = channelId,
            iconRes = android.R.drawable.ic_popup_reminder,
            title = title,
            body = body,
            notificationId = notificationId,
            isTask = true,
            tuneUriString = _prefsFlow.value.taskTuneUri,
            targetRoute = ROUTE_REQUESTS,
            targetId = requestId,
            notificationDocId = notificationDocId,
            unreadCount = unreadCount
        )
    }

    fun showMessageNotification(
        context: Context,
        title: String,
        body: String,
        notificationId: Int,
        targetRoute: String = ROUTE_COMMS,
        targetId: String = "",
        notificationDocId: String = "",
        unreadCount: Int = 0
    ) {
        initIfNeeded(context)
        val channelId = ensureChannel(context, isTask = false, uriString = _prefsFlow.value.messageTuneUri)
        postNotification(
            context = context,
            channelId = channelId,
            iconRes = android.R.drawable.stat_notify_chat,
            title = title,
            body = body,
            notificationId = notificationId,
            isTask = false,
            tuneUriString = _prefsFlow.value.messageTuneUri,
            targetRoute = targetRoute,
            targetId = targetId,
            notificationDocId = notificationDocId,
            unreadCount = unreadCount
        )
    }

    fun showNotificationForRecord(
        context: Context,
        notification: AppNotification,
        unreadCount: Int = 0
    ) {
        val route = targetRouteForNotificationType(notification.type)
        when (notification.type) {
            "task_alert" -> showTaskNotification(
                context = context,
                title = notification.title,
                body = notification.body,
                notificationId = notification.id.hashCode(),
                taskId = notification.relatedId,
                notificationDocId = notification.id,
                unreadCount = unreadCount
            )
            "attendance_alert" -> {
                initIfNeeded(context)
                val tuneUri = _prefsFlow.value.taskTuneUri
                val channelId = ensureChannel(context, isTask = true, uriString = tuneUri)
                postNotification(
                    context = context,
                    channelId = channelId,
                    iconRes = android.R.drawable.ic_popup_reminder,
                    title = notification.title,
                    body = notification.body,
                    notificationId = notification.id.hashCode(),
                    isTask = true,
                    tuneUriString = tuneUri,
                    targetRoute = ROUTE_STAFF,
                    targetId = "gps:${notification.relatedId}",
                    notificationDocId = notification.id,
                    unreadCount = unreadCount
                )
            }
            "request_update" -> showRequestNotification(
                context = context,
                title = notification.title,
                body = notification.body,
                notificationId = notification.id.hashCode(),
                requestId = notification.relatedId,
                notificationDocId = notification.id,
                unreadCount = unreadCount
            )
            "message", "internal_message" -> showMessageNotification(
                context = context,
                title = notification.title,
                body = notification.body,
                notificationId = notification.id.hashCode(),
                targetRoute = route,
                targetId = notification.relatedId,
                notificationDocId = notification.id,
                unreadCount = unreadCount
            )
            else -> {
                initIfNeeded(context)
                val useMessageChannel = notification.isBroadcast || notification.type == "broadcast" ||
                    notification.type in setOf("booking_update", "catalog_suggestion", "invoice", "debt_update")
                val tuneUri = if (useMessageChannel) _prefsFlow.value.messageTuneUri else _prefsFlow.value.taskTuneUri
                val channelId = ensureChannel(context, isTask = !useMessageChannel, uriString = tuneUri)
                postNotification(
                    context = context,
                    channelId = channelId,
                    iconRes = android.R.drawable.ic_popup_reminder,
                    title = notification.title,
                    body = notification.body,
                    notificationId = notification.id.hashCode(),
                    isTask = !useMessageChannel,
                    tuneUriString = tuneUri,
                    targetRoute = route,
                    targetId = notification.relatedId,
                    notificationDocId = notification.id,
                    unreadCount = unreadCount,
                    isBroadcast = notification.isBroadcast || notification.type == "broadcast"
                )
            }
        }
    }

    fun showAppUpdateNotification(
        context: Context,
        config: AppReleaseConfig,
        resolvedUpdateUrl: String
    ) {
        if (!config.requiresCompulsoryUpdate(BuildConfig.VERSION_CODE)) return
        initIfNeeded(context)
        if (!hasNotificationPermission(context)) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val channelId = ensureChannel(context, isTask = true, uriString = _prefsFlow.value.taskTuneUri)
        val notifId = "app_update_v${config.latestVersionCode}".hashCode()

        val targetUrl = resolvedUpdateUrl.trim()
        val actionIntent = if (targetUrl.startsWith("http://", ignoreCase = true) ||
            targetUrl.startsWith("https://", ignoreCase = true)
        ) {
            Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
        } else {
            Intent().apply {
                component = ComponentName(context.packageName, "com.example.MainActivity")
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_NEW_TASK
            }
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notifId,
            actionIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = "Compulsory App Update: v${config.latestVersionName}"
        val body = "Build ${config.latestVersionCode} (${config.featureTitle.ifBlank { "Mandatory Release" }}) published. Download & update is required to run Super Service."
        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setDefaults(NotificationCompat.DEFAULT_VIBRATE or NotificationCompat.DEFAULT_LIGHTS)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)

        manager.notify(notifId, builder.build())
        wakeScreenForAlert(context)
    }

    fun cancelNotification(context: Context, notificationId: Int) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        manager.cancel(notificationId)
    }

    fun cancelNotificationByDocId(context: Context, docId: String) {
        if (docId.isBlank()) return
        cancelNotification(context, docId.hashCode())
    }

    fun cancelNotificationForRecord(context: Context, notification: AppNotification) {
        cancelNotificationByDocId(context, notification.id)
        if (notification.relatedId.isNotBlank()) {
            when (notification.type) {
                "task_alert" -> cancelTaskNotifications(context, notification.relatedId, listOf(notification.id))
                "request_update" -> cancelRequestNotifications(context, notification.relatedId, listOf(notification.id))
            }
        }
    }

    fun cancelTaskNotifications(
        context: Context,
        taskId: String,
        relatedNotificationDocIds: List<String> = emptyList()
    ) {
        cancelRelatedNotifications(
            context = context,
            prefix = KEY_TASK_NOTIF_PREFIX,
            primaryNotificationId = notificationIdForTask(taskId),
            entityId = taskId,
            relatedNotificationDocIds = relatedNotificationDocIds
        )
    }

    fun cancelRequestNotifications(
        context: Context,
        requestId: String,
        relatedNotificationDocIds: List<String> = emptyList()
    ) {
        cancelRelatedNotifications(
            context = context,
            prefix = KEY_REQUEST_NOTIF_PREFIX,
            primaryNotificationId = notificationIdForRequest(requestId),
            entityId = requestId,
            relatedNotificationDocIds = relatedNotificationDocIds
        )
    }

    private fun cancelRelatedNotifications(
        context: Context,
        prefix: String,
        primaryNotificationId: Int,
        entityId: String,
        relatedNotificationDocIds: List<String>
    ) {
        if (entityId.isBlank()) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        manager.cancel(primaryNotificationId)
        manager.cancel(entityId.hashCode())
        relatedNotificationDocIds.forEach { docId ->
            if (docId.isNotBlank()) manager.cancel(docId.hashCode())
        }
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val key = "$prefix$entityId"
        val storedIds = prefs.getStringSet(key, emptySet()) ?: emptySet()
        storedIds.forEach { rawId ->
            rawId.toIntOrNull()?.let { manager.cancel(it) }
        }
        if (storedIds.isNotEmpty()) {
            prefs.edit().remove(key).apply()
        }
        if (prefix == KEY_TASK_NOTIF_PREFIX) {
            manager.cancel(notificationIdForTask("rem_$entityId"))
            prefs.edit().remove("$KEY_TASK_REMINDER_AT_PREFIX$entityId").apply()
        }
    }

    fun parseTaskDueTimestampMs(dueDate: String, dueTime: String): Long? {
        val cleanDate = dueDate.trim()
        if (cleanDate.length != 10) return null
        val cleanTime = dueTime.trim().ifBlank { "09:00 AM" }
        val combined = "$cleanDate $cleanTime"
        val patterns = listOf("yyyy-MM-dd hh:mm a", "yyyy-MM-dd h:mm a", "yyyy-MM-dd HH:mm")
        for (pattern in patterns) {
            val parsed = runCatching {
                SimpleDateFormat(pattern, Locale.US).apply { isLenient = true }.parse(combined)?.time
            }.getOrNull()
            if (parsed != null) return parsed
        }
        return runCatching {
            SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = true }.parse(cleanDate)?.time
        }.getOrNull()
    }

    fun isTaskDueTodayOrOverdue(
        dueDate: String,
        dueTime: String,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        val cleanDate = dueDate.trim()
        if (cleanDate.length != 10) return true
        val todayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMs))
        if (cleanDate <= todayKey) return true
        val dueMs = parseTaskDueTimestampMs(cleanDate, dueTime) ?: return false
        return dueMs <= nowMs
    }

    fun evaluatePendingTaskReminder(
        task: OperationalTask,
        nowMs: Long,
        lastRemindedAtMs: Long,
        cooldownMs: Long = DEFAULT_PENDING_TASK_REMINDER_INTERVAL_MS
    ): Boolean {
        if (task.id.isBlank() || task.status == "completed") return false
        if (task.assignedStaffUid.isBlank()) return false
        if (!isTaskDueTodayOrOverdue(task.dueDate, task.dueTime, nowMs)) return false
        if (lastRemindedAtMs > 0L && (nowMs - lastRemindedAtMs) < cooldownMs) return false
        return true
    }

    @Synchronized
    fun shouldFirePendingTaskReminder(
        context: Context,
        task: OperationalTask,
        cooldownMs: Long = DEFAULT_PENDING_TASK_REMINDER_INTERVAL_MS
    ): Boolean {
        val nowMs = System.currentTimeMillis()
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val key = "$KEY_TASK_REMINDER_AT_PREFIX${task.id}"
        val lastAt = prefs.getLong(key, 0L)
        if (!evaluatePendingTaskReminder(task, nowMs, lastAt, cooldownMs)) return false
        prefs.edit().putLong(key, nowMs).apply()
        return true
    }

    fun formatPendingTaskReminderBody(
        task: OperationalTask,
        nowMs: Long = System.currentTimeMillis()
    ): String {
        val dueMs = parseTaskDueTimestampMs(task.dueDate, task.dueTime)
        val prefix = when {
            dueMs != null && dueMs < nowMs -> "OVERDUE"
            task.status == "in_progress" -> "IN PROGRESS"
            else -> "PENDING"
        }
        val descSnippet = task.description.trim().takeIf { it.isNotBlank() }?.let { " • ${it.take(80)}" } ?: ""
        return "$prefix • Due ${task.dueDate} at ${task.dueTime} (${task.priority.uppercase(Locale.US)})$descSnippet"
    }

    @Synchronized
    fun wasBgNotified(context: Context, uniqueKey: String): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return (prefs.getStringSet(KEY_BG_NOTIFIED_IDS, emptySet()) ?: emptySet()).contains(uniqueKey)
    }

    @Synchronized
    fun markBgNotified(context: Context, uniqueKey: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val existing = prefs.getStringSet(KEY_BG_NOTIFIED_IDS, emptySet())?.toMutableSet() ?: mutableSetOf()
        if (existing.add(uniqueKey)) {
            val bounded = if (existing.size > 400) existing.drop(existing.size - 250).toSet() else existing
            prefs.edit().putStringSet(KEY_BG_NOTIFIED_IDS, bounded).apply()
        }
    }

    @Synchronized
    fun tryMarkAlerted(context: Context, uniqueKey: String): Boolean {
        if (wasBgNotified(context, uniqueKey)) return false
        markBgNotified(context, uniqueKey)
        return true
    }

    fun openNotificationChannelSettings(context: Context, isTask: Boolean): Boolean {
        initIfNeeded(context)
        val uriString = if (isTask) _prefsFlow.value.taskTuneUri else _prefsFlow.value.messageTuneUri
        val channelId = ensureChannel(context, isTask = isTask, uriString = uriString)
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                putExtra(Settings.EXTRA_CHANNEL_ID, channelId)
            }
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun openAppNotificationSettings(context: Context): Boolean {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun openBatteryOptimizationSettings(context: Context): Boolean {
        val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val opened = runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
        if (opened) return true
        val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(fallback)
            true
        }.getOrDefault(false)
    }

    fun openDialer(context: Context, phone: String): Boolean {
        val cleaned = phone.trim().filter { it.isDigit() || it == '+' }
        if (cleaned.length < 3) return false
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$cleaned")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    /**
     * Zero-permission Play-compliant SMS dispatch via ACTION_SENDTO ("smsto:").
     * Opens the device SMS app prefilled with recipient phone (if supplied) and task/message body.
     */
    fun openSmsComposer(context: Context, phone: String, messageBody: String): Boolean {
        val cleaned = phone.trim().filter { it.isDigit() || it == '+' }
        val smsUri = if (cleaned.length >= 3) Uri.parse("smsto:$cleaned") else Uri.parse("smsto:")
        val intent = Intent(Intent.ACTION_SENDTO, smsUri).apply {
            putExtra("sms_body", messageBody.take(480))
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun openExternalUrl(context: Context, rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) return false
        val safeUrl = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            trimmed
        } else {
            "https://$trimmed"
        }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    private fun trackRelatedNotificationId(
        context: Context,
        prefix: String,
        entityId: String,
        notificationId: Int
    ) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val key = "$prefix$entityId"
        val current = prefs.getStringSet(key, emptySet())?.toMutableSet() ?: mutableSetOf()
        current.add(notificationId.toString())
        prefs.edit().putStringSet(key, current).apply()
    }

    private fun initIfNeeded(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (_prefsFlow.value.taskTuneUri == null && _prefsFlow.value.messageTuneUri == null &&
            (prefs.contains(KEY_TASK_URI) || prefs.contains(KEY_MSG_URI) ||
                prefs.contains(KEY_AUTO_SMS_PROMPT) || prefs.contains(KEY_WAKE_SCREEN_ON_ALERT) ||
                prefs.contains(KEY_SCREEN_OFF_SYNC_SERVICE))
        ) {
            init(context)
        }
    }

    private fun postNotification(
        context: Context,
        channelId: String,
        iconRes: Int,
        title: String,
        body: String,
        notificationId: Int,
        isTask: Boolean,
        tuneUriString: String?,
        targetRoute: String,
        targetId: String,
        notificationDocId: String,
        unreadCount: Int = 0,
        isBroadcast: Boolean = false
    ) {
        if (!hasNotificationPermission(context)) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val launchIntent = Intent().apply {
            component = ComponentName(context.packageName, "com.example.MainActivity")
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_NEW_TASK
            putExtra(EXTRA_TARGET_ROUTE, targetRoute)
            putExtra(EXTRA_TARGET_ID, targetId)
            putExtra(EXTRA_NOTIFICATION_DOC_ID, notificationDocId)
            putExtra(EXTRA_IS_BROADCAST, isBroadcast)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(iconRes)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(if (isTask) NotificationCompat.CATEGORY_REMINDER else NotificationCompat.CATEGORY_MESSAGE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setDefaults(NotificationCompat.DEFAULT_VIBRATE or NotificationCompat.DEFAULT_LIGHTS)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .apply {
                if (unreadCount > 0) {
                    setNumber(unreadCount)
                }
            }

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O && tuneUriString != SILENT_SENTINEL) {
            val soundUri = if (tuneUriString.isNullOrBlank()) {
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            } else {
                Uri.parse(tuneUriString)
            }
            builder.setSound(soundUri)
        }

        manager.notify(notificationId, builder.build())
        wakeScreenForAlert(context)
    }

    private fun savePref(
        context: Context,
        uriKey: String,
        titleKey: String,
        uriValue: String?,
        titleValue: String
    ) {
        val editor = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
        if (uriValue == null) {
            editor.remove(uriKey)
        } else {
            editor.putString(uriKey, uriValue)
        }
        editor.putString(titleKey, titleValue).apply()
    }

    private fun ensureChannel(context: Context, isTask: Boolean, uriString: String?): String {
        val prefix = if (isTask) TASK_CHANNEL_PREFIX else MSG_CHANNEL_PREFIX
        val suffix = (uriString ?: "default").hashCode().toUInt().toString(16)
        val channelId = "$prefix$suffix"
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return channelId

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return channelId

        runCatching {
            manager.notificationChannels
                .filter { it.id.startsWith(prefix) && it.id != channelId }
                .forEach { old -> manager.deleteNotificationChannel(old.id) }
        }

        if (manager.getNotificationChannel(channelId) == null) {
            val name = if (isTask) "Super Service Task Pop-Up Alerts" else "Super Service Message Pop-Up Alerts"
            val channel = NotificationChannel(channelId, name, NotificationManager.IMPORTANCE_HIGH).apply {
                description = if (isTask) {
                    "Heads-up task assignments, calendar reminders, and shift updates"
                } else {
                    "Heads-up internal messages and client communication alerts"
                }
                enableVibration(true)
                vibrationPattern = longArrayOf(0L, 280L, 120L, 280L)
                enableLights(true)
                lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
                setShowBadge(true)
                val audioAttrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                when {
                    uriString == SILENT_SENTINEL -> setSound(null, null)
                    !uriString.isNullOrBlank() -> setSound(Uri.parse(uriString), audioAttrs)
                    else -> setSound(
                        RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                        audioAttrs
                    )
                }
            }
            manager.createNotificationChannel(channel)
        }
        return channelId
    }
}
