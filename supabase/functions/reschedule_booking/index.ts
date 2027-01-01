import { createClient } from "https://esm.sh/@supabase/supabase-js@2";

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
};

Deno.serve(async (req) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });

  try {
    const body = await req.json();
    const supabase = createClient(
      Deno.env.get("SUPABASE_URL")!,
      Deno.env.get("SUPABASE_ANON_KEY") || Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!
    );

    let bookingId = body.booking_id ? Number(body.booking_id) : 0;
    const salonId = body.salon_id || "spikes-n-curls-nashik";

    // Allow lookup by customer_phone or customer_name if booking_id is not known by caller
    if (!bookingId && (body.customer_phone || body.customer_name)) {
      let q = supabase
        .from("bookings")
        .select("id, booking_date, start_min")
        .eq("salon_id", salonId)
        .eq("status", "Confirmed")
        .order("booking_date", { ascending: true })
        .order("start_min", { ascending: true });

      if (body.customer_phone) {
        const norm = String(body.customer_phone).replace(/\D/g, "").slice(-10);
        if (norm.length === 10) q = q.eq("customer_phone", norm);
      } else if (body.customer_name) {
        q = q.ilike("customer_name", `%${String(body.customer_name).trim()}%`);
      }

      const { data: matches } = await q.limit(1);
      if (matches && matches.length > 0) {
        bookingId = matches[0].id;
      }
    }

    if (!bookingId) {
      return new Response(JSON.stringify({ ok: false, error: "Could not find an active booking for this customer." }), {
        status: 404,
        headers: { ...corsHeaders, "Content-Type": "application/json" },
      });
    }

    const { data, error } = await supabase.rpc("reschedule_booking_safe", {
      p_booking_id: bookingId,
      p_new_date: body.new_date,
      p_new_start_min: Number(body.new_start_min),
      p_new_stylist_id: body.new_stylist_id || null,
    });

    if (error) throw error;
    return new Response(JSON.stringify(data), {
      status: data?.ok ? 200 : 409,
      headers: { ...corsHeaders, "Content-Type": "application/json" },
    });
  } catch (err) {
    return new Response(JSON.stringify({ ok: false, error: String(err) }), {
      status: 500,
      headers: { ...corsHeaders, "Content-Type": "application/json" },
    });
  }
});
