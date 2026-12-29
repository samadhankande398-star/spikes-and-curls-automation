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
import android.view.ViewGroup
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var tabJob: Job? = null
    private var activeTab = 0 // 0=Bookings, 1=Staff, 2=⚙
    private var bookingDayFilter = "all" // "all" or exact ISO date "yyyy-MM-dd"
    private var selectedStylistFilterId = "all"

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

        // Handle status bar & navigation bar insets cleanly on all Android versions (no overlap!)
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        // Top App Header with Spikes & Curls Official Logo
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.parseColor("#1B1C20"))
            setPadding(dp(14), dp(12), dp(14), dp(12))
        }
        val logo = ImageView(this).apply {
            setImageResource(R.drawable.logo_spikes)
            scaleType = ImageView.ScaleType.FIT_CENTER
            layoutParams = LinearLayout.LayoutParams(dp(116), dp(38))
        }
        val midLabel = TextView(this).apply {
            text = "Owner Hub"
            setTextColor(Color.parseColor("#B5B2AA"))
            textSize = 12f
            setPadding(dp(10), 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val testCallBtn = makePill("Test Call", R.drawable.bg_pill_primary, "#FFFFFF").apply {
            setOnClickListener {
                val phone = SalonConfig.getTestPhone(this@MainActivity)
                CallReceiver().launchBookingPopup(this@MainActivity, phone, isDemo = true)
            }
        }
        header.addView(logo)
        header.addView(midLabel)
        header.addView(testCallBtn)
        root.addView(header)

        // 3-Tab Bar: Equal 1/3rd width each so Bookings | Staff | ⚙ NEVER clip or cut off!
        val tabBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            weightSum = 3f
            setBackgroundColor(Color.parseColor("#16171B"))
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        tabBookingsBtn = makeTabButton("Bookings", 0, 1f)
        tabStaffBtn = makeTabButton("Staff", 1, 1f)
        tabSettingsBtn = makeTabButton("⚙", 2, 1f).apply {
            textSize = 18f
            contentDescription = "Settings"
        }
        tabBar.addView(tabBookingsBtn)
        tabBar.addView(tabStaffBtn)
        tabBar.addView(tabSettingsBtn)
        root.addView(tabBar)

        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        contentContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(14), dp(14), dp(28))
        }
        scroll.addView(contentContainer)
        root.addView(scroll)

        setContentView(root)
    }

    private fun makeTabButton(label: String, idx: Int, weight: Float): TextView = TextView(this).apply {
        text = label
        gravity = Gravity.CENTER
        textSize = 13f
        isSingleLine = true
        setTypeface(null, Typeface.BOLD)
        setPadding(dp(4), dp(12), dp(4), dp(12))
        layoutParams = LinearLayout.LayoutParams(0, dp(48), weight).apply {
            marginEnd = if (idx < 2) dp(8) else 0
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
            tv.setBackgroundResource(if (sel) R.drawable.bg_pill_primary else R.drawable.bg_pill_dark)
            tv.setTextColor(Color.parseColor(if (sel) "#FFFFFF" else "#B5B2AA"))
        }
    }

    private fun renderActiveTab() {
        tabJob?.cancel()
        updateTabColors()
        contentContainer.removeAllViews()
        when (activeTab) {
            0 -> renderBookingsTab()
            1 -> renderStaffTab()
            2 -> renderSettingsTab()
        }
    }

    // ------------------------------------------------------------------------
    // TAB 1: BOOKINGS DASHBOARD (Clickable Stylist -> Today / Tomorrow / Week)
    // ------------------------------------------------------------------------
    private fun renderBookingsTab() {
        if (!SalonConfig.isConfigured(this)) {
            contentContainer.addView(infoCard("Connect Supabase First", "Tap the ⚙ icon tab and enter your SUPABASE_URL & SUPABASE_ANON_KEY."))
            return
        }

        val today = SlotEngine.todayIso()
        val tomorrow = SlotEngine.tomorrowIso()

        tabJob = scope.launch {
            // Auto-complete and remove any past/finished haircut bookings automatically
            SupabaseApi.autoCompletePastBookings(this@MainActivity)
            val allUpcoming = SupabaseApi.fetch7DayBookings(this@MainActivity).filter { it.status == "Confirmed" }
            val stylists = SupabaseApi.fetchStylists(this@MainActivity)
            contentContainer.removeAllViews()

            val todayCount = allUpcoming.count { it.bookingDate == today }
            val tomorrowCount = allUpcoming.count { it.bookingDate == tomorrow }

            val kpiRow = LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                weightSum = 3f
            }
            kpiRow.addView(kpiBox("Active", allUpcoming.size.toString(), "#E0531F", 8f))
            kpiRow.addView(kpiBox("Today", todayCount.toString(), "#16A34A", 8f))
            kpiRow.addView(kpiBox("Tomorrow", tomorrowCount.toString(), "#D4A853", 0f))
            contentContainer.addView(kpiRow)

            val stylistLoadLabel = TextView(this@MainActivity).apply {
                text = "Tap a Stylist to View Today / Tomorrow / Week Bookings"
                setTextColor(Color.parseColor("#B5B2AA"))
                textSize = 12f
                setTypeface(null, Typeface.BOLD)
                setPadding(0, dp(12), 0, dp(6))
            }
            contentContainer.addView(stylistLoadLabel)

            val stStrip = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.HORIZONTAL }
            val allSel = selectedStylistFilterId == "all"
            stStrip.addView(stylistChipCard("All Stylists", "Today: $todayCount • Tmrw: $tomorrowCount", allSel) {
                selectedStylistFilterId = "all"
                renderActiveTab()
            })

            stylists.forEach { st ->
                val tCnt = allUpcoming.count { it.stylistId == st.id && it.bookingDate == today }
                val tmCnt = allUpcoming.count { it.stylistId == st.id && it.bookingDate == tomorrow }
                val isSel = selectedStylistFilterId == st.id
                stStrip.addView(stylistChipCard(st.name, "Today: $tCnt • Tmrw: $tmCnt", isSel) {
                    selectedStylistFilterId = st.id
                    renderActiveTab()
                })
            }
            contentContainer.addView(HorizontalScrollView(this@MainActivity).apply { addView(stStrip) })

            // Individual 7-Day Date Chips (All | Today | Tomorrow | Next 5 dates) sorted chronologically
            val filterRow = LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, dp(12), 0, dp(4))
            }
            val dateChips = mutableListOf("all" to "All Upcoming")
            SlotEngine.next7Days(null).forEachIndexed { idx, (iso, lbl) ->
                val chipLbl = if (idx == 1) "Tomorrow" else lbl
                dateChips.add(iso to chipLbl)
            }
            dateChips.forEach { (id, lbl) ->
                val sel = bookingDayFilter == id
                filterRow.addView(makePill(lbl, if (sel) R.drawable.bg_pill_gold else R.drawable.bg_pill_dark, if (sel) "#111214" else "#FFFFFF").apply {
                    setOnClickListener {
                        bookingDayFilter = id
                        renderActiveTab()
                    }
                })
            }
            filterRow.addView(makePill("↻", R.drawable.bg_pill_dark, "#D4A853").apply {
                setOnClickListener { renderActiveTab() }
            })
            contentContainer.addView(HorizontalScrollView(this@MainActivity).apply { addView(filterRow) })

            val filtered = allUpcoming.filter { bk ->
                val matchStylist = selectedStylistFilterId == "all" || bk.stylistId == selectedStylistFilterId
                val matchDay = bookingDayFilter == "all" || bk.bookingDate == bookingDayFilter
                matchStylist && matchDay
            }

            if (filtered.isEmpty()) {
                contentContainer.addView(infoCard("No Active Bookings", "Completed orders are auto-removed. New bookings from Website or Call Popup will appear here live."))
                return@launch
            }

            filtered.forEach { bk ->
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
                    text = "${bk.servicesText} • Stylist: ${bk.stylistName}"
                    setTextColor(Color.parseColor("#B5B2AA"))
                    textSize = 12f
                    setPadding(0, 0, 0, dp(10))
                })

                // Clean 2-button action row: Reschedule (any date/time) & Cancel (auto-completes past ones!)
                val actions = LinearLayout(this@MainActivity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    weightSum = 2f
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                }
                actions.addView(makeEqualBtn("Reschedule", R.drawable.bg_pill_gold, "#111214", 8) {
                    showRescheduleDialog(bk, stylists)
                })
                actions.addView(makeEqualBtn("Cancel", R.drawable.bg_slot_booked, "#FCA5A5", 0) {
                    scope.launch {
                        if (SupabaseApi.cancelBooking(this@MainActivity, bk.id)) {
                            Toast.makeText(this@MainActivity, "Cancelled #${bk.id}", Toast.LENGTH_SHORT).show()
                            renderActiveTab()
                        }
                    }
                })
                card.addView(actions)
                contentContainer.addView(card)
            }
        }
    }

    private fun showRescheduleDialog(bk: BookingItem, stylists: List<StylistItem>) {
        val days = SlotEngine.next7Days(null)
        val dayLabels = days.map { "${it.second} (${it.first})" }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("Reschedule #${bk.id} — Pick New Date")
            .setItems(dayLabels) { _, dayIdx ->
                val targetDate = days[dayIdx].first
                val stylistNames = stylists.map { it.name }.toTypedArray()
                AlertDialog.Builder(this)
                    .setTitle("Pick Stylist for $targetDate")
                    .setItems(stylistNames) { _, stIdx ->
                        val targetStylist = stylists[stIdx]
                        scope.launch {
                            val dur = (bk.endMin - bk.startMin - 5).coerceAtLeast(20)
                            val dateBookings = SupabaseApi.fetchBookingsForDate(this@MainActivity, targetDate)
                            val freeSlots = SlotEngine.computeSlots(null, targetStylist, dateBookings, dur).filter { it.isFree }
                            if (freeSlots.isEmpty()) {
                                Toast.makeText(this@MainActivity, "No free slots on $targetDate for ${targetStylist.name}", Toast.LENGTH_LONG).show()
                                return@launch
                            }
                            val slotLabels = freeSlots.map { it.time12 }.toTypedArray()
                            AlertDialog.Builder(this@MainActivity)
                                .setTitle("Pick New Time ($targetDate)")
                                .setItems(slotLabels) { _, slotIdx ->
                                    val chosen = freeSlots[slotIdx]
                                    scope.launch {
                                        val (ok, msg) = SupabaseApi.rescheduleBookingSafe(
                                            this@MainActivity, bk.id, targetDate, chosen.startMin, targetStylist.id
                                        )
                                        Toast.makeText(this@MainActivity, msg, Toast.LENGTH_LONG).show()
                                        if (ok) renderActiveTab()
                                    }
                                }
                                .show()
                        }
                    }
                    .show()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun stylistChipCard(title: String, sub: String, selected: Boolean, onClick: () -> Unit): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(if (selected) R.drawable.bg_pill_primary else R.drawable.bg_card_dark)
            setPadding(dp(14), dp(8), dp(14), dp(8))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                marginEnd = dp(8)
            }
            addView(TextView(this@MainActivity).apply {
                text = title
                setTextColor(Color.WHITE)
                textSize = 13f
                setTypeface(null, Typeface.BOLD)
            })
            addView(TextView(this@MainActivity).apply {
                text = sub
                setTextColor(Color.parseColor(if (selected) "#FFFFFF" else "#D4A853"))
                textSize = 11f
            })
            setOnClickListener { onClick() }
        }
    }

    private fun kpiBox(label: String, value: String, colorHex: String, marginEndDp: Float): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundResource(R.drawable.bg_card_dark)
            setPadding(dp(10), dp(12), dp(10), dp(12))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                if (marginEndDp > 0f) marginEnd = dp(8)
            }
            addView(TextView(this@MainActivity).apply {
                text = value
                setTextColor(Color.parseColor(colorHex))
                textSize = 22f
                setTypeface(null, Typeface.BOLD)
            })
            addView(TextView(this@MainActivity).apply {
                text = label
                setTextColor(Color.parseColor("#B5B2AA"))
                textSize = 11f
            })
        }
    }

    // ------------------------------------------------------------------------
    // TAB 2: STAFF MANAGEMENT (Equal-width non-clipping buttons, 12h AM/PM)
    // ------------------------------------------------------------------------
    private fun renderStaffTab() {
        val addBtn = makePill("+ Add New Stylist / Staff", R.drawable.bg_pill_primary, "#FFFFFF").apply {
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46))
            setOnClickListener { showAddStaffDialog() }
        }
        contentContainer.addView(addBtn)

        if (!SalonConfig.isConfigured(this)) {
            contentContainer.addView(infoCard("Supabase Not Connected", "Connect Supabase in the ⚙ tab to manage staff."))
            return
        }

        val today = SlotEngine.todayIso()
        tabJob = scope.launch {
            val staff = SupabaseApi.fetchStylists(this@MainActivity, includeInactive = true)
            val todayBookings = SupabaseApi.fetchBookingsForDate(this@MainActivity, today)

            staff.forEach { st ->
                val isOnLeaveToday = st.leaveDate == today
                val bookedTodayCount = todayBookings.count { it.stylistId == st.id && it.status == "Confirmed" }
                val shift12 = "${SlotEngine.hhmmTo12h(st.shiftStart)} – ${SlotEngine.hhmmTo12h(st.shiftEnd)}"
                val lunch12 = "${SlotEngine.hhmmTo12h(st.lunchStart)} – ${SlotEngine.hhmmTo12h(st.lunchEnd)}"

                val card = LinearLayout(this@MainActivity).apply {
                    orientation = LinearLayout.VERTICAL
                    setBackgroundResource(R.drawable.bg_card_dark)
                    setPadding(dp(14), dp(14), dp(14), dp(14))
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        topMargin = dp(10)
                    }
                }

                val topRow = LinearLayout(this@MainActivity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                }
                val avatar = TextView(this@MainActivity).apply {
                    text = st.name.take(1).uppercase()
                    gravity = Gravity.CENTER
                    setTextColor(Color.parseColor("#111214"))
                    setBackgroundResource(R.drawable.bg_pill_gold)
                    textSize = 15f
                    setTypeface(null, Typeface.BOLD)
                    layoutParams = LinearLayout.LayoutParams(dp(38), dp(38)).apply { marginEnd = dp(10) }
                }
                val nameCol = LinearLayout(this@MainActivity).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    addView(TextView(this@MainActivity).apply {
                        text = st.name
                        setTextColor(Color.WHITE)
                        textSize = 16f
                        setTypeface(null, Typeface.BOLD)
                    })
                    addView(TextView(this@MainActivity).apply {
                        text = st.role
                        setTextColor(Color.parseColor("#D4A853"))
                        textSize = 11f
                    })
                }
                val deleteBtn = makePill("Delete", R.drawable.bg_slot_booked, "#FCA5A5").apply {
                    setOnClickListener {
                        AlertDialog.Builder(this@MainActivity)
                            .setTitle("Delete ${st.name} Permanently?")
                            .setMessage("This will permanently remove ${st.name} from the salon staff list.")
                            .setPositiveButton("Delete") { _, _ ->
                                scope.launch {
                                    SupabaseApi.deleteStylist(this@MainActivity, st.id)
                                    renderActiveTab()
                                }
                            }
                            .setNegativeButton("Cancel", null)
                            .show()
                    }
                }
                topRow.addView(avatar); topRow.addView(nameCol); topRow.addView(deleteBtn)
                card.addView(topRow)

                card.addView(TextView(this@MainActivity).apply {
                    text = "Shift: $shift12\nLunch: $lunch12\nStatus: ${if (!st.active) "Disabled" else if (isOnLeaveToday) "ON LEAVE TODAY ($today)" else "Active • $bookedTodayCount booking(s) today"}"
                    setTextColor(Color.parseColor(if (isOnLeaveToday) "#FCA5A5" else "#B5B2AA"))
                    textSize = 12f
                    setPadding(0, dp(8), 0, dp(10))
                })

                // Equal-width 3-column button row so nothing ever overflows or cuts off!
                val btnRow = LinearLayout(this@MainActivity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    weightSum = 3f
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                }
                btnRow.addView(makeEqualBtn(if (isOnLeaveToday) "Return" else "Leave Today", if (isOnLeaveToday) R.drawable.bg_slot_selected else R.drawable.bg_slot_booked, "#FFFFFF", 6) {
                    if (!isOnLeaveToday && bookedTodayCount > 0) {
                        showReassignBookingsDialog(st, staff.filter { it.id != st.id && it.active && it.leaveDate != today }, today, markLeaveAfter = true)
                    } else {
                        scope.launch {
                            SupabaseApi.setStylistLeaveToday(this@MainActivity, st.id, if (isOnLeaveToday) null else today)
                            renderActiveTab()
                        }
                    }
                })
                btnRow.addView(makeEqualBtn("Shift (12h)", R.drawable.bg_pill_gold, "#111214", 6) {
                    showEditShiftDialog(st, staff.filter { it.id != st.id && it.active }, bookedTodayCount, today)
                })
                btnRow.addView(makeEqualBtn(if (st.active) "Disable" else "Enable", R.drawable.bg_pill_dark, "#FFFFFF", 0) {
                    scope.launch {
                        SupabaseApi.toggleStylistActive(this@MainActivity, st.id, !st.active)
                        renderActiveTab()
                    }
                })
                card.addView(btnRow)
                contentContainer.addView(card)
            }
        }
    }

    private fun showReassignBookingsDialog(
        fromStylist: StylistItem,
        otherStylists: List<StylistItem>,
        dateIso: String,
        markLeaveAfter: Boolean
    ) {
        if (otherStylists.isEmpty()) {
            Toast.makeText(this, "No other active stylist available to reassign.", Toast.LENGTH_LONG).show()
            return
        }
        val names = otherStylists.map { it.name }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("Move ${fromStylist.name}'s Bookings To:")
            .setItems(names) { _, which ->
                val target = otherStylists[which]
                scope.launch {
                    val (ok, msg) = SupabaseApi.reassignStylistBookings(this@MainActivity, fromStylist.id, target.id, dateIso)
                    Toast.makeText(this@MainActivity, msg, Toast.LENGTH_LONG).show()
                    if (markLeaveAfter && ok) {
                        SupabaseApi.setStylistLeaveToday(this@MainActivity, fromStylist.id, dateIso)
                    }
                    renderActiveTab()
                }
            }
            .setNegativeButton("Skip / Cancel", null)
            .show()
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

    private fun showEditShiftDialog(st: StylistItem, otherStylists: List<StylistItem>, bookedTodayCount: Int, todayIso: String) {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(10), dp(18), dp(4))
        }
        val sStart = EditText(this).apply { hint = "Shift Start (10:00 AM)"; setText(SlotEngine.hhmmTo12h(st.shiftStart)) }
        val sEnd = EditText(this).apply { hint = "Shift End (09:00 PM)"; setText(SlotEngine.hhmmTo12h(st.shiftEnd)) }
        val lStart = EditText(this).apply { hint = "Lunch Start (01:30 PM)"; setText(SlotEngine.hhmmTo12h(st.lunchStart)) }
        val lEnd = EditText(this).apply { hint = "Lunch End (02:15 PM)"; setText(SlotEngine.hhmmTo12h(st.lunchEnd)) }
        box.addView(sStart); box.addView(sEnd); box.addView(lStart); box.addView(lEnd)

        AlertDialog.Builder(this)
            .setTitle("Edit ${st.name} (12-Hour Format)")
            .setView(box)
            .setPositiveButton("Update") { _, _ ->
                scope.launch {
                    SupabaseApi.updateStylistShiftLunch(
                        this@MainActivity, st.id,
                        SlotEngine.parse12hTo24h(sStart.text.toString()),
                        SlotEngine.parse12hTo24h(sEnd.text.toString()),
                        SlotEngine.parse12hTo24h(lStart.text.toString()),
                        SlotEngine.parse12hTo24h(lEnd.text.toString())
                    )
                    if (bookedTodayCount > 0 && otherStylists.isNotEmpty()) {
                        showReassignBookingsDialog(st, otherStylists, todayIso, markLeaveAfter = false)
                    } else {
                        renderActiveTab()
                    }
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    // ------------------------------------------------------------------------
    // TAB 3: ⚙ SETTINGS (AI Call Assistant ON/OFF + Essential Permissions)
    // ------------------------------------------------------------------------
    private fun renderSettingsTab() {
        contentContainer.addView(infoCard("AI Assistant & Permissions", "Toggle AI Call Assistant ON/OFF and manage lock-screen & call permissions."))

        // AI Call Assistant ON/OFF Switch (Synced live to Supabase salons.ai_assistant_enabled)
        val aiSwitch = SwitchCompat(this).apply {
            isChecked = false
        }
        val aiCard = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundResource(R.drawable.bg_card_dark)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(8)
            }
            val textCol = LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
                addView(TextView(this@MainActivity).apply {
                    text = "AI Call Assistant (Bolna.ai)"
                    setTextColor(Color.parseColor("#D4A853"))
                    textSize = 14f
                    setTypeface(null, Typeface.BOLD)
                })
                addView(TextView(this@MainActivity).apply {
                    text = "ON = AI books calls • OFF = Manual owner popup"
                    setTextColor(Color.parseColor("#B5B2AA"))
                    textSize = 11f
                })
            }
            addView(textCol)
            addView(aiSwitch)
        }
        contentContainer.addView(aiCard)
        scope.launch {
            val currentAi = SupabaseApi.fetchAiAssistantEnabled(this@MainActivity)
            aiSwitch.isChecked = currentAi
            aiSwitch.setOnCheckedChangeListener { _, checked ->
                scope.launch {
                    val ok = SupabaseApi.setAiAssistantEnabled(this@MainActivity, checked)
                    Toast.makeText(
                        this@MainActivity,
                        if (ok) (if (checked) "AI Call Assistant ON" else "AI Call Assistant OFF (Manual Mode)") else "Sync failed",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }

        val hasOverlay = Settings.canDrawOverlays(this)
        val hasPhone = ContextCompat.checkSelfPermission(this, Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.READ_CALL_LOG) == PackageManager.PERMISSION_GRANTED
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        val isUnrestricted = pm.isIgnoringBatteryOptimizations(packageName)
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        val hasFullScreen = Build.VERSION.SDK_INT < 34 || nm.canUseFullScreenIntent()

        contentContainer.addView(switchRow("Overlay Popup", if (hasOverlay) "ON — Tap to change" else "OFF — Tap to allow", hasOverlay) {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        })
        contentContainer.addView(switchRow("Lock-Screen Fullscreen", if (hasFullScreen) "ON — Works on lock screen" else "OFF — Tap to allow", hasFullScreen) {
            if (Build.VERSION.SDK_INT >= 34) {
                startActivity(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:$packageName")))
            } else {
                startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
            }
        })
        contentContainer.addView(switchRow("Phone & Call Log", if (hasPhone) "ON — Tap to change" else "OFF — Tap to allow", hasPhone) {
            if (hasPhone) {
                startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
            } else {
                ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.READ_PHONE_STATE, Manifest.permission.READ_CALL_LOG), 501)
            }
        })
        contentContainer.addView(switchRow("Battery: Unrestricted", if (isUnrestricted) "ON — Tap to change" else "OFF — Tap to allow", isUnrestricted) {
            if (isUnrestricted) {
                startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
            } else {
                startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))
            }
        })

        // 3. Test Phone Only
        val cfgCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.bg_card_dark)
            setPadding(dp(14), dp(14), dp(14), dp(14))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(14)
            }
        }
        cfgCard.addView(TextView(this).apply {
            text = "Testing Phone Number"
            setTextColor(Color.parseColor("#D4A853"))
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
        })
        val testPhoneEt = makeInput("Test Phone (10 digits)", SalonConfig.getTestPhone(this))
        val saveBtn = makePill("Save", R.drawable.bg_pill_primary, "#FFFFFF").apply {
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46)).apply { topMargin = dp(10) }
            setOnClickListener {
                SalonConfig.saveSettings(
                    this@MainActivity,
                    SalonConfig.getSupabaseUrl(this@MainActivity),
                    SalonConfig.getSupabaseKey(this@MainActivity),
                    testPhoneEt.text.toString(),
                    true
                )
                Toast.makeText(this@MainActivity, "Saved!", Toast.LENGTH_SHORT).show()
            }
        }
        cfgCard.addView(testPhoneEt); cfgCard.addView(saveBtn)
        contentContainer.addView(cfgCard)
    }

    private fun switchRow(label: String, subLabel: String, granted: Boolean, onToggle: () -> Unit): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundResource(R.drawable.bg_card_dark)
            setPadding(dp(14), dp(10), dp(14), dp(10))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(8)
            }
            val textCol = LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
                addView(TextView(this@MainActivity).apply {
                    text = label
                    setTextColor(Color.WHITE)
                    textSize = 13f
                    setTypeface(null, Typeface.BOLD)
                })
                addView(TextView(this@MainActivity).apply {
                    text = subLabel
                    setTextColor(Color.parseColor(if (granted) "#86EFAC" else "#FCA5A5"))
                    textSize = 11f
                })
            }
            addView(textCol)
            addView(SwitchCompat(this@MainActivity).apply {
                isChecked = granted
                setOnClickListener {
                    isChecked = granted
                    onToggle()
                }
            })
        }
    }

    private fun makeEqualBtn(label: String, bgResId: Int, fgHex: String, marginEndDp: Int, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            setTextColor(Color.parseColor(fgHex))
            setBackgroundResource(bgResId)
            textSize = 12f
            isSingleLine = true
            gravity = Gravity.CENTER
            setTypeface(null, Typeface.BOLD)
            setPadding(dp(6), dp(9), dp(6), dp(9))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                if (marginEndDp > 0) marginEnd = dp(marginEndDp)
            }
            setOnClickListener { onClick() }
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
            topMargin = dp(8)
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

    private fun makePill(label: String, bgResId: Int, fgHex: String): TextView = TextView(this).apply {
        text = label
        setTextColor(Color.parseColor(fgHex))
        setBackgroundResource(bgResId)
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
