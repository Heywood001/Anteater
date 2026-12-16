// Anteater torrent link eater: magnet links and .torrent files, downloaded in the browser.
// Uses WebTorrent (MIT), hosted with the site in assets/vendor/. It reaches peers that
// share over the web (WebRTC). Files go straight to the visitor's device, never our server.
{
  const $ = (id) => document.getElementById(id);
  const panel = $("torrent-panel");
  if (!panel) throw new Error("no torrent panel");
  const list = $("tor-list"), note = $("tor-note");
  const VENDOR = new URL("vendor/webtorrent.min.js", document.currentScript ? document.currentScript.src : location.href).href;
  const TRACKERS = ["wss://tracker.webtorrent.dev", "wss://tracker.openwebtorrent.com", "wss://tracker.btorrent.xyz"];
  globalThis.WEBTORRENT_ANNOUNCE = TRACKERS;

  // Free downloads: 5, then the day pass. The pass isn't on sale yet, so the counter
  // only counts and informs until ENFORCE_LIMIT is switched on with sign-in and M-Pesa.
  const FREE_SAVES = 5, ENFORCE_LIMIT = false;
  const saves = { get: () => { try { return +localStorage.getItem("ae-saves") || 0; } catch (e) { return 0; } }, add: () => { try { localStorage.setItem("ae-saves", String(saves.get() + 1)); } catch (e) {} } };

  const fmtBytes = (n) => { if (!n && n !== 0) return "?"; const u = ["B", "KB", "MB", "GB", "TB"]; let i = 0; while (n >= 1024 && i < u.length - 1) { n /= 1024; i++; } return (i ? n.toFixed(n < 10 ? 1 : 0) : n) + " " + u[i]; };
  const fmtTime = (ms) => { if (!isFinite(ms) || ms <= 0) return ""; const s = Math.round(ms / 1000); if (s < 60) return s + "s left"; const m = Math.round(s / 60); if (m < 60) return m + " min left"; return Math.floor(m / 60) + " h " + (m % 60) + " min left"; };
  const isMedia = (name) => /\.(mp4|webm|m4v|mov|mkv|mp3|m4a|ogg|wav|flac)$/i.test(name);
  const setNote = (text) => { note.textContent = text; };

  let client = null, loading = null, swReg = null;
  const getClient = () => {
    if (client) return Promise.resolve(client);
    if (loading) return loading;
    if (!("RTCPeerConnection" in window)) return Promise.reject(new Error("This browser can't make the web connections torrents need. Try Chrome, Edge or Firefox."));
    setNote("Waking up the torrent eater…");
    loading = import(VENDOR).then(async (mod) => {
      const WebTorrent = mod.default;
      client = new WebTorrent();
      client.on("error", (err) => setNote("Something went wrong: " + (err && err.message ? err.message : err)));
      // Play while downloading needs a service worker at the site root. Optional.
      try {
        if ("serviceWorker" in navigator && window.isSecureContext) {
          swReg = await navigator.serviceWorker.register("sw.min.js", { scope: "./" });
          const ready = (w) => new Promise((res) => { if (w.state === "activated") return res(); w.addEventListener("statechange", () => { if (w.state === "activated") res(); }); });
          await ready(swReg.installing || swReg.waiting || swReg.active);
          client.createServer({ controller: swReg });
        }
      } catch (e) { swReg = null; }
      setNote("");
      return client;
    });
    return loading;
  };

  // One card per torrent.
  const card = (t) => {
    const li = document.createElement("li");
    li.className = "tor";
    li.innerHTML = '<div class="tor-top"><b class="tor-name">Finding the files…</b><button type="button" class="tor-x" aria-label="Stop and remove">×</button></div>' +
      '<div class="tor-bar"><i></i></div><div class="tor-stats"></div><ul class="tor-files"></ul><div class="tor-media"></div>';
    list.prepend(li);
    const name = li.querySelector(".tor-name"), bar = li.querySelector(".tor-bar i"), stats = li.querySelector(".tor-stats"), files = li.querySelector(".tor-files"), media = li.querySelector(".tor-media");
    li.querySelector(".tor-x").addEventListener("click", () => { try { t.destroy(); } catch (e) {} li.remove(); });

    let lonely = setTimeout(() => {
      if (t.numPeers === 0 && !t.done) stats.dataset.warn = "No web peers yet. Most torrents are shared by desktop apps that browsers can't reach. Keep this open, or use the Anteater app when torrents arrive there.";
    }, 25000);

    const tick = () => {
      if (t.destroyed) return;
      const pct = Math.round((t.progress || 0) * 1000) / 10;
      bar.style.width = pct + "%";
      const parts = [pct + "%", fmtBytes(t.downloaded) + (t.length ? " of " + fmtBytes(t.length) : ""), "↓ " + fmtBytes(t.downloadSpeed) + "/s", t.numPeers + (t.numPeers === 1 ? " peer" : " peers")];
      if (!t.done) parts.push(fmtTime(t.timeRemaining));
      stats.textContent = parts.filter(Boolean).join(" · ");
      if (t.numPeers > 0) { delete stats.dataset.warn; clearTimeout(lonely); }
      li.classList.toggle("done", t.done);
    };
    const timer = setInterval(() => { if (t.destroyed) clearInterval(timer); else tick(); }, 700);

    const showFiles = () => {
      name.textContent = t.name || "Torrent";
      files.innerHTML = "";
      t.files.forEach((f) => {
        const row = document.createElement("li");
        const label = document.createElement("span");
        label.textContent = f.name + " · " + fmtBytes(f.length);
        const save = document.createElement("button");
        save.type = "button"; save.className = "mini"; save.textContent = "Save";
        save.addEventListener("click", () => saveFile(f, save));
        row.append(label, save);
        if (isMedia(f.name)) {
          const play = document.createElement("button");
          play.type = "button"; play.className = "mini ghost"; play.textContent = "Play";
          play.addEventListener("click", () => playFile(f, media));
          row.append(play);
        }
        files.append(row);
      });
    };
    if (t.ready) showFiles(); else t.on("ready", showFiles);
    t.on("done", () => { tick(); window.Anteater?.say?.("Torrent eaten. Every piece is here.", false); });
    t.on("error", (err) => { stats.textContent = "Couldn't eat this one: " + (err.message || err); });
    tick();
  };

  const saveFile = async (f, btn) => {
    if (saves.get() >= FREE_SAVES) {
      if (ENFORCE_LIMIT) { setNote("You've used your 5 free downloads. Sign in and get a KES 20 day pass for unlimited downloads."); return; }
      setNote("That's more than 5 downloads. Soon you'll sign in and pay KES 20 for a day of unlimited downloads. For now, it's on the house.");
    }
    if (f.progress < 1) { btn.textContent = "Waits for 100%"; f._torrent?.once?.("done", () => { btn.textContent = "Save"; }); setNote("This file is still downloading. Save it once it reaches 100%."); return; }
    btn.disabled = true; btn.textContent = "Saving…";
    try {
      if (window.showSaveFilePicker && window.self === window.top) {
        // Chrome and Edge: stream straight to disk, good for big files.
        const handle = await window.showSaveFilePicker({ suggestedName: f.name });
        const out = await handle.createWritable();
        await f.stream().pipeTo(out);
      } else {
        const blob = await f.blob();
        const url = URL.createObjectURL(blob);
        const a = document.createElement("a");
        a.href = url; a.download = f.name; document.body.append(a); a.click(); a.remove();
        setTimeout(() => URL.revokeObjectURL(url), 60000);
      }
      saves.add();
      btn.textContent = "Saved";
    } catch (e) {
      btn.textContent = "Save";
      if (e && e.name !== "AbortError") setNote("Couldn't save: " + (e.message || e));
    } finally { btn.disabled = false; }
  };

  const playFile = async (f, box) => {
    box.innerHTML = "";
    const el = document.createElement(/\.(mp3|m4a|ogg|wav|flac)$/i.test(f.name) ? "audio" : "video");
    el.controls = true; el.playsInline = true;
    box.append(el);
    if (swReg) { f.streamTo(el); el.play().catch(() => {}); return; }
    if (f.progress < 1) { box.textContent = "This browser plays the file once it's fully downloaded."; return; }
    el.src = URL.createObjectURL(await f.blob());
  };

  // A one-time note: torrent peers can see the visitor's IP address.
  const pending = [];
  const consent = () => {
    try { if (localStorage.getItem("ae-tor-ok") === "1") return true; } catch (e) {}
    $("tor-consent").hidden = false;
    return false;
  };
  $("tor-consent-ok").addEventListener("click", () => {
    try { localStorage.setItem("ae-tor-ok", "1"); } catch (e) {}
    $("tor-consent").hidden = true;
    if (pending.length) { const p = pending.splice(0); p.forEach((x) => start(x)); }
  });

  const start = (input) => {
    if (!consent()) { pending.push(input); return; }
    getClient().then((c) => {
      const existing = typeof input === "string" && c.torrents.find((t) => t.magnetURI && input.includes(t.infoHash));
      if (existing) { setNote("Already eating that one."); return; }
      try {
        const t = c.add(input, { announce: TRACKERS });
        card(t);
      } catch (e) { setNote("That doesn't look like a working magnet link."); }
    }).catch((e) => setNote(e.message || String(e)));
  };

  // Share your own file: the browser seeds it and gives a magnet link to send.
  $("tor-seed").addEventListener("change", (e) => {
    const file = e.target.files && e.target.files[0];
    if (!file) return;
    if (!consent()) { setNote("Accept the note above first, then choose the file again."); e.target.value = ""; return; }
    getClient().then((c) => {
      c.seed(file, { announce: TRACKERS }, (t) => {
        const box = $("tor-share");
        box.hidden = false;
        $("tor-magnet").value = t.magnetURI;
        setNote("Sharing " + file.name + ". Keep this page open while others download it.");
        card(t);
      });
    }).catch((err) => setNote(err.message || String(err)));
    e.target.value = "";
  });
  $("tor-copy").addEventListener("click", () => {
    const v = $("tor-magnet").value;
    if (navigator.clipboard) navigator.clipboard.writeText(v).then(() => { $("tor-copy").textContent = "Copied"; setTimeout(() => { $("tor-copy").textContent = "Copy"; }, 1500); }).catch(() => $("tor-magnet").select());
    else $("tor-magnet").select();
  });

  // .torrent files: pick or drop.
  const takeFile = (file) => {
    if (!file) return;
    if (!/\.torrent$/i.test(file.name)) { setNote("That's not a .torrent file."); return; }
    file.arrayBuffer().then((buf) => start(new Uint8Array(buf)));
  };
  $("tor-file").addEventListener("change", (e) => { takeFile(e.target.files && e.target.files[0]); e.target.value = ""; });
  const drop = $("tor-drop");
  ["dragenter", "dragover"].forEach((ev) => drop.addEventListener(ev, (e) => { e.preventDefault(); drop.classList.add("over"); }));
  ["dragleave", "drop"].forEach((ev) => drop.addEventListener(ev, (e) => { e.preventDefault(); drop.classList.remove("over"); }));
  drop.addEventListener("drop", (e) => takeFile(e.dataTransfer.files && e.dataTransfer.files[0]));

  window.AnteaterTorrent = { add: (magnet) => { panel.hidden = false; start(magnet); } };
}
