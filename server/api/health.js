// GET /api/health  ->  says whether the server is up and which settings are still missing.
import { json, PAYSTACK_SECRET, SUPABASE_URL, SUPABASE_KEY } from "../lib/config.js";

export function GET() {
  return json({
    ok: true,
    paystackKey: PAYSTACK_SECRET ? (PAYSTACK_SECRET.startsWith("sk_live_") ? "live" : "test") : "missing",
    database: SUPABASE_URL && SUPABASE_KEY ? "set" : "missing",
  });
}
