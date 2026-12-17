#!/usr/bin/env python3
"""Builds the Anteater website pages in site/ from one shared header and footer.
Run: python3 tools/build_site.py   (no packages needed)"""
from pathlib import Path

SITE = Path(__file__).resolve().parent.parent / "site"
FB = "https://www.facebook.com/profile.php?id=61597638749184"
REL = "https://github.com/Heywood001/Anteater/releases"
APK = REL + "/latest/download/anteater-arm64.apk"
APK_OLD = REL + "/latest/download/anteater-armv7.apk"

PAGES = [  # file, nav label, title, description
    ("about.html", "About", "About us", "Who makes Anteater and why."),
    ("features.html", "Features", "Features", "What the Anteater app and website can do."),
    ("install.html", "Install", "How to install", "Install the Anteater Android app in four steps."),
    ("pricing.html", "Pricing", "Pricing", "Five free downloads, then KES 20 for a day of unlimited downloads."),
    ("terms.html", "Terms", "Terms of use", "Terms for using the Anteater app and website."),
    ("privacy.html", "Privacy", "Privacy", "How the Anteater app and website handle your data."),
]

def head(title, desc, home=False):
    full = "Anteater: I eat links." if home else f"{title} · Anteater"
    return f"""<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>{full}</title>
<meta name="description" content="{desc}">
<meta name="theme-color" content="#050505">
<meta property="og:title" content="{full}">
<meta property="og:description" content="{desc}">
<meta property="og:image" content="assets/share.jpg">
<meta property="og:type" content="website">
<link rel="icon" href="assets/favicon.png" type="image/png">
<link rel="apple-touch-icon" href="assets/apple-touch-icon.png">
<link rel="preconnect" href="https://fonts.googleapis.com">
<link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
<link href="https://fonts.googleapis.com/css2?family=Changa:wght@400;600;700&display=swap" rel="stylesheet">
<link rel="stylesheet" href="assets/style.css">
</head>
"""

def top(current):
    links = "\n      ".join(
        f'<a href="{f}"{" aria-current=\"page\"" if f == current else ""}>{label}</a>' for f, label, _, _ in PAGES)
    return f"""<a class="skip" href="#main">Skip to content</a>
<canvas id="rain" aria-hidden="true"></canvas>
<header class="top">
  <div class="wrap">
    <a class="brand" href="index.html"><img src="assets/favicon.png" alt="" width="34" height="34">ANTEATER</a>
    <nav class="nav" aria-label="Main">
      {links}
    </nav>
  </div>
</header>
"""

FOOT = f"""<footer>
  <div class="wrap">
    <span>© <span id="year">2026</span> Anteater is a product of ATLAS LLC. Only download what you have the right to save.</span>
    <nav aria-label="Footer">
      <a href="terms.html#takedown">Copyright and takedowns</a>
      <a href="{FB}" rel="noopener">Facebook</a>
      <a href="{REL}" rel="noopener">All releases</a>
    </nav>
    <p class="sisters">More from ATLAS: <a href="https://jazawatu.co.ke" rel="noopener">Jaza Watu</a> · <a href="https://unbiasedplanet.co.ke" rel="noopener">Unbiased Planet</a></p>
  </div>
</footer>
"""

def page(file, title, desc, body):
    html = head(title, desc) + '<body class="inner">\n' + top(file) + \
        f'<main id="main" class="page"><div class="wrap doc">\n{body}\n</div></main>\n' + FOOT + \
        '<script src="assets/site.js" defer></script>\n</body>\n</html>\n'
    (SITE / file).write_text(html)

