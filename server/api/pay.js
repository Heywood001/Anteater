// POST /api/pay  {phone, device, account?}  ->  {paymentId}
// Sends the KES 20 M-Pesa prompt to the customer's phone through Paystack.
import crypto from "node:crypto";
import { json, planFor, preflight } from "../lib/config.js";

export const OPTIONS = preflight;
import { addPayment, promptsSince, ACCOUNT_RE } from "../lib/db.js";
import { chargeMpesa, normalisePhone } from "../lib/paystack.js";

// Last prompt time per number, kept in this server copy's memory only (numbers are never stored).
const lastPrompt = new Map();
function phoneBusy(phone) {
  const now = Date.now();
  for (const [k, t] of lastPrompt) if (now - t > 60_000) lastPrompt.delete(k);
  if (lastPrompt.has(phone)) return true;
  lastPrompt.set(phone, now);
  return false;
}

export async function POST(request) {
  let body;
  try { body = await request.json(); } catch { return json({ error: "Bad request" }, 400); }
  const phone = normalisePhone(body.phone);
  const device = String(body.device || "").slice(0, 64);
  const account = body.account && ACCOUNT_RE.test(String(body.account)) ? String(body.account) : null;
  if (!phone) return json({ error: "That is not a Safaricom number." }, 400);
  if (!/^[A-Za-z0-9_-]{4,64}$/.test(device)) return json({ error: "Missing device." }, 400);
  // The price always comes from the server, never from what the phone or page sends.
  const plan = planFor(body.plan || "day");
  if (!plan) return json({ error: "That pass isn't on sale." }, 400);

  // At most 3 M-Pesa prompts per phone app in 10 minutes, so nobody can flood a number with prompts.
  const tenMinutesAgo = new Date(Date.now() - 10 * 60 * 1000).toISOString();
  if ((await promptsSince(device, tenMinutesAgo)) >= 3) {
    return json({ error: "Too many tries. Wait a few minutes, then try again." }, 429);
  }
  // The same number can't be sent prompts from many devices at once either (this server copy only).
  if (phoneBusy(phone)) return json({ error: "A prompt was just sent to that number. Check the phone, or wait a minute." }, 429);

  const reference = `ant_${Date.now()}_${crypto.randomBytes(4).toString("hex")}`;
  // The phone number is not stored: Paystack keeps it with the payment.
  await addPayment({ reference, device, account, amount_kes: plan.kes, status: "pending" });
  try {
    await chargeMpesa({ phone, kes: plan.kes, reference, metadata: { device, account, plan: plan.id } });
  } catch (e) {
    return json({ error: e.message }, 502);
  }
  return json({ paymentId: reference, plan: plan.id, kes: plan.kes });
}
