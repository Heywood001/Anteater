import crypto from "node:crypto";
import { PAYSTACK_SECRET } from "./config.js";

async function call(path, body) {
  const res = await fetch(`https://api.paystack.co${path}`, {
    method: body ? "POST" : "GET",
    headers: {
      authorization: `Bearer ${PAYSTACK_SECRET}`,
      "content-type": "application/json",
    },
    body: body ? JSON.stringify(body) : undefined,
  });
  const data = await res.json().catch(() => ({}));
  if (!res.ok || data.status === false) throw new Error(data.message || `Paystack error ${res.status}`);
  return data.data;
}

/** Sends an M-Pesa prompt (STK push) to the phone. Amount is in shillings. */
export function chargeMpesa({ phone, kes, reference, metadata }) {
  return call("/charge", {
    // Paystack needs an email; customers don't give one, so each device gets a stand-in.
    email: `${metadata.device}@anteater.app`,
    amount: kes * 100, // Paystack counts in cents
    currency: "KES",
    reference,
    metadata,
    mobile_money: { phone, provider: "mpesa" },
  });
}

export const verify = (reference) => call(`/transaction/verify/${encodeURIComponent(reference)}`);

/** True if the webhook really came from Paystack. */
export function signatureOk(rawBody, signature) {
  if (!signature || !PAYSTACK_SECRET) return false;
  const expected = crypto.createHmac("sha512", PAYSTACK_SECRET).update(rawBody).digest("hex");
  const a = Buffer.from(expected);
  const b = Buffer.from(String(signature));
  return a.length === b.length && crypto.timingSafeEqual(a, b);
}

/** Kenyan number in the form Paystack wants: +2547XXXXXXXX or +2541XXXXXXXX. */
export function normalisePhone(input) {
  const d = String(input || "").replace(/\D/g, "");
  const m = d.match(/^(?:254|0)?([17]\d{8})$/);
  return m ? `+254${m[1]}` : null;
}
