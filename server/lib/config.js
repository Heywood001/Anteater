// Settings come from Vercel environment variables, never from the code.
export const PASS_KES = Number(process.env.PASS_KES || 20);
export const PASS_HOURS = Number(process.env.PASS_HOURS || 24);

/**
 * Passes on sale. The day pass is the one Heywood set (KES 20 for 24 hours).
 * Week and month are a proposal, priced like Tulia's (KES 100 a week, KES 300 a month),
 * and can be changed or switched off with PASS_WEEK_KES / PASS_MONTH_KES (0 = not sold).
 */
export const PLANS = {
  day: { kes: PASS_KES, hours: PASS_HOURS, name: "Day pass" },
  week: { kes: Number(process.env.PASS_WEEK_KES ?? 100), hours: 7 * 24, name: "Week pass" },
  month: { kes: Number(process.env.PASS_MONTH_KES ?? 300), hours: 30 * 24, name: "Month pass" },
};
export const planFor = (id) => (PLANS[id] && PLANS[id].kes > 0 ? { id, ...PLANS[id] } : null);
/** The plan a stored payment belongs to, found from what was charged. */
export const planByAmount = (kes) => Object.entries(PLANS).find(([, p]) => p.kes > 0 && p.kes === kes)?.[0] ?? null;
export const plansOnSale = () =>
  Object.entries(PLANS).filter(([, p]) => p.kes > 0).map(([id, p]) => ({ id, kes: p.kes, hours: p.hours, name: p.name }));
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
