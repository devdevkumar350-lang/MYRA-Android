package com.optomaster.myra

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.BatteryManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.Worker
import androidx.work.WorkerParameters

/**
 * Periodic battery check. WorkManager periodic work has a minimum 15-minute interval
 * and Android/OEM power management may delay execution; this is not an instant guarantee.
 */
class BatteryMonitorWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        val manager = applicationContext.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        val percent = manager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        if (percent in 1..20) {
            val channel = "myra_battery"
            val nm = applicationContext.getSystemService(NotificationManager::class.java)
            if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(
                NotificationChannel(channel, "MYRA battery alerts", NotificationManager.IMPORTANCE_DEFAULT)
            )
            nm.notify(3001, NotificationCompat.Builder(applicationContext, channel)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("MYRA: Battery low")
                .setContentText("Boss, phone ${percent}% par hai. Charge par laga dein.")
                .setAutoCancel(true).build())
        }
        return Result.success()
    }
}
