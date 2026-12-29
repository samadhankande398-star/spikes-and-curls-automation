package com.spikesncurls.automation

import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.os.Build
import android.os.IBinder
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

/**
 * Displays Step 1 ("Private Call" vs "Customer Booking") over the live call screen.
 * Tapping "Customer Booking" swaps the WindowManager view cleanly to a 72%-tall
 * Step-2 overlay using ContextThemeWrapper so every widget renders reliably.
 */
class OverlayPopupService : Service() {

    companion object {
        @Volatile
        var isShowingBookingForm: Boolean = false
    }

    private lateinit var wm: WindowManager
    private var overlayView: View? = null
    private var controller: BookingPopupController? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val isDemo = intent?.getBooleanExtra(CallReceiver.EXTRA_IS_DEMO, false) ?: false
        // Production guard: do NOT let a late OFFHOOK broadcast wipe out an active Step-2 booking form!
        if (isShowingBookingForm && !isDemo) {
            return START_NOT_STICKY
        }

        removeOverlay()
        isShowingBookingForm = false
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val themedCtx = ContextThemeWrapper(this, R.style.Theme_SpikesAndCurls)
        val phone = intent?.getStringExtra(CallReceiver.EXTRA_PHONE).orEmpty()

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

        val root = LinearLayout(themedCtx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.bg_card_dark)
            setPadding(dp(16), dp(14), dp(16), dp(16))
        }

        val topBar = LinearLayout(themedCtx).apply {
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

        val logo = ImageView(themedCtx).apply {
            setImageResource(R.drawable.logo_spikes)
            scaleType = ImageView.ScaleType.FIT_CENTER
            layoutParams = LinearLayout.LayoutParams(dp(92), dp(32))
        }
        val tag = TextView(themedCtx).apply {
            text = if (isDemo) "Test Call" else "Incoming Call"
            setTextColor(Color.parseColor("#D4A853"))
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            setPadding(dp(10), 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val closeBtn = TextView(themedCtx).apply {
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

        val callerTv = TextView(themedCtx).apply {
            text = if (phone.isNotBlank()) "Caller: $phone" else "Incoming Salon Call"
            setTextColor(Color.WHITE)
            textSize = 16f
            setTypeface(null, Typeface.BOLD)
            setPadding(0, 0, 0, dp(12))
        }
        root.addView(callerTv)

        val btnRow = LinearLayout(themedCtx).apply {
            orientation = LinearLayout.HORIZONTAL
            weightSum = 2f
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        val privateBtn = TextView(themedCtx).apply {
            text = "Private Call"
            setTextColor(Color.parseColor("#B5B2AA"))
            setBackgroundResource(R.drawable.bg_pill_dark)
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, dp(46), 1f).apply { marginEnd = dp(8) }
            setOnClickListener { stopSelf() }
        }
        val bookingBtn = TextView(themedCtx).apply {
            text = "Customer Booking"
            setTextColor(Color.WHITE)
            setBackgroundResource(R.drawable.bg_pill_primary)
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, dp(46), 1f)
            setOnClickListener {
                openStep2Overlay(themedCtx, phone, isDemo)
            }
        }
        btnRow.addView(privateBtn)
        btnRow.addView(bookingBtn)
        root.addView(btnRow)

        overlayView = root
        wm.addView(overlayView, params)
        return START_NOT_STICKY
    }

    private fun openStep2Overlay(themedCtx: ContextThemeWrapper, phone: String, isDemo: Boolean) {
        try {
            removeOverlay()
            isShowingBookingForm = true
            val screenH = resources.displayMetrics.heightPixels
            val step2Params = WindowManager.LayoutParams(
                (resources.displayMetrics.widthPixels * 0.95).toInt(),
                (screenH * 0.72).toInt(),
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                else
                    @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE,
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                y = 70
                softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
            }

            var initialY = 0
            var initialTouchY = 0f
            val dragListener: (View, MotionEvent) -> Boolean = { _, event ->
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> { initialY = step2Params.y; initialTouchY = event.rawY; true }
                    MotionEvent.ACTION_MOVE -> {
                        step2Params.y = initialY + (event.rawY - initialTouchY).toInt()
                        overlayView?.let { try { wm.updateViewLayout(it, step2Params) } catch (_: Exception) {} }
                        true
                    }
                    else -> false
                }
            }

            controller = BookingPopupController(
                ctx = themedCtx,
                callerPhone = phone,
                isDemo = isDemo,
                skipStep1 = true,
                onDismiss = {
                    isShowingBookingForm = false
                    stopSelf()
                },
                onResizeHeight = { fraction ->
                    step2Params.height = (screenH * fraction).toInt()
                    overlayView?.let { try { wm.updateViewLayout(it, step2Params) } catch (_: Exception) {} }
                },
                onDragTouch = dragListener
            )
            overlayView = controller?.buildView()
            wm.addView(overlayView, step2Params)
        } catch (e: Exception) {
            isShowingBookingForm = false
            Toast.makeText(this, "Booking popup error: ${e.message}", Toast.LENGTH_LONG).show()
            stopSelf()
        }
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun removeOverlay() {
        overlayView?.let {
            try { wm.removeView(it) } catch (_: Exception) {}
        }
        overlayView = null
    }

    override fun onDestroy() {
        isShowingBookingForm = false
        controller?.destroy()
        controller = null
        removeOverlay()
        super.onDestroy()
    }
}