HOME = f"""<main id="main" class="page">
  <section class="stage" aria-label="Feed Anteater a link">
    <div class="hero-bar" id="portal">
      <div class="hero-in">
        <p class="ov-title">ANTEATER</p>
        <p class="ov-sub" id="portal-sub">I eat links.</p>
        <form class="feed" id="feed" autocomplete="off">
          <label class="skip" for="feed-input">Link to feed Anteater</label>
          <input id="feed-input" type="text" inputmode="url" placeholder="Paste a link and feed me…" spellcheck="false">
          <button class="btn btn-main" type="submit">Feed it</button>
        </form>
      </div>
    </div>
    <p class="quip" id="quip" aria-live="off"><span id="quip-text">I eat links.</span><span class="cursor" aria-hidden="true">&nbsp;</span></p>
    <p class="reply" id="reply" aria-live="polite"></p>
  </section>

  <section class="block" id="tools" aria-labelledby="tools-title">
    <div class="wrap">
      <h2 id="tools-title">Switch on a tool</h2>
      <p class="sub">Two web tools that work alongside the app, on a phone or a computer.</p>
      <div class="toggles">
        <button class="toggle" id="toggle-torrent" type="button" aria-pressed="false">
          <span class="switch" aria-hidden="true"></span>
          <span><strong class="t">Torrent link eater <span class="tag live">New</span></strong>
          <span class="d">Feed the bar a magnet link or a .torrent file and download it right in your browser.</span></span>
        </button>
        <button class="toggle" id="toggle-bar" type="button" aria-pressed="false">
          <span class="switch" aria-hidden="true"></span>
          <span><strong class="t">Download list <span class="tag live">Open</span></strong>
          <span class="d">Like IDM: the bar at the bottom of the screen and the green drop ring are always there. Big files come in 6 parts, with pause and resume.</span></span>
        </button>
      </div>
    </div>
  </section>

  <section class="block torrent" id="torrent-panel" hidden aria-labelledby="tor-title">
    <div class="wrap">
      <h2 id="tor-title">Torrent link eater</h2>
      <p class="sub">Feed the bar a magnet link, or drop a .torrent file here. Downloads happen in your browser.</p>
      <div class="tor-consent" id="tor-consent" hidden>
        <p>While a torrent downloads, other people sharing the same file can see your IP address. Only download what you have the right to save.</p>
        <button class="btn btn-main" type="button" id="tor-consent-ok">Got it, start</button>
      </div>
      <div class="tor-drop" id="tor-drop">
        <label class="btn btn-ghost">Choose a .torrent file<input type="file" id="tor-file" accept=".torrent,application/x-bittorrent" hidden></label>
        <label class="btn btn-ghost">Share my own file<input type="file" id="tor-seed" hidden></label>
        <span class="tor-hint">or drop a .torrent file anywhere in this box</span>
      </div>
      <div class="tor-share" id="tor-share" hidden>
        <label for="tor-magnet">Your magnet link: send it to whoever should get the file</label>
        <div class="tor-copyrow"><input id="tor-magnet" readonly><button class="btn btn-main" type="button" id="tor-copy">Copy</button></div>
      </div>
      <p class="tor-note" id="tor-note" aria-live="polite"></p>
      <ul class="tor-list" id="tor-list"></ul>
    </div>
  </section>

  <section class="block" id="get" aria-labelledby="get-title">
    <div class="wrap">
      <h2 id="get-title">Get Anteater</h2>
      <p class="sub">Paste or share a video link in the app, pick MP4 or MP3, and it's saved on your phone.</p>
      <div class="downloads">
        <a class="btn btn-main pulse" href="{APK}">Download for Android</a>
        <a class="btn btn-ghost" href="{APK_OLD}">Android, older phones</a>
        <a class="btn btn-soon" id="pc-btn" href="#tools">PC: coming soon</a>
      </div>
      <p class="version" data-app-version>Android app v0.2.1</p>
      <p class="price-line"><b>5 downloads free.</b> Then sign in, and <b>KES 20</b> by M-Pesa gets you unlimited downloads for a whole day. <a href="pricing.html">How it works</a></p>
    </div>
  </section>

  <section class="block" aria-labelledby="more-title">
    <div class="wrap">
      <h2 id="more-title">Everything else</h2>
      <p class="sub">Each opens its own page. They're in the menu at the top too.</p>
      <div class="tiles">
        <a class="tile" href="about.html"><i>→</i><b>About us</b><span>Who makes Anteater, and why.</span></a>
        <a class="tile" href="features.html"><i>→</i><b>Features</b><span>What the app and the web tools do.</span></a>
        <a class="tile" href="install.html"><i>→</i><b>How to install</b><span>Four steps to get the app on your phone.</span></a>
        <a class="tile" href="pricing.html"><i>→</i><b>Pricing</b><span>5 free, then KES 20 a day.</span></a>
        <a class="tile" href="terms.html"><i>→</i><b>Terms</b><span>Fair use, and how takedowns work.</span></a>
        <a class="tile" href="privacy.html"><i>→</i><b>Privacy</b><span>Your links stay on your device.</span></a>
      </div>
    </div>
  </section>
</main>

<aside class="dlbar on" id="dlbar" aria-label="Downloads">
  <div class="dlbar-head"><b id="dlbar-title" role="button" tabindex="0">⇣ Downloads</b><span class="count" id="dlbar-count">empty</span><button type="button" class="dl-head-btn" id="dl-pauseall">Pause all</button><button type="button" class="dl-head-btn" id="dl-clear">Clear done</button><button type="button" id="dlbar-close" aria-label="Open or close the download list" aria-expanded="false">▴</button></div>
  <ul id="dlbar-list"></ul>
</aside>
<button class="droptarget on" id="droptarget" type="button" aria-label="Anteater drop target: drag a link here to download it, or tap to show the download bar">
  <span class="ring"></span><span class="lbl"><span>DROP<small>links here</small></span></span>
</button>
<div class="page-drop" id="page-drop" aria-hidden="true">Drop it. I'll eat it.</div>
<div class="dl-qr" id="dl-qr" hidden role="dialog" aria-label="Open this link on your phone">
  <div class="dl-qr-box"><button type="button" id="dl-qr-close" aria-label="Close">×</button>
    <p><b>Scan with your phone</b> to open this link there, then share it to the Anteater app.</p>
    <div class="qr"></div><p class="qr-url"></p></div>
</div>
"""

