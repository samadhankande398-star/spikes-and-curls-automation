package com.spikesncurls.automation

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

object SupabaseApi {

    private fun request(
        ctx: Context,
        method: String,
        path: String,
        body: String? = null,
        prefer: String? = null
    ): Pair<Int, String> {
        val baseUrl = SalonConfig.getSupabaseUrl(ctx)
        val apiKey = SalonConfig.getSupabaseKey(ctx)
        if (baseUrl.isBlank() || apiKey.isBlank()) return 0 to "{\"error\":\"Supabase not configured\"}"

        val conn = (URL("$baseUrl$path").openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 8000
            readTimeout = 8000
            setRequestProperty("apikey", apiKey)
            setRequestProperty("Authorization", "Bearer $apiKey")
            setRequestProperty("Content-Type", "application/json")
            if (prefer != null) setRequestProperty("Prefer", prefer)
            if (body != null) {
                doOutput = true
                OutputStreamWriter(outputStream, Charsets.UTF_8).use { it.write(body) }
            }
        }

        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else (conn.errorStream ?: conn.inputStream)
        val text = BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
        conn.disconnect()
        return code to text
    }

    suspend fun fetchSalon(ctx: Context): SalonInfo? = withContext(Dispatchers.IO) {
        val (code, raw) = request(ctx, "GET", "/rest/v1/salons?id=eq.${SalonConfig.SALON_ID}&select=*")
        if (code !in 200..299) return@withContext null
        val arr = JSONArray(raw)
        if (arr.length() == 0) return@withContext null
        val o = arr.getJSONObject(0)
        SalonInfo(
            id = o.getString("id"),
            name = o.getString("name"),
            openTimeWeekday = o.optString("open_time_weekday", "10:00"),
            openTimeSun = o.optString("open_time_sun", "10:00"),
            closeTime = o.optString("close_time", "21:00"),
            closedDay = if (o.isNull("closed_day")) null else o.getInt("closed_day"),
            bufferMinutes = o.optInt("buffer_minutes", 5),
            ownerPhone = o.optString("owner_phone", "7773877781"),
            testPhone = o.optString("test_phone", "9800000000"),
            testMode = o.optBoolean("test_mode", true)
        )
    }

