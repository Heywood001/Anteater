// Run with: node --test server/test/*.test.mjs
import { test } from "node:test";
import assert from "node:assert/strict";

process.env.SUPABASE_URL = "https://db.example";
process.env.SUPABASE_SERVICE_ROLE_KEY = "sb_secret_test";
const seen = [];
globalThis.fetch = async (url) => { seen.push(String(url)); return new Response("[]", { status: 200 }); };
const { paymentsFor, promptsSince } = await import("../lib/db.js");

test("a normal device id is looked up by itself", async () => {
  seen.length = 0;
  await paymentsFor("abc123def456", null);
  assert.match(seen[0], /payments\?device=eq\.abc123def456&order=created_at\.desc/);
});

test("an account with filter characters is ignored, so it can't match everyone's payments", async () => {
  seen.length = 0;
  await paymentsFor("abc123def456", "x,device.neq.zzz");
  assert.ok(!seen[0].includes("or="), seen[0]);
  assert.ok(!seen[0].includes("neq"), seen[0]);
});

test("a bad device id never reaches the database", async () => {
  seen.length = 0;
  assert.deepEqual(await paymentsFor("a),status.eq.paid", null), []);
  assert.equal(await promptsSince("a,b", new Date().toISOString()), 0);
  assert.equal(seen.length, 0);
});

test("a plain account is quoted inside the or filter", async () => {
  seen.length = 0;
  await paymentsFor("abc123def456", "heywood@example.com");
  assert.match(seen[0], /or=\(device\.eq\."abc123def456",account\.eq\."heywood%40example\.com"\)/);
});
