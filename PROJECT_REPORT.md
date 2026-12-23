# Spikes & Curls — Real-Time Salon Booking Automation Report

This folder (`Booking Automation/`) contains the complete **Supabase backend + AI-ready Edge Functions + Custom Branded Android Call Overlay App** for **Spikes & Curls Unisex Hair Salon (Canada Corner, Nashik)**, connected live to the Spikes & Curls website.

---

## 1. What Was Built

### A. Supabase Real-Time Database (`supabase/`)
- **`supabase/schema.sql`**: Multi-salon ready PostgreSQL schema (`salons`, `services`, `stylists`, `bookings`) with:
  - Sequential booking IDs (`1, 2, 3...`), 12-hour `AM/PM` time formatting (`mins_to_12h`), and normalized 10-digit phone numbers.
  - Atomic double-booking protection via PostgreSQL RPCs: `create_booking_safe`, `reschedule_booking_safe`, `edit_booking_services_safe`.
  - Daily stylist lunch break (`lunch_start` / `lunch_end`) and 1-day emergency leave (`leave_date`).
  - Supabase Realtime enabled on `bookings`, `stylists`, and `services`.
- **`supabase/seed.sql`**: Pre-populated with Spikes & Curls' real profile (`10:00 AM – 9:00 PM` Mon–Sun), 4 stylists (`Darshan More`, `Hema`, `Joy`, `Aarti`), and all **92 verified services & prices**.
- **`supabase/functions/`**: 5 AI-ready Edge Functions (`check_availability`, `create_booking`, `cancel_booking`, `reschedule_booking`, `edit_booking_service`) ready for **Bolna.ai** & **Meta WhatsApp Cloud API** integration in Phase 2.

### B. Connected Spikes & Curls Website (`../`)
- **`assets/js/supabase-client.js`** + **`assets/js/data.js`** + **`assets/js/main.js`**:
  - `booking.html` now includes a **Service Department Filter** (for 92 services) and a live **Green (Free) / Red (Booked)** slot grid that hides lunch breaks and stylists on leave.
  - `bookings-sheet.html` syncs live with Supabase Realtime so bookings from the Android Call App and Website appear instantly on all screens.

### C. Custom Branded Android Call Overlay App (`android-app/`)
- **Multi-DPI Launcher Icons (`mipmap-mdpi` to `xxxhdpi`)**: Generated from `logo-clean.png` on `#111214` charcoal background.
- **Lock-Screen Support (`LockScreenBookingActivity.kt` + `CallReceiver.kt`)**: Detects `KeyguardManager.isKeyguardLocked` and opens a high-priority lock-screen popup + full-screen notification even when the phone is locked.
- **2-Step Draggable Overlay (`OverlayPopupService.kt` + `BookingPopupController.kt`)**:
  - Step 1: `Private Call` (dismisses) vs `Customer Booking` (expands).
  - Returning customer detection by normalized 10-digit phone number.
  - Department filter chips + search box for fast selection across 92 services.
  - 7-day date strip, Red/Green 3-column pill slot grid, and inline Red slot actions (`Cancel`, `Reschedule`, `Edit/Add Service`).
  - `Size: S / M / L` (`36% / 50% / 70%`) + draggable dark top bar.
- **Owner 3-Tab Hub (`MainActivity.kt`)**:
  1. **Bookings:** 7-day live schedule with 1-tap Cancel & Reschedule.
  2. **Staff Dashboard:** Add new staff, edit shift/lunch timings, toggle active, and 1-tap **`Mark Leave Today`** (with conflict warning if bookings exist).
  3. **Permissions & Settings:** 1-tap Overlay, Phone/CallLog/Notifications, **`Set Battery: Unrestricted`**, plus `Supabase URL`, `Anon Key`, and `TEST_PHONE`.
- **Cloud APK Build (`.github/workflows/build-apk.yml`)**: Automatically builds `app-debug.apk` on GitHub Actions.

---

## 2. Step-by-Step Setup Guide (5 Minutes)

### Step 1: Create Free Supabase Project & Run SQL
1. Go to [supabase.com](https://supabase.com) -> **New Project** (e.g. `spikes-and-curls`).
2. Open **SQL Editor -> New Query**, paste **`supabase/schema.sql`** and click **Run**.
3. Open another **New Query**, replace `'9800000000'` in **`supabase/seed.sql`** with your `TEST_PHONE`, paste, and click **Run**.
4. Go to **Project Settings -> API** and copy:
   - **Project URL** (`https://xxxx.supabase.co`)
   - **`anon` public key**

### Step 2: Connect the Website
1. Open `SpikesnCurls/assets/js/data.js` and paste your `url` and `anonKey` into `supabase: { url: "...", anonKey: "..." }`.

### Step 3: Build & Install the Android APK via GitHub Actions
1. Push the `Booking Automation/` folder to a GitHub repository (with `.github/workflows/build-apk.yml` at the repo root).
2. Open **GitHub -> Actions -> Build Spikes & Curls Android APK -> Run workflow** (or push to `main`).
3. Download **`SpikesAndCurls-Booking-APK`** artifact -> install `app-debug.apk` on your Android phone.
4. Open the app -> **Permissions** tab -> enable all 3 permission rows (including **Battery: Unrestricted**), paste your `Supabase URL`, `Anon Key`, and `TEST_PHONE`, tap **Save Settings**, and tap **Test Call**!
