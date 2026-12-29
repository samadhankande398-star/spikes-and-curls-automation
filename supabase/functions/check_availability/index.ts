import { createClient } from "https://esm.sh/@supabase/supabase-js@2";

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
};

function toMins(hhmm: string): number {
  const [h, m] = hhmm.split(":").map(Number);
  return h * 60 + m;
}

function minsTo12h(m: number): string {
  const h24 = Math.floor(m / 60) % 24;
  const mins = m % 60;
  const ampm = h24 >= 12 ? "PM" : "AM";
  const h12 = h24 % 12 === 0 ? 12 : h24 % 12;
  return `${String(h12).padStart(2, "0")}:${String(mins).padStart(2, "0")} ${ampm}`;
}

Deno.serve(async (req) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });

  try {
    const body = req.method === "GET"
      ? Object.fromEntries(new URL(req.url).searchParams.entries())
      : await req.json();

    const salonId = body.salon_id || "spikes-n-curls-nashik";
    const date = body.date;
    const stylistId = body.stylist_id;
    const durationMin = Number(body.duration_minutes || 30);

    if (!date) {
      return new Response(JSON.stringify({ ok: false, error: "date (YYYY-MM-DD) is required" }), {
        status: 400,
        headers: { ...corsHeaders, "Content-Type": "application/json" },
      });
    }

    const supabase = createClient(
      Deno.env.get("SUPABASE_URL")!,
      Deno.env.get("SUPABASE_ANON_KEY") || Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!
    );

    const [{ data: salon }, { data: stylists }, { data: bookings }] = await Promise.all([
      supabase.from("salons").select("*").eq("id", salonId).single(),
      supabase.from("stylists").select("*").eq("salon_id", salonId).eq("active", true),
      supabase.from("bookings").select("*").eq("salon_id", salonId).eq("booking_date", date).eq("status", "Confirmed"),
    ]);

    if (!salon) {
      return new Response(JSON.stringify({ ok: false, error: "Salon not found" }), {
        status: 404,
        headers: { ...corsHeaders, "Content-Type": "application/json" },
      });
    }

    const dayOfWeek = new Date(`${date}T00:00:00`).getDay();
    if (salon.closed_day !== null && salon.closed_day === dayOfWeek) {
      return new Response(JSON.stringify({ ok: true, closed: true, slots: [] }), {
        headers: { ...corsHeaders, "Content-Type": "application/json" },
      });
    }

    const buffer = salon.buffer_minutes ?? 5;
    const step = durationMin <= 20 ? 20 : 30;
    const availableStylists = (stylists || []).filter((s) =>
      (!stylistId || s.id === stylistId) && s.leave_date !== date
    );

    const resultStylists = availableStylists.map((st) => {
      const shiftStart = toMins(st.shift_start || "10:00");
      const shiftEnd = toMins(st.shift_end || "21:00");
      const lunchStart = toMins(st.lunch_start || "13:30");
      const lunchEnd = toMins(st.lunch_end || "14:15");
      const stBookings = (bookings || []).filter((b) => b.stylist_id === st.id);

      const slots = [];
      for (let start = shiftStart; start + durationMin <= shiftEnd; start += step) {
        const end = start + durationMin + buffer;
        const hitsLunch = !(end <= lunchStart || start >= lunchEnd);
        if (hitsLunch) continue;

        const conflict = stBookings.find((b) => !(b.end_min <= start || b.start_min >= end));
        slots.push({
          start_min: start,
          time_12: minsTo12h(start),
          free: !conflict,
          booking_id: conflict ? conflict.id : null,
        });
      }

      return { stylist_id: st.id, stylist_name: st.name, slots };
    });

    return new Response(JSON.stringify({ ok: true, closed: false, date, stylists: resultStylists }), {
      headers: { ...corsHeaders, "Content-Type": "application/json" },
    });
  } catch (err) {
    return new Response(JSON.stringify({ ok: false, error: String(err) }), {
      status: 500,
      headers: { ...corsHeaders, "Content-Type": "application/json" },
    });
  }
});
