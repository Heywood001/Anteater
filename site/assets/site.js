// Anteater website: shared bits for every page.
// Matrix rain, Rachael the guide, the newest app version, the footer year.
{
  const REPO = "Heywood001/Anteater";
  const reduceMotion = window.matchMedia && matchMedia("(prefers-reduced-motion: reduce)").matches;
  window.Anteater = window.Anteater || {};

  // ---------- Matrix rain (same glyphs and colours as the app) ----------
  const canvas = document.getElementById("rain");
  const ctx = canvas && canvas.getContext ? canvas.getContext("2d") : null;
  if (ctx) {
    const glyphs = "アイウエオカキクケコサシスセソタチツテトナニヌネノハヒフヘホ0123456789ANTEATR<>#$@*";
    const size = 16;
    let drops = [], purple = [], last = 0, speed = 60, party = false;
    const resize = () => {
      const ratio = Math.min(window.devicePixelRatio || 1, 2);
      canvas.width = innerWidth * ratio;
      canvas.height = innerHeight * ratio;
      ctx.setTransform(ratio, 0, 0, ratio, 0, 0);
      ctx.fillStyle = "#050505";
      ctx.fillRect(0, 0, innerWidth, innerHeight);
      const cols = Math.ceil(innerWidth / size);
      drops = Array.from({ length: cols }, () => -Math.random() * (innerHeight / size));
      purple = Array.from({ length: cols }, () => Math.random() < 1 / 7);
    };
    const step = (t) => {
      if (t - last > speed) {
        last = t;
        ctx.fillStyle = "rgba(5,5,5,0.14)";
        ctx.fillRect(0, 0, innerWidth, innerHeight);
        ctx.font = size + "px monospace";
        const rows = innerHeight / size;
        for (let i = 0; i < drops.length; i++) {
          const y = drops[i] * size;
          if (y > 0) {
            ctx.fillStyle = party ? `hsl(${(t / 8 + i * 9) % 360},90%,60%)`
              : Math.random() < 1 / 12 ? "#d2ffe1" : purple[i] ? "#8a2be2" : "#2bff6a";
            ctx.fillText(glyphs[Math.floor(Math.random() * glyphs.length)], i * size, y);
          }
          drops[i] += 1;
          if (drops[i] > rows && Math.random() > 0.975) { drops[i] = 0; purple[i] = Math.random() < 1 / 7; }
        }
      }
      if (!document.hidden) requestAnimationFrame(step);
    };
    resize();
    addEventListener("resize", resize);
    if (!reduceMotion) {
      requestAnimationFrame(step);
      document.addEventListener("visibilitychange", () => { if (!document.hidden) requestAnimationFrame(step); });
    } else {
      for (let k = 0; k < 40; k++) step(k * 100);
    }
    // Easter eggs can speed the rain up or make it rainbow for a while.
    Anteater.rainBoost = (ms = 5000) => { speed = 20; setTimeout(() => { speed = 60; }, ms); };
    Anteater.rainParty = (ms = 8000) => { party = true; setTimeout(() => { party = false; }, ms); };
  }

  // ---------- App facts next to the download button ----------
  // Built into the page; refreshed from GitHub so a new release shows without a rebuild.
  const facts = document.querySelectorAll("[data-apk]");
  if (facts.length) {
    fetch("https://api.github.com/repos/" + REPO + "/releases/latest", { headers: { Accept: "application/vnd.github+json" } })
      .then((r) => (r.ok ? r.json() : null))
      .then((rel) => {
        if (!rel || !rel.tag_name) return;
        const date = rel.published_at ? new Date(rel.published_at).toLocaleDateString("en-GB", { day: "numeric", month: "short", year: "numeric" }) : "";
        facts.forEach((el) => {
          const a = (rel.assets || []).find((x) => x.name === el.dataset.apk);
          if (!a) return;
          const set = (k, v) => { const n = el.querySelector('[data-f="' + k + '"]'); if (n && v) n.textContent = v; };
          set("ver", rel.tag_name); set("date", date); set("size", Math.round(a.size / 1048576) + " MB");
          const sha = (a.digest || "").replace("sha256:", "");
          const code = el.querySelector('[data-f="sha"]'), btn = el.querySelector(".copy-sha");
          if (sha && code) { code.textContent = sha.slice(0, 8) + "…" + sha.slice(-6); code.title = sha; if (btn) btn.dataset.sha = sha; }
        });
      })
      .catch(() => {});
  }
  document.addEventListener("click", (e) => {
    const b = e.target.closest(".copy-sha");
    if (!b) return;
    const done = () => { b.textContent = "Copied"; setTimeout(() => { b.textContent = "Copy"; }, 1500); };
    if (navigator.clipboard) navigator.clipboard.writeText(b.dataset.sha).then(done).catch(() => { b.textContent = b.dataset.sha; });
    else b.textContent = b.dataset.sha;
  });

  const year = document.getElementById("year");
  if (year) year.textContent = new Date().getFullYear();

  // ---------- Rachael, the guide ----------
  // A simple helper that matches what people type to the right page.
  // No AI service and nothing is sent anywhere: it all runs in the browser.
  const ANSWERS = [
    { keys: ["install", "apk", "how do i get", "setup", "set up", "unknown", "allow"], text: "Tap Download for Android, open the file, allow installs from your browser if Android asks, then tap Install. The full steps are on the install page.", link: ["How to install", "install.html"] },
    { keys: ["download", "android", "phone", "get the app", "app"], text: "The Android app is one tap away: use Download for Android on the home page. Older phone? Use the button for older phones.", link: ["Go to downloads", "index.html#get"] },
    { keys: ["pc", "computer", "laptop", "windows", "mac", "desktop"], text: "There's no PC app yet. On a computer, the torrent eater and the download bar on the home page work in Chrome, Edge or Firefox.", link: ["Home page tools", "index.html#tools"] },
    { keys: ["price", "pay", "cost", "free", "ksh", "kes", "money", "mpesa", "m-pesa", "unlimited", "day pass", "sign in", "signin", "login", "log in", "account"], text: "Your first 5 downloads are free. After that you sign in, and KES 20 by M-Pesa gives you unlimited downloads for a whole day.", link: ["See pricing", "pricing.html"] },
    { keys: ["torrent", "magnet", "seed", "peer"], text: "Turn on Torrent link eater on the home page, then feed the bar a magnet link or drop a .torrent file. It downloads in your browser from people sharing over the web.", link: ["Open the toggles", "index.html#tools"] },
    { keys: ["idm", "bar", "fast", "resume", "pause", "queue", "many links", "batch"], text: "Turn on the Download bar on the home page and feed the bar a file link. Like IDM, big files come in 6 parts at once, and you can pause and resume, even after closing the tab. Some sites block web downloads; then use Open link or To phone.", link: ["Open the toggles", "index.html#tools"] },
    { keys: ["youtube", "tiktok", "instagram", "facebook video", "twitter", "x.com", "video", "mp3", "mp4", "song", "music", "audio"], text: "Video and music links eat best in the Android app: paste the link, pick MP4 or MP3, and tap Feed it.", link: ["What the app does", "features.html"] },
    { keys: ["about", "who", "atlas", "made", "owner", "company"], text: "Anteater is made in Kenya by ATLAS CAPITAL LLC. The story is on the about page.", link: ["About us", "about.html"] },
    { keys: ["contact", "help", "support", "talk", "message", "whatsapp", "email"], text: "You can message us on the Ant Eater App Facebook page. I'll keep helping here too.", link: ["Facebook page", "https://www.facebook.com/profile.php?id=61597638749184"] },
    { keys: ["copyright", "takedown", "dmca", "legal", "pirat", "illegal", "allowed"], text: "Only download what you have the right to save. Anteater doesn't host or list any videos or torrents. Copyright owners can reach us through the takedown section.", link: ["Terms and takedowns", "terms.html#takedown"] },
    { keys: ["privacy", "data", "track", "cookie", "safe", "virus", "malware"], text: "Your links and files stay on your device. The app has no ad trackers, and only comes from this site or our GitHub page.", link: ["Privacy", "privacy.html"] },
    { keys: ["feature", "what can", "what does", "do"], text: "The app saves videos and songs from links. On the website, the torrent eater downloads magnet links and the download bar pulls big files in 6 parts, like IDM.", link: ["All features", "features.html"] },
    { keys: ["illuminati"], text: "The Illuminati asked me to tell you nothing. So: nothing. 👁️" },
    { keys: ["alien", "ufo"], text: "Aliens? Never heard of them. Please ignore the spaceship parked behind the hole." },
    { keys: ["rachael", "who are you", "your name"], text: "I'm Rachael, Anteater's guide. I know where everything on this site lives." },
    { keys: ["hello", "hi", "hey", "sasa", "mambo", "habari", "niaje"], text: "Hey! Poa sana. What are you looking for today?" },
    { keys: ["thank", "asante", "thanks"], text: "Karibu! Happy eating." }
  ];
  const CHIPS = [["How do I install?", "install"], ["Is it free?", "price"], ["Torrents", "torrent"], ["On a PC?", "pc"], ["Contact", "contact"], ["About us", "about"]];

  // Rachael's mark, the same orb and woven rings as on Jaza Watu.
  const wave = (R, A, k, phase, n = 240) => {
    let d = "";
    for (let i = 0; i <= n; i++) {
      const t = (i / n) * Math.PI * 2, r = R + A * Math.sin(k * t + phase);
      d += (i ? "L" : "M") + (50 + r * Math.cos(t)).toFixed(2) + " " + (50 + r * Math.sin(t)).toFixed(2);
    }
    return d + "Z";
  };
  const strands = (R, A, k, count, color, w) => Array.from({ length: count }, (_, i) =>
    `<path class="rm-s rm-s${i}" d="${wave(R, A, k, i * 0.55)}" fill="none" stroke="${color}" stroke-width="${w}" stroke-opacity=".9"/>`).join("");
  let uid = 0;
  const rachaelMark = () => {
    const id = "rq" + (++uid);
    return `<svg class="rmark" viewBox="0 0 100 100" aria-hidden="true" focusable="false">
      <defs><radialGradient id="${id}" cx="38%" cy="34%" r="70%"><stop offset="0" stop-color="#d8fff0"/><stop offset=".28" stop-color="#46d6a0"/><stop offset=".75" stop-color="#1c7a5c"/><stop offset="1" stop-color="#0d3d2f"/></radialGradient></defs>
      <circle cx="50" cy="50" r="48" fill="#06231b" stroke="#1d5c49" stroke-width="1"/>
      <circle class="rm-halo" cx="50" cy="50" r="47" fill="none" stroke="#46d6a0" stroke-width="1.6" stroke-opacity=".0"/>
      <circle class="rm-dots" cx="50" cy="50" r="45.5" fill="none" stroke="#a08a3c" stroke-width="1.2" stroke-dasharray="1 2.2"/>
      <g class="rm-out">${strands(38, 3.2, 18, 4, "#6fe0b8", .9)}</g>
      <g class="rm-in">${strands(28, 2.6, 12, 3, "#9c8a3e", .8)}</g>
      <circle class="rm-orb" cx="50" cy="50" r="17" fill="url(#${id})"/>
      <g class="rm-shine"><ellipse cx="44" cy="44" rx="5.5" ry="3.8" fill="#fff" fill-opacity=".45"/><circle cx="42.6" cy="43.4" r="1.6" fill="#fff"/></g>
    </svg>`;
  };
  const btn = document.createElement("button");
  btn.className = "rachael-btn";
  btn.type = "button";
  btn.setAttribute("aria-label", "Ask Rachael, the Anteater guide");
  btn.setAttribute("aria-expanded", "false");
  btn.innerHTML = rachaelMark() + "<span>Ask Rachael</span>";
  const hint = document.createElement("div");
  hint.className = "rachael-hint";
  hint.textContent = "Lost? Ask Rachael.";
  const panel = document.createElement("section");
  panel.className = "rachael";
  panel.setAttribute("aria-label", "Rachael, the Anteater guide");
  panel.innerHTML = '<header><span class="av">' + rachaelMark() + '</span><div><b>Rachael</b><small>Anteater guide</small></div><button type="button" aria-label="Close Rachael">×</button></header>' +
    '<div class="log" aria-live="polite"></div><div class="chips"></div>' +
    '<form><input type="text" placeholder="Ask me anything…" aria-label="Ask Rachael"><button type="submit">Ask</button></form>';
  document.body.append(hint, panel, btn);
  const log = panel.querySelector(".log");
  const chips = panel.querySelector(".chips");
  const form = panel.querySelector("form");
  const input = form.querySelector("input");

  const say = (who, text, link) => {
    const m = document.createElement("div");
    m.className = "msg " + who;
    m.textContent = text;
    if (link) {
      m.append(" ");
      const a = document.createElement("a");
      a.href = link[1];
      a.textContent = link[0] + " →";
      if (/^https?:/.test(link[1])) a.rel = "noopener";
      m.append(a);
    }
    log.append(m);
    log.scrollTop = log.scrollHeight;
  };
  const answer = (q) => {
    const s = q.toLowerCase();
    const words = s.split(/[^a-z0-9\-]+/);
    // Short keys (pc, hi, do) must be whole words; longer ones can sit inside a word.
    const has = (k) => (k.length <= 3 ? words.includes(k) : s.includes(k));
    const hit = ANSWERS.find((a) => a.keys.some(has));
    const typing = document.createElement("div");
    typing.className = "msg bot typing";
    typing.textContent = "Rachael is typing…";
    log.append(typing);
    log.scrollTop = log.scrollHeight;
    setTimeout(() => {
      typing.remove();
      if (hit) say("bot", hit.text, hit.link);
      else say("bot", "I didn't catch that one. Try asking about install, price, torrents, the PC, or contact.");
    }, reduceMotion ? 0 : 550);
  };
  CHIPS.forEach(([label, q]) => {
    const c = document.createElement("button");
    c.type = "button";
    c.textContent = label;
    c.addEventListener("click", () => { say("me", label); answer(q); });
    chips.append(c);
  });
  let greeted = false;
  const open = (on) => {
    panel.classList.toggle("open", on);
    btn.setAttribute("aria-expanded", String(on));
    hint.classList.remove("show");
    if (on && !greeted) { greeted = true; say("bot", "Hi, I'm Rachael. I can help you find anything on Anteater. What are you looking for?"); }
    if (on) setTimeout(() => input.focus(), 250);
  };
  btn.addEventListener("click", () => open(!panel.classList.contains("open")));
  panel.querySelector("header button").addEventListener("click", () => open(false));
  form.addEventListener("submit", (e) => {
    e.preventDefault();
    const q = input.value.trim();
    if (!q) return;
    say("me", q);
    input.value = "";
    answer(q);
  });
  document.addEventListener("keydown", (e) => { if (e.key === "Escape") open(false); });
  // A gentle nudge once per visit.
  let hinted = false;
  try { hinted = sessionStorage.getItem("ae-hint") === "1"; } catch (e) {}
  if (!hinted) setTimeout(() => {
    if (panel.classList.contains("open")) return;
    hint.classList.add("show");
    try { sessionStorage.setItem("ae-hint", "1"); } catch (e) {}
    setTimeout(() => hint.classList.remove("show"), 6000);
  }, 15000);
  Anteater.rachael = { open, say, answer };
  // The app's "Ask Rachael" tile opens the site at #rachael.
  if (location.hash === "#rachael") setTimeout(() => open(true), 400);
}
