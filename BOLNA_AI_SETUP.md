# Spikes & Curls — Bolna.ai Voice AI Call Assistant Setup Guide

Your Supabase backend (`yxwnwyzzfxaqoitfbmeo`) is ready for **Bolna.ai** (Marathi / Hindi / Hinglish / English Voice AI Receptionist) with an **Owner ON/OFF toggle** directly inside the Android App (`⚙` tab -> **AI Call Assistant**).

## 1. How the Owner ON/OFF Control Works
- **AI Call Assistant = ON:** `salons.ai_assistant_enabled` is `true` in Supabase. Bolna.ai can check free slots and book/cancel/reschedule calls automatically.
- **AI Call Assistant = OFF:** `salons.ai_assistant_enabled` is `false`. The `create_booking` Edge Function returns `403 ai_paused` for `voice_ai` calls, while your manual Android Call Popup & Website keep working normally.

## 2. Deploy the 5 AI Edge Functions (One-Time Command)
Run in `Booking Automation/`:
```bash
npx supabase login
npx supabase link --project-ref yxwnwyzzfxaqoitfbmeo
npx supabase functions deploy check_availability --no-verify-jwt
npx supabase functions deploy create_booking --no-verify-jwt
npx supabase functions deploy cancel_booking --no-verify-jwt
npx supabase functions deploy reschedule_booking --no-verify-jwt
npx supabase functions deploy edit_booking_service --no-verify-jwt
```

## 3. Bolna.ai Agent Configuration (Free Trial Credits)
1. Sign in to [app.bolna.ai](https://app.bolna.ai) -> **Create Agent** (`Spikes & Curls Receptionist`).
2. **System Prompt (Copy-Paste):**
   > You are the polite, friendly receptionist for **Spikes & Curls Unisex Hair Salon**, Canada Corner, Nashik (Open 10 AM – 9 PM, all 7 days). Speak naturally in Hinglish, Marathi, or English matching the caller. Always ask for the caller's name, service, preferred stylist (Darshan More, Hema, Joy, Aarti), date, and time. Use `check_availability` before confirming any slot, and use `create_booking` / `reschedule_booking` / `cancel_booking` to update the live salon schedule.
3. **Custom Tools (Add these 4 HTTP Tool URLs in Bolna.ai):**
   - `check_availability`: `POST https://yxwnwyzzfxaqoitfbmeo.supabase.co/functions/v1/check_availability`
   - `create_booking`: `POST https://yxwnwyzzfxaqoitfbmeo.supabase.co/functions/v1/create_booking`
   - `reschedule_booking`: `POST https://yxwnwyzzfxaqoitfbmeo.supabase.co/functions/v1/reschedule_booking`
   - `cancel_booking`: `POST https://yxwnwyzzfxaqoitfbmeo.supabase.co/functions/v1/cancel_booking`
4. Test directly inside Bolna.ai's **Web Call / Test Agent** button using free trial tokens — every booking/cancel/reschedule will appear live in your Android App & Website!
