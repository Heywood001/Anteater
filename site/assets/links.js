// Anteater download bar: an IDM-style downloader that runs in the browser.
// Big files come in 6 parts at once, each in 2 MB pieces kept in the browser's own
// storage, so a download can pause, survive a closed tab and resume where it stopped.
// It works for links whose server lets other websites fetch the file (CORS). Links
// that don't get "Open link" and a QR code to send them to a phone.
{
  const $ = (id) => document.getElementById(id);
  const list = $("dlbar-list"), count = $("dlbar-count");
  if (!list) throw new Error("no download bar");
  const PARTS = 6, PIECE = 2 * 1024 * 1024, MIN_SPLIT = 4 * 1024 * 1024;
  const MAX_ACTIVE = 2;   // files downloading at once; the rest wait in the queue, like IDM
  const RETRIES = 4;      // tries per piece before giving up, with growing waits
  const FREE_SAVES = 5, ENFORCE_LIMIT = false; // see torrent.js: counts only until the day pass is on sale
  const saves = { get: () => { try { return +localStorage.getItem("ae-saves") || 0; } catch (e) { return 0; } }, add: () => { try { localStorage.setItem("ae-saves", String(saves.get() + 1)); } catch (e) {} } };

  const fmtBytes = (n) => { if (n == null) return "?"; const u = ["B", "KB", "MB", "GB", "TB"]; let i = 0; while (n >= 1024 && i < u.length - 1) { n /= 1024; i++; } return (i ? n.toFixed(n < 10 ? 1 : 0) : n) + " " + u[i]; };
  const fmtTime = (s) => { if (!isFinite(s) || s <= 0) return ""; s = Math.round(s); if (s < 60) return s + "s left"; const m = Math.round(s / 60); return m < 60 ? m + " min left" : Math.floor(m / 60) + " h " + (m % 60) + " min left"; };
  const nameFrom = (url) => { try { const p = new URL(url).pathname.split("/").filter(Boolean).pop(); return p ? decodeURIComponent(p) : new URL(url).hostname; } catch (e) { return "download"; } };

  // ---------- Browser storage (IndexedDB) ----------
  let dbp = null;
  const db = () => dbp || (dbp = new Promise((res, rej) => {
    if (!("indexedDB" in window)) return rej(new Error("no storage"));
    const r = indexedDB.open("anteater-dl", 1);
    r.onupgradeneeded = () => { r.result.createObjectStore("jobs", { keyPath: "id" }); r.result.createObjectStore("pieces"); };
    r.onsuccess = () => res(r.result);
    r.onerror = () => rej(r.error);
  }));
  const tx = (store, mode, fn) => db().then((d) => new Promise((res, rej) => {
    const t = d.transaction(store, mode); const out = fn(t.objectStore(store));
    t.oncomplete = () => res(out && "result" in out ? out.result : undefined); t.onerror = () => rej(t.error); t.onabort = () => rej(t.error);
  }));
  // If the browser won't give us storage (private mode, some in-app viewers), keep pieces
  // in memory instead: downloads still work, they just can't resume after closing the tab.
  const mem = { jobs: new Map(), pieces: new Map() };
  const memKeys = (id) => [...mem.pieces.keys()].filter((k) => k.startsWith(id + ":")).sort();
  const store = (fn, fallback) => fn().catch(() => fallback());
  const saveJob = (j) => {
    const rec = { id: j.id, url: j.url, name: j.name, size: j.size, ranges: j.ranges, parts: j.parts, status: j.status === "downloading" || j.status === "checking" ? "paused" : j.status, created: j.created };
    return store(() => tx("jobs", "readwrite", (s) => s.put(rec)), () => { mem.jobs.set(j.id, rec); });
  };
  const pieceKey = (id, off) => id + ":" + String(off).padStart(15, "0");
  const putPiece = (id, off, blob) => store(() => tx("pieces", "readwrite", (s) => s.put(blob, pieceKey(id, off))), () => { mem.pieces.set(pieceKey(id, off), blob); });
  const piecesOf = (id) => store(() => tx("pieces", "readonly", (s) => s.getAll(IDBKeyRange.bound(id + ":", id + ":\uffff"))), () => memKeys(id).map((k) => mem.pieces.get(k)))
    .then((list) => (list && list.length ? list : memKeys(id).map((k) => mem.pieces.get(k))));
  const dropPieces = (id) => { memKeys(id).forEach((k) => mem.pieces.delete(k)); return store(() => tx("pieces", "readwrite", (s) => s.delete(IDBKeyRange.bound(id + ":", id + ":\uffff"))), () => {}); };

  // ---------- Jobs ----------
  const jobs = [];
  const dropT = $("droptarget");
  const render = () => {
    const active = jobs.filter((j) => j.status === "downloading" || j.status === "checking").length;
    if (dropT) {
      // The drop target's ring fills with the total progress of active downloads, like IDM's.
      const run = jobs.filter((j) => j.status === "downloading" && j.size);
      const size = run.reduce((a, j) => a + j.size, 0);
      const got = run.reduce((a, j) => a + (j.parts ? j.parts.reduce((x, p) => x + (p.got || 0), 0) : 0), 0);
      dropT.style.setProperty("--p", size ? Math.round((got / size) * 100) : 0);
      dropT.classList.toggle("busy", active > 0);
    }
    count.textContent = jobs.length ? `${jobs.length} ${jobs.length === 1 ? "file" : "files"}${active ? ` · ${active} active` : ""}` : "empty";
    if (!jobs.length) list.innerHTML = '<li class="empty">Nothing downloading yet. Feed the bar above a file link, drop a link on the green ring, or paste one anywhere. <button type="button" class="mini" data-try>Try a 6 MB test video</button></li>';
    else { const e = list.querySelector(".empty"); if (e) e.remove(); }
  };

  const row = (j) => {
    const li = document.createElement("li");
    li.className = "dl";
    li.innerHTML = '<span class="name"></span><span class="state"></span><span class="segs"></span><span class="acts"></span>';
    li.querySelector(".name").textContent = j.name;
    li.querySelector(".name").title = j.url;
    j.el = li;
    list.prepend(li);
    draw(j);
  };

  const draw = (j) => {
    if (!j.el) return;
    const st = j.el.querySelector(".state"), segs = j.el.querySelector(".segs"), acts = j.el.querySelector(".acts");
    const got = j.parts ? j.parts.reduce((a, p) => a + (p.got || 0), 0) : j.got || 0;
    const pct = j.size ? Math.min(100, Math.floor((got / j.size) * 100)) : 0;
    const speed = j.speed || 0;
    const msg = {
      checking: "Tasting the link…",
      queued: "In the queue. Starts when a spot frees up.",
      downloading: `${pct}% · ${fmtBytes(got)}${j.size ? " of " + fmtBytes(j.size) : ""} · ${fmtBytes(speed)}/s ${j.size && speed ? "· " + fmtTime((j.size - got) / speed) : ""}`,
      paused: `Paused at ${pct}% · ${fmtBytes(got)}${j.size ? " of " + fmtBytes(j.size) : ""}`,
      done: `Done · ${fmtBytes(j.size || got)}${j.saved ? " · saved" : ""}`,
      blocked: "This site doesn't let other websites fetch its files. Open it directly, or send it to your phone.",
      failed: j.error || "Couldn't download this link."
    }[j.status] || "";
    st.textContent = msg;
    // Segment bars, one per part, like IDM.
    const n = j.parts ? j.parts.length : 1;
    if (segs.children.length !== n) segs.innerHTML = "<i><b></b></i>".repeat(n);
    [...segs.children].forEach((seg, i) => {
      const p = j.parts ? j.parts[i] : null;
      const w = p ? ((p.got || 0) / (p.end - p.start + 1)) * 100 : pct;
      seg.firstChild.style.width = Math.min(100, w) + "%";
    });
    segs.hidden = j.status === "blocked" || j.status === "checking";
    // Buttons
    const want = j.status === "downloading" ? ["pause", "x"] : j.status === "paused" ? ["resume", "x"] : j.status === "queued" ? ["now", "x"]
      : j.status === "done" ? ["save", "x"] : j.status === "failed" ? ["retry", "open", "x"] : j.status === "blocked" ? ["open", "phone", "x"] : ["x"];
    if (acts.dataset.set !== want.join()) {
      acts.dataset.set = want.join(); acts.innerHTML = "";
      const label = { pause: "Pause", resume: "Resume", save: "Save", open: "Open link", phone: "To phone", retry: "Retry", now: "Start now", x: "×" };
      want.forEach((k) => {
        const b = document.createElement("button");
        b.type = "button"; b.className = k === "x" ? "dl-x" : "mini" + (k === "save" || k === "resume" || k === "retry" ? "" : " ghost");
        b.textContent = label[k];
        if (k === "x") b.setAttribute("aria-label", "Remove " + j.name);
        b.addEventListener("click", () => act(j, k, b));
        acts.append(b);
      });
    }
    j.el.classList.toggle("done", j.status === "done");
    render();
  };

  const act = (j, k, b) => {
    if (k === "pause") { pause(j); next(); }
    else if (k === "resume" || k === "retry") { j.error = null; enqueue(j); }
    else if (k === "now") run(j);
    else if (k === "save") saveFile(j, b);
    else if (k === "open") window.open(j.url, "_blank", "noopener");
    else if (k === "phone") showQr(j);
    else if (k === "x") { remove(j); next(); }
  };

  const remove = (j) => { pause(j); jobs.splice(jobs.indexOf(j), 1); j.el.remove(); mem.jobs.delete(j.id); tx("jobs", "readwrite", (s) => s.delete(j.id)).catch(() => {}); dropPieces(j.id); render(); };

  // The queue: at most MAX_ACTIVE files at once, the others wait their turn.
  const activeCount = () => jobs.filter((j) => j.status === "downloading" || j.status === "checking").length;
  const enqueue = (j) => { if (activeCount() < MAX_ACTIVE) run(j); else { j.status = "queued"; saveJob(j); draw(j); } };
  const next = () => { const q = jobs.find((j) => j.status === "queued"); if (q && activeCount() < MAX_ACTIVE) { run(q); next(); } };

  const pause = (j) => { (j.ctrls || []).forEach((c) => c.abort()); j.ctrls = []; if (j.status === "downloading") { j.status = "paused"; j.speed = 0; saveJob(j); draw(j); } };

  // Ask the server how big the file is and whether it can send parts.
  const probe = async (j) => {
    let size = null, ranges = false;
    try {
      const h = await fetch(j.url, { method: "HEAD" });
      if (h.ok) size = +h.headers.get("content-length") || null;
    } catch (e) { /* fall through to the range check */ }
    const ctrl = new AbortController();
    const r = await fetch(j.url, { headers: { Range: "bytes=0-0" }, signal: ctrl.signal });
    const cd = r.headers.get("content-disposition") || "";
    const m = /filename\*=UTF-8''([^;]+)/i.exec(cd) || /filename="?([^";]+)"?/i.exec(cd);
    if (m) { try { j.name = decodeURIComponent(m[1]).replace(/[\\/:*?"<>|]+/g, "_"); if (j.el) j.el.querySelector(".name").textContent = j.name; } catch (e) {} }
    if (r.status === 206) {
      ranges = true;
      const cr = r.headers.get("content-range");
      if (cr && /\/(\d+)$/.test(cr)) size = +cr.match(/\/(\d+)$/)[1];
    } else if (!size) size = +r.headers.get("content-length") || null;
    ctrl.abort();
    if (!r.ok && r.status !== 206) throw Object.assign(new Error("The server said " + r.status + "."), { http: true });
    return { size, ranges };
  };

  const run = async (j) => {
    if (j.status === "downloading") return;
    j.status = "downloading"; j.ctrls = []; j.speed = 0; draw(j);
    try {
      if (j.size == null && !j.parts) {
        j.status = "checking"; draw(j);
        const info = await probe(j);
        j.size = info.size; j.ranges = info.ranges;
        j.status = "downloading";
      }
      if (!j.parts) {
        const n = j.ranges && j.size && j.size >= MIN_SPLIT ? PARTS : 1;
        if (n === 1 || !j.size) j.parts = [{ start: 0, end: (j.size || 1) - 1, got: 0, whole: !j.ranges || !j.size }];
        else { const step = Math.ceil(j.size / n); j.parts = Array.from({ length: n }, (_, i) => ({ start: i * step, end: Math.min(j.size - 1, (i + 1) * step - 1), got: 0 })); }
        saveJob(j);
      }
      if (j.parts.some((p) => p.got > 0)) j.everGot = true;
      startSpeed(j);
      await Promise.all(j.parts.map((p) => (p.whole ? wholePart(j, p) : rangePart(j, p))));
      if (j.status !== "downloading") return;
      j.status = "done"; j.speed = 0; saveJob(j); draw(j);
      window.Anteater?.say?.("Burp. " + j.name + " is ready.", false);
      autoSave(j);
      next();
    } catch (e) {
      if (e.name === "AbortError") return;
      if (e.name === "TypeError" && !e.http) { j.status = "blocked"; }
      else { j.status = "failed"; j.error = e.name === "QuotaExceededError" ? "Your browser ran out of storage for this file. Use the Anteater app for big files." : (e.message || "Couldn't download this link."); }
      (j.ctrls || []).forEach((c) => c.abort());
      j.speed = 0; saveJob(j); draw(j);
      next();
    }
  };

  // Download one part in 2 MB pieces. Finished pieces are skipped on resume.
  const rangePart = async (j, p) => {
    p.got = p.got || 0;
    while (j.status === "downloading" && p.start + p.got <= p.end) {
      const from = p.start + p.got, to = Math.min(p.end, from + PIECE - 1);
      const blob = await withRetry(j, async () => {
        const ctrl = new AbortController(); j.ctrls.push(ctrl);
        const r = await fetch(j.url, { headers: { Range: `bytes=${from}-${to}` }, signal: ctrl.signal });
        if (r.status !== 206) throw Object.assign(new Error("The server stopped sending parts (" + r.status + ")."), { http: true, status: r.status });
        const b = await readCounting(j, r);
        if (b.size !== to - from + 1) throw Object.assign(new Error("A piece came back short."), { http: true, status: 0 });
        return b;
      });
      await putPiece(j.id, from, blob);
      p.got += blob.size; j.everGot = true;
      saveJob(j); draw(j);
    }
  };

  // Try a piece again after a dropped connection or a busy server, waiting longer each time.
  const withRetry = async (j, fn) => {
    for (let i = 0; ; i++) {
      try { return await fn(); }
      catch (e) {
        if (e.name === "AbortError" || j.status !== "downloading") throw e;
        const temporary = !e.http || e.status === 0 || e.status === 408 || e.status === 429 || e.status >= 500;
        if (!temporary || i >= RETRIES - 1 || (!j.everGot && !e.http)) throw e;
        await new Promise((r) => setTimeout(r, 1000 * 2 ** i));
      }
    }
  };

  // Servers that can't send parts: one stream, kept in 2 MB pieces. Restarts on resume.
  const wholePart = async (j, p) => {
    await dropPieces(j.id); p.got = 0;
    const ctrl = new AbortController(); j.ctrls.push(ctrl);
    const r = await fetch(j.url, { signal: ctrl.signal });
    if (!r.ok) throw Object.assign(new Error("The server said " + r.status + "."), { http: true });
    const reader = r.body.getReader();
    let buf = [], bufSize = 0, off = 0;
    for (;;) {
      const { done, value } = await reader.read();
      if (value) { buf.push(value); bufSize += value.length; j.tick = (j.tick || 0) + value.length; }
      if (bufSize >= PIECE || (done && bufSize)) {
        const blob = new Blob(buf); await putPiece(j.id, off, blob); off += blob.size; p.got = off; buf = []; bufSize = 0;
        if (!j.size) p.end = off - 1; draw(j);
      }
      if (done) break;
    }
    if (!j.size) j.size = off;
  };

  const readCounting = async (j, r) => {
    const reader = r.body.getReader(); const parts = [];
    for (;;) {
      const { done, value } = await reader.read();
      if (done) break;
      parts.push(value); j.tick = (j.tick || 0) + value.length;
    }
    return new Blob(parts);
  };

  // Speed from bytes received in the last moments.
  const startSpeed = (j) => {
    clearInterval(j.speedTimer);
    let last = performance.now();
    j.speedTimer = setInterval(() => {
      if (j.status !== "downloading") { clearInterval(j.speedTimer); return; }
      const now = performance.now(); const b = j.tick || 0; j.tick = 0;
      j.speed = (j.speed || 0) * 0.6 + (b / ((now - last) / 1000)) * 0.4; last = now; draw(j);
    }, 800);
  };

  const saveFile = async (j, btn) => {
    if (saves.get() >= FREE_SAVES) {
      if (ENFORCE_LIMIT) { window.Anteater?.say?.("5 free downloads used. Sign in for a KES 20 day pass.", false); return; }
    }
    btn.disabled = true; btn.textContent = "Saving…";
    try {
      const pieces = await piecesOf(j.id);
      const blob = new Blob(pieces);
      if (window.showSaveFilePicker && window.self === window.top) {
        const handle = await window.showSaveFilePicker({ suggestedName: j.name });
        const out = await handle.createWritable(); await out.write(blob); await out.close();
      } else {
        const url = URL.createObjectURL(blob); const a = document.createElement("a");
        a.href = url; a.download = j.name; document.body.append(a); a.click(); a.remove();
        setTimeout(() => URL.revokeObjectURL(url), 60000);
      }
      saves.add(); btn.textContent = "Saved";
    } catch (e) {
      btn.textContent = "Save";
      if (e.name !== "AbortError") window.Anteater?.say?.("Couldn't save that one. Try again.", false);
    } finally { btn.disabled = false; }
  };

  // Like IDM, a finished file is handed to the browser's downloads right away.
  const autoSave = async (j) => {
    if (saves.get() >= FREE_SAVES && ENFORCE_LIMIT) { draw(j); return; }
    try {
      const blob = new Blob(await piecesOf(j.id));
      const url = URL.createObjectURL(blob); const a = document.createElement("a");
      a.href = url; a.download = j.name; document.body.append(a); a.click(); a.remove();
      setTimeout(() => URL.revokeObjectURL(url), 60000);
      j.saved = true; saves.add(); draw(j);
    } catch (e) { /* the Save button is still there */ }
  };

  const pauseAll = $("dl-pauseall"), clearDone = $("dl-clear");
  if (pauseAll) pauseAll.addEventListener("click", () => {
    const running = jobs.filter((j) => j.status === "downloading" || j.status === "queued");
    if (running.length) { running.forEach((j) => { if (j.status === "queued") { j.status = "paused"; saveJob(j); draw(j); } else pause(j); }); pauseAll.textContent = "Resume all"; }
    else { jobs.filter((j) => j.status === "paused").forEach(enqueue); pauseAll.textContent = "Pause all"; }
  });
  if (clearDone) clearDone.addEventListener("click", () => { jobs.filter((j) => j.status === "done").forEach(remove); });

  // QR code so the phone can open the same link (for example, in the Anteater app).
  const showQr = (j) => {
    const box = $("dl-qr");
    if (!box || typeof qrcode !== "function") return;
    const q = qrcode(0, "M"); q.addData(j.url); q.make();
    box.querySelector(".qr").innerHTML = q.createSvgTag({ cellSize: 5, margin: 2, scalable: true });
    box.querySelector(".qr-url").textContent = j.url;
    box.hidden = false;
  };
  const qrClose = $("dl-qr-close"); if (qrClose) qrClose.addEventListener("click", () => { $("dl-qr").hidden = true; });

  const add = (url) => {
    if (jobs.some((j) => j.url === url && j.status !== "done")) { window.Anteater?.say?.("Already chewing that one.", false); return; }
    const j = { id: Date.now().toString(36) + Math.random().toString(36).slice(2, 6), url, name: nameFrom(url), size: null, status: "paused", created: Date.now() };
    jobs.push(j); row(j); enqueue(j);
    window.Anteater?.showBar?.();
  };

  // A real test video from this site (20 s, made for testing), so anyone can watch the bar work: 6 parts, pause, resume.
  const TEST_FILE = "assets/test/anteater-test-clip.mp4";
  list.addEventListener("click", (e) => { if (e.target.closest("[data-try]")) add(new URL(TEST_FILE, location.href).href); });
  const tryBtn = $("dl-try-top"); if (tryBtn) tryBtn.addEventListener("click", () => add(new URL(TEST_FILE, location.href).href));

  // Bring back downloads from earlier visits, paused where they stopped.
  tx("jobs", "readonly", (s) => s.getAll()).then((saved) => {
    (saved || []).sort((a, b) => a.created - b.created).forEach((j) => { if (j.status === "downloading" || j.status === "checking" || j.status === "queued") j.status = "paused"; jobs.push(j); row(j); });
    render();
  }).catch(render);
  render();

  window.AnteaterLinks = { add };
}
