// Anteater home page: the link-eating hole, jokes and Easter eggs, the two toggles,
// the floating download bar (IDM style) and the feed box.
{
  const reduceMotion = window.matchMedia && matchMedia("(prefers-reduced-motion: reduce)").matches;
  const $ = (id) => document.getElementById(id);
  const A = window.Anteater || {};

  // ---------- Jokes and Easter eggs ----------
  // Plain jokes about eating links, plus "egg" lines that show up now and then.
  // Shuffled, so a visitor goes through the whole list before anything repeats.
  const JOKES = [
    "I eat links.", "Feed me a link.", "Links are my favourite snack.", "Tongue out. Video in.", "Slurp. Saved.",
    "Hungry for URLs.", "Breakfast of champions: https://", "I don't do salads. I do links.", "One link a day keeps the boredom away.",
    "My diet is 100% hyperlinks.", "Chew. Chew. Download complete.", "Warning: may burp up MP4s.", "Got links? I got appetite.",
    "Paste it, I'll taste it.", "I've never met a link I didn't like.", "Ants are so 2025. Links are the new ants.",
    "I eat links faster than you eat chapati.", "Smaller than a bundle, bigger than an appetite.", "Your link, my lunch.",
    "Magnet links? Those are dessert.", "No ads. Just appetite.", "Links in, files out. That's the whole recipe.",
    "Night bundles were made for me.", "I don't sleep. I digest.", "Feed me after midnight. Nothing bad happens. Promise.",
    "Some collect stamps. I collect links.", "I chew in several parts at once. Very polite.", "Long link? Long slurp.",
    "Short link? Snack size.", "Error 404: hunger not found. Kidding, I'm starving.", "I speak fluent https.",
    "My favourite letters: www.", "Copy. Paste. Feast.", "Every link deserves a home. Mine is a hole.",
    "Kenya's hungriest downloader.", "I'm on a seafood diet. I see links, I eat them.", "Feed me, Seymour. I mean, Heywood.",
    "Still hungry. Always hungry.", "Download speed: hungry.", "Pole pole? Not me. Haraka haraka.",
    "I eat links so you don't have to.", "Matrix rain is just my crumbs.", "Wifi detected. Appetite rising.",
    "Links taste better on a Friday."
  ];
  const EGGS = [
    "The Illuminati is watching. They like your taste in links.", "Aliens are on earth. One of them uses Anteater.",
    "The pyramids were built to store links. Probably.", "Area 51 called. They want their download speed back.",
    "There is no spoon. There is only the link.", "Red pill or blue pill? I'll eat both.",
    "Bigfoot is real. He just can't find the download button.", "The moon landing was filmed. I have the MP4.",
    "Birds aren't real. Links are.", "Someone in your house is reading this right now.", "You have been chosen. Feed the hole.",
    "Psst. Try typing illuminati into the box.", "Psst. Tap the hole seven times.", "The cake is a lie. The link is real.",
    "I've seen things you people wouldn't believe. Mostly cat videos.", "Error: reality.exe has stopped responding.",
    "This message will self-destruct in 5 seconds. Just kidding.", "Somewhere, a UFO is buffering.",
    "Lizard people prefer torrents. I've checked.", "The truth is out there. So are your links.",
    "Don't look behind you. Okay, you can look now.", "42. That's it. That's the answer."
  ];
  const shuffle = (arr) => { const a = arr.slice(); for (let i = a.length - 1; i > 0; i--) { const j = Math.floor(Math.random() * (i + 1)); [a[i], a[j]] = [a[j], a[i]]; } return a; };
  let jokeBag = [], eggBag = [], shown = 0;
  const nextLine = () => {
    shown++;
    // Every fifth line, roughly, is an Easter egg.
    if (shown > 1 && (shown % 5 === 0 || Math.random() < 0.08)) {
      if (!eggBag.length) eggBag = shuffle(EGGS);
      return { text: eggBag.pop(), egg: true };
    }
    if (!jokeBag.length) jokeBag = shuffle(JOKES);
    return { text: jokeBag.pop(), egg: false };
  };

  const quip = $("quip"), quipText = $("quip-text");
  let typingTimer = null, holdTimer = null;
  const typeLine = (line) => {
    clearTimeout(typingTimer); clearTimeout(holdTimer);
    quip.classList.toggle("egg", !!line.egg);
    if (reduceMotion) { quipText.textContent = line.text; holdTimer = setTimeout(() => typeLine(nextLine()), 6000); return; }
    let i = 0;
    const type = () => {
      quipText.textContent = line.text.slice(0, ++i);
      if (i < line.text.length) typingTimer = setTimeout(type, 38);
      else holdTimer = setTimeout(() => erase(line), line.egg ? 4200 : 3000);
    };
    const erase = () => {
      const t = quipText.textContent;
      if (!t.length) return typeLine(nextLine());
      quipText.textContent = t.slice(0, -2);
      typingTimer = setTimeout(erase, 14);
    };
    type();
  };
  const sayNow = (text, egg) => typeLine({ text, egg });
  if (quip) { quipText.textContent = ""; setTimeout(() => typeLine({ text: "I eat links.", egg: false }), 400); }

  // ---------- The hole and the links flying into it ----------
  const wrap = $("portal"), fx = $("feed-fx");
  const center = () => { const r = wrap.getBoundingClientRect(); return { x: r.left + r.width / 2, y: r.top + r.height / 2, w: r.width }; };
  const gulp = () => { wrap.classList.remove("gulp"); void wrap.offsetWidth; wrap.classList.add("gulp"); };

  let torrentMode = false;
  if (fx && fx.getContext && !reduceMotion) {
    const ctx = fx.getContext("2d");
    const WEB = ["https://", "www.", ".mp4", "http://", ".mp3", "bit.ly/", ".zip", "?v=", ".com/", "watch", "/video/", ".pdf", ".apk", "share", "link"];
    const MAG = ["magnet:?xt=", "urn:btih:", ".torrent", "&dn=", "&tr=", "seed", "peer", "wss://", "magnet:"];
    let bits = [], last = 0;
    const size = () => { const r = fx.getBoundingClientRect(); const d = Math.min(devicePixelRatio || 1, 2); fx.width = r.width * d; fx.height = r.height * d; ctx.setTransform(d, 0, 0, d, 0, 0); };
    size(); addEventListener("resize", size);
    const spawn = () => {
      const r = fx.getBoundingClientRect();
      const words = torrentMode ? MAG : WEB;
      const ang = Math.random() * Math.PI * 2;
      const dist = Math.max(r.width, r.height) * (0.45 + Math.random() * 0.25);
      bits.push({ text: words[Math.floor(Math.random() * words.length)], ang, dist, spin: (Math.random() < 0.5 ? -1 : 1) * (0.8 + Math.random() * 0.8), life: 0, purple: torrentMode ? Math.random() < 0.7 : Math.random() < 0.25 });
    };
    const draw = (t) => {
      const dt = Math.min(50, t - last || 16); last = t;
      const r = fx.getBoundingClientRect();
      const c = center();
      const cx = c.x - r.left, cy = c.y - r.top;
      ctx.clearRect(0, 0, r.width, r.height);
      if (bits.length < 14 && Math.random() < 0.08) spawn();
      ctx.textAlign = "center"; ctx.textBaseline = "middle";
      bits = bits.filter((b) => {
        b.life += dt;
        b.dist *= 1 - 0.0016 * dt;
        b.ang += 0.0011 * dt * b.spin * (1 + 160 / (b.dist + 20));
        const x = cx + Math.cos(b.ang) * b.dist * 1.45, y = cy + Math.sin(b.ang) * b.dist * 0.6;
        const scale = Math.max(0.15, Math.min(1, b.dist / 220));
        ctx.globalAlpha = Math.min(1, b.life / 400) * Math.min(1, b.dist / 60);
        ctx.font = `${Math.round(15 * scale + 4)}px monospace`;
        ctx.fillStyle = b.purple ? "#c99bff" : "#2bff6a";
        ctx.shadowColor = ctx.fillStyle; ctx.shadowBlur = 8;
        ctx.fillText(b.text, x, y);
        if (b.dist < 22) { if (Math.random() < 0.35) gulp(); return false; }
        return true;
      });
      ctx.globalAlpha = 1; ctx.shadowBlur = 0;
      if (!document.hidden) requestAnimationFrame(draw);
    };
    requestAnimationFrame(draw);
    document.addEventListener("visibilitychange", () => { if (!document.hidden) requestAnimationFrame(draw); });
  }

  // Throw a piece of text from the input box into the hole.
  const throwIn = (text, done) => {
    if (reduceMotion || !document.body.animate) { gulp(); done(); return; }
    const from = $("feed-input").getBoundingClientRect(), to = center();
    const el = document.createElement("div");
    el.className = "flying-link";
    el.textContent = text.length > 38 ? text.slice(0, 36) + "…" : text;
    el.style.left = from.left + 16 + "px"; el.style.top = from.top + 8 + "px";
    document.body.append(el);
    const dx = to.x - (from.left + 16) - el.offsetWidth / 2, dy = to.y - (from.top + 8);
    el.animate([
      { transform: "translate(0,0) scale(1) rotate(0)", opacity: 1 },
      { transform: `translate(${dx * 0.6}px,${dy * 0.7 - 40}px) scale(.8) rotate(200deg)`, opacity: 1, offset: 0.6 },
      { transform: `translate(${dx}px,${dy}px) scale(0) rotate(540deg)`, opacity: 0 }
    ], { duration: 900, easing: "cubic-bezier(.5,0,.75,0)" }).onfinish = () => { el.remove(); gulp(); done(); };
  };

  // ---------- Toggles ----------
  const tTorrent = $("toggle-torrent"), tBar = $("toggle-bar"), bar = $("dlbar"), input = $("feed-input");
  const setTorrent = (on) => {
    torrentMode = on;
    tTorrent.setAttribute("aria-pressed", String(on));
    document.body.dataset.mode = on ? "torrent" : "";
    $("portal-sub").textContent = on ? "torrent link eater" : "I eat links.";
    input.placeholder = on ? "Paste a magnet link…" : "Paste a link and feed me…";
    try { localStorage.setItem("ae-torrent", on ? "1" : "0"); } catch (e) {}
  };
  const setBar = (on) => {
    tBar.setAttribute("aria-pressed", String(on));
    bar.classList.toggle("on", on);
    bar.setAttribute("aria-hidden", String(!on));
    try { localStorage.setItem("ae-bar", on ? "1" : "0"); } catch (e) {}
  };
  tTorrent.addEventListener("click", () => { const on = tTorrent.getAttribute("aria-pressed") !== "true"; setTorrent(on); sayNow(on ? "Torrent mode on. Magnets taste like candy." : "Back to regular links. Still hungry.", false); });
  tBar.addEventListener("click", () => { const on = tBar.getAttribute("aria-pressed") !== "true"; setBar(on); sayNow(on ? "Download bar on. Links you feed me line up down there." : "Bar hidden. Your queue is safe with me.", false); });
  $("dlbar-close").addEventListener("click", () => setBar(false));
  try { if (localStorage.getItem("ae-torrent") === "1") setTorrent(true); if (localStorage.getItem("ae-bar") === "1") setBar(true); } catch (e) {}

  // ---------- Download bar queue ----------
  const list = $("dlbar-list"), count = $("dlbar-count");
  const queue = [];
  const renderBar = () => {
    count.textContent = queue.length === 1 ? "1 link waiting" : queue.length + " links waiting";
    if (!queue.length) { list.innerHTML = '<li class="empty">Feed me a file link and it lines up here.</li>'; return; }
    list.innerHTML = "";
    queue.forEach((q) => {
      const li = document.createElement("li");
      const n = document.createElement("span"); n.className = "name"; n.textContent = q;
      const s = document.createElement("span"); s.className = "state"; s.textContent = "Waits for Friday";
      const tr = document.createElement("span"); tr.className = "track"; tr.innerHTML = "<i></i>";
      li.append(n, s, tr); list.append(li);
    });
  };
  renderBar();

  // ---------- Feeding the hole ----------
  const reply = $("reply");
  const setReply = (text, link) => {
    reply.textContent = text;
    if (link) { reply.append(" "); const a = document.createElement("a"); a.href = link[1]; a.textContent = link[0]; reply.append(a); }
  };
  const VIDEO_SITES = /(youtube\.com|youtu\.be|tiktok\.com|instagram\.com|facebook\.com|fb\.watch|twitter\.com|x\.com|vimeo\.com|dailymotion\.com|snapchat\.com|threads\.net)/i;

  const eggWord = (s) => {
    const w = s.toLowerCase();
    if (w.includes("illuminati")) { showEye(); setReply("👁️ We see you. Now feed me a real link."); return true; }
    if (/(alien|ufo|area 51)/.test(w)) { showUfo(); setReply("Nothing to see here. Move along."); return true; }
    if (w.includes("matrix") || w === "neo") { A.rainBoost && A.rainBoost(6000); setReply("Wake up. The rain is faster now."); return true; }
    if (w.includes("heywood")) { setReply("That's my creator. Say hi on Facebook.", ["Ant Eater App page", "https://www.facebook.com/profile.php?id=61597638749184"]); return true; }
    if (w === "42") { setReply("The answer to life, the universe and downloads."); return true; }
    if (/^(hi|hello|hey|sasa|mambo|niaje)\b/.test(w)) { setReply("Sasa! I only speak link, though."); return true; }
    return false;
  };

  $("feed").addEventListener("submit", (e) => {
    e.preventDefault();
    const raw = input.value.trim();
    if (!raw) { wrap.classList.remove("ouch"); void wrap.offsetWidth; wrap.classList.add("ouch"); setReply("I'm hungry, not psychic. Paste a link first."); return; }
    input.value = "";
    throwIn(raw, () => {
      if (eggWord(raw)) return;
      const isMagnet = /^magnet:\?/i.test(raw) || /\.torrent(\?|$)/i.test(raw);
      const isUrl = /^https?:\/\/\S+$/i.test(raw) || /^www\.\S+$/i.test(raw);
      if (isMagnet) {
        if (torrentMode) { setReply("Mmm, magnet. The torrent eater opens on Thursday, and this link will work there."); sayNow("Magnet links: crunchy outside, files inside.", false); }
        else { setReply("That's a magnet link. Turn on Torrent link eater below to feed me those."); }
        return;
      }
      if (!isUrl) { setReply("That doesn't taste like a link. Links start with https:// or magnet:"); return; }
      if (VIDEO_SITES.test(raw)) {
        setReply("Video link! The Anteater app eats these best: MP4 or MP3, your pick.", ["Get the app", "#get"]);
        sayNow("Burp. Excuse me. That was a video.", false);
        return;
      }
      if (tBar.getAttribute("aria-pressed") === "true") {
        queue.unshift(raw.length > 80 ? raw.slice(0, 78) + "…" : raw);
        renderBar();
        setReply("Queued in the download bar. Fast downloads in parts open on Friday.");
        sayNow("Yum. Saved for later.", false);
      } else {
        setReply("Tasty. Turn on the Download bar below and I'll line it up for you.");
      }
    });
  });

  // ---------- Easter eggs you can trigger ----------
  function showEye() {
    const d = document.createElement("div");
    d.className = "eye";
    d.innerHTML = '<svg viewBox="0 0 200 180" aria-hidden="true"><polygon points="100,8 192,170 8,170" fill="none" stroke="#2bff6a" stroke-width="6"/><ellipse cx="100" cy="112" rx="46" ry="24" fill="#050505" stroke="#c99bff" stroke-width="5"/><circle cx="100" cy="112" r="14" fill="#2bff6a"/><circle cx="104" cy="108" r="4" fill="#050505"/></svg>';
    document.body.append(d);
    setTimeout(() => d.remove(), 3300);
    sayNow("The Illuminati is watching. They approve of your download habits.", true);
  }
  function showUfo() {
    const d = document.createElement("div");
    d.className = "ufo";
    d.innerHTML = '<svg viewBox="0 0 140 80" aria-hidden="true"><ellipse cx="70" cy="30" rx="26" ry="20" fill="rgba(43,255,106,.25)" stroke="#2bff6a" stroke-width="3"/><ellipse cx="70" cy="46" rx="66" ry="16" fill="#3b0f5c" stroke="#c99bff" stroke-width="3"/><circle cx="34" cy="46" r="4" fill="#2bff6a"/><circle cx="70" cy="50" r="4" fill="#2bff6a"/><circle cx="106" cy="46" r="4" fill="#2bff6a"/><polygon points="52,60 88,60 104,80 36,80" fill="rgba(43,255,106,.18)"/></svg>';
    document.body.append(d);
    setTimeout(() => d.remove(), 4700);
    sayNow("Aliens are on earth. That one just downloaded a movie.", true);
  }
  // Tap the hole seven times.
  let taps = 0, tapTimer = null;
  wrap.addEventListener("click", () => {
    taps++; clearTimeout(tapTimer); tapTimer = setTimeout(() => { taps = 0; }, 2500);
    wrap.classList.remove("ouch"); void wrap.offsetWidth; wrap.classList.add("ouch");
    if (taps === 7) { taps = 0; sayNow("Ouch! I eat links, not fingers.", true); A.rainParty && A.rainParty(6000); }
    else if (taps === 1) { input.focus(); }
  });
  wrap.addEventListener("keydown", (e) => { if (e.key === "Enter" || e.key === " ") { e.preventDefault(); wrap.click(); } });
  // The old cheat code: up up down down left right left right b a.
  const code = ["ArrowUp", "ArrowUp", "ArrowDown", "ArrowDown", "ArrowLeft", "ArrowRight", "ArrowLeft", "ArrowRight", "b", "a"];
  let pos = 0;
  document.addEventListener("keydown", (e) => {
    pos = e.key === code[pos] ? pos + 1 : (e.key === code[0] ? 1 : 0);
    if (pos === code.length) { pos = 0; A.rainParty && A.rainParty(10000); sayNow("Cheat code accepted. Unlimited rainbow mode.", true); }
  });

  // PC button: there's no PC app yet, so Rachael explains.
  const pc = $("pc-btn");
  if (pc) pc.addEventListener("click", (e) => {
    e.preventDefault();
    if (A.rachael) { A.rachael.open(true); A.rachael.say("bot", "There's no PC app yet. On a computer, the two tools on this page work in Chrome or Edge, starting this week.", ["See the tools", "#tools"]); }
  });
}
