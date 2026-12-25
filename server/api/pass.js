// GET /api/pass?device=...&account=...  ->  {passUntil}  (milliseconds, 0 if none)
// Also settles payments still marked pending, in case Paystack's webhook is slow.
import { json, preflight } from "../lib/config.js";

export const OPTIONS = preflight;
import { paymentsFor } from "../lib/db.js";
import { settle } from "../lib/pass.js";

export async function GET(request) {
  const q = new URL(request.url).searchParams;
  const device = q.get("device") || "";
  const account = q.get("account") || null;
  if (!/^[A-Za-z0-9_-]{4,64}$/.test(device)) return json({ error: "Missing device." }, 400);

  let rows = await paymentsFor(device, account);
  const latest = () => Math.max(0, ...rows.filter((r) => r.pass_until).map((r) => Date.parse(r.pass_until)));
  const tenMinutes = 10 * 60 * 1000;
  for (const r of rows) {
    if (r.status === "pending" && Date.now() - Date.parse(r.created_at) < tenMinutes) {
      try {
        const done = await settle(r.reference, latest());
        if (done) rows = rows.map((x) => (x.reference === done.reference ? done : x));
      } catch { /* try again on the next check */ }
    }
  }
  return json({ passUntil: latest() });
}
