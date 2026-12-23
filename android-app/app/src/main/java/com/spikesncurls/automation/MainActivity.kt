package com.spikesncurls.automation

import android.Manifest
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var activeTab = 0 // 0=Bookings, 1=Staff, 2=Settings

    private lateinit var tabBookingsBtn: TextView
    private lateinit var tabStaffBtn: TextView
    private lateinit var tabSettingsBtn: TextView
    private lateinit var contentContainer: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ContextCompat.startForegroundService(this, Intent(this, CallMonitorService::class.java))
        buildRootUi()
        renderActiveTab()
    }

    override fun onResume() {
        super.onResume()
        if (activeTab == 2) renderActiveTab()
    }

    private fun buildRootUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#111214"))
        }

        // Top App Header
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.parseColor("#1B1C20"))
            setPadding(dp(16), dp(14), dp(16), dp(14))
        }
        val title = TextView(this).apply {
            text = "Spikes & Curls Automation"
            setTextColor(Color.parseColor("#D4A853"))
            textSize = 18f
            setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val testCallBtn = makePill("Test Call", "#E0531F", "#FFFFFF").apply {
            setOnClickListener {
                val phone = SalonConfig.getTestPhone(this@MainActivity)
                CallReceiver().launchBookingPopup(this@MainActivity, phone, isDemo = true)
            }
        }
        header.addView(title)
        header.addView(testCallBtn)
        root.addView(header)

        // 3-Tab Bar: Bookings | Staff | Settings
        val tabBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            weightSum = 3f
            setBackgroundColor(Color.parseColor("#16171B"))
            setPadding(dp(10), dp(8), dp(10), dp(8))
        }
        tabBookingsBtn = makeTabButton("Bookings", 0)
        tabStaffBtn = makeTabButton("Staff", 1)
        tabSettingsBtn = makeTabButton("Permissions", 2)
        tabBar.addView(tabBookingsBtn)
        tabBar.addView(tabStaffBtn)
        tabBar.addView(tabSettingsBtn)
        root.addView(tabBar)

        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        contentContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(14), dp(14), dp(24))
        }
        scroll.addView(contentContainer)
        root.addView(scroll)

        setContentView(root)
    }

    private fun makeTabButton(label: String, idx: Int): TextView = TextView(this).apply {
        text = label
        gravity = Gravity.CENTER
        textSize = 13f
        setTypeface(null, Typeface.BOLD)
        setPadding(dp(8), dp(10), dp(8), dp(10))
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginEnd = if (idx < 2) dp(6) else 0
        }
        setOnClickListener {
            activeTab = idx
            renderActiveTab()
        }
    }

    private fun updateTabColors() {
        val tabs = listOf(tabBookingsBtn, tabStaffBtn, tabSettingsBtn)
        tabs.forEachIndexed { idx, tv ->
            val sel = idx == activeTab
            tv.setBackgroundColor(Color.parseColor(if (sel) "#E0531F" else "#25272D"))
            tv.setTextColor(Color.parseColor(if (sel) "#FFFFFF" else "#B5B2AA"))
        }
    }

    private fun renderActiveTab() {
        updateTabColors()
        contentContainer.removeAllViews()
        when (activeTab) {
            0 -> renderBookingsTab()
            1 -> renderStaffTab()
            2 -> renderSettingsTab()
        }
    }

    // ------------------------------------------------------------------------
    // TAB 1: 7-DAY BOOKINGS MANAGER
    // ------------------------------------------------------------------------
    private fun renderBookingsTab() {
        if (!SalonConfig.isConfigured(this)) {
            contentContainer.addView(infoCard("Connect Supabase First", "Go to the Permissions tab and paste your SUPABASE_URL & SUPABASE_ANON_KEY to sync live bookings."))
            return
        }

        val refreshBtn = makePill("Refresh Live Schedule", "#25272D", "#D4A853").apply {
            gravity = Gravity.CENTER
            setOnClickListener { renderBookingsTab() }
        }
        contentContainer.addView(refreshBtn)

        scope.launch {
            val list = SupabaseApi.fetch7DayBookings(this@MainActivity)
            if (list.isEmpty()) {
                contentContainer.addView(infoCard("No Upcoming Bookings", "Bookings from the Website, Call Popup, or AI Agent will appear here instantly."))
                return@launch
            }
            list.forEach { bk ->
                val card = LinearLayout(this@MainActivity).apply {
                    orientation = LinearLayout.VERTICAL
                    setBackgroundResource(R.drawable.bg_card_dark)
                    setPadding(dp(14), dp(12), dp(14), dp(12))
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        topMargin = dp(10)
                    }
                }
                card.addView(TextView(this@MainActivity).apply {
                    text = "#${bk.id} • ${bk.bookingDate} • ${bk.startTime12} - ${bk.endTime12}"
                    setTextColor(Color.parseColor("#D4A853"))
                    textSize = 13f
                    setTypeface(null, Typeface.BOLD)
                })
                card.addView(TextView(this@MainActivity).apply {
                    text = "${bk.customerName} (${bk.customerPhone})"
                    setTextColor(Color.WHITE)
                    textSize = 15f
                    setTypeface(null, Typeface.BOLD)
                    setPadding(0, dp(3), 0, dp(2))
                })
                card.addView(TextView(this@MainActivity).apply {
                    text = "${bk.servicesText} • Stylist: ${bk.stylistName} • [${bk.source}]"
                    setTextColor(Color.parseColor("#B5B2AA"))
                    textSize = 12f
                    setPadding(0, 0, 0, dp(8))
                })

                val actions = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.HORIZONTAL }
                actions.addView(makePill("Cancel", "#DC2626", "#FFFFFF").apply {
                    setOnClickListener {
                        scope.launch {
                            if (SupabaseApi.cancelBooking(this@MainActivity, bk.id)) {
                                Toast.makeText(this@MainActivity, "Cancelled #${bk.id}", Toast.LENGTH_SHORT).show()
                                renderActiveTab()
                            }
                        }
                    }
                })
                actions.addView(makePill("Reschedule (+30m)", "#D4A853", "#111214").apply {
                    setOnClickListener {
                        scope.launch {
                            val (ok, msg) = SupabaseApi.rescheduleBookingSafe(this@MainActivity, bk.id, bk.bookingDate, bk.startMin + 30, bk.stylistId)
                            Toast.makeText(this@MainActivity, msg, Toast.LENGTH_LONG).show()
                            if (ok) renderActiveTab()
                        }
                    }
                })
                card.addView(actions)
                contentContainer.addView(card)
            }
        }
    }

    // ------------------------------------------------------------------------
    // TAB 2: SPECIAL STAFF MANAGEMENT DASHBOARD
    // ------------------------------------------------------------------------
    private fun renderStaffTab() {
        val addBtn = makePill("+ Add New Stylist / Staff", "#E0531F", "#FFFFFF").apply {
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46))
            setOnClickListener { showAddStaffDialog() }
        }
        contentContainer.addView(addBtn)

        if (!SalonConfig.isConfigured(this)) {
            contentContainer.addView(infoCard("Supabase Not Connected", "Connect Supabase in the Permissions tab to manage live staff shifts, lunch breaks, and 1-day leave."))
            return
        }

        val today = SlotEngine.todayIso()
        scope.launch {
            val staff = SupabaseApi.fetchStylists(this@MainActivity, includeInactive = true)
            val todayBookings = SupabaseApi.fetchBookingsForDate(this@MainActivity, today)

            staff.forEach { st ->
                val isOnLeaveToday = st.leaveDate == today
                val bookedTodayCount = todayBookings.count { it.stylistId == st.id && it.status == "Confirmed" }

                val card = LinearLayout(this@MainActivity).apply {
                    orientation = LinearLayout.VERTICAL
                    setBackgroundResource(R.drawable.bg_card_dark)
                    setPadding(dp(14), dp(12), dp(14), dp(12))
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        topMargin = dp(10)
                    }
                }

                card.addView(TextView(this@MainActivity).apply {
                    text = "${st.name} • ${st.role}"
                    setTextColor(Color.WHITE)
                    textSize = 15f
                    setTypeface(null, Typeface.BOLD)
                })
                card.addView(TextView(this@MainActivity).apply {
                    text = "Shift: ${st.shiftStart}–${st.shiftEnd} • Lunch: ${st.lunchStart}–${st.lunchEnd}\nStatus: ${if (!st.active) "Inactive" else if (isOnLeaveToday) "ON LEAVE TODAY ($today)" else "Active • $bookedTodayCount bookings today"}"
                    setTextColor(Color.parseColor(if (isOnLeaveToday) "#FCA5A5" else "#B5B2AA"))
                    textSize = 12f
                    setPadding(0, dp(4), 0, dp(10))
                })

                val row = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.HORIZONTAL }
                row.addView(makePill(if (isOnLeaveToday) "Return Today" else "Mark Leave Today", if (isOnLeaveToday) "#16A34A" else "#DC2626", "#FFFFFF").apply {
                    setOnClickListener {
                        if (!isOnLeaveToday && bookedTodayCount > 0) {
                            AlertDialog.Builder(this@MainActivity)
                                .setTitle("Bookings Conflict Warning")
                                .setMessage("${st.name} already has $bookedTodayCount confirmed booking(s) today. Reassign them in Bookings tab or still mark leave?")
                                .setPositiveButton("Mark Leave Anyway") { _, _ ->
                                    scope.launch {
                                        SupabaseApi.setStylistLeaveToday(this@MainActivity, st.id, today)
                                        renderActiveTab()
                                    }
                                }
                                .setNegativeButton("Cancel", null)
                                .show()
                        } else {
                            scope.launch {
                                SupabaseApi.setStylistLeaveToday(this@MainActivity, st.id, if (isOnLeaveToday) null else today)
                                renderActiveTab()
                            }
                        }
                    }
                })
                row.addView(makePill("Edit Shift/Lunch", "#D4A853", "#111214").apply {
                    setOnClickListener { showEditShiftDialog(st) }
                })
                row.addView(makePill(if (st.active) "Disable" else "Enable", "#25272D", "#FFFFFF").apply {
                    setOnClickListener {
                        scope.launch {
                            SupabaseApi.toggleStylistActive(this@MainActivity, st.id, !st.active)
                            renderActiveTab()
                        }
                    }
                })
                card.addView(row)
                contentContainer.addView(card)
            }
        }
    }

    private fun showAddStaffDialog() {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(10), dp(18), dp(4))
        }
        val nameEt = EditText(this).apply { hint = "Stylist Name *" }
        val roleEt = EditText(this).apply { hint = "Role (e.g. Senior Stylist)"; setText("Stylist") }
        val specEt = EditText(this).apply { hint = "Specialty (e.g. Haircuts & Keratin)" }
        box.addView(nameEt); box.addView(roleEt); box.addView(specEt)

        AlertDialog.Builder(this)
            .setTitle("Add New Salon Staff")
            .setView(box)
            .setPositiveButton("Save") { _, _ ->
                val n = nameEt.text.toString().trim()
                if (n.isNotBlank()) {
                    scope.launch {
                        SupabaseApi.addStylist(this@MainActivity, n, roleEt.text.toString(), specEt.text.toString())
                        renderActiveTab()
                    }
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showEditShiftDialog(st: StylistItem) {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(10), dp(18), dp(4))
        }
        val sStart = EditText(this).apply { hint = "Shift Start (10:00)"; setText(st.shiftStart) }
        val sEnd = EditText(this).apply { hint = "Shift End (21:00)"; setText(st.shiftEnd) }
        val lStart = EditText(this).apply { hint = "Lunch Start (13:30)"; setText(st.lunchStart) }
        val lEnd = EditText(this).apply { hint = "Lunch End (14:15)"; setText(st.lunchEnd) }
        box.addView(sStart); box.addView(sEnd); box.addView(lStart); box.addView(lEnd)

        AlertDialog.Builder(this)
            .setTitle("Edit ${st.name} Shift & Lunch")
            .setView(box)
            .setPositiveButton("Update") { _, _ ->
                scope.launch {
                    SupabaseApi.updateStylistShiftLunch(
                        this@MainActivity, st.id,
                        sStart.text.toString(), sEnd.text.toString(),
                        lStart.text.toString(), lEnd.text.toString()
                    )
                    renderActiveTab()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    // ------------------------------------------------------------------------
    // TAB 3: PERMISSIONS & SALON SETTINGS
    // ------------------------------------------------------------------------
    private fun renderSettingsTab() {
        contentContainer.addView(infoCard("Required Salon Permissions", "Grant all permissions below so call popups work even when the screen is locked or after phone restart."))

        val hasOverlay = Settings.canDrawOverlays(this)
        val hasPhone = ContextCompat.checkSelfPermission(this, Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED
        val hasCallLog = ContextCompat.checkSelfPermission(this, Manifest.permission.READ_CALL_LOG) == PackageManager.PERMISSION_GRANTED
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        val isUnrestricted = pm.isIgnoringBatteryOptimizations(packageName)

        contentContainer.addView(permissionRow("1. Draw Over Other Apps (Call Popup)", hasOverlay) {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        })

        contentContainer.addView(permissionRow("2. Phone State, Call Log & Notifications", hasPhone && hasCallLog) {
            val perms = mutableListOf(Manifest.permission.READ_PHONE_STATE, Manifest.permission.READ_CALL_LOG)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) perms.add(Manifest.permission.POST_NOTIFICATIONS)
            ActivityCompat.requestPermissions(this, perms.toTypedArray(), 501)
        })

        contentContainer.addView(permissionRow("3. Battery: Unrestricted (OEM Fix)", isUnrestricted) {
            startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))
        })

        // Supabase & Test Phone Config
        val cfgCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.bg_card_dark)
            setPadding(dp(14), dp(14), dp(14), dp(14))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(14)
            }
        }
        cfgCard.addView(TextView(this).apply {
            text = "Supabase & Testing Settings"
            setTextColor(Color.parseColor("#D4A853"))
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            setPadding(0, 0, 0, dp(8))
        })

        val urlEt = makeInput("Supabase URL (https://xxx.supabase.co)", SalonConfig.getSupabaseUrl(this))
        val keyEt = makeInput("Supabase Anon Key", SalonConfig.getSupabaseKey(this))
        val testPhoneEt = makeInput("Test Phone (10 digits)", SalonConfig.getTestPhone(this))
        val testModeCb = CheckBox(this).apply {
            text = "Test Mode Enabled (Safe Testing)"
            setTextColor(Color.WHITE)
            isChecked = SalonConfig.isTestMode(this@MainActivity)
        }

        val saveBtn = makePill("Save Settings", "#E0531F", "#FFFFFF").apply {
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46)).apply { topMargin = dp(10) }
            setOnClickListener {
                SalonConfig.saveSettings(
                    this@MainActivity,
                    urlEt.text.toString(),
                    keyEt.text.toString(),
                    testPhoneEt.text.toString(),
                    testModeCb.isChecked
                )
                Toast.makeText(this@MainActivity, "Settings saved!", Toast.LENGTH_SHORT).show()
            }
        }

        cfgCard.addView(urlEt); cfgCard.addView(keyEt); cfgCard.addView(testPhoneEt); cfgCard.addView(testModeCb); cfgCard.addView(saveBtn)
        contentContainer.addView(cfgCard)
    }

    private fun permissionRow(label: String, granted: Boolean, onClick: () -> Unit): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundResource(R.drawable.bg_card_dark)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(8)
            }
            addView(TextView(this@MainActivity).apply {
                text = label
                setTextColor(Color.WHITE)
                textSize = 13f
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            addView(makePill(if (granted) "Granted ✓" else "Enable", if (granted) "#16A34A" else "#E0531F", "#FFFFFF").apply {
                setOnClickListener { onClick() }
            })
        }
    }

    private fun makeInput(hintText: String, initial: String): EditText = EditText(this).apply {
        hint = hintText
        setText(initial)
        setHintTextColor(Color.parseColor("#8A8D96"))
        setTextColor(Color.WHITE)
        setBackgroundColor(Color.parseColor("#25272D"))
        setPadding(dp(10), dp(10), dp(10), dp(10))
        textSize = 13f
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(8)
        }
    }

    private fun infoCard(title: String, body: String): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setBackgroundResource(R.drawable.bg_card_dark)
        setPadding(dp(14), dp(12), dp(14), dp(12))
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) }
        addView(TextView(this@MainActivity).apply {
            text = title; setTextColor(Color.parseColor("#D4A853")); textSize = 14f; setTypeface(null, Typeface.BOLD)
        })
        addView(TextView(this@MainActivity).apply {
            text = body; setTextColor(Color.parseColor("#B5B2AA")); textSize = 12f; setPadding(0, dp(4), 0, 0)
        })
    }

    private fun makePill(label: String, bgHex: String, fgHex: String): TextView = TextView(this).apply {
        text = label
        setTextColor(Color.parseColor(fgHex))
        setBackgroundColor(Color.parseColor(bgHex))
        textSize = 12f
        setTypeface(null, Typeface.BOLD)
        setPadding(dp(12), dp(8), dp(12), dp(8))
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(6) }
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
