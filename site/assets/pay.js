// Day pass page: the app opens it as pay.html?device=...; pays KES 20 by M-Pesa through the payments server.
(() => {
  const box = document.getElementById("paybox");
  if (!box) return;
  const api = box.dataset.api.replace(/\/$/, "");
  const $ = (id) => document.getElementById(id);
  const state = $("pay-state"), form = $("pay-form"), note = $("pay-note"), back = $("pay-back");
  const q = new URLSearchParams(location.search);
  const device = q.get("device") || "";
  const fromApp = /^[A-Za-z0-9_-]{4,64}$/.test(device);
  // Opens the Anteater app again on Android.
  back.href = "intent://open#Intent;scheme=anteater;package=com.atlasllc.anteater;end";

  const getJSON = async (path, opts) => {
    const r = await fetch(api + path, Object.assign({ cache: "no-store" }, opts || {}));
    const j = await r.json().catch(() => ({}));
    if (!r.ok) throw new Error(j.error || "The payments server didn't answer.");
    return j;
  };
  const plansBox = $("pay-plans");
  let plans = [{ id: "day", kes: 20, hours: 24, name: "Day pass" }];
  let chosen = q.get("plan") || "day";
  const perDay = (p) => Math.round(p.kes / (p.hours / 24));
  const drawPlans = () => {
    plansBox.innerHTML = "";
    if (!plans.some((p) => p.id === chosen)) chosen = plans[0].id;
    plans.forEach((p) => {
      const b = document.createElement("button");
      b.type = "button";
      b.className = "plan-opt" + (p.id === chosen ? " on" : "");
      b.setAttribute("role", "radio");
      b.setAttribute("aria-checked", p.id === chosen ? "true" : "false");
      const days = p.hours / 24;
      b.innerHTML = "<b>" + p.name + "</b><span>KES " + p.kes + "</span><small>" +
        (days <= 1 ? "24 hours" : days + " days, about KES " + perDay(p) + " a day") + "</small>";
      b.addEventListener("click", () => { chosen = p.id; drawPlans(); });
      plansBox.appendChild(b);
    });
    const p = plans.find((x) => x.id === chosen);
    $("pay-go").textContent = "Pay KES " + p.kes;
  };
  const until = (ms) => new Date(ms).toLocaleString([], { weekday: "short", hour: "2-digit", minute: "2-digit" });
  const passOn = async () => {
    const j = await getJSON("/api/pass?device=" + encodeURIComponent(device));
    return j.passUntil > Date.now() ? j.passUntil : 0;
  };
  const showPass = (ms) => {
    state.innerHTML = "<b>Your pass is on</b> until " + until(ms) + ". Unlimited downloads in the app.";
    form.hidden = true;
    back.hidden = false;
  };

  const start = async () => {
    if (!fromApp) {
      state.innerHTML = 'Open this page from the Anteater app: tap <b>Day pass</b> there, so the pass goes to your phone. ' +
        'No app yet? <a href="index.html#get">Get Anteater</a>.';
      return;
    }
    try {
      const h = await getJSON("/api/health");
      if (!h.paymentsReady) {
        state.innerHTML = "<b>M-Pesa payments open soon.</b> Until then, every download in the Anteater app is free.";
        back.hidden = false;
        return;
      }
      if (Array.isArray(h.plans) && h.plans.length) plans = h.plans;
      const ms = await passOn();
      if (ms) return showPass(ms);
      state.textContent = "Choose a pass for unlimited downloads on this phone.";
      drawPlans();
      form.hidden = false;
    } catch (e) {
      state.textContent = "Payments can't be reached right now. Try again in a minute.";
    }
  };

  form.addEventListener("submit", async (e) => {
    e.preventDefault();
    const phone = $("pay-phone").value.replace(/\D/g, "");
    if (!/^(?:254|0)?[17]\d{8}$/.test(phone)) { note.textContent = "That doesn't look like a Safaricom number."; return; }
    const go = $("pay-go");
    go.disabled = true;
    note.textContent = "Sending the M-Pesa prompt…";
    try {
      await getJSON("/api/pay", { method: "POST", headers: { "content-type": "application/json" },
        body: JSON.stringify({ phone, device, plan: chosen }) });
      note.textContent = "Check your phone and enter your M-Pesa PIN.";
      for (let i = 0; i < 24; i++) {
        await new Promise((r) => setTimeout(r, 5000));
        const ms = await passOn().catch(() => 0);
        if (ms) { note.textContent = "Paid. Thank you!"; return showPass(ms); }
      }
      note.textContent = "No payment came through yet. If you paid, go back to the app; it checks again by itself.";
      back.hidden = false;
    } catch (err) {
      note.textContent = "The payment could not start. " + err.message;
    }
    go.disabled = false;
  });

  start();
})();
