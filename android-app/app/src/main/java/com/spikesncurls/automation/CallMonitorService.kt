package com.spikesncurls.automation

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.IBinder
import android.telephony.TelephonyManager
import androidx.core.app.NotificationCompat

class CallMonitorService : Service() {

    companion object {
        const val CHANNEL_ID = "spikes_curls_call_monitor"
        const val NOTIF_ID = 1001
    }

    private var dynamicReceiver: CallReceiver? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
        startForeground(NOTIF_ID, buildNotification())
        // Register dynamically so OEM phones (Redmi/Realme/Vivo/Samsung) always deliver real call broadcasts
        dynamicReceiver = CallReceiver()
        registerReceiver(dynamicReceiver, IntentFilter(TelephonyManager.ACTION_PHONE_STATE_CHANGED))
    }

    override fun onDestroy() {
        dynamicReceiver?.let {
            try { unregisterReceiver(it) } catch (_: Exception) {}
        }
        dynamicReceiver = null
        super.onDestroy()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Call Booking Listener", NotificationManager.IMPORTANCE_LOW)
            )
        }
    }

    private fun buildNotification(): Notification {
        val pi = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Spikes & Curls Call Booking Active")
            .setContentText("Listening for incoming salon booking calls")
            .setOngoing(true)
            .setContentIntent(pi)
            .build()
    }
}
