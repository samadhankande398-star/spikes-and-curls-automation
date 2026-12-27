package com.spikesncurls.automation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SlotEngineTest {

    @Test
    fun test12hConversionRoundTrip() {
        assertEquals("10:00 AM", SlotEngine.hhmmTo12h("10:00"))
        assertEquals("01:30 PM", SlotEngine.hhmmTo12h("13:30"))
        assertEquals("09:00 PM", SlotEngine.hhmmTo12h("21:00"))
        assertEquals("13:30", SlotEngine.parse12hTo24h("01:30 PM"))
        assertEquals("21:00", SlotEngine.parse12hTo24h("9:00 PM"))
    }

    @Test
    fun testPhoneNormalization() {
        assertEquals("7773877781", SlotEngine.normalizePhone10("+91 77738 77781"))
        assertEquals("9800000000", SlotEngine.normalizePhone10("09800000000"))
    }

    @Test
    fun testLunchBlockAndConflictDetection() {
        val salon = SalonInfo("s1", "Spikes", "10:00", "10:00", "21:00", null, 5, "7773877781", "9800000000", true)
        val stylist = StylistItem("st-darshan", "Darshan More", "Stylist", "", true, "10:00", "21:00", "13:30", "14:15", null)
        val existing = listOf(
            BookingItem(1, "2026-12-25", 600, 635, "10:00 AM", "10:35 AM", "Test", "9800000000", "Haircut", "st-darshan", "Darshan More", "call_app", "Confirmed")
        )
        val slots = SlotEngine.computeSlots(salon, stylist, existing, 30)
        // 10:00 AM must be booked (Red)
        assertFalse(slots.first { it.startMin == 600 }.isFree)
        // 10:30 AM must also be booked due to 5m buffer (end=635 > 630)
        assertFalse(slots.first { it.startMin == 630 }.isFree)
        // 11:00 AM must be free (Green)
        assertTrue(slots.first { it.startMin == 660 }.isFree)
        // 01:30 PM (810) and 02:00 PM (840) must be hidden due to lunch (13:30-14:15)
        assertTrue(slots.none { it.startMin == 810 })
    }

    @Test
    fun test20MinStepAnd7Days() {
        val salon = SalonInfo("s1", "Spikes", "10:00", "10:00", "21:00", null, 5, "7773877781", "9800000000", true)
        val stylist = StylistItem("st-joy", "Joy", "Stylist", "", true, "10:00", "21:00", "13:30", "14:15", null)
        val slots = SlotEngine.computeSlots(salon, stylist, emptyList(), 15)
        // <=20m service uses 20-min step: 10:00 AM (600), 10:20 AM (620), 10:40 AM (640)
        assertEquals(620, slots[1].startMin)
        assertEquals(7, SlotEngine.next7Days(null).size)
    }
}
