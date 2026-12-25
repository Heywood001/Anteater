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
    "Magnet links? Those are dessert.", "No pop-ups. Just appetite.", "Links in, files out. That's the whole recipe.",
    "Night bundles were made for me.", "I don't sleep. I digest.", "Feed me after midnight. Nothing bad happens. Promise.",
    "Some collect stamps. I collect links.", "I chew in several parts at once. Very polite.", "Long link? Long slurp.",
    "Short link? Snack size.", "Error 404: hunger not found. Kidding, I'm starving.", "I speak fluent https.",
    "My favourite letters: www.", "Copy. Paste. Feast.", "Every link deserves a home. Mine is this bar.",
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
    "Psst. Try typing illuminati into the box.", "Psst. Tap my name seven times.", "The cake is a lie. The link is real.",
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
  A.say = sayNow;
  if (quip) { quipText.textContent = ""; setTimeout(() => typeLine({ text: "I eat links.", egg: false }), 400); }

  // ---------- The oval stays still; the link bar does the eating ----------
  // Its edge turns like the rings in the app, and speeds up while it chews.
  const wrap = $("portal"), feedForm = $("feed");
  let torrentMode = false;
  const gulp = () => { feedForm.classList.remove("eating"); void feedForm.offsetWidth; feedForm.classList.add("eating"); setTimeout(() => feedForm.classList.remove("eating"), 1600); };
  const throwIn = (text, done) => { gulp(); setTimeout(done, reduceMotion ? 0 : 520); };

  // ---------- Toggles ----------
  const tTorrent = $("toggle-torrent"), tBar = $("toggle-bar"), bar = $("dlbar"), input = $("feed-input");
  const setTorrent = (on) => {
    torrentMode = on;
    tTorrent.setAttribute("aria-pressed", String(on));
    document.body.dataset.mode = on ? "torrent" : "";
    const tp = $("torrent-panel"); if (tp) tp.hidden = !on;
    $("portal-sub").textContent = on ? "Torrent link eater" : "I eat links.";
    input.placeholder = on ? "Paste a magnet link…" : "Paste a link and feed me…";
    try { localStorage.setItem("ae-torrent", on ? "1" : "0"); } catch (e) {}
  };
  const drop = $("droptarget");
  // The download bar and the drop ring are always on screen, like IDM.
  // The toggle (and the bar's own arrow) open or close the list of downloads.
  const barToggle = $("dlbar-close");
  const setBar = (on) => {
    tBar.setAttribute("aria-pressed", String(on));
    bar.classList.toggle("open", on);
    barToggle.setAttribute("aria-expanded", String(on));
    barToggle.textContent = on ? "▾" : "▴";
    try { localStorage.setItem("ae-bar", on ? "1" : "0"); } catch (e) {}
  };
  bar.classList.add("on"); bar.setAttribute("aria-hidden", "false");
  if (drop) drop.classList.add("on");
  const torrentSoon = tTorrent.dataset.soon === "1";
  if (torrentSoon) tTorrent.addEventListener("click", () => sayNow("The torrent eater is coming soon. Magnets will have to wait a little.", false));
  else tTorrent.addEventListener("click", () => { const on = tTorrent.getAttribute("aria-pressed") !== "true"; setTorrent(on); sayNow(on ? "Torrent mode on. Magnets taste like candy." : "Back to regular links. Still hungry.", false); });
  tBar.addEventListener("click", () => { const on = tBar.getAttribute("aria-pressed") !== "true"; setBar(on); sayNow(on ? "Download bar open. Your files line up down there." : "Bar folded away. Your queue is safe with me.", false); });
  barToggle.addEventListener("click", () => setBar(!bar.classList.contains("open")));
  $("dlbar-title").addEventListener("click", () => setBar(!bar.classList.contains("open")));
  A.showBar = () => setBar(true);

  // ---------- IDM-style floating drop target ----------
  // Drag it anywhere. Drop a link on it (or anywhere on the page) to download.
  // Tap it to show or hide the download bar. Paste a link anywhere on the page too.
  const eat = (text) => { input.value = text.trim(); feedForm.requestSubmit ? feedForm.requestSubmit() : feedForm.dispatchEvent(new Event("submit", { cancelable: true })); };
  const linkFrom = (dt) => {
    const uri = (dt.getData("text/uri-list") || "").split(/\r?\n/).find((l) => l && !l.startsWith("#"));
    return (uri || dt.getData("text/plain") || "").trim();
  };
  if (drop) {
    try { const p = JSON.parse(localStorage.getItem("ae-drop") || "null"); if (p) { drop.style.left = p.x + "px"; drop.style.top = p.y + "px"; drop.style.right = "auto"; drop.style.bottom = "auto"; } } catch (e) {}
    let sx = 0, sy = 0, ox = 0, oy = 0, moved = false, down = false;
    drop.addEventListener("pointerdown", (e) => { down = true; moved = false; sx = e.clientX; sy = e.clientY; const r = drop.getBoundingClientRect(); ox = r.left; oy = r.top; drop.setPointerCapture(e.pointerId); });
    drop.addEventListener("pointermove", (e) => {
      if (!down) return;
      const dx = e.clientX - sx, dy = e.clientY - sy;
      if (!moved && Math.hypot(dx, dy) < 6) return;
      moved = true; drop.classList.add("dragging");
      const x = Math.max(4, Math.min(innerWidth - 82, ox + dx)), y = Math.max(66, Math.min(innerHeight - 82, oy + dy));
      Object.assign(drop.style, { left: x + "px", top: y + "px", right: "auto", bottom: "auto" });
    });
    drop.addEventListener("pointerup", () => {
      down = false; drop.classList.remove("dragging");
      if (moved) { const r = drop.getBoundingClientRect(); try { localStorage.setItem("ae-drop", JSON.stringify({ x: r.left, y: r.top })); } catch (e) {} }
      else setBar(!bar.classList.contains("open"));
    });
    ["dragenter", "dragover"].forEach((ev) => drop.addEventListener(ev, (e) => { e.preventDefault(); drop.classList.add("over"); }));
    drop.addEventListener("dragleave", () => drop.classList.remove("over"));
    drop.addEventListener("drop", (e) => { e.preventDefault(); e.stopPropagation(); drop.classList.remove("over"); pageDrop.classList.remove("on"); const l = linkFrom(e.dataTransfer); if (l) eat(l); });
  }
  // Drop a link anywhere on the home page.
  const pageDrop = $("page-drop");
  let dragDepth = 0;
  const isLinkDrag = (e) => [...(e.dataTransfer?.types || [])].some((t) => t === "text/uri-list" || t === "text/plain");
  document.addEventListener("dragenter", (e) => { if (!isLinkDrag(e) || e.target.closest?.("#tor-drop")) return; dragDepth++; pageDrop.classList.add("on"); });
  document.addEventListener("dragleave", () => { dragDepth = Math.max(0, dragDepth - 1); if (!dragDepth) pageDrop.classList.remove("on"); });
  document.addEventListener("dragover", (e) => { if (isLinkDrag(e) && !e.target.closest?.("#tor-drop")) e.preventDefault(); });
  document.addEventListener("drop", (e) => {
    dragDepth = 0; pageDrop.classList.remove("on");
    if (e.target.closest?.("#tor-drop") || !isLinkDrag(e)) return;
    e.preventDefault(); const l = linkFrom(e.dataTransfer); if (l) eat(l);
  });
  // Paste a link anywhere (not inside a box) and it goes straight in, like IDM catching links.
  document.addEventListener("paste", (e) => {
    const el = document.activeElement;
    if (el && (el.tagName === "INPUT" || el.tagName === "TEXTAREA" || el.isContentEditable)) return;
    const t = (e.clipboardData?.getData("text") || "").trim();
    if (/^(https?:\/\/|magnet:\?|www\.)\S+$/i.test(t)) { e.preventDefault(); eat(t); }
  });
  try { if (!torrentSoon && localStorage.getItem("ae-torrent") === "1") setTorrent(true); setBar(localStorage.getItem("ae-bar") !== "0"); } catch (e) { setBar(true); }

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

  feedForm.addEventListener("submit", (e) => {
    e.preventDefault();
    const raw = input.value.trim();
    if (!raw) { wrap.classList.remove("ouch"); void wrap.offsetWidth; wrap.classList.add("ouch"); setReply("I'm hungry, not psychic. Paste a link first."); return; }
    input.value = "";
    throwIn(raw, () => {
      if (eggWord(raw)) return;
      const isMagnet = /^magnet:\?/i.test(raw) || /\.torrent(\?|$)/i.test(raw);
      const isUrl = /^https?:\/\/\S+$/i.test(raw) || /^www\.\S+$/i.test(raw);
      if (isMagnet) {
        if (torrentMode && window.AnteaterTorrent) { setReply("Mmm, magnet. It's downloading below."); sayNow("Magnet links: crunchy outside, files inside.", false); window.AnteaterTorrent.add(raw); $("torrent-panel").scrollIntoView({ behavior: reduceMotion ? "auto" : "smooth", block: "start" }); }
        else if (torrentSoon) { setReply("That's a magnet link. The torrent eater is coming soon."); }
        else { setReply("That's a magnet link. Turn on Torrent link eater below to feed me those."); }
        return;
      }
      if (!isUrl) { setReply("That doesn't taste like a link. Links start with https:// or magnet:"); return; }
      if (VIDEO_SITES.test(raw)) {
        setReply("Video link! The Anteater app eats these best: MP4 or MP3, your pick.", ["Get the app", "#get"]);
        sayNow("Burp. Excuse me. That was a video.", false);
        return;
      }
      if (window.AnteaterLinks && !VIDEO_SITES.test(raw)) {
        setBar(true);
        const url = /^www\./i.test(raw) ? "https://" + raw : raw;
        window.AnteaterLinks.add(url);
        setReply("In the download bar now. Big files come in 6 parts at once.");
        sayNow("Yum. Chewing in 6 parts.", false);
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
  const title = document.querySelector(".ov-title");
  title.style.cursor = "pointer";
  title.addEventListener("click", (e) => {
    taps++; clearTimeout(tapTimer); tapTimer = setTimeout(() => { taps = 0; }, 2500);
    wrap.classList.remove("ouch"); void wrap.offsetWidth; wrap.classList.add("ouch");
    if (taps === 7) { taps = 0; sayNow("Ouch! I eat links, not fingers.", true); A.rainParty && A.rainParty(6000); }

  });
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
    if (A.rachael) { A.rachael.open(true); A.rachael.say("bot", "There's no PC app yet. On a computer, the two tools on this page work in Chrome, Edge or Firefox.", ["See the tools", "#tools"]); }
  });
}
