package com.spikesncurls.automation

import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

class LockScreenBookingActivity : AppCompatActivity() {

    private var controller: BookingPopupController? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            val km = getSystemService(KEYGUARD_SERVICE) as android.app.KeyguardManager
            km.requestDismissKeyguard(this, null)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            )
        }

        val phone = intent.getStringExtra(CallReceiver.EXTRA_PHONE).orEmpty()
        val isDemo = intent.getBooleanExtra(CallReceiver.EXTRA_IS_DEMO, false)
        val skipStep1 = intent.getBooleanExtra("extra_skip_step1", false)
        val reschedId = intent.getLongExtra("extra_reschedule_id", -1L)
        val custName = intent.getStringExtra("extra_customer_name").orEmpty()
        val stylistId = intent.getStringExtra("extra_stylist_id").orEmpty()
        val initDate = intent.getStringExtra("extra_date").orEmpty()
        val initSource = intent.getStringExtra("extra_source") ?: "call_app"

        controller = BookingPopupController(
            ctx = this,
            callerPhone = phone,
            isDemo = isDemo,
            skipStep1 = skipStep1,
            initialRescheduleId = reschedId,
            initialCustomerName = custName,
            initialStylistId = stylistId,
            initialDate = initDate,
            initialSource = initSource,
            onDismiss = { finish() }
        )
        val view = controller!!.buildView()
        ViewCompat.setOnApplyWindowInsetsListener(view) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(bars.left + 24, bars.top + 20, bars.right + 24, bars.bottom + 20)
            insets
        }
        setContentView(view)
    }

    override fun onDestroy() {
        controller?.destroy()
        super.onDestroy()
    }
}
