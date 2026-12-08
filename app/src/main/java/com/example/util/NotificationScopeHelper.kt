package com.example.util

import com.example.data.model.AppNotification
import com.example.data.model.BroadcastNotification
import com.example.data.model.BroadcastReceipt
import com.example.data.model.PortalMode

/**
 * Pure helper enforcing portal-scoped notification visibility and read-before-remove rules.
 * In Guest User Portal, a user receives ONLY notifications made for that user (recipientUid == uid)
 * or Admin broadcasts targeted to Guest Users / Clients / All.
 */
object NotificationScopeHelper {
    val GUEST_PORTAL_BROADCAST_AUDIENCES = listOf("client", "guest", "all")
    val STAFF_PORTAL_BROADCAST_AUDIENCES = listOf("staff", "all")
    private val ADMIN_ONLY_NOTIFICATION_TYPES = setOf("attendance_alert", "contract_expiry")
    private val STAFF_ONLY_NOTIFICATION_TYPES = setOf("task_alert", "staff_approval")

    fun isGuestPortalName(portalModeName: String?): Boolean =
        portalModeName in setOf("GUEST_USER", "CLIENT", "GUEST")

    fun broadcastAudiencesForPortal(
        portalMode: PortalMode?,
        isPrivilegedUser: Boolean
    ): List<String> = when (portalMode) {
        PortalMode.ADMIN, PortalMode.STAFF -> STAFF_PORTAL_BROADCAST_AUDIENCES
        PortalMode.GUEST_USER -> GUEST_PORTAL_BROADCAST_AUDIENCES
        null -> if (isPrivilegedUser) STAFF_PORTAL_BROADCAST_AUDIENCES else GUEST_PORTAL_BROADCAST_AUDIENCES
    }

    fun broadcastAudiencesForPortalName(
        portalModeName: String?,
        isPrivilegedUser: Boolean
    ): List<String> = when {
        portalModeName == "ADMIN" || portalModeName == "STAFF" -> STAFF_PORTAL_BROADCAST_AUDIENCES
        isGuestPortalName(portalModeName) -> GUEST_PORTAL_BROADCAST_AUDIENCES
        else -> if (isPrivilegedUser) STAFF_PORTAL_BROADCAST_AUDIENCES else GUEST_PORTAL_BROADCAST_AUDIENCES
    }

    fun isPersonalNotificationAllowedForPortal(
        notification: AppNotification,
        currentUserId: String,
        isGuestPortal: Boolean,
        isAdminUser: Boolean = false
    ): Boolean {
        if (notification.isBroadcast) return false
        if (notification.recipientUid != currentUserId) return false
        if (notification.type in ADMIN_ONLY_NOTIFICATION_TYPES && !isAdminUser) return false
        if (isGuestPortal && notification.type in STAFF_ONLY_NOTIFICATION_TYPES) return false
        return true
    }

    fun filterNotificationsForUserAndPortal(
        personal: List<AppNotification>,
        broadcasts: List<BroadcastNotification>,
        receipts: Map<String, BroadcastReceipt>,
        currentUserId: String,
        portalMode: PortalMode?,
        isAdminUser: Boolean = portalMode == PortalMode.ADMIN
    ): List<AppNotification> {
        val isGuestPortal = portalMode == PortalMode.GUEST_USER
        val effectiveAdmin = isAdminUser && portalMode != PortalMode.GUEST_USER && portalMode != PortalMode.STAFF
        val allowedAudiences = if (isGuestPortal) {
            GUEST_PORTAL_BROADCAST_AUDIENCES.toSet()
        } else {
            null
        }
        val personalAlerts = personal.filter { alert ->
            isPersonalNotificationAllowedForPortal(
                notification = alert,
                currentUserId = currentUserId,
                isGuestPortal = isGuestPortal,
                isAdminUser = effectiveAdmin
            )
        }
        val broadcastAlerts = broadcasts
            .filter { b ->
                receipts[b.id]?.isRemoved != true &&
                    (allowedAudiences == null || b.targetAudience in allowedAudiences)
            }
            .map { b ->
                val receipt = receipts[b.id]
                AppNotification(
                    id = b.id,
                    recipientUid = currentUserId,
                    title = b.title,
                    body = b.body,
                    type = "broadcast",
                    isRead = receipt?.isRead == true,
                    relatedId = b.id,
                    createdByUid = b.createdByUid,
                    createdAt = b.createdAt,
                    isBroadcast = true,
                    targetAudience = b.targetAudience
                )
            }
        return (personalAlerts + broadcastAlerts)
            .sortedByDescending { it.createdAt?.seconds ?: 0L }
    }

    fun canRemoveNotification(alert: AppNotification): Boolean = alert.isRead
}
