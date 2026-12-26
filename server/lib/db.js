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

// Only plain ids reach the database filters. Commas, brackets and quotes could otherwise change
// the filter itself (for example to match everyone's payments and hand out a free pass).
export const DEVICE_RE = /^[A-Za-z0-9_-]{4,64}$/;
export const ACCOUNT_RE = /^[A-Za-z0-9_.@+-]{3,100}$/;

/** Payments for this device, or for this signed-in account, newest first. */
export function paymentsFor(device, account) {
  if (!DEVICE_RE.test(device)) return Promise.resolve([]);
  const acct = account && ACCOUNT_RE.test(account) ? account : null;
  const who = acct
    ? `or=(device.eq."${encodeURIComponent(device)}",account.eq."${encodeURIComponent(acct)}")`
    : `device=eq.${encodeURIComponent(device)}`;
  return rest(`payments?${who}&order=created_at.desc&limit=20`);
}

/** How many payment prompts this device started since the given time. */
export async function promptsSince(device, sinceIso) {
  if (!DEVICE_RE.test(device)) return 0;
  const rows = await rest(
    `payments?device=eq.${encodeURIComponent(device)}&created_at=gte.${encodeURIComponent(sinceIso)}&select=reference`
  );
  return rows.length;
}