def build():
    (SITE / "index.html").write_text(
        head("Home", "Anteater eats links: paste or share a link and save the video or song. Free Android app, plus web tools for torrents and fast downloads.", home=True)
        + "<body>\n" + top("index.html") + HOME + FOOT
        + '<script src="assets/site.js" defer></script>\n<script src="assets/home.js" defer></script>\n<script src="assets/torrent.js" defer></script>\n<script src="assets/vendor/qrcode.js" defer></script>\n<script src="assets/links.js" defer></script>\n</body>\n</html>\n')

    page("about.html", "About us", PAGES[0][3], f"""<h1>About us</h1>
<p class="lede">Anteater is made in Kenya by ATLAS LLC. It does one thing well: it eats links and gives you the file.</p>
<h2>Why Anteater</h2>
<p>Saving a video or a song you're allowed to keep shouldn't mean dodging pop-ups and fake download buttons. Anteater keeps it simple: paste the link, pick MP4 or MP3, and it's on your phone.</p>
<h2>What we care about</h2>
<div class="cards">
  <div class="card"><h3>No ads</h3><p>No banners and no pop-ups, in the app or on this site.</p></div>
  <div class="card"><h3>Your files stay yours</h3><p>Downloads go straight to your device, never through our servers.</p></div>
  <div class="card"><h3>Fair to creators</h3><p>We don't host, list or search for anyone's videos or torrents.</p></div>
  <div class="card"><h3>Built for Kenyan data</h3><p>Fast, light, and made for downloads that survive a dropped connection.</p></div>
</div>
<h2>Who's behind it</h2>
<p>Anteater is built by Heywood at ATLAS LLC. Say hi, report a bug or suggest a feature on our <a href="{FB}" rel="noopener">Facebook page</a>.</p>""")

    page("features.html", "Features", PAGES[1][3], f"""<h1>Features</h1>
<p class="lede">The Android app saves videos and songs. The website eats torrents and pulls big files in parts, like IDM.</p>
<h2>In the Android app now</h2>
<div class="cards">
  <div class="card"><h3>Share or paste</h3><p>Tap Share in any app and pick Anteater, or paste the link and tap Feed it.</p></div>
  <div class="card"><h3>MP4 or MP3</h3><p>Save the video, or just the audio, in the quality you choose.</p></div>
  <div class="card"><h3>One folder</h3><p>Everything lands in Downloads/Anteater, ready offline.</p></div>
  <div class="card"><h3>Keeps itself current</h3><p>Anteater updates its video engine when it starts, so links keep working.</p></div>
</div>
<h2>On the website</h2>
<div class="cards">
  <div class="card"><h3>Torrent link eater</h3><p>Paste a magnet link or drop a .torrent file and download it in your browser, or share your own file with a magnet link. Live now.</p></div>
  <div class="card"><h3>Download bar</h3><p>Like IDM: big files in 6 parts at once, pause, resume even after closing the tab, and a queue. Live now, for links whose site allows web downloads.</p></div>
</div>
<h2>Coming next</h2>
<ul>
  <li>Fast downloads in parts, with resume, inside the app</li>
  <li>Magnet and torrent downloads inside the app</li>
  <li>Wi-Fi-only and night-time downloads to save your bundles</li>
  <li>Send a link from your computer to your phone with a QR code</li>
</ul>
<p class="note">Torrent peers can see your IP address while you share a file. Only download what you have the right to save.</p>""")

    page("install.html", "How to install", PAGES[2][3], f"""<h1>How to install</h1>
<p class="lede">Anteater comes straight from us, not from the Play Store, so Android asks you to allow it once.</p>
<ol class="steps">
  <li><span>Tap <a href="{APK}"><b>Download for Android</b></a>. Most phones from the last few years use this one.</span></li>
  <li><span>Open the downloaded file when it finishes.</span></li>
  <li><span>If Android asks, allow installs from your browser, then tap <b>Install</b>.</span></li>
  <li><span>Open Anteater, paste a link and tap <b>Feed it</b>.</span></li>
</ol>
<p class="note">Won't install? Try the <a href="{APK_OLD}">version for older phones</a>. Only download Anteater from this website or our <a href="{REL}" rel="noopener">GitHub releases page</a>, so you know it's the real one.</p>""")

    page("pricing.html", "Pricing", PAGES[3][3], """<h1>Pricing</h1>
<p class="lede">Try Anteater free. When you need more, a day of unlimited downloads costs less than a soda.</p>
<div class="plans">
  <div class="plan"><h2 style="margin-top:0">Free</h2><div class="amt">KES 0</div><ul><li>Your first 5 downloads</li><li>MP4 and MP3</li><li>No sign-in needed</li></ul></div>
  <div class="plan best"><h2 style="margin-top:0">Day pass</h2><div class="amt">KES 20 <small>/ 24 hours</small></div><ul><li>Unlimited downloads for a whole day</li><li>Many links at once</li><li>Pay with M-Pesa, after you sign in</li></ul></div>
</div>
<h2>How it works</h2>
<ol class="steps">
  <li><span>Use your 5 free downloads.</span></li>
  <li><span>Sign in when Anteater asks.</span></li>
  <li><span>Pay KES 20 with M-Pesa. Your day pass starts right away and lasts 24 hours.</span></li>
</ol>
<p class="note">Sign-in and the day pass arrive with the next app update. Until then, Anteater is free to use.</p>""")

    page("terms.html", "Terms of use", PAGES[4][3], f"""<h1>Terms of use</h1>
<p class="updated">Last updated 16 December 2026</p>
<p>Anteater is a tool by ATLAS LLC that helps you save files from links you give it. By using the Anteater app or this website, you agree to these terms.</p>
<h2>Download only what you have the right to</h2>
<p>Use Anteater only for files you own, files the owner has allowed you to save, or files that are free to share, such as open-licence films and public domain works. Don't use Anteater to copy films, music, shows or other work that you have no right to.</p>
<p>Some sites don't allow downloads in their own rules. Following those rules is up to you.</p>
<h2>What Anteater does and doesn't do</h2>
<ul>
<li>Anteater works on links you paste or share. It doesn't search for, list or suggest videos, music or torrents.</li>
<li>Files go straight from where they are to your phone or browser. Anteater doesn't store or host them.</li>
<li>When you use a magnet or torrent link, your device connects to other people sharing that file, and they can see your IP address.</li>
</ul>
<h2>Paid features</h2>
<p>When Anteater offers paid features, the price and what you get are shown before you pay. Payments are handled by a payment provider; we never see your M-Pesa PIN or card details.</p>
<h2>No guarantees</h2>
<p>Anteater is provided as it is. Sites change, links break and downloads sometimes fail. We do our best to keep things working, but we can't promise that every link will work.</p>
<h2 id="takedown">Copyright and takedowns</h2>
<p>We respect creators. Anteater hosts no files, but if you believe something on this website or in our app infringes your copyright, tell us. Include what the work is, where you saw it, and how to reach you. We act on notices within 48 hours.</p>
<!-- TODO(Heywood): add a takedown email address here. Until then, notices go to the Facebook page. -->
<p>Contact: send us a message on our <a href="{FB}" rel="noopener">Facebook page</a>.</p>
<h2>Changes</h2>
<p>We may update these terms. The date at the top shows the latest version. These terms are governed by the laws of Kenya.</p>""")

    page("privacy.html", "Privacy", PAGES[5][3], f"""<h1>Privacy</h1>
<p class="updated">Last updated 16 December 2026</p>
<p class="lede">Anteater is built to keep what you download to yourself.</p>
<h2>The app</h2>
<ul>
<li>Your links and files stay on your phone. They don't pass through our servers.</li>
<li>The app has no ads and no ad trackers.</li>
<li>If you buy a day pass, we keep a record of the payment and your account so your pass works. Payments go through a payment provider.</li>
</ul>
<h2>This website</h2>
<ul>
<li>You don't need an account to look around, and we don't set tracking cookies.</li>
<li>The web tools run in your own browser. Files you download with them go straight to your device.</li>
<li>Your browser remembers which tools you switched on. That stays on your device.</li>
<li>Rachael, the guide, runs in your browser. What you type to her isn't sent anywhere.</li>
<li>The download buttons take you to GitHub, which hosts the app file. The site also asks GitHub for the newest version number, and loads its font from Google Fonts.</li>
<li>Magnet and torrent downloads connect your browser to other people sharing the same file, and they can see your IP address.</li>
</ul>
<h2>Contact</h2>
<p>Questions about your privacy? Send us a message on our <a href="{FB}" rel="noopener">Facebook page</a>.</p>""")

if __name__ == "__main__":
    build()
    print("built", sorted(p.name for p in SITE.glob("*.html")))
