/*
 * ARCH CONTRACT — TimerAlarmReceiver
 * Role: BroadcastReceiver posting high-priority notification alerts when exact background timer alarms fire.
 * Owns: Notification channel creation and finished-timer alarm notification delivery.
 * Does NOT own: Timer countdown state or speaker/TTS playback (KitchenDeviceHub).
 * Depends on: android.app.NotificationManager, androidx.core.app.NotificationCompat
 * Invariant: Must remain fast, stateless, and safe to invoke when the app process is backgrounded.
 */
package com.local.recipebook.domain.devices

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat

class TimerAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val label = intent.getStringExtra("label") ?: "Kitchen Timer"
        val recipeTitle = intent.getStringExtra("recipeTitle") ?: "ouRecipes"

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "kitchen_timers_done"
        if (manager.getNotificationChannel(channelId) == null) {
            val channel = NotificationChannel(
                channelId,
                "Finished Kitchen Timers",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts when a cooking timer finishes"
            }
            manager.createNotificationChannel(channel)
        }

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("Timer Done: $label")
            .setContentText(recipeTitle)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .build()

        manager.notify(label.hashCode(), notification)
    }
}
