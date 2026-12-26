#!/usr/bin/env python3
"""Builds the Anteater website pages in site/ from one shared header and footer.
Run: python3 tools/build_site.py   (no packages needed)"""
from pathlib import Path

SITE = Path(__file__).resolve().parent.parent / "site"
import sys, json, urllib.request

FB = "https://www.facebook.com/profile.php?id=61597638749184"

# Set these once the new domain is ready, then run:  python3 tools/build_site.py
# SITE_URL is used for link previews (WhatsApp, Facebook), the sitemap and robots.txt.
SITE_URL = "https://anteater.unbiasedplanet.co.ke"   # change when the anteater domain is bought (no slash at the end)
CONTACT_EMAIL = "stevenheywood44@gmail.com"         # takedown notices and contact (Heywood gave it, Dec 17)
CONTACT_PHONE = "0727998362"                        # contact section only (Heywood gave it, Dec 17)

# The torrent eater stays off while the site is on shared Truehost hosting, whose rules ban torrent tools.
# Set True (and rebuild) only once it has a host that allows it.
TORRENT_ON = False

# The payments server (Vercel project anteater-pay). The day pass is paid on pay.html.
PAY_API = "https://anteater-pay.vercel.app"
# Dec 26, Heywood: "For now, let's make Anteater free." With this off, the pages say Anteater is free
# and nothing links to the pay page. Turn it on together with PlanConfig.PAYMENTS_ON in the app.
PAYMENTS_ON = False

REL = "https://github.com/Heywood001/Anteater/releases"
APK = REL + "/latest/download/anteater-arm64.apk"
APK_OLD = REL + "/latest/download/anteater-armv7.apk"

PAGES = [  # file, nav label, title, description
    ("about.html", "About", "About us", "Who makes Anteater and why."),
    ("features.html", "Features", "Features", "What the Anteater app and website can do."),
    ("install.html", "Install", "How to install", "Install the Anteater Android app in four steps."),
    ("pricing.html", "Pricing", "Pricing", "Five free downloads, then KES 20 for a day of unlimited downloads."
     if PAYMENTS_ON else "Anteater is free: no download limit, no ads."),
    ("terms.html", "Terms", "Terms of use", "Terms for using the Anteater app and website."),
    ("privacy.html", "Privacy", "Privacy", "How the Anteater app and website handle your data."),
]

RELEASE_CACHE = Path(__file__).resolve().parent / "release.json"

def release_info():
    """Newest app release from GitHub: version, date, and each APK's size and SHA-256."""
    try:
        req = urllib.request.Request("https://api.github.com/repos/Heywood001/Anteater/releases/latest",
                                     headers={"Accept": "application/vnd.github+json", "User-Agent": "anteater-site-build"})
        rel = json.load(urllib.request.urlopen(req, timeout=15))
        info = {"tag": rel["tag_name"], "date": rel["published_at"][:10],
                "assets": {a["name"]: {"size": a["size"], "sha256": (a.get("digest") or "").replace("sha256:", "")} for a in rel["assets"]}}
        RELEASE_CACHE.write_text(json.dumps(info, indent=2))
        return info
    except Exception as e:
        print("release info: using saved copy (" + str(e)[:60] + ")")
        return json.loads(RELEASE_CACHE.read_text())

def apk_facts(info, name, label):
    a = info["assets"].get(name, {})
    mb = f'{a.get("size", 0) / 1048576:.0f} MB' if a.get("size") else ""
    sha = a.get("sha256", "")
    import datetime
    d = datetime.date.fromisoformat(info["date"]).strftime("%-d %b %Y")
    short = (sha[:8] + "…" + sha[-6:]) if sha else ""
    return (f'<div class="apk" data-apk="{name}"><b>{label}</b> <span data-f="ver">{info["tag"]}</span> · <span data-f="size">{mb}</span> · <span data-f="date">{d}</span>'
            + (f'<br><span class="sha">SHA-256 <code data-f="sha" title="{sha}">{short}</code> <button type="button" class="mini ghost copy-sha" data-sha="{sha}">Copy</button></span>' if sha else "") + '</div>')

def contact_html(phone=False):
    if CONTACT_EMAIL:
        tel = f' or call or WhatsApp <a href="tel:+254{CONTACT_PHONE[1:]}">{CONTACT_PHONE}</a>' if (phone and CONTACT_PHONE) else ""
        return f'<a href="mailto:{CONTACT_EMAIL}">{CONTACT_EMAIL}</a>{tel}'
    return '<mark class="todo">[email address on the new domain goes here]</mark>'

