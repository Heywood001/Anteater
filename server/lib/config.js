// Settings come from Vercel environment variables, never from the code.
export const PASS_KES = Number(process.env.PASS_KES || 20);
export const PASS_HOURS = Number(process.env.PASS_HOURS || 24);
export const PAYSTACK_SECRET = process.env.PAYSTACK_SECRET_KEY || "";
export const SUPABASE_URL = (process.env.SUPABASE_URL || "").replace(/\/$/, "");
export const SUPABASE_KEY = process.env.SUPABASE_SERVICE_ROLE_KEY || "";

export function json(data, status = 200) {
  return new Response(JSON.stringify(data), {
    status,
    headers: { "content-type": "application/json" },
  });
}
