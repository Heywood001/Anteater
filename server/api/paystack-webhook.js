// POST /api/paystack-webhook  (set this address in the Paystack dashboard)
import { json } from "../lib/config.js";
import { getPayment, paymentsFor } from "../lib/db.js";
import { signatureOk } from "../lib/paystack.js";
import { settle } from "../lib/pass.js";

export async function POST(request) {
  const raw = await request.text();
  if (!signatureOk(raw, request.headers.get("x-paystack-signature"))) {
    return json({ error: "Bad signature" }, 401);
  }
  const event = JSON.parse(raw);
  if (event.event === "charge.success" && event.data?.reference) {
    const row = await getPayment(event.data.reference);
    if (row) {
      const others = await paymentsFor(row.device, row.account);
      const latest = Math.max(0, ...others.filter((r) => r.pass_until).map((r) => Date.parse(r.pass_until)));
      // settle() checks the payment again with Paystack before giving the pass.
      await settle(row.reference, latest);
    }
  }
  return json({ ok: true });
}
