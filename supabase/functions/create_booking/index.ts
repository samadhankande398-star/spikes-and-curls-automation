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

    const { data, error } = await supabase.rpc("create_booking_safe", {
      p_salon_id: body.salon_id || "spikes-n-curls-nashik",
      p_booking_date: body.booking_date,
      p_start_min: Number(body.start_min),
      p_duration_min: Number(body.duration_minutes || 30),
      p_customer_name: body.customer_name,
      p_customer_phone: body.customer_phone,
      p_services_list: body.services_list || [],
      p_stylist_id: body.stylist_id,
      p_source: body.source || "voice_ai",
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
