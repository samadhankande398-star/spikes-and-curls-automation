package com.spikesncurls.automation

import android.app.Service
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager

class OverlayPopupService : Service() {

    private lateinit var wm: WindowManager
    private var overlayView: View? = null
    private var controller: BookingPopupController? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        removeOverlay()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val phone = intent?.getStringExtra(CallReceiver.EXTRA_PHONE) ?: SalonConfig.getTestPhone(this)
        val isDemo = intent?.getBooleanExtra(CallReceiver.EXTRA_IS_DEMO, false) ?: false

        val screenH = resources.displayMetrics.heightPixels
        val params = WindowManager.LayoutParams(
            (resources.displayMetrics.widthPixels * 0.94).toInt(),
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else
                @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = 100
        }

        var initialY = 0
        var initialTouchY = 0f
        val dragListener: (View, MotionEvent) -> Boolean = { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialY = params.y
                    initialTouchY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.y = initialY + (event.rawY - initialTouchY).toInt()
                    overlayView?.let {
                        try { wm.updateViewLayout(it, params) } catch (_: Exception) {}
                    }
                    true
                }
                else -> false
            }
        }

        controller = BookingPopupController(
            ctx = this,
            callerPhone = phone,
            isDemo = isDemo,
            onDismiss = { stopSelf() },
            onResizeHeight = { fraction ->
                // Explicitly set WindowManager pixel height so Step 2 always expands cleanly!
                params.height = (screenH * fraction).toInt()
                overlayView?.let {
                    try { wm.updateViewLayout(it, params) } catch (_: Exception) {}
                }
            },
            onDragTouch = dragListener
        )

        overlayView = controller?.buildView()
        wm.addView(overlayView, params)
        return START_NOT_STICKY
    }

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