def head(title, desc, home=False, file="index.html"):
    full = "Anteater: I eat links." if home else f"{title} · Anteater"
    page_url = (SITE_URL + "/" + ("" if file == "index.html" else file)) if SITE_URL else ""
    og_extra = (f'<meta property="og:image" content="{SITE_URL}/assets/share.jpg">\n<meta property="og:image:width" content="1200">\n<meta property="og:image:height" content="630">\n<meta property="og:url" content="{page_url}">\n<link rel="canonical" href="{page_url}">\n'
                if SITE_URL else '<meta property="og:image" content="assets/share.jpg">\n<!-- TODO: set SITE_URL in tools/build_site.py so link previews use a full picture address -->\n')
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
{og_extra}<meta property="og:type" content="website">
<meta property="og:site_name" content="Anteater">
<meta property="og:image:alt" content="Anteater: I eat links. Free Android app and web download tools.">
<meta name="twitter:card" content="summary_large_image">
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
    <span>© <span id="year">2026</span> Anteater is a product of ATLAS CAPITAL LLC. Only download what you have the right to save.</span>
    <nav aria-label="Footer">
      <a href="terms.html#takedown">Copyright and takedowns</a>
      <a href="terms.html#contact">Contact</a>
      <a href="{FB}" rel="noopener">Facebook</a>
      <a href="{REL}" rel="noopener">All releases</a>
    </nav>
    <p class="sisters">More from ATLAS: <a href="https://jazawatu.co.ke" rel="noopener">Jaza Watu</a> · <a href="https://unbiasedplanet.co.ke" rel="noopener">Unbiased Planet</a></p>
  </div>
</footer>
"""

def page(file, title, desc, body):
    html = head(title, desc, file=file) + '<body class="inner">\n' + top(file) + \
        f'<main id="main" class="page"><div class="wrap doc">\n{body}\n</div></main>\n' + FOOT + \
        '<script src="assets/site.js" defer></script>\n</body>\n</html>\n'
    (SITE / file).write_text(html)

PRICE_LINE = ('<p class="price-line"><b>5 downloads free.</b> Then <b>KES 20</b> by M-Pesa gets you unlimited downloads for a whole day. <a href="pricing.html">How it works</a></p>'
              if PAYMENTS_ON else '<p class="price-line"><b>Free.</b> No download limit and no ads. <a href="pricing.html">Why it\'s free</a></p>')
PRICE_TILE = "5 free, then KES 20 a day." if PAYMENTS_ON else "Free, with no limit."
PRICING_FREE = """<h1>Pricing</h1>
<p class="lede">Anteater is free. Download as much as you like, with no ads and no sign-in.</p>
<div class="plans">
  <div class="plan best"><h2 style="margin-top:0">Free</h2><div class="amt">KES 0</div><ul><li>Unlimited downloads in the app</li><li>MP4 and MP3, in the quality you pick</li><li>Many links at once</li><li>No ads, no sign-in</li></ul></div>
</div>
<p>If Anteater saves you time, you can buy Heywood a soda from the app. It's never needed, and every download stays free.</p>"""

PAY_BODY = f"""<h1>Day pass</h1>
<p class="lede">KES 20 with M-Pesa gets this phone unlimited Anteater downloads for 24 hours.</p>
<div class="plan best paybox" id="paybox" data-api="{PAY_API}">
  <p class="pay-state" id="pay-state" aria-live="polite">Checking payments…</p>
  <form id="pay-form" hidden autocomplete="on">
    <label for="pay-phone">Your M-Pesa number</label>
    <input id="pay-phone" type="tel" inputmode="tel" placeholder="0712 345 678" autocomplete="tel">
    <button class="btn btn-main" type="submit" id="pay-go">Pay KES 20</button>
  </form>
  <p class="pay-note" id="pay-note" aria-live="polite"></p>
  <a class="btn btn-ghost" id="pay-back" href="#" hidden>Back to the Anteater app</a>
</div>
<p class="note">The day pass belongs to the phone you opened this page from in the Anteater app. You get the M-Pesa prompt on your phone and type your PIN there; we never see your PIN.</p>
<script src="assets/pay.js" defer></script>"""

TORRENT_PANEL_HTML = """  <section class="block torrent" id="torrent-panel" hidden aria-labelledby="tor-title">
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
"""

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
{{TORRENT_TOGGLE}}
        <button class="toggle" id="toggle-bar" type="button" aria-pressed="false">
          <span class="switch" aria-hidden="true"></span>
          <span><strong class="t">Download list <span class="tag live">Open</span></strong>
          <span class="d">Like IDM: the bar at the bottom of the screen and the green drop ring are always there. Big files come in 6 parts, with pause and resume.</span></span>
        </button>
      </div>
    </div>
  </section>

