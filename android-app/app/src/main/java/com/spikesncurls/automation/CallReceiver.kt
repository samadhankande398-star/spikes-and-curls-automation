package com.spikesncurls.automation

import android.app.KeyguardManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.CallLog
import android.provider.Settings
import android.telephony.TelephonyManager
import androidx.core.app.NotificationCompat

class CallReceiver : BroadcastReceiver() {

    companion object {
        const val EXTRA_PHONE = "extra_phone"
        const val EXTRA_IS_DEMO = "extra_is_demo"
        const val LOCK_CHANNEL_ID = "spikes_curls_lock_call"
        private var lastHandledPhone: String = ""
        private var lastHandledAt: Long = 0L
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return
        if (!SalonConfig.isPopupEnabled(context)) return

        val stateStr = intent.getStringExtra(TelephonyManager.EXTRA_STATE) ?: return
        val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager

        // Ignore stale/queued broadcasts if phone is already IDLE
        @Suppress("DEPRECATION")
        if (stateStr == TelephonyManager.EXTRA_STATE_IDLE || tm.callState == TelephonyManager.CALL_STATE_IDLE) {
            return
        }

        if (stateStr != TelephonyManager.EXTRA_STATE_RINGING && stateStr != TelephonyManager.EXTRA_STATE_OFFHOOK) {
            return
        }

        // Real call number capture: broadcast extra -> CallLog fallback
        @Suppress("DEPRECATION")
        var caller = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER).orEmpty()
        if (caller.isBlank()) {
            caller = readLastCallLogNumber(context)
        }
        val norm = SlotEngine.normalizePhone10(caller)
        if (norm.length < 10) return

        // Deduplicate 2nd broadcast (RINGING -> OFFHOOK) for same number within 15s
        val now = System.currentTimeMillis()
        if (norm == lastHandledPhone && (now - lastHandledAt) < 15_000L) return
        lastHandledPhone = norm
        lastHandledAt = now

        launchBookingPopup(context, norm, isDemo = false)
    }

    private fun readLastCallLogNumber(ctx: Context): String {
        return try {
            ctx.contentResolver.query(
                CallLog.Calls.CONTENT_URI,
                arrayOf(CallLog.Calls.NUMBER),
                null,
                null,
                "${CallLog.Calls.DATE} DESC"
            )?.use { c ->
                if (c.moveToFirst()) c.getString(0).orEmpty() else ""
            }.orEmpty()
        } catch (_: SecurityException) {
            ""
        }
    }

    fun launchBookingPopup(context: Context, phone10: String, isDemo: Boolean) {
        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        val isLocked = km.isKeyguardLocked

        if (isLocked || !Settings.canDrawOverlays(context)) {
            showLockScreenPopup(context, phone10, isDemo)
        } else {
            val svcIntent = Intent(context, OverlayPopupService::class.java).apply {
                putExtra(EXTRA_PHONE, phone10)
                putExtra(EXTRA_IS_DEMO, isDemo)
            }
            context.startService(svcIntent)
        }
    }

    private fun showLockScreenPopup(context: Context, phone10: String, isDemo: Boolean) {
        val activityIntent = Intent(context, LockScreenBookingActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_PHONE, phone10)
            putExtra(EXTRA_IS_DEMO, isDemo)
        }

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(
                NotificationChannel(LOCK_CHANNEL_ID, "Lock Screen Booking Popup", NotificationManager.IMPORTANCE_HIGH).apply {
                    lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
                }
            )
        }

        val fullScreenPi = PendingIntent.getActivity(
            context, 2002, activityIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notif = NotificationCompat.Builder(context, LOCK_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Incoming Salon Call: $phone10")
            .setContentText("Tap to open Spikes & Curls Booking Sheet")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setFullScreenIntent(fullScreenPi, true)
            .setAutoCancel(true)
            .build()

        nm.notify(2002, notif)
        try {
            context.startActivity(activityIntent)
        } catch (_: Exception) {
        }
    }
}
