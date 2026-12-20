// Settings come from Vercel environment variables, never from the code.
export const PASS_KES = Number(process.env.PASS_KES || 20);
export const PASS_HOURS = Number(process.env.PASS_HOURS || 24);
export const PAYSTACK_SECRET = process.env.PAYSTACK_SECRET_KEY || "";
export const SUPABASE_URL = (process.env.SUPABASE_URL || "").replace(/\/$/, "");
export const SUPABASE_KEY = process.env.SUPABASE_SERVICE_ROLE_KEY || "";

// The Anteater website (on another address) calls /api/pay and /api/pass from the browser.
export const CORS = {
  "access-control-allow-origin": "*",
  "access-control-allow-methods": "GET, POST, OPTIONS",
  "access-control-allow-headers": "content-type",
  "access-control-max-age": "86400",
};

export function json(data, status = 200) {
  return new Response(JSON.stringify(data), {
    status,
    headers: { "content-type": "application/json", "cache-control": "no-store", ...CORS },
  });
}

/** Answer for the browser's pre-flight check before a POST from the website. */
export function preflight() {
  return new Response(null, { status: 204, headers: CORS });
}