{{TORRENT_PANEL}}
  <section class="block" id="get" aria-labelledby="get-title">
    <div class="wrap">
      <h2 id="get-title">Get Anteater</h2>
      <p class="sub">Paste or share a video link in the app, pick MP4 or MP3, and it's saved on your phone.</p>
      <div class="downloads">
        <a class="btn btn-main pulse" href="{APK}">Download for Android</a>
        <a class="btn btn-ghost" href="{APK_OLD}">Android, older phones</a>
        <a class="btn btn-soon" id="pc-btn" href="#tools">PC: coming soon</a>
      </div>
      <div class="apk-facts">{{APK_FACTS}}</div>
      <p class="version">Check a download: the SHA-256 of the file on your phone should match the one shown. <a href="install.html#check">How</a></p>
      {PRICE_LINE}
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
        <a class="tile" href="pricing.html"><i>→</i><b>Pricing</b><span>{PRICE_TILE}</span></a>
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

def torrent_toggle():
    if TORRENT_ON:
        return """        <button class="toggle" id="toggle-torrent" type="button" aria-pressed="false">
          <span class="switch" aria-hidden="true"></span>
          <span><strong class="t">Torrent link eater <span class="tag live">New</span></strong>
          <span class="d">Feed the bar a magnet link or a .torrent file and download it right in your browser.</span></span>
        </button>"""
    return """        <button class="toggle soon" id="toggle-torrent" type="button" aria-pressed="false" data-soon="1">
          <span class="switch" aria-hidden="true"></span>
          <span><strong class="t">Torrent link eater <span class="tag">Coming soon</span></strong>
          <span class="d">Magnet links and .torrent files, right in your browser. It's on its way.</span></span>
        </button>"""

def build():
    info = release_info()
    facts = apk_facts(info, "anteater-arm64.apk", "Android") + apk_facts(info, "anteater-armv7.apk", "Older phones")
    (SITE / "index.html").write_text(
        head("Home", "Anteater eats links: paste or share a link and save the video or song. Free Android app, plus web tools for torrents and fast downloads.", home=True)
        + "<body>\n" + top("index.html") + HOME.replace("{APK_FACTS}", facts).replace("{TORRENT_TOGGLE}", torrent_toggle()).replace("{TORRENT_PANEL}", TORRENT_PANEL_HTML.replace("{{", "{").replace("}}", "}") if TORRENT_ON else "") + FOOT
        + '<script src="assets/site.js" defer></script>\n<script src="assets/home.js" defer></script>\n' + ('<script src="assets/torrent.js" defer></script>\n' if TORRENT_ON else '') + '<script src="assets/vendor/qrcode.js" defer></script>\n<script src="assets/links.js" defer></script>\n</body>\n</html>\n')

    page("about.html", "About us", PAGES[0][3], f"""<h1>About us</h1>
<p class="lede">Anteater is made in Kenya by ATLAS CAPITAL LLC. It does one thing well: it eats links and gives you the file.</p>
<h2>Why Anteater</h2>
<p>Saving a video or a song you're allowed to keep shouldn't mean dodging pop-ups and fake download buttons. Anteater keeps it simple: paste the link, pick MP4 or MP3, and it's on your phone.</p>
<h2>What we care about</h2>
<div class="cards">
  <div class="card"><h3>No tricks</h3><p>No pop-ups and no fake download buttons, in the app or on this site.</p></div>
  <div class="card"><h3>Your files stay yours</h3><p>Downloads go straight to your device, never through our servers.</p></div>
  <div class="card"><h3>Fair to creators</h3><p>We don't host, list or search for anyone's videos or torrents.</p></div>
  <div class="card"><h3>Built for Kenyan data</h3><p>Fast, light, and made for downloads that survive a dropped connection.</p></div>
</div>
<h2>Who's behind it</h2>
<p>Anteater is built by Heywood at ATLAS CAPITAL LLC. Say hi, report a bug or suggest a feature on our <a href="{FB}" rel="noopener">Facebook page</a>.</p>""")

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
  <div class="card"><h3>Torrent link eater</h3><p>Paste a magnet link or drop a .torrent file and download it in your browser, or share your own file with a magnet link. {"Live now." if TORRENT_ON else "Coming soon."}</p></div>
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
<h2 id="check">Check that the file is the real one</h2>
<p>Every app file has a fingerprint called a SHA-256. The home page shows it next to the download button. On Android, apps like Hash Droid can show the fingerprint of the file you downloaded; on a computer, run <code>certutil -hashfile anteater-arm64.apk SHA256</code> (Windows) or <code>shasum -a 256 anteater-arm64.apk</code> (Mac). If the two match, the file is exactly the one we released.</p>
<p class="note">Won't install? Try the <a href="{APK_OLD}">version for older phones</a>. Only download Anteater from this website or our <a href="{REL}" rel="noopener">GitHub releases page</a>, so you know it's the real one.</p>""")

    page("pricing.html", "Pricing", PAGES[3][3], PRICING_FREE if not PAYMENTS_ON else """<h1>Pricing</h1>
