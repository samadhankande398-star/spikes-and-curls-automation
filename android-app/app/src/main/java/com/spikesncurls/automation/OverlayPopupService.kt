package com.spikesncurls.automation

import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Lightweight floating Step-1 overlay ("Private Call" vs "Customer Booking").
 * Tapping "Customer Booking" launches LockScreenBookingActivity cleanly so
 * scrolling, keyboard input, and slot selection NEVER fail on any Android OEM.
 */
class OverlayPopupService : Service() {

    private lateinit var wm: WindowManager
    private var overlayView: View? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        removeOverlay()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val phone = intent?.getStringExtra(CallReceiver.EXTRA_PHONE).orEmpty()
        val isDemo = intent?.getBooleanExtra(CallReceiver.EXTRA_IS_DEMO, false) ?: false

        val params = WindowManager.LayoutParams(
            (resources.displayMetrics.widthPixels * 0.92).toInt(),
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else
                @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = 140
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.bg_card_dark)
            setPadding(dp(16), dp(14), dp(16), dp(16))
        }

        // Draggable Top Header with Spikes & Curls Logo
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(10))
        }
        var initialY = 0
        var initialTouchY = 0f
        topBar.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> { initialY = params.y; initialTouchY = event.rawY; true }
                MotionEvent.ACTION_MOVE -> {
                    params.y = initialY + (event.rawY - initialTouchY).toInt()
                    overlayView?.let { try { wm.updateViewLayout(it, params) } catch (_: Exception) {} }
                    true
                }
                else -> false
            }
        }

        val logo = ImageView(this).apply {
            setImageResource(R.drawable.logo_spikes)
            scaleType = ImageView.ScaleType.FIT_CENTER
            layoutParams = LinearLayout.LayoutParams(dp(92), dp(32))
        }
        val tag = TextView(this).apply {
            text = if (isDemo) "Test Call" else "Incoming Call"
            setTextColor(Color.parseColor("#D4A853"))
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            setPadding(dp(10), 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val closeBtn = TextView(this).apply {
            text = "✕"
            setTextColor(Color.WHITE)
            setBackgroundResource(R.drawable.bg_pill_dark)
            textSize = 13f
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(6), dp(12), dp(6))
            setOnClickListener { stopSelf() }
        }
        topBar.addView(logo); topBar.addView(tag); topBar.addView(closeBtn)
        root.addView(topBar)

        val callerTv = TextView(this).apply {
            text = if (phone.isNotBlank()) "Caller: $phone" else "Incoming Salon Call"
            setTextColor(Color.WHITE)
            textSize = 16f
            setTypeface(null, Typeface.BOLD)
            setPadding(0, 0, 0, dp(12))
        }
        root.addView(callerTv)

        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            weightSum = 2f
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        val privateBtn = TextView(this).apply {
            text = "Private Call"
            setTextColor(Color.parseColor("#B5B2AA"))
            setBackgroundResource(R.drawable.bg_pill_dark)
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, dp(46), 1f).apply { marginEnd = dp(8) }
            setOnClickListener { stopSelf() }
        }
        val bookingBtn = TextView(this).apply {
            text = "Customer Booking"
            setTextColor(Color.WHITE)
            setBackgroundResource(R.drawable.bg_pill_primary)
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, dp(46), 1f)
            setOnClickListener {
                // Launch full native Booking Activity so it ALWAYS opens cleanly!
                val actIntent = Intent(this@OverlayPopupService, LockScreenBookingActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    putExtra(CallReceiver.EXTRA_PHONE, phone)
                    putExtra(CallReceiver.EXTRA_IS_DEMO, isDemo)
                    putExtra("extra_skip_step1", true)
                }
                startActivity(actIntent)
                stopSelf()
            }
        }
        btnRow.addView(privateBtn)
        btnRow.addView(bookingBtn)
        root.addView(btnRow)

        overlayView = root
        wm.addView(overlayView, params)
        return START_NOT_STICKY
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun removeOverlay() {
        overlayView?.let {
            try { wm.removeView(it) } catch (_: Exception) {}
        }
        overlayView = null
    }

    override fun onDestroy() {
        removeOverlay()
        super.onDestroy()
    }
}
