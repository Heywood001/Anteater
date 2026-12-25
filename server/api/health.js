// GET /api/health  ->  says whether the server is up and which settings are still missing.
import { json, plansOnSale, preflight, PAYSTACK_SECRET, SUPABASE_URL, SUPABASE_KEY } from "../lib/config.js";

export const OPTIONS = preflight;

export function GET() {
  return json({
    ok: true,
    // The app only stops people at 5 free downloads once this is true, so nobody is stuck unable to pay.
    paymentsReady: PAYSTACK_SECRET.startsWith("sk_live_") && Boolean(SUPABASE_URL && SUPABASE_KEY),
    paystackKey: PAYSTACK_SECRET ? (PAYSTACK_SECRET.startsWith("sk_live_") ? "live" : "test") : "missing",
    database: SUPABASE_URL && SUPABASE_KEY ? "set" : "missing",
    plans: plansOnSale(),
  });
}
