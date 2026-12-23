package com.spikesncurls.automation

data class SalonInfo(
    val id: String,
    val name: String,
    val openTimeWeekday: String,
    val openTimeSun: String,
    val closeTime: String,
    val closedDay: Int?,
    val bufferMinutes: Int,
    val ownerPhone: String,
    val testPhone: String,
    val testMode: Boolean
)

data class ServiceItem(
    val id: String,
    val category: String,
    val subCategory: String,
    val name: String,
    val durationMinutes: Int,
    val priceDisplay: String
)

data class StylistItem(
    val id: String,
    val name: String,
    val role: String,
    val specialty: String,
    val active: Boolean,
    val shiftStart: String,
    val shiftEnd: String,
    val lunchStart: String,
    val lunchEnd: String,
    val leaveDate: String?
)

data class BookingItem(
    val id: Long,
    val bookingDate: String,
    val startMin: Int,
    val endMin: Int,
    val startTime12: String,
    val endTime12: String,
    val customerName: String,
    val customerPhone: String,
    val servicesText: String,
    val stylistId: String,
    val stylistName: String,
    val source: String,
    val status: String
)

data class SlotItem(
    val startMin: Int,
    val time12: String,
    val isFree: Boolean,
    val conflictBooking: BookingItem? = null
)

data class ReturningInfo(
    val previousName: String,
    val lastService: String,
    val lastStylist: String
)
