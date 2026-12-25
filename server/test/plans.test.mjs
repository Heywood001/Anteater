import { test } from "node:test";
import assert from "node:assert/strict";

process.env.SUPABASE_URL = "https://db.example";
process.env.SUPABASE_SERVICE_ROLE_KEY = "sb_secret_test";
process.env.PAYSTACK_SECRET_KEY = "sk_test_x";

let row, tx, patched;
globalThis.fetch = async (url, init = {}) => {
  url = String(url);
  if (url.includes("api.paystack.co")) return new Response(JSON.stringify({ status: true, data: tx }));
  if (init.method === "PATCH") { patched = JSON.parse(init.body); return new Response(JSON.stringify([{ ...row, ...patched }])); }
  return new Response(JSON.stringify([row]));
};
const { settle } = await import("../lib/pass.js");
const { planFor, plansOnSale } = await import("../lib/config.js");

const hoursGiven = () => (Date.parse(patched.pass_until) - Date.now()) / 3600e3;

test("day, week and month are on sale at 20, 100 and 300", () => {
  assert.deepEqual(plansOnSale().map((p) => [p.id, p.kes]), [["day", 20], ["week", 100], ["month", 300]]);
  assert.equal(planFor("year"), null);
});

test("a paid week pass gives 7 days", async () => {
  row = { reference: "r1", status: "pending", amount_kes: 100 }; tx = { status: "success", currency: "KES", amount: 10000 };
  await settle("r1", 0);
  assert.equal(patched.status, "paid");
  assert.ok(Math.abs(hoursGiven() - 168) < 0.1);
});

test("a day pass still gives 24 hours", async () => {
  row = { reference: "r2", status: "pending", amount_kes: 20 }; tx = { status: "success", currency: "KES", amount: 2000 };
  await settle("r2", 0);
  assert.ok(Math.abs(hoursGiven() - 24) < 0.1);
});

test("paying less than the plan's price gives nothing", async () => {
  row = { reference: "r3", status: "pending", amount_kes: 300 }; tx = { status: "success", currency: "KES", amount: 2000 };
  await settle("r3", 0);
  assert.equal(patched.status, "wrong_amount");
});

test("a new pass starts when the running one ends", async () => {
  const later = Date.now() + 10 * 3600e3;
  row = { reference: "r4", status: "pending", amount_kes: 20 }; tx = { status: "success", currency: "KES", amount: 2000 };
  await settle("r4", later);
  assert.ok(Math.abs(hoursGiven() - 34) < 0.1);
});
