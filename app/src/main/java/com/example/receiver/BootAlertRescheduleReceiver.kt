package com.example.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.util.NotificationAlertHelper
import com.example.worker.TaskAlertBackgroundWorker

/**
 * Reschedules WorkManager background alert sync and restores the screen-off monitor
 * cleanly after device reboot or app update.
 */
class BootAlertRescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) {
            return
        }
        NotificationAlertHelper.init(context)
        TaskAlertBackgroundWorker.schedulePeriodicSync(context)
        runCatching {
            NotificationAlertHelper.syncScreenOffMonitorService(context)
        }
    }
}