    suspend fun fetchServices(ctx: Context): List<ServiceItem> = withContext(Dispatchers.IO) {
        val (code, raw) = request(ctx, "GET", "/rest/v1/services?salon_id=eq.${SalonConfig.SALON_ID}&active=eq.true&order=sort_order.asc")
        if (code !in 200..299) return@withContext emptyList()
        val arr = JSONArray(raw)
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            ServiceItem(
                id = o.getString("id"),
                category = o.getString("category"),
                subCategory = o.getString("sub_category"),
                name = o.getString("name"),
                durationMinutes = o.optInt("duration_minutes", 30),
                priceDisplay = o.optString("price_display", "")
            )
        }
    }

    suspend fun fetchStylists(ctx: Context, includeInactive: Boolean = false): List<StylistItem> = withContext(Dispatchers.IO) {
        val filter = if (includeInactive) "" else "&active=eq.true"
        val (code, raw) = request(ctx, "GET", "/rest/v1/stylists?salon_id=eq.${SalonConfig.SALON_ID}$filter&order=name.asc")
        if (code !in 200..299) return@withContext emptyList()
        val arr = JSONArray(raw)
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            StylistItem(
                id = o.getString("id"),
                name = o.getString("name"),
                role = o.optString("role", "Stylist"),
                specialty = o.optString("specialty", ""),
                active = o.optBoolean("active", true),
                shiftStart = o.optString("shift_start", "10:00"),
                shiftEnd = o.optString("shift_end", "21:00"),
                lunchStart = o.optString("lunch_start", "13:30"),
                lunchEnd = o.optString("lunch_end", "14:15"),
                leaveDate = if (o.isNull("leave_date")) null else o.optString("leave_date")
            )
        }
    }

    suspend fun fetchBookingsForDate(ctx: Context, dateIso: String): List<BookingItem> = withContext(Dispatchers.IO) {
        val (code, raw) = request(
            ctx,
            "GET",
            "/rest/v1/bookings?salon_id=eq.${SalonConfig.SALON_ID}&booking_date=eq.$dateIso&order=start_min.asc"
        )
        parseBookings(code, raw)
    }

    suspend fun fetch7DayBookings(ctx: Context): List<BookingItem> = withContext(Dispatchers.IO) {
        val today = SlotEngine.todayIso()
        val (code, raw) = request(
            ctx,
            "GET",
            "/rest/v1/bookings?salon_id=eq.${SalonConfig.SALON_ID}&booking_date=gte.$today&status=eq.Confirmed&order=booking_date.asc,start_min.asc"
        )
        parseBookings(code, raw)
    }

    private fun parseBookings(code: Int, raw: String): List<BookingItem> {
        if (code !in 200..299) return emptyList()
        val arr = JSONArray(raw)
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val svcArr = o.optJSONArray("services_list")
            val svcNames = if (svcArr != null) {
                (0 until svcArr.length()).mapNotNull { idx ->
                    val el = svcArr.opt(idx)
                    if (el is JSONObject) el.optString("name") else el?.toString()
                }.joinToString(", ")
            } else ""
            BookingItem(
                id = o.getLong("id"),
                bookingDate = o.getString("booking_date"),
                startMin = o.getInt("start_min"),
                endMin = o.getInt("end_min"),
                startTime12 = o.getString("start_time_12"),
                endTime12 = o.getString("end_time_12"),
                customerName = o.getString("customer_name"),
                customerPhone = o.getString("customer_phone"),
                servicesText = svcNames,
                stylistId = o.optString("stylist_id", ""),
                stylistName = o.optString("stylist_name", ""),
                source = o.optString("source", "call_app"),
                status = o.optString("status", "Confirmed")
            )
        }
    }

    suspend fun lookupReturningCustomer(ctx: Context, rawPhone: String): ReturningInfo? = withContext(Dispatchers.IO) {
        val norm = SlotEngine.normalizePhone10(rawPhone)
        if (norm.length < 10) return@withContext null
        val (code, raw) = request(
            ctx,
            "GET",
            "/rest/v1/bookings?salon_id=eq.${SalonConfig.SALON_ID}&customer_phone=eq.$norm&order=created_at.desc&limit=1"
        )
        val list = parseBookings(code, raw)
        val last = list.firstOrNull() ?: return@withContext null
        ReturningInfo(last.customerName, last.servicesText.ifBlank { "Salon Service" }, last.stylistName)
    }

    suspend fun createBookingSafe(
        ctx: Context,
        dateIso: String,
        startMin: Int,
        durationMin: Int,
        customerName: String,
        customerPhone: String,
        service: ServiceItem,
        stylistId: String,
        source: String = "call_app"
    ): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val svcJson = JSONArray().put(JSONObject().put("id", service.id).put("name", service.name).put("duration", service.durationMinutes))
        val payload = JSONObject()
            .put("p_salon_id", SalonConfig.SALON_ID)
            .put("p_booking_date", dateIso)
            .put("p_start_min", startMin)
            .put("p_duration_min", durationMin)
            .put("p_customer_name", customerName)
            .put("p_customer_phone", customerPhone)
            .put("p_services_list", svcJson)
            .put("p_stylist_id", stylistId)
            .put("p_source", source)

        val (code, raw) = request(ctx, "POST", "/rest/v1/rpc/create_booking_safe", payload.toString())
        if (code !in 200..299) return@withContext false to "Network/DB error ($code)"
        val res = JSONObject(raw)
        if (res.optBoolean("ok", false)) {
            true to "Booked #${res.optLong("booking_id")} (${res.optString("start_time_12")})"
        } else {
            false to res.optString("error", "Slot conflict")
        }
    }

    suspend fun cancelBooking(ctx: Context, bookingId: Long): Boolean = withContext(Dispatchers.IO) {
        val body = JSONObject().put("status", "Cancelled").toString()
        val (code, _) = request(ctx, "PATCH", "/rest/v1/bookings?id=eq.$bookingId", body)
        code in 200..299
    }

    suspend fun rescheduleBookingSafe(
        ctx: Context,
        bookingId: Long,
        newDateIso: String,
        newStartMin: Int,
        newStylistId: String? = null
    ): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val payload = JSONObject()
            .put("p_booking_id", bookingId)
            .put("p_new_date", newDateIso)
            .put("p_new_start_min", newStartMin)
        if (newStylistId != null) payload.put("p_new_stylist_id", newStylistId)
        val (code, raw) = request(ctx, "POST", "/rest/v1/rpc/reschedule_booking_safe", payload.toString())
        if (code !in 200..299) return@withContext false to "Error ($code)"
        val res = JSONObject(raw)
        res.optBoolean("ok", false) to (if (res.optBoolean("ok")) "Rescheduled to ${res.optString("start_time_12")}" else res.optString("error"))
    }

    suspend fun editBookingServicesSafe(
        ctx: Context,
        bookingId: Long,
        services: List<ServiceItem>
    ): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val arr = JSONArray()
        var totalDur = 0
        services.forEach { s ->
            totalDur += s.durationMinutes
            arr.put(JSONObject().put("id", s.id).put("name", s.name).put("duration", s.durationMinutes))
        }
        val payload = JSONObject()
            .put("p_booking_id", bookingId)
            .put("p_services_list", arr)
            .put("p_total_duration_min", totalDur)
        val (code, raw) = request(ctx, "POST", "/rest/v1/rpc/edit_booking_services_safe", payload.toString())
        if (code !in 200..299) return@withContext false to "Error ($code)"
        val res = JSONObject(raw)
        res.optBoolean("ok", false) to (if (res.optBoolean("ok")) "Updated! Ends at ${res.optString("end_time_12")}" else res.optString("error"))
    }

    suspend fun setStylistLeaveToday(ctx: Context, stylistId: String, leaveDate: String?): Boolean = withContext(Dispatchers.IO) {
        val body = JSONObject().put("leave_date", leaveDate ?: JSONObject.NULL).toString()
        val (code, _) = request(ctx, "PATCH", "/rest/v1/stylists?id=eq.$stylistId", body)
        code in 200..299
    }

    suspend fun toggleStylistActive(ctx: Context, stylistId: String, active: Boolean): Boolean = withContext(Dispatchers.IO) {
        val body = JSONObject().put("active", active).toString()
        val (code, _) = request(ctx, "PATCH", "/rest/v1/stylists?id=eq.$stylistId", body)
        code in 200..299
    }

    suspend fun updateStylistShiftLunch(
        ctx: Context,
        stylistId: String,
        shiftStart: String,
        shiftEnd: String,
        lunchStart: String,
        lunchEnd: String
    ): Boolean = withContext(Dispatchers.IO) {
        val body = JSONObject()
            .put("shift_start", shiftStart)
            .put("shift_end", shiftEnd)
            .put("lunch_start", lunchStart)
            .put("lunch_end", lunchEnd)
            .toString()
        val (code, _) = request(ctx, "PATCH", "/rest/v1/stylists?id=eq.$stylistId", body)
        code in 200..299
    }

    suspend fun addStylist(ctx: Context, name: String, role: String, specialty: String): Boolean = withContext(Dispatchers.IO) {
        val id = "st-" + name.lowercase().replace(Regex("[^a-z0-9]"), "") + "-" + (System.currentTimeMillis() % 1000)
        val body = JSONObject()
            .put("id", id)
            .put("salon_id", SalonConfig.SALON_ID)
            .put("name", name)
            .put("role", role)
            .put("specialty", specialty)
            .put("active", true)
            .put("shift_start", "10:00")
            .put("shift_end", "21:00")
            .put("lunch_start", "13:30")
            .put("lunch_end", "14:15")
            .toString()
        val (code, _) = request(ctx, "POST", "/rest/v1/stylists", body, "return=minimal")
        code in 200..299
    }

    suspend fun deleteStylist(ctx: Context, stylistId: String): Boolean = withContext(Dispatchers.IO) {
        val (code, _) = request(ctx, "DELETE", "/rest/v1/stylists?id=eq.$stylistId")
        code in 200..299
    }

    suspend fun completeAndCleanupBooking(ctx: Context, bookingId: Long, autoCleanup: Boolean): Boolean = withContext(Dispatchers.IO) {
        val body = JSONObject().put("status", "Completed").toString()
        val (code, _) = request(ctx, "PATCH", "/rest/v1/bookings?id=eq.$bookingId", body)
        if (code in 200..299 && autoCleanup) {
            val payload = JSONObject().put("p_salon_id", SalonConfig.SALON_ID).toString()
            request(ctx, "POST", "/rest/v1/rpc/cleanup_completed_bookings", payload)
        }
        code in 200..299
    }

    suspend fun reassignStylistBookings(
        ctx: Context,
        fromStylistId: String,
        toStylistId: String,
        dateIso: String
    ): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val payload = JSONObject()
            .put("p_from_stylist_id", fromStylistId)
            .put("p_to_stylist_id", toStylistId)
            .put("p_booking_date", dateIso)
            .toString()
        val (code, raw) = request(ctx, "POST", "/rest/v1/rpc/reassign_stylist_bookings", payload)
        if (code !in 200..299) return@withContext false to "Error ($code)"
        val res = JSONObject(raw)
        if (res.optBoolean("ok", false)) {
            true to "Moved ${res.optInt("moved_count", 0)} booking(s) to ${res.optString("to_stylist")}"
        } else {
            false to res.optString("error", "Reassign failed")
        }
    }

    suspend fun autoCompletePastBookings(ctx: Context): Int = withContext(Dispatchers.IO) {
        val payload = JSONObject().put("p_salon_id", SalonConfig.SALON_ID).toString()
        val (code, raw) = request(ctx, "POST", "/rest/v1/rpc/auto_complete_past_bookings", payload)
        if (code in 200..299) raw.trim().toIntOrNull() ?: 0 else 0
    }

    suspend fun setAiAssistantEnabled(ctx: Context, enabled: Boolean): Boolean = withContext(Dispatchers.IO) {
        val body = JSONObject().put("ai_assistant_enabled", enabled).toString()
        val (code, _) = request(ctx, "PATCH", "/rest/v1/salons?id=eq.${SalonConfig.SALON_ID}", body)
        code in 200..299
    }

    suspend fun fetchAiAssistantEnabled(ctx: Context): Boolean = withContext(Dispatchers.IO) {
        val (code, raw) = request(ctx, "GET", "/rest/v1/salons?id=eq.${SalonConfig.SALON_ID}&select=ai_assistant_enabled")
        if (code !in 200..299) return@withContext false
        val arr = JSONArray(raw)
        if (arr.length() == 0) false else arr.getJSONObject(0).optBoolean("ai_assistant_enabled", false)
    }
}