<p class="lede">Try Anteater free. When you need more, a day of unlimited downloads costs less than a soda.</p>
<div class="plans">
  <div class="plan"><h2 style="margin-top:0">Free</h2><div class="amt">KES 0</div><ul><li>Your first 5 downloads in the app</li><li>MP4 and MP3</li><li>No sign-in needed</li></ul></div>
  <div class="plan best"><h2 style="margin-top:0">Day pass</h2><div class="amt">KES 20 <small>/ 24 hours</small></div><ul><li>Unlimited downloads for a whole day</li><li>Many links at once</li><li>Pay with M-Pesa on this website</li></ul></div>
</div>
<h2>How it works</h2>
<ol class="steps">
  <li><span>Use your 5 free downloads in the Anteater app.</span></li>
  <li><span>Tap <b>Day pass</b> in the app. It opens the pay page on this website.</span></li>
  <li><span>Pay KES 20 with M-Pesa. Go back to the app: your day pass is on and lasts 24 hours.</span></li>
</ol>
<p class="note">Until M-Pesa payments are switched on, every download in the app is free.</p>""")

    page("pay.html", "Day pass", "Pay KES 20 with M-Pesa for a day of unlimited Anteater downloads.", PAY_BODY)

    page("terms.html", "Terms of use", PAGES[4][3], f"""<h1>Terms of use</h1>
<p class="updated">Last updated 16 December 2026</p>
<p>Anteater is a tool by ATLAS CAPITAL LLC that helps you save files from links you give it. By using the Anteater app or this website, you agree to these terms.</p>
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
<p>Send takedown notices by email to {contact_html()}. You can also message our <a href="{FB}" rel="noopener">Facebook page</a>.</p>
<h2 id="contact">Contact</h2>
<p>Email {contact_html(phone=True)}, or message our <a href="{FB}" rel="noopener">Facebook page</a>.</p>
<h2>Changes</h2>
<p>We may update these terms. The date at the top shows the latest version. These terms are governed by the laws of Kenya.</p>""")

    page("privacy.html", "Privacy", PAGES[5][3], f"""<h1>Privacy</h1>
<p class="updated">Last updated 16 December 2026</p>
<p class="lede">Anteater is built to keep what you download to yourself.</p>
<h2>The app</h2>
<ul>
<li>Your links and files stay on your phone. They don't pass through our servers.</li>
<li>The app has no ad trackers. If ads are ever added, this page will say so first.</li>
<li>If you buy a day pass, we keep a record of the payment and your account so your pass works. Payments go through a payment provider.</li>
</ul>
<h2>This website</h2>
<ul>
<li>You don't need an account to look around, and we don't set tracking cookies.</li>
<li>The web tools run in your own browser. Files you download with them go straight to your device.</li>
<li>Your browser remembers which tools you switched on. That stays on your device.</li>
<li>Rachael, the guide, runs in your browser. What you type to her isn't sent anywhere.</li>
<li>The download buttons take you to GitHub, which hosts the app file. The site also asks GitHub for the newest app details and loads its font from Google Fonts. {"When you use the torrent link eater, your browser loads the WebTorrent tool from jsDelivr." if TORRENT_ON else ""}</li>
<li>Magnet and torrent downloads connect your browser to other people sharing the same file, and they can see your IP address.</li>
</ul>
<h2>Contact</h2>
<p>Questions about your privacy? Email {contact_html()} or message our <a href="{FB}" rel="noopener">Facebook page</a>.</p>""")

def seo_files():
    robots = "User-agent: *\nAllow: /\nDisallow: /assets/test/\n"
    files = ["index.html"] + [f for f, *_ in PAGES]
    if SITE_URL:
        robots += f"Sitemap: {SITE_URL}/sitemap.xml\n"
        import datetime
        today = datetime.date.today().isoformat()
        urls = "".join(f"  <url><loc>{SITE_URL}/{'' if f == 'index.html' else f}</loc><lastmod>{today}</lastmod></url>\n" for f in files)
        (SITE / "sitemap.xml").write_text(f'<?xml version="1.0" encoding="UTF-8"?>\n<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">\n{urls}</urlset>\n')
    else:
        print("sitemap.xml: waiting for SITE_URL")
    (SITE / "robots.txt").write_text(robots)
    page("404.html", "Not found", "This page doesn't exist.", """<h1>404: I ate this page</h1>
<p class="lede">Sorry, this link went down the wrong hole. The page you want isn't here.</p>
<p><a class="btn btn-main" href="index.html">Back to the home page</a></p>""")

if __name__ == "__main__":
    build()
    seo_files()
    print("built", sorted(p.name for p in SITE.glob("*.html")))
