// Tiny Supabase REST client: one table, "payments" (see schema.sql).
import { SUPABASE_URL, SUPABASE_KEY } from "./config.js";

async function rest(path, init = {}) {
  const res = await fetch(`${SUPABASE_URL}/rest/v1/${path}`, {
    ...init,
    headers: {
      apikey: SUPABASE_KEY,
      // Older Supabase keys are JWTs and also go in Authorization; newer sb_secret_ keys go only in apikey.
      ...(SUPABASE_KEY.startsWith("eyJ") ? { authorization: `Bearer ${SUPABASE_KEY}` } : {}),
      "content-type": "application/json",
      prefer: "return=representation",
      ...(init.headers || {}),
    },
  });
  if (!res.ok) throw new Error(`Database error ${res.status}: ${await res.text()}`);
  const text = await res.text();
  return text ? JSON.parse(text) : [];
}

export const addPayment = (row) =>
  rest("payments", { method: "POST", body: JSON.stringify(row) });

export const getPayment = (reference) =>
  rest(`payments?reference=eq.${encodeURIComponent(reference)}&limit=1`).then((r) => r[0]);

export const updatePayment = (reference, fields) =>
  rest(`payments?reference=eq.${encodeURIComponent(reference)}`, {
    method: "PATCH",
    body: JSON.stringify(fields),
  });

/** Payments for this device, or for this signed-in account, newest first. */
export function paymentsFor(device, account) {
  const who = account
    ? `or=(device.eq.${encodeURIComponent(device)},account.eq.${encodeURIComponent(account)})`
    : `device=eq.${encodeURIComponent(device)}`;
  return rest(`payments?${who}&order=created_at.desc&limit=20`);
}
