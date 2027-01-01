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
      Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!
    );

    const salonId = body.salon_id || "spikes-n-curls-nashik";
    const source = body.source || "voice_ai";
    const rawName = String(body.customer_name || "").trim();
    const invalidNames = ["customer", "guest", "user", "caller", "unknown", "test"];

    if (!rawName || invalidNames.includes(rawName.toLowerCase())) {
      return new Response(
        JSON.stringify({ ok: false, error: "Please ask the caller for their actual name (do not pass 'Customer' or 'Guest')." }),
        { status: 400, headers: { ...corsHeaders, "Content-Type": "application/json" } }
      );
    }

    // Respect owner's AI Call Assistant ON/OFF toggle for voice_ai requests
    if (source === "voice_ai") {
      const { data: salonRow } = await supabase
        .from("salons")
        .select("ai_assistant_enabled")
        .eq("id", salonId)
        .single();
      if (salonRow && salonRow.ai_assistant_enabled === false) {
        return new Response(
          JSON.stringify({ ok: false, ai_paused: true, error: "AI Call Assistant is currently turned OFF by the salon owner." }),
          { status: 403, headers: { ...corsHeaders, "Content-Type": "application/json" } }
        );
      }
    }

    const { data, error } = await supabase.rpc("create_booking_safe", {
      p_salon_id: salonId,
      p_booking_date: body.booking_date,
      p_start_min: Number(body.start_min),
      p_duration_min: Number(body.duration_minutes || 30),
      p_customer_name: body.customer_name,
      p_customer_phone: body.customer_phone,
      p_services_list: body.services_list || [],
      p_stylist_id: body.stylist_id,
      p_source: source,
      p_notes: body.notes || null,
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
