import { PLANS, planByAmount } from "./config.js";
import { getPayment, updatePayment } from "./db.js";
import { verify } from "./paystack.js";

/**
 * Marks a payment paid after checking it with Paystack, and gives it a pass window.
 * A pass bought while another is still running starts when the old one ends.
 * Safe to call twice for the same payment.
 */
export async function settle(reference, latestPassUntil = 0) {
  const row = await getPayment(reference);
  if (!row || row.status === "paid") return row;
  const tx = await verify(reference);
  if (tx.status !== "success") {
    if (["failed", "abandoned", "reversed"].includes(tx.status)) {
      await updatePayment(reference, { status: tx.status });
    }
    return row;
  }
  // Paid amount must match what this payment was started for, and a plan that is on sale.
  const planId = planByAmount(row.amount_kes);
  if (tx.currency !== "KES" || !planId || tx.amount !== row.amount_kes * 100) {
    await updatePayment(reference, { status: "wrong_amount" });
    return row;
  }
  const start = Math.max(Date.now(), latestPassUntil);
  const passUntil = new Date(start + PLANS[planId].hours * 3600 * 1000).toISOString();
  const [updated] = await updatePayment(reference, { status: "paid", pass_until: passUntil });
  return updated;
}
