package com.spikesncurls.automation

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.GridLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class BookingPopupController(
    private val ctx: Context,
    private val callerPhone: String,
    private val isDemo: Boolean,
    private val skipStep1: Boolean = false,
    private val initialRescheduleId: Long = -1L,
    private val initialCustomerName: String = "",
    private val initialStylistId: String = "",
    private val initialDate: String = "",
    private val initialSource: String = "call_app",
    private val onDismiss: () -> Unit,
    private val onResizeHeight: ((Float) -> Unit)? = null,
    private val onDragTouch: ((View, MotionEvent) -> Boolean)? = null
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private var salonInfo: SalonInfo? = null
    private var allServices: List<ServiceItem> = emptyList()
    private var allStylists: List<StylistItem> = emptyList()
    private var bookingsForDate: List<BookingItem> = emptyList()

    private var selectedDate: String = initialDate.ifBlank { SlotEngine.todayIso() }
    private var selectedCategory: String = "all"
    private var serviceQuery: String = ""
    private var selectedService: ServiceItem? = null
    private var selectedStylist: StylistItem? = null
    private var selectedSlot: SlotItem? = null
    private var activeBookedSlot: BookingItem? = null
    private var rescheduleTargetBooking: BookingItem? = if (initialRescheduleId > 0L) {
        BookingItem(initialRescheduleId, selectedDate, 0, 0, "", "", initialCustomerName, callerPhone, "", initialStylistId, "", initialSource, "Confirmed")
    } else null
    private var multiBookingCount: Int = 0
    private var keepOpenForMulti: Boolean = false

    private var sizeIndex = 1 // 0=S(45%), 1=M(65%), 2=L(85%)
    private val sizeFractions = floatArrayOf(0.45f, 0.65f, 0.85f)
    private val sizeLabels = arrayOf("S", "M", "L")

    private lateinit var rootLayout: LinearLayout
    private lateinit var step1Box: LinearLayout
    private lateinit var step2Scroll: ScrollView
    private lateinit var returningTv: TextView
    private lateinit var nameInput: EditText
    private lateinit var phoneInput: EditText
    private lateinit var dateStrip: LinearLayout
    private lateinit var catStrip: LinearLayout
    private lateinit var serviceListContainer: LinearLayout
    private lateinit var stylistStrip: LinearLayout
    private lateinit var summaryBadgesTv: TextView
    private lateinit var slotGrid: GridLayout
    private lateinit var redActionBar: LinearLayout
    private lateinit var redActionTitle: TextView
    private lateinit var confirmBtn: TextView
    private lateinit var multiStatusTv: TextView

    fun buildView(): View {
        rootLayout = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.bg_card_dark)
            setPadding(dp(14), dp(12), dp(14), dp(14))
        }

        // Top Dark Draggable Bar with Spikes & Curls Logo
        val topBar = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), dp(4), dp(4), dp(10))
            if (onDragTouch != null) setOnTouchListener(onDragTouch)
        }

        val logoImg = ImageView(ctx).apply {
            setImageResource(R.drawable.logo_spikes)
            scaleType = ImageView.ScaleType.FIT_CENTER
            layoutParams = LinearLayout.LayoutParams(dp(84), dp(30)).apply { marginEnd = dp(8) }
        }
        topBar.addView(logoImg)

        val titleTv = TextView(ctx).apply {
            text = when {
                initialRescheduleId > 0L -> "Reschedule #$initialRescheduleId"
                initialSource == "walk_in" -> "Walk-In Booking"
                isDemo -> "Test Call"
                else -> "Live Call"
            }
            setTextColor(Color.parseColor("#D4A853"))
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        topBar.addView(titleTv)

        if (onResizeHeight != null) {
            val sizeBtn = makePill("Size: M", R.drawable.bg_pill_dark, "#F7F5F0").apply {
                setOnClickListener {
                    sizeIndex = (sizeIndex + 1) % 3
                    text = "Size: ${sizeLabels[sizeIndex]}"
                    onResizeHeight.invoke(sizeFractions[sizeIndex])
                }
            }
            topBar.addView(sizeBtn)
        }

        val closeBtn = makePill("✕", R.drawable.bg_pill_dark, "#F7F5F0").apply {
            (layoutParams as? LinearLayout.LayoutParams)?.marginStart = dp(6)
            setOnClickListener { destroy() }
        }
        topBar.addView(closeBtn)
        rootLayout.addView(topBar)

        // STEP 1: Private Call vs Customer Booking (skipped when launched from OverlayPopupService)
        step1Box = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            visibility = if (skipStep1) View.GONE else View.VISIBLE
            setPadding(0, dp(6), 0, dp(4))
        }
        val callerHeading = TextView(ctx).apply {
            text = "Incoming Call: " + callerPhone.ifBlank { "Live Caller" }
            setTextColor(Color.WHITE)
            textSize = 16f
            setTypeface(null, Typeface.BOLD)
        }
        returningTv = TextView(ctx).apply {
            text = "Checking client history..."
            setTextColor(Color.parseColor("#D4A853"))
            textSize = 12f
            setPadding(0, dp(4), 0, dp(10))
        }
        val step1Btns = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            weightSum = 2f
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        val privateBtn = makePill("Private Call", R.drawable.bg_pill_dark, "#B5B2AA").apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(46), 1f).apply { marginEnd = dp(8) }
            gravity = Gravity.CENTER
            isClickable = true
            setOnClickListener { destroy() }
        }
        val customerBtn = makePill("Customer Booking", R.drawable.bg_pill_primary, "#FFFFFF").apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(46), 1f)
            gravity = Gravity.CENTER
            isClickable = true
            setOnClickListener {
                step1Box.visibility = View.GONE
                step2Scroll.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
                step2Scroll.visibility = View.VISIBLE
                onResizeHeight?.invoke(sizeFractions[sizeIndex])
                step2Scroll.requestLayout()
                rootLayout.requestLayout()
            }
        }
        step1Btns.addView(privateBtn)
        step1Btns.addView(customerBtn)
        step1Box.addView(callerHeading)
        step1Box.addView(returningTv)
        step1Box.addView(step1Btns)
        rootLayout.addView(step1Box)

        // STEP 2: Full Booking Panel
        step2Scroll = ScrollView(ctx).apply {
            visibility = if (skipStep1) View.VISIBLE else View.GONE
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        val body = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(4), 0, dp(8))
        }

        phoneInput = EditText(ctx).apply {
            hint = "10-digit Customer Phone *"
            setText(callerPhone)
            setHintTextColor(Color.parseColor("#8A8D96"))
            setTextColor(Color.parseColor("#D4A853"))
            setBackgroundColor(Color.parseColor("#25272D"))
            setPadding(dp(12), dp(10), dp(12), dp(10))
            textSize = 14f
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(6)
            }
        }
        body.addView(phoneInput)

        nameInput = EditText(ctx).apply {
            hint = "Customer Name *"
            setHintTextColor(Color.parseColor("#8A8D96"))
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#25272D"))
            setPadding(dp(12), dp(10), dp(12), dp(10))
            textSize = 14f
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(6)
                bottomMargin = dp(8)
            }
        }
        body.addView(nameInput)
        if (initialCustomerName.isNotBlank()) {
            nameInput.setText(initialCustomerName)
        }

        // Multi-Booking Toggle (Native TextView pill — safe in Service context, zero AppCompat crash!)
        val multiPill = makePill("Multi-Booking: OFF (1 Slot)", R.drawable.bg_pill_dark, "#B5B2AA").apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(6)
            }
            gravity = Gravity.CENTER
            setOnClickListener {
                keepOpenForMulti = !keepOpenForMulti
                if (keepOpenForMulti) {
                    text = "Multi-Booking: ON (Keep Open for 2+ Slots)"
                    setBackgroundResource(R.drawable.bg_pill_gold)
                    setTextColor(Color.parseColor("#111214"))
                } else {
                    text = "Multi-Booking: OFF (1 Slot)"
                    setBackgroundResource(R.drawable.bg_pill_dark)
                    setTextColor(Color.parseColor("#B5B2AA"))
                }
            }
        }
        body.addView(multiPill)

        multiStatusTv = TextView(ctx).apply {
            visibility = if (initialRescheduleId > 0L) View.VISIBLE else View.GONE
            text = if (initialRescheduleId > 0L) "RESCHEDULE #$initialRescheduleId: Tap any GREEN Free slot to move!" else ""
            setTextColor(Color.parseColor("#86EFAC"))
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            setPadding(0, dp(4), 0, dp(4))
        }
        body.addView(multiStatusTv)

        // 7-Day Date Strip
        body.addView(sectionLabel("1. Select Date"))
        dateStrip = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        body.addView(HorizontalScrollView(ctx).apply { addView(dateStrip) })

        // Service Department Filter + Search
        body.addView(sectionLabel("2. Select Service (Filter or Search)"))
        catStrip = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        body.addView(HorizontalScrollView(ctx).apply { addView(catStrip) })

        val searchBox = EditText(ctx).apply {
            hint = "Search haircut, keratin, O3+, beard, bridal..."
            setHintTextColor(Color.parseColor("#8A8D96"))
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#25272D"))
            setPadding(dp(10), dp(8), dp(10), dp(8))
            textSize = 13f
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(6)
                bottomMargin = dp(6)
            }
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    serviceQuery = s?.toString().orEmpty()
                    renderServicePills()
                }
                override fun afterTextChanged(s: Editable?) {}
            })
        }
        body.addView(searchBox)

        serviceListContainer = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        body.addView(HorizontalScrollView(ctx).apply { addView(serviceListContainer) })

        // Stylist Strip
        body.addView(sectionLabel("3. Select Stylist (Leave auto-hidden)"))
        stylistStrip = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        body.addView(HorizontalScrollView(ctx).apply { addView(stylistStrip) })

        // Summary Badges + 3-Column Red/Green Slot Grid
        summaryBadgesTv = TextView(ctx).apply {
            text = "Loading slots..."
            setTextColor(Color.WHITE)
            textSize = 12f
            setPadding(0, dp(10), 0, dp(6))
        }
        body.addView(summaryBadgesTv)

        slotGrid = GridLayout(ctx).apply {
            columnCount = 3
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        body.addView(slotGrid)

        // Inline Red Slot Action Bar
        redActionBar = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            setBackgroundColor(Color.parseColor("#2A1818"))
            setPadding(dp(10), dp(10), dp(10), dp(10))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(8)
            }
        }
        redActionTitle = TextView(ctx).apply {
            setTextColor(Color.WHITE)
            textSize = 12f
            setPadding(0, 0, 0, dp(6))
        }
        val redBtns = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        val btnCancelBk = makePill("Cancel", R.drawable.bg_slot_booked, "#FCA5A5").apply {
            setOnClickListener { handleCancelBooked() }
        }
        val btnReschedBk = makePill("Reschedule", R.drawable.bg_pill_gold, "#111214").apply {
            (layoutParams as? LinearLayout.LayoutParams)?.marginStart = dp(6)
            setOnClickListener {
                rescheduleTargetBooking = activeBookedSlot
                Toast.makeText(ctx, "Now tap any GREEN Free slot to move #${activeBookedSlot?.id}", Toast.LENGTH_LONG).show()
            }
        }
        val btnEditSvc = makePill("Edit/Add Svc", R.drawable.bg_pill_primary, "#FFFFFF").apply {
            (layoutParams as? LinearLayout.LayoutParams)?.marginStart = dp(6)
            setOnClickListener { handleEditServiceBooked() }
        }
        redBtns.addView(btnCancelBk)
        redBtns.addView(btnReschedBk)
        redBtns.addView(btnEditSvc)
        redActionBar.addView(redActionTitle)
        redActionBar.addView(redBtns)
        body.addView(redActionBar)

        val footerBtns = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(12)
            }
        }
        confirmBtn = makePill("Confirm Booking", R.drawable.bg_pill_primary, "#FFFFFF").apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(48), 1f)
            gravity = Gravity.CENTER
            textSize = 14f
            setOnClickListener { handleConfirmBooking() }
        }
        val doneBtn = makePill("Done", R.drawable.bg_pill_dark, "#F7F5F0").apply {
            layoutParams = LinearLayout.LayoutParams(dp(80), dp(48)).apply { marginStart = dp(8) }
            gravity = Gravity.CENTER
            setOnClickListener { destroy() }
        }
        footerBtns.addView(confirmBtn)
        footerBtns.addView(doneBtn)
        body.addView(footerBtns)

        step2Scroll.addView(body)
        rootLayout.addView(step2Scroll)

        loadInitialData()
        return rootLayout
    }

    private fun loadInitialData() {
        scope.launch {
            val returning = SupabaseApi.lookupReturningCustomer(ctx, callerPhone)
            if (returning != null) {
                returningTv.text = "Returning: ${returning.previousName} • Last: ${returning.lastService} w/ ${returning.lastStylist}"
                if (nameInput.text.isBlank()) nameInput.setText(returning.previousName)
            } else {
                returningTv.text = "New Caller • Ready to book"
            }

            salonInfo = SupabaseApi.fetchSalon(ctx)
            allServices = SupabaseApi.fetchServices(ctx)
            allStylists = SupabaseApi.fetchStylists(ctx)
            selectedService = allServices.firstOrNull()

            renderDateStrip()
            renderCategoryChips()
            renderServicePills()
            loadBookingsAndRenderSlots()
        }
    }

    private suspend fun loadBookingsAndRenderSlots() {
        bookingsForDate = SupabaseApi.fetchBookingsForDate(ctx, selectedDate)
        renderStylistChips()
        renderSlots()
    }

    private fun renderDateStrip() {
        dateStrip.removeAllViews()
        SlotEngine.next7Days(salonInfo?.closedDay).forEach { (iso, label) ->
            val active = iso == selectedDate
            val pill = makePill(label, if (active) R.drawable.bg_pill_primary else R.drawable.bg_pill_dark, "#FFFFFF").apply {
                setOnClickListener {
                    selectedDate = iso
                    selectedSlot = null
                    redActionBar.visibility = View.GONE
                    renderDateStrip()
                    scope.launch { loadBookingsAndRenderSlots() }
                }
            }
            dateStrip.addView(pill)
        }
    }

    private fun renderCategoryChips() {
        catStrip.removeAllViews()
        val cats = listOf("all" to "All", "mens" to "Men's", "womens" to "Women's", "skin" to "Skin", "makeup" to "Makeup", "bridal" to "Bridal")
        cats.forEach { (id, label) ->
            val active = id == selectedCategory
            catStrip.addView(makePill(label, if (active) R.drawable.bg_pill_gold else R.drawable.bg_pill_dark, if (active) "#111214" else "#FFFFFF").apply {
                setOnClickListener {
                    selectedCategory = id
                    renderCategoryChips()
                    renderServicePills()
                }
            })
        }
    }

    private fun renderServicePills() {
        serviceListContainer.removeAllViews()
        val q = serviceQuery.trim().lowercase()
        val list = allServices.filter { s ->
            (selectedCategory == "all" || s.category == selectedCategory) &&
                (q.isBlank() || s.name.lowercase().contains(q) || s.subCategory.lowercase().contains(q))
        }.take(25)

        if (list.isEmpty()) {
            serviceListContainer.addView(makePill("No matching service", R.drawable.bg_pill_dark, "#B5B2AA"))
            return
        }
        list.forEach { svc ->
            val active = svc.id == selectedService?.id
            serviceListContainer.addView(makePill("${svc.name} (${svc.priceDisplay})", if (active) R.drawable.bg_pill_primary else R.drawable.bg_pill_dark, "#FFFFFF").apply {
                setOnClickListener {
                    selectedService = svc
                    selectedSlot = null
                    renderServicePills()
                    renderSlots()
                }
            })
        }
    }

    private fun renderStylistChips() {
        stylistStrip.removeAllViews()
        val available = allStylists.filter { it.leaveDate != selectedDate }
        if (selectedStylist == null || available.none { it.id == selectedStylist?.id }) {
            selectedStylist = available.firstOrNull()
        }
        available.forEach { st ->
            val active = st.id == selectedStylist?.id
            stylistStrip.addView(makePill(st.name, if (active) R.drawable.bg_pill_gold else R.drawable.bg_pill_dark, if (active) "#111214" else "#FFFFFF").apply {
                setOnClickListener {
                    selectedStylist = st
                    selectedSlot = null
                    renderStylistChips()
                    renderSlots()
                }
            })
        }
    }

    private fun renderSlots() {
        slotGrid.removeAllViews()
        val dur = selectedService?.durationMinutes ?: 30
        val slots = SlotEngine.computeSlots(salonInfo, selectedStylist, bookingsForDate, dur, selectedDate)
        val freeCount = slots.count { it.isFree }
        val bookedCount = slots.count { !it.isFree }
        summaryBadgesTv.text = "● $freeCount Free   ● $bookedCount Booked   (${dur}m + lunch blocked)"

        slots.forEach { slot ->
            val isSelected = selectedSlot?.startMin == slot.startMin && slot.isFree
            val tv = TextView(ctx).apply {
                text = slot.time12
                textSize = 12f
                setTypeface(null, Typeface.BOLD)
                gravity = Gravity.CENTER
                setPadding(dp(6), dp(9), dp(6), dp(9))
                when {
                    !slot.isFree -> {
                        setBackgroundResource(R.drawable.bg_slot_booked)
                        setTextColor(Color.parseColor("#FCA5A5"))
                    }
                    isSelected -> {
                        setBackgroundResource(R.drawable.bg_slot_selected)
                        setTextColor(Color.WHITE)
                    }
                    else -> {
                        setBackgroundResource(R.drawable.bg_slot_free)
                        setTextColor(Color.parseColor("#86EFAC"))
                    }
                }
                layoutParams = GridLayout.LayoutParams().apply {
                    width = 0
                    columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                    setMargins(dp(4), dp(4), dp(4), dp(4))
                }
                setOnClickListener {
                    if (slot.isFree) {
                        if (rescheduleTargetBooking != null) {
                            performReschedule(rescheduleTargetBooking!!, slot)
                        } else {
                            selectedSlot = slot
                            redActionBar.visibility = View.GONE
                            renderSlots()
                        }
                    } else if (slot.conflictBooking != null) {
                        activeBookedSlot = slot.conflictBooking
                        val b = slot.conflictBooking
                        redActionTitle.text = "#${b.id} • ${b.customerName} • ${b.servicesText} • ${b.startTime12}"
                        redActionBar.visibility = View.VISIBLE
                    }
                }
            }
            slotGrid.addView(tv)
        }
    }

    private fun handleConfirmBooking() {
        val cName = nameInput.text.toString().trim().ifBlank { "Walk-in / Call Guest" }
        val cPhone = SlotEngine.normalizePhone10(phoneInput.text.toString()).ifBlank { callerPhone }
        if (cPhone.length < 10) {
            Toast.makeText(ctx, "Please enter a valid 10-digit phone number", Toast.LENGTH_SHORT).show()
            return
        }
        val svc = selectedService ?: return
        val st = selectedStylist ?: return
        val slot = selectedSlot ?: run {
            Toast.makeText(ctx, "Tap any GREEN Free slot first", Toast.LENGTH_SHORT).show()
            return
        }
        confirmBtn.isEnabled = false
        confirmBtn.text = "Booking..."
        scope.launch {
            val (ok, msg) = SupabaseApi.createBookingSafe(
                ctx, selectedDate, slot.startMin, svc.durationMinutes, cName, cPhone, svc, st.id, initialSource
            )
            Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()
            if (ok) {
                if (keepOpenForMulti) {
                    multiBookingCount++
                    multiStatusTv.visibility = View.VISIBLE
                    multiStatusTv.text = "✓ $msg saved! Pick next slot/stylist or tap Done."
                    selectedSlot = null
                    confirmBtn.isEnabled = true
                    confirmBtn.text = "Confirm Next Booking"
                    loadBookingsAndRenderSlots()
                } else {
                    destroy()
                }
            } else {
                confirmBtn.isEnabled = true
                confirmBtn.text = "Confirm Booking"
                loadBookingsAndRenderSlots()
            }
        }
    }

    private fun performReschedule(bk: BookingItem, newSlot: SlotItem) {
        scope.launch {
            val (ok, msg) = SupabaseApi.rescheduleBookingSafe(ctx, bk.id, selectedDate, newSlot.startMin, selectedStylist?.id)
            Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()
            if (ok) {
                if (initialRescheduleId > 0L) {
                    destroy()
                } else {
                    rescheduleTargetBooking = null
                    redActionBar.visibility = View.GONE
                    loadBookingsAndRenderSlots()
                }
            }
        }
    }

    private fun handleCancelBooked() {
        val bk = activeBookedSlot ?: return
        scope.launch {
            val ok = SupabaseApi.cancelBooking(ctx, bk.id)
            Toast.makeText(ctx, if (ok) "Cancelled #${bk.id}" else "Failed to cancel", Toast.LENGTH_SHORT).show()
            redActionBar.visibility = View.GONE
            if (ok) loadBookingsAndRenderSlots()
        }
    }

    private fun handleEditServiceBooked() {
        val bk = activeBookedSlot ?: return
        val svc = selectedService ?: return
        scope.launch {
            val (ok, msg) = SupabaseApi.editBookingServicesSafe(ctx, bk.id, listOf(svc))
            Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()
            if (ok) {
                redActionBar.visibility = View.GONE
                loadBookingsAndRenderSlots()
            }
        }
    }

    private fun sectionLabel(label: String): TextView = TextView(ctx).apply {
        text = label
        setTextColor(Color.parseColor("#B5B2AA"))
        textSize = 12f
        setTypeface(null, Typeface.BOLD)
        setPadding(0, dp(10), 0, dp(4))
    }

    private fun makePill(label: String, bgResId: Int, fgHex: String): TextView = TextView(ctx).apply {
        text = label
        setTextColor(Color.parseColor(fgHex))
        setBackgroundResource(bgResId)
        textSize = 12f
        setTypeface(null, Typeface.BOLD)
        setPadding(dp(12), dp(8), dp(12), dp(8))
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            marginEnd = dp(6)
        }
    }

    fun setScrollHeight(px: Int) {
        step2Scroll.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, px)
        step2Scroll.requestLayout()
        rootLayout.requestLayout()
    }

    private fun dp(v: Int): Int = (v * ctx.resources.displayMetrics.density).toInt()

    fun destroy() {
        scope.cancel()
        onDismiss()
    }
}
