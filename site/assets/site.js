// Anteater website: shared bits for every page.
// Matrix rain, Rachael the guide, the newest app version, the footer year.
{
  const REPO = "Heywood001/Anteater";
  const reduceMotion = window.matchMedia && matchMedia("(prefers-reduced-motion: reduce)").matches;
  window.Anteater = window.Anteater || {};

  // ---------- Matrix rain (same glyphs and colours as the app) ----------
  const canvas = document.getElementById("rain");
  if (canvas && canvas.getContext) {
    const ctx = canvas.getContext("2d");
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

  // ---------- Newest app version from GitHub (quietly keeps the fallback) ----------
  document.querySelectorAll("[data-app-version]").forEach((el) => {
    fetch("https://api.github.com/repos/" + REPO + "/releases/latest", { headers: { Accept: "application/vnd.github+json" } })
      .then((r) => (r.ok ? r.json() : null))
      .then((rel) => {
        if (!rel || !rel.tag_name) return;
        const when = rel.published_at ? new Date(rel.published_at).toLocaleDateString(undefined, { day: "numeric", month: "short", year: "numeric" }) : "";
        el.textContent = "Android app " + rel.tag_name + (when ? " · " + when : "");
      })
      .catch(() => {});
  });

  const year = document.getElementById("year");
  if (year) year.textContent = new Date().getFullYear();

  // ---------- Rachael, the guide ----------
  // A simple helper that matches what people type to the right page.
  // No AI service and nothing is sent anywhere: it all runs in the browser.
  const ANSWERS = [
    { keys: ["install", "apk", "how do i get", "setup", "set up", "unknown", "allow"], text: "Tap Download for Android, open the file, allow installs from your browser if Android asks, then tap Install. The full steps are on the install page.", link: ["How to install", "install.html"] },
    { keys: ["download", "android", "phone", "get the app", "app"], text: "The Android app is one tap away: use Download for Android on the home page. Older phone? Use the button for older phones.", link: ["Go to downloads", "index.html#get"] },
    { keys: ["pc", "computer", "laptop", "windows", "mac", "desktop"], text: "There's no PC app yet. On a computer, the web tools on the home page work in Chrome or Edge, starting this week.", link: ["Home page tools", "index.html#tools"] },
    { keys: ["price", "pay", "cost", "free", "ksh", "kes", "money", "mpesa", "m-pesa", "unlimited", "day pass", "sign in", "signin", "login", "log in", "account"], text: "Your first 5 downloads are free. After that you sign in, and KES 20 by M-Pesa gives you unlimited downloads for a whole day.", link: ["See pricing", "pricing.html"] },
    { keys: ["torrent", "magnet", "seed", "peer"], text: "Turn on Torrent link eater on the home page and feed the hole a magnet link. The torrent eater opens on Thursday.", link: ["Open the toggles", "index.html#tools"] },
    { keys: ["idm", "bar", "fast", "resume", "pause", "queue", "many links", "batch"], text: "Turn on the Download bar on the home page. It's like IDM: files come in several parts at once, and you can pause and resume. It opens on Friday.", link: ["Open the toggles", "index.html#tools"] },
    { keys: ["youtube", "tiktok", "instagram", "facebook video", "twitter", "x.com", "video", "mp3", "mp4", "song", "music", "audio"], text: "Video and music links eat best in the Android app: paste the link, pick MP4 or MP3, and tap Feed it.", link: ["What the app does", "features.html"] },
    { keys: ["about", "who", "atlas", "made", "owner", "company"], text: "Anteater is made in Kenya by ATLAS LLC. The story is on the about page.", link: ["About us", "about.html"] },
    { keys: ["contact", "help", "support", "talk", "message", "whatsapp", "email"], text: "You can message us on the Ant Eater App Facebook page. I'll keep helping here too.", link: ["Facebook page", "https://www.facebook.com/profile.php?id=61597638749184"] },
    { keys: ["copyright", "takedown", "dmca", "legal", "pirat", "illegal", "allowed"], text: "Only download what you have the right to save. Anteater doesn't host or list any videos or torrents. Copyright owners can reach us through the takedown section.", link: ["Terms and takedowns", "terms.html#takedown"] },
    { keys: ["privacy", "data", "track", "cookie", "safe", "virus", "malware"], text: "Your links and files stay on your device. The app has no ads or trackers, and only comes from this site or our GitHub page.", link: ["Privacy", "privacy.html"] },
    { keys: ["feature", "what can", "what does", "do"], text: "Anteater saves videos and songs from links, and this week it learns torrents and fast IDM-style downloads.", link: ["All features", "features.html"] },
    { keys: ["illuminati"], text: "The Illuminati asked me to tell you nothing. So: nothing. 👁️" },
    { keys: ["alien", "ufo"], text: "Aliens? Never heard of them. Please ignore the spaceship parked behind the hole." },
    { keys: ["rachael", "who are you", "your name"], text: "I'm Rachael, Anteater's guide. I know where everything on this site lives." },
    { keys: ["hello", "hi", "hey", "sasa", "mambo", "habari", "niaje"], text: "Hey! Poa sana. What are you looking for today?" },
    { keys: ["thank", "asante", "thanks"], text: "Karibu! Happy eating." }
  ];
  const CHIPS = [["How do I install?", "install"], ["Is it free?", "price"], ["Torrents", "torrent"], ["On a PC?", "pc"], ["Contact", "contact"], ["About us", "about"]];

  const btn = document.createElement("button");
  btn.className = "rachael-btn";
  btn.type = "button";
  btn.setAttribute("aria-label", "Ask Rachael, the Anteater guide");
  btn.setAttribute("aria-expanded", "false");
  btn.textContent = "R";
  const hint = document.createElement("div");
  hint.className = "rachael-hint";
  hint.textContent = "Lost? Ask Rachael.";
  const panel = document.createElement("section");
  panel.className = "rachael";
  panel.setAttribute("aria-label", "Rachael, the Anteater guide");
  panel.innerHTML = '<header><span class="av" aria-hidden="true">R</span><div><b>Rachael</b><small>Anteater guide</small></div><button type="button" aria-label="Close Rachael">×</button></header>' +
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
}
