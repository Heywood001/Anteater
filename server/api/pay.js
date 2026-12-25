// POST /api/pay  {phone, device, account?}  ->  {paymentId}
// Sends the KES 20 M-Pesa prompt to the customer's phone through Paystack.
import crypto from "node:crypto";
import { PASS_KES, json, preflight } from "../lib/config.js";

export const OPTIONS = preflight;
import { addPayment } from "../lib/db.js";
import { chargeMpesa, normalisePhone } from "../lib/paystack.js";

export async function POST(request) {
  let body;
  try { body = await request.json(); } catch { return json({ error: "Bad request" }, 400); }
  const phone = normalisePhone(body.phone);
  const device = String(body.device || "").slice(0, 64);
  const account = body.account ? String(body.account).slice(0, 200) : null;
  if (!phone) return json({ error: "That is not a Safaricom number." }, 400);
  if (!/^[A-Za-z0-9_-]{4,64}$/.test(device)) return json({ error: "Missing device." }, 400);

  const reference = `ant_${Date.now()}_${crypto.randomBytes(4).toString("hex")}`;
  // The phone number is not stored: Paystack keeps it with the payment.
  await addPayment({ reference, device, account, amount_kes: PASS_KES, status: "pending" });
  try {
    await chargeMpesa({ phone, kes: PASS_KES, reference, metadata: { device, account } });
  } catch (e) {
    return json({ error: e.message }, 502);
  }
  return json({ paymentId: reference });
}
