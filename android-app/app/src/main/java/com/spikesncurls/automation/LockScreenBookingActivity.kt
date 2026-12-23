package com.spikesncurls.automation

import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.appcompat.app.AppCompatActivity

class LockScreenBookingActivity : AppCompatActivity() {

    private var controller: BookingPopupController? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            )
        }

        val phone = intent.getStringExtra(CallReceiver.EXTRA_PHONE) ?: SalonConfig.getTestPhone(this)
        val isDemo = intent.getBooleanExtra(CallReceiver.EXTRA_IS_DEMO, false)

        controller = BookingPopupController(
            ctx = this,
            callerPhone = phone,
            isDemo = isDemo,
            onDismiss = { finish() },
            onResizeHeight = { fraction ->
                val screenH = resources.displayMetrics.heightPixels
                controller?.setScrollHeight((screenH * fraction).toInt())
            }
        )
        setContentView(controller!!.buildView())
    }

    override fun onDestroy() {
        controller?.destroy()
        super.onDestroy()
    }
}
