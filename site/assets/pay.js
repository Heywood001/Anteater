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
  const until = (ms) => new Date(ms).toLocaleString([], { weekday: "short", hour: "2-digit", minute: "2-digit" });
  const passOn = async () => {
    const j = await getJSON("/api/pass?device=" + encodeURIComponent(device));
    return j.passUntil > Date.now() ? j.passUntil : 0;
  };
  const showPass = (ms) => {
    state.innerHTML = "<b>Your day pass is on</b> until " + until(ms) + ". Unlimited downloads in the app.";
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
      const ms = await passOn();
      if (ms) return showPass(ms);
      state.textContent = "Pay KES 20 for 24 hours of unlimited downloads on this phone.";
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
        body: JSON.stringify({ phone, device, amount: 20 }) });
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
