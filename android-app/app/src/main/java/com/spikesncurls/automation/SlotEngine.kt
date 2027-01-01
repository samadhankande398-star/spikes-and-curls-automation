package com.spikesncurls.automation

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

object SlotEngine {

    fun toMinutes(hhmm: String): Int {
        val parts = hhmm.trim().split(":")
        val h = parts.getOrNull(0)?.toIntOrNull() ?: 10
        val m = parts.getOrNull(1)?.toIntOrNull() ?: 0
        return h * 60 + m
    }

    fun minsTo12h(m: Int): String {
        val h24 = (m / 60) % 24
        val mins = m % 60
        val ampm = if (h24 >= 12) "PM" else "AM"
        val h12 = if (h24 % 12 == 0) 12 else h24 % 12
        return String.format(Locale.US, "%02d:%02d %s", h12, mins, ampm)
    }

    fun normalizePhone10(raw: String?): String {
        val digits = (raw ?: "").replace(Regex("\\D"), "")
        return if (digits.length > 10) digits.takeLast(10) else digits
    }

    fun todayIso(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Calendar.getInstance().time)

    fun tomorrowIso(): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_MONTH, 1)
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
    }

    fun hhmmTo12h(hhmm: String): String = minsTo12h(toMinutes(hhmm))

    fun parse12hTo24h(input: String): String {
        val clean = input.trim().uppercase(Locale.US)
        val m = Regex("^(\\d{1,2}):(\\d{2})\\s*(AM|PM)$").find(clean)
        if (m != null) {
            var h = m.groupValues[1].toInt()
            val mins = m.groupValues[2].toInt().coerceIn(0, 59)
            val ap = m.groupValues[3]
            if (ap == "PM" && h != 12) h += 12
            if (ap == "AM" && h == 12) h = 0
            return String.format(Locale.US, "%02d:%02d", h.coerceIn(0, 23), mins)
        }
        return if (Regex("^\\d{1,2}:\\d{2}$").matches(clean)) clean else "10:00"
    }

    fun next7Days(closedDay: Int?): List<Pair<String, String>> {
        val isoFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val dispFmt = SimpleDateFormat("EEE d", Locale.US)
        val list = mutableListOf<Pair<String, String>>()
        val cal = Calendar.getInstance()
        for (i in 0 until 7) {
            val iso = isoFmt.format(cal.time)
            val dow = cal.get(Calendar.DAY_OF_WEEK) - 1 // 0=Sun..6=Sat
            val label = if (i == 0) "Today" else dispFmt.format(cal.time)
            val finalLabel = if (closedDay != null && closedDay == dow) "$label (Off)" else label
            list.add(iso to finalLabel)
            cal.add(Calendar.DAY_OF_MONTH, 1)
        }
        return list
    }

    fun nowMinutesOfDay(): Int {
        val cal = Calendar.getInstance()
        return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    }

    /**
     * <1ms local Red/Green slot calculation respecting:
     * - Intersection of Salon Hours & Stylist Shift
     * - Past slots hidden for Today
     * - Service duration + buffer
     * - 20-min step for <=20m services, 30-min step for >=30m
     * - Daily lunch break auto-block
     * - Confirmed bookings for selected stylist
     */
    fun computeSlots(
        salon: SalonInfo?,
        stylist: StylistItem?,
        bookingsForDate: List<BookingItem>,
        serviceDurationMin: Int,
        dateIso: String = "",
        currentMinOfDay: Int = -1
    ): List<SlotItem> {
        val buffer = salon?.bufferMinutes ?: 5
        val salonOpen = toMinutes(salon?.openTimeWeekday ?: "10:00")
        val salonClose = toMinutes(salon?.closeTime ?: "21:00")
        val stStart = toMinutes(stylist?.shiftStart ?: salon?.openTimeWeekday ?: "10:00")
        val stEnd = toMinutes(stylist?.shiftEnd ?: salon?.closeTime ?: "21:00")
        val effectiveStart = maxOf(salonOpen, stStart)
        val effectiveEnd = minOf(salonClose, stEnd)

        val lunchStart = toMinutes(stylist?.lunchStart ?: "13:30")
        val lunchEnd = toMinutes(stylist?.lunchEnd ?: "14:15")
        val step = if (serviceDurationMin <= 20) 20 else 30
        val isToday = dateIso.isNotBlank() && dateIso == todayIso()
        val nowMin = if (isToday && currentMinOfDay >= 0) currentMinOfDay else if (isToday) nowMinutesOfDay() else -1

        val stBookings = bookingsForDate.filter {
            it.status == "Confirmed" && (stylist == null || it.stylistId == stylist.id)
        }

        val out = mutableListOf<SlotItem>()
        var m = effectiveStart
        while (m + serviceDurationMin <= effectiveEnd) {
            if (isToday && m <= nowMin) {
                m += step
                continue
            }
            val end = m + serviceDurationMin + buffer
            val hitsLunch = !(end <= lunchStart || m >= lunchEnd)
            if (!hitsLunch) {
                val conflict = stBookings.firstOrNull { !(it.endMin <= m || it.startMin >= end) }
                out.add(
                    SlotItem(
                        startMin = m,
                        time12 = minsTo12h(m),
                        isFree = conflict == null,
                        conflictBooking = conflict
                    )
                )
            }
            m += step
        }
        return out
    }
}
