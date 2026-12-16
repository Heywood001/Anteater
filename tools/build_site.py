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
    <div class="oval-wrap" id="portal">
      <svg class="oval" viewBox="0 0 1000 580" aria-hidden="true" focusable="false">
        <defs>
          <radialGradient id="ov-core" cx="50%" cy="50%" r="55%"><stop offset="0" stop-color="#0a0410"/><stop offset=".62" stop-color="#0d0618"/><stop offset=".86" stop-color="#1c0933"/><stop offset="1" stop-color="#2b0d4d"/></radialGradient>
          <linearGradient id="ov-edge" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#2bff6a"/><stop offset=".5" stop-color="#8a2be2"/><stop offset="1" stop-color="#2bff6a"/></linearGradient>
          <radialGradient id="ov-glow" cx="50%" cy="50%" r="50%"><stop offset=".7" stop-color="#2bff6a" stop-opacity="0"/><stop offset="1" stop-color="#2bff6a" stop-opacity=".18"/></radialGradient>
          <pattern id="ov-grid" width="26" height="26" patternUnits="userSpaceOnUse"><path d="M26 0H0V26" fill="none" stroke="#2bff6a" stroke-opacity=".06" stroke-width="1"/></pattern>
        </defs>
        <ellipse cx="500" cy="290" rx="498" ry="288" fill="url(#ov-glow)"/>
        <ellipse cx="500" cy="290" rx="480" ry="272" fill="url(#ov-core)" stroke="url(#ov-edge)" stroke-width="3"/>
        <ellipse cx="500" cy="290" rx="440" ry="240" fill="url(#ov-grid)"/>
        <circle cx="991.5" cy="302.0" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="987.8" cy="326.0" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="980.3" cy="349.7" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="969.2" cy="373.0" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="954.5" cy="395.6" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="936.4" cy="417.4" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="914.9" cy="438.3" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="890.3" cy="458.0" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="862.7" cy="476.5" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="832.4" cy="493.5" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="799.5" cy="509.0" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="764.4" cy="522.8" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="727.2" cy="534.8" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="688.3" cy="545.0" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="647.9" cy="553.2" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="606.5" cy="559.5" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="564.2" cy="563.6" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="521.5" cy="565.7" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="478.5" cy="565.7" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="435.8" cy="563.6" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="393.5" cy="559.5" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="352.1" cy="553.2" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="311.7" cy="545.0" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="272.8" cy="534.8" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="235.6" cy="522.8" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="200.5" cy="509.0" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="167.6" cy="493.5" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="137.3" cy="476.5" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="109.7" cy="458.0" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="85.1" cy="438.3" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="63.6" cy="417.4" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="45.5" cy="395.6" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="30.8" cy="373.0" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="19.7" cy="349.7" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="12.2" cy="326.0" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="8.5" cy="302.0" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="8.5" cy="278.0" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="12.2" cy="254.0" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="19.7" cy="230.3" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="30.8" cy="207.0" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="45.5" cy="184.4" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="63.6" cy="162.6" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="85.1" cy="141.7" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="109.7" cy="122.0" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="137.3" cy="103.5" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="167.6" cy="86.5" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="200.5" cy="71.0" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="235.6" cy="57.2" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="272.8" cy="45.2" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="311.7" cy="35.0" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="352.1" cy="26.8" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="393.5" cy="20.5" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="435.8" cy="16.4" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="478.5" cy="14.3" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="521.5" cy="14.3" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="564.2" cy="16.4" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="606.5" cy="20.5" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="647.9" cy="26.8" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="688.3" cy="35.0" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="727.2" cy="45.2" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="764.4" cy="57.2" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="799.5" cy="71.0" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="832.4" cy="86.5" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="862.7" cy="103.5" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="890.3" cy="122.0" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="914.9" cy="141.7" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="936.4" cy="162.6" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="954.5" cy="184.4" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="969.2" cy="207.0" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="980.3" cy="230.3" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="987.8" cy="254.0" r="1.6" fill="#c99bff" opacity=".7"/><circle cx="991.5" cy="278.0" r="1.6" fill="#c99bff" opacity=".7"/>
        <line x1="968.0" y1="290.0" x2="930.6" y2="290.0" stroke="#2bff6a" stroke-width="2.2"/><line x1="967.6" y1="301.4" x2="955.7" y2="301.1" stroke="#1f6b3a" stroke-width="1.4"/><line x1="966.2" y1="312.8" x2="954.4" y2="312.2" stroke="#1f6b3a" stroke-width="1.4"/><line x1="964.0" y1="324.2" x2="952.2" y2="323.3" stroke="#1f6b3a" stroke-width="1.4"/><line x1="960.9" y1="335.5" x2="939.1" y2="333.2" stroke="#8a2be2" stroke-width="1.4"/><line x1="956.9" y1="346.7" x2="945.3" y2="345.2" stroke="#1f6b3a" stroke-width="1.4"/><line x1="952.1" y1="357.8" x2="940.6" y2="356.0" stroke="#1f6b3a" stroke-width="1.4"/><line x1="946.3" y1="368.8" x2="935.0" y2="366.7" stroke="#1f6b3a" stroke-width="1.4"/><line x1="939.8" y1="379.6" x2="919.0" y2="375.2" stroke="#8a2be2" stroke-width="1.4"/><line x1="932.4" y1="390.3" x2="921.4" y2="387.6" stroke="#1f6b3a" stroke-width="1.4"/><line x1="924.2" y1="400.7" x2="913.4" y2="397.8" stroke="#1f6b3a" stroke-width="1.4"/><line x1="915.1" y1="411.0" x2="904.6" y2="407.7" stroke="#1f6b3a" stroke-width="1.4"/><line x1="905.3" y1="421.0" x2="872.9" y2="410.0" stroke="#2bff6a" stroke-width="2.2"/><line x1="894.7" y1="430.8" x2="884.7" y2="427.0" stroke="#1f6b3a" stroke-width="1.4"/><line x1="883.4" y1="440.3" x2="873.6" y2="436.3" stroke="#1f6b3a" stroke-width="1.4"/><line x1="871.3" y1="449.5" x2="861.8" y2="445.2" stroke="#1f6b3a" stroke-width="1.4"/><line x1="858.5" y1="458.4" x2="841.6" y2="450.1" stroke="#8a2be2" stroke-width="1.4"/><line x1="845.0" y1="467.0" x2="836.3" y2="462.3" stroke="#1f6b3a" stroke-width="1.4"/><line x1="830.9" y1="475.3" x2="822.5" y2="470.3" stroke="#1f6b3a" stroke-width="1.4"/><line x1="816.2" y1="483.2" x2="808.1" y2="478.0" stroke="#1f6b3a" stroke-width="1.4"/><line x1="800.8" y1="490.7" x2="786.6" y2="480.7" stroke="#8a2be2" stroke-width="1.4"/><line x1="784.9" y1="497.9" x2="777.7" y2="492.3" stroke="#1f6b3a" stroke-width="1.4"/><line x1="768.4" y1="504.6" x2="761.6" y2="498.9" stroke="#1f6b3a" stroke-width="1.4"/><line x1="751.5" y1="511.0" x2="745.1" y2="505.1" stroke="#1f6b3a" stroke-width="1.4"/><line x1="734.0" y1="516.9" x2="715.3" y2="497.8" stroke="#2bff6a" stroke-width="2.2"/><line x1="716.1" y1="522.4" x2="710.6" y2="516.2" stroke="#1f6b3a" stroke-width="1.4"/><line x1="697.8" y1="527.5" x2="692.8" y2="521.1" stroke="#1f6b3a" stroke-width="1.4"/><line x1="679.1" y1="532.1" x2="674.5" y2="525.6" stroke="#1f6b3a" stroke-width="1.4"/><line x1="660.1" y1="536.2" x2="652.5" y2="524.0" stroke="#8a2be2" stroke-width="1.4"/><line x1="640.7" y1="539.9" x2="637.2" y2="533.2" stroke="#1f6b3a" stroke-width="1.4"/><line x1="621.1" y1="543.1" x2="618.0" y2="536.3" stroke="#1f6b3a" stroke-width="1.4"/><line x1="601.3" y1="545.8" x2="598.7" y2="539.0" stroke="#1f6b3a" stroke-width="1.4"/><line x1="581.3" y1="548.0" x2="577.4" y2="535.2" stroke="#8a2be2" stroke-width="1.4"/><line x1="561.1" y1="549.8" x2="559.5" y2="542.8" stroke="#1f6b3a" stroke-width="1.4"/><line x1="540.8" y1="551.0" x2="539.8" y2="544.0" stroke="#1f6b3a" stroke-width="1.4"/><line x1="520.4" y1="551.8" x2="519.9" y2="544.8" stroke="#1f6b3a" stroke-width="1.4"/><line x1="500.0" y1="552.0" x2="500.0" y2="530.0" stroke="#2bff6a" stroke-width="2.2"/><line x1="479.6" y1="551.8" x2="480.1" y2="544.8" stroke="#1f6b3a" stroke-width="1.4"/><line x1="459.2" y1="551.0" x2="460.2" y2="544.0" stroke="#1f6b3a" stroke-width="1.4"/><line x1="438.9" y1="549.8" x2="440.5" y2="542.8" stroke="#1f6b3a" stroke-width="1.4"/><line x1="418.7" y1="548.0" x2="422.6" y2="535.2" stroke="#8a2be2" stroke-width="1.4"/><line x1="398.7" y1="545.8" x2="401.3" y2="539.0" stroke="#1f6b3a" stroke-width="1.4"/><line x1="378.9" y1="543.1" x2="382.0" y2="536.3" stroke="#1f6b3a" stroke-width="1.4"/><line x1="359.3" y1="539.9" x2="362.8" y2="533.2" stroke="#1f6b3a" stroke-width="1.4"/><line x1="339.9" y1="536.2" x2="347.5" y2="524.0" stroke="#8a2be2" stroke-width="1.4"/><line x1="320.9" y1="532.1" x2="325.5" y2="525.6" stroke="#1f6b3a" stroke-width="1.4"/><line x1="302.2" y1="527.5" x2="307.2" y2="521.1" stroke="#1f6b3a" stroke-width="1.4"/><line x1="283.9" y1="522.4" x2="289.4" y2="516.2" stroke="#1f6b3a" stroke-width="1.4"/><line x1="266.0" y1="516.9" x2="284.7" y2="497.8" stroke="#2bff6a" stroke-width="2.2"/><line x1="248.5" y1="511.0" x2="254.9" y2="505.1" stroke="#1f6b3a" stroke-width="1.4"/><line x1="231.6" y1="504.6" x2="238.4" y2="498.9" stroke="#1f6b3a" stroke-width="1.4"/><line x1="215.1" y1="497.9" x2="222.3" y2="492.3" stroke="#1f6b3a" stroke-width="1.4"/><line x1="199.2" y1="490.7" x2="213.4" y2="480.7" stroke="#8a2be2" stroke-width="1.4"/><line x1="183.8" y1="483.2" x2="191.9" y2="478.0" stroke="#1f6b3a" stroke-width="1.4"/><line x1="169.1" y1="475.3" x2="177.5" y2="470.3" stroke="#1f6b3a" stroke-width="1.4"/><line x1="155.0" y1="467.0" x2="163.7" y2="462.3" stroke="#1f6b3a" stroke-width="1.4"/><line x1="141.5" y1="458.4" x2="158.4" y2="450.1" stroke="#8a2be2" stroke-width="1.4"/><line x1="128.7" y1="449.5" x2="138.2" y2="445.2" stroke="#1f6b3a" stroke-width="1.4"/><line x1="116.6" y1="440.3" x2="126.4" y2="436.3" stroke="#1f6b3a" stroke-width="1.4"/><line x1="105.3" y1="430.8" x2="115.3" y2="427.0" stroke="#1f6b3a" stroke-width="1.4"/><line x1="94.7" y1="421.0" x2="127.1" y2="410.0" stroke="#2bff6a" stroke-width="2.2"/><line x1="84.9" y1="411.0" x2="95.4" y2="407.7" stroke="#1f6b3a" stroke-width="1.4"/><line x1="75.8" y1="400.7" x2="86.6" y2="397.8" stroke="#1f6b3a" stroke-width="1.4"/><line x1="67.6" y1="390.3" x2="78.6" y2="387.6" stroke="#1f6b3a" stroke-width="1.4"/><line x1="60.2" y1="379.6" x2="81.0" y2="375.2" stroke="#8a2be2" stroke-width="1.4"/><line x1="53.7" y1="368.8" x2="65.0" y2="366.7" stroke="#1f6b3a" stroke-width="1.4"/><line x1="47.9" y1="357.8" x2="59.4" y2="356.0" stroke="#1f6b3a" stroke-width="1.4"/><line x1="43.1" y1="346.7" x2="54.7" y2="345.2" stroke="#1f6b3a" stroke-width="1.4"/><line x1="39.1" y1="335.5" x2="60.9" y2="333.2" stroke="#8a2be2" stroke-width="1.4"/><line x1="36.0" y1="324.2" x2="47.8" y2="323.3" stroke="#1f6b3a" stroke-width="1.4"/><line x1="33.8" y1="312.8" x2="45.6" y2="312.2" stroke="#1f6b3a" stroke-width="1.4"/><line x1="32.4" y1="301.4" x2="44.3" y2="301.1" stroke="#1f6b3a" stroke-width="1.4"/><line x1="32.0" y1="290.0" x2="69.4" y2="290.0" stroke="#2bff6a" stroke-width="2.2"/><line x1="32.4" y1="278.6" x2="44.3" y2="278.9" stroke="#1f6b3a" stroke-width="1.4"/><line x1="33.8" y1="267.2" x2="45.6" y2="267.8" stroke="#1f6b3a" stroke-width="1.4"/><line x1="36.0" y1="255.8" x2="47.8" y2="256.7" stroke="#1f6b3a" stroke-width="1.4"/><line x1="39.1" y1="244.5" x2="60.9" y2="246.8" stroke="#8a2be2" stroke-width="1.4"/><line x1="43.1" y1="233.3" x2="54.7" y2="234.8" stroke="#1f6b3a" stroke-width="1.4"/><line x1="47.9" y1="222.2" x2="59.4" y2="224.0" stroke="#1f6b3a" stroke-width="1.4"/><line x1="53.7" y1="211.2" x2="65.0" y2="213.3" stroke="#1f6b3a" stroke-width="1.4"/><line x1="60.2" y1="200.4" x2="81.0" y2="204.8" stroke="#8a2be2" stroke-width="1.4"/><line x1="67.6" y1="189.7" x2="78.6" y2="192.4" stroke="#1f6b3a" stroke-width="1.4"/><line x1="75.8" y1="179.3" x2="86.6" y2="182.2" stroke="#1f6b3a" stroke-width="1.4"/><line x1="84.9" y1="169.0" x2="95.4" y2="172.3" stroke="#1f6b3a" stroke-width="1.4"/><line x1="94.7" y1="159.0" x2="127.1" y2="170.0" stroke="#2bff6a" stroke-width="2.2"/><line x1="105.3" y1="149.2" x2="115.3" y2="153.0" stroke="#1f6b3a" stroke-width="1.4"/><line x1="116.6" y1="139.7" x2="126.4" y2="143.7" stroke="#1f6b3a" stroke-width="1.4"/><line x1="128.7" y1="130.5" x2="138.2" y2="134.8" stroke="#1f6b3a" stroke-width="1.4"/><line x1="141.5" y1="121.6" x2="158.4" y2="129.9" stroke="#8a2be2" stroke-width="1.4"/><line x1="155.0" y1="113.0" x2="163.7" y2="117.7" stroke="#1f6b3a" stroke-width="1.4"/><line x1="169.1" y1="104.7" x2="177.5" y2="109.7" stroke="#1f6b3a" stroke-width="1.4"/><line x1="183.8" y1="96.8" x2="191.9" y2="102.0" stroke="#1f6b3a" stroke-width="1.4"/><line x1="199.2" y1="89.3" x2="213.4" y2="99.3" stroke="#8a2be2" stroke-width="1.4"/><line x1="215.1" y1="82.1" x2="222.3" y2="87.7" stroke="#1f6b3a" stroke-width="1.4"/><line x1="231.6" y1="75.4" x2="238.4" y2="81.1" stroke="#1f6b3a" stroke-width="1.4"/><line x1="248.5" y1="69.0" x2="254.9" y2="74.9" stroke="#1f6b3a" stroke-width="1.4"/><line x1="266.0" y1="63.1" x2="284.7" y2="82.2" stroke="#2bff6a" stroke-width="2.2"/><line x1="283.9" y1="57.6" x2="289.4" y2="63.8" stroke="#1f6b3a" stroke-width="1.4"/><line x1="302.2" y1="52.5" x2="307.2" y2="58.9" stroke="#1f6b3a" stroke-width="1.4"/><line x1="320.9" y1="47.9" x2="325.5" y2="54.4" stroke="#1f6b3a" stroke-width="1.4"/><line x1="339.9" y1="43.8" x2="347.5" y2="56.0" stroke="#8a2be2" stroke-width="1.4"/><line x1="359.3" y1="40.1" x2="362.8" y2="46.8" stroke="#1f6b3a" stroke-width="1.4"/><line x1="378.9" y1="36.9" x2="382.0" y2="43.7" stroke="#1f6b3a" stroke-width="1.4"/><line x1="398.7" y1="34.2" x2="401.3" y2="41.0" stroke="#1f6b3a" stroke-width="1.4"/><line x1="418.7" y1="32.0" x2="422.6" y2="44.8" stroke="#8a2be2" stroke-width="1.4"/><line x1="438.9" y1="30.2" x2="440.5" y2="37.2" stroke="#1f6b3a" stroke-width="1.4"/><line x1="459.2" y1="29.0" x2="460.2" y2="36.0" stroke="#1f6b3a" stroke-width="1.4"/><line x1="479.6" y1="28.2" x2="480.1" y2="35.2" stroke="#1f6b3a" stroke-width="1.4"/><line x1="500.0" y1="28.0" x2="500.0" y2="50.0" stroke="#2bff6a" stroke-width="2.2"/><line x1="520.4" y1="28.2" x2="519.9" y2="35.2" stroke="#1f6b3a" stroke-width="1.4"/><line x1="540.8" y1="29.0" x2="539.8" y2="36.0" stroke="#1f6b3a" stroke-width="1.4"/><line x1="561.1" y1="30.2" x2="559.5" y2="37.2" stroke="#1f6b3a" stroke-width="1.4"/><line x1="581.3" y1="32.0" x2="577.4" y2="44.8" stroke="#8a2be2" stroke-width="1.4"/><line x1="601.3" y1="34.2" x2="598.7" y2="41.0" stroke="#1f6b3a" stroke-width="1.4"/><line x1="621.1" y1="36.9" x2="618.0" y2="43.7" stroke="#1f6b3a" stroke-width="1.4"/><line x1="640.7" y1="40.1" x2="637.2" y2="46.8" stroke="#1f6b3a" stroke-width="1.4"/><line x1="660.1" y1="43.8" x2="652.5" y2="56.0" stroke="#8a2be2" stroke-width="1.4"/><line x1="679.1" y1="47.9" x2="674.5" y2="54.4" stroke="#1f6b3a" stroke-width="1.4"/><line x1="697.8" y1="52.5" x2="692.8" y2="58.9" stroke="#1f6b3a" stroke-width="1.4"/><line x1="716.1" y1="57.6" x2="710.6" y2="63.8" stroke="#1f6b3a" stroke-width="1.4"/><line x1="734.0" y1="63.1" x2="715.3" y2="82.2" stroke="#2bff6a" stroke-width="2.2"/><line x1="751.5" y1="69.0" x2="745.1" y2="74.9" stroke="#1f6b3a" stroke-width="1.4"/><line x1="768.4" y1="75.4" x2="761.6" y2="81.1" stroke="#1f6b3a" stroke-width="1.4"/><line x1="784.9" y1="82.1" x2="777.7" y2="87.7" stroke="#1f6b3a" stroke-width="1.4"/><line x1="800.8" y1="89.3" x2="786.6" y2="99.3" stroke="#8a2be2" stroke-width="1.4"/><line x1="816.2" y1="96.8" x2="808.1" y2="102.0" stroke="#1f6b3a" stroke-width="1.4"/><line x1="830.9" y1="104.7" x2="822.5" y2="109.7" stroke="#1f6b3a" stroke-width="1.4"/><line x1="845.0" y1="113.0" x2="836.3" y2="117.7" stroke="#1f6b3a" stroke-width="1.4"/><line x1="858.5" y1="121.6" x2="841.6" y2="129.9" stroke="#8a2be2" stroke-width="1.4"/><line x1="871.3" y1="130.5" x2="861.8" y2="134.8" stroke="#1f6b3a" stroke-width="1.4"/><line x1="883.4" y1="139.7" x2="873.6" y2="143.7" stroke="#1f6b3a" stroke-width="1.4"/><line x1="894.7" y1="149.2" x2="884.7" y2="153.0" stroke="#1f6b3a" stroke-width="1.4"/><line x1="905.3" y1="159.0" x2="872.9" y2="170.0" stroke="#2bff6a" stroke-width="2.2"/><line x1="915.1" y1="169.0" x2="904.6" y2="172.3" stroke="#1f6b3a" stroke-width="1.4"/><line x1="924.2" y1="179.3" x2="913.4" y2="182.2" stroke="#1f6b3a" stroke-width="1.4"/><line x1="932.4" y1="189.7" x2="921.4" y2="192.4" stroke="#1f6b3a" stroke-width="1.4"/><line x1="939.8" y1="200.4" x2="919.0" y2="204.8" stroke="#8a2be2" stroke-width="1.4"/><line x1="946.3" y1="211.2" x2="935.0" y2="213.3" stroke="#1f6b3a" stroke-width="1.4"/><line x1="952.1" y1="222.2" x2="940.6" y2="224.0" stroke="#1f6b3a" stroke-width="1.4"/><line x1="956.9" y1="233.3" x2="945.3" y2="234.8" stroke="#1f6b3a" stroke-width="1.4"/><line x1="960.9" y1="244.5" x2="939.1" y2="246.8" stroke="#8a2be2" stroke-width="1.4"/><line x1="964.0" y1="255.8" x2="952.2" y2="256.7" stroke="#1f6b3a" stroke-width="1.4"/><line x1="966.2" y1="267.2" x2="954.4" y2="267.8" stroke="#1f6b3a" stroke-width="1.4"/><line x1="967.6" y1="278.6" x2="955.7" y2="278.9" stroke="#1f6b3a" stroke-width="1.4"/>
        <path d="M-9,-7 L4,0 L-9,7 Z" fill="#2bff6a" transform="translate(500.0,6.0) rotate(90.0)"/><path d="M-9,-7 L4,0 L-9,7 Z" fill="#8a2be2" transform="translate(750.0,44.0) rotate(135.5)"/><path d="M-9,-7 L4,0 L-9,7 Z" fill="#2bff6a" transform="translate(933.0,148.0) rotate(161.8)"/><path d="M-9,-7 L4,0 L-9,7 Z" fill="#8a2be2" transform="translate(1000.0,290.0) rotate(180.0)"/><path d="M-9,-7 L4,0 L-9,7 Z" fill="#2bff6a" transform="translate(933.0,432.0) rotate(-161.8)"/><path d="M-9,-7 L4,0 L-9,7 Z" fill="#8a2be2" transform="translate(750.0,536.0) rotate(-135.5)"/><path d="M-9,-7 L4,0 L-9,7 Z" fill="#2bff6a" transform="translate(500.0,574.0) rotate(-90.0)"/><path d="M-9,-7 L4,0 L-9,7 Z" fill="#8a2be2" transform="translate(250.0,536.0) rotate(-44.5)"/><path d="M-9,-7 L4,0 L-9,7 Z" fill="#2bff6a" transform="translate(67.0,432.0) rotate(-18.2)"/><path d="M-9,-7 L4,0 L-9,7 Z" fill="#8a2be2" transform="translate(0.0,290.0) rotate(-0.0)"/><path d="M-9,-7 L4,0 L-9,7 Z" fill="#2bff6a" transform="translate(67.0,148.0) rotate(18.2)"/><path d="M-9,-7 L4,0 L-9,7 Z" fill="#8a2be2" transform="translate(250.0,44.0) rotate(44.5)"/>
        <ellipse cx="500" cy="290" rx="410" ry="214" fill="none" stroke="#8a2be2" stroke-opacity=".55" stroke-width="1.2" stroke-dasharray="2 7"/>
        <ellipse cx="500" cy="290" rx="360" ry="180" fill="none" stroke="#2bff6a" stroke-opacity=".22" stroke-width="1"/>
        <path d="M150 290H300M700 290H850M500 40V95M500 485V540" stroke="#2bff6a" stroke-opacity=".35" stroke-width="1"/>
        <path d="M232 160A300 160 0 0 0 232 420M768 160A300 160 0 0 1 768 420" fill="none" stroke="#c99bff" stroke-opacity=".5" stroke-width="2"/>
        <g font-family="ui-monospace,Menlo,Consolas,monospace" font-size="13" letter-spacing="2">
          <text x="500" y="74" text-anchor="middle" fill="#2bff6a" fill-opacity=".75">ア ン テ ー タ ー · L I N K · E A T E R</text>
          <text x="500" y="520" text-anchor="middle" fill="#c99bff" fill-opacity=".75">TYPE: OMNIVORE · DIET: LINKS · STATUS: HUNGRY</text>
          <text x="118" y="280" text-anchor="middle" fill="#2bff6a" fill-opacity=".6">04°03′S</text>
          <text x="118" y="304" text-anchor="middle" fill="#2bff6a" fill-opacity=".6">39°40′E</text>
          <text x="882" y="280" text-anchor="middle" fill="#c99bff" fill-opacity=".7">SIGNAL</text>
          <text x="882" y="304" text-anchor="middle" fill="#c99bff" fill-opacity=".7">▮▮▮▮▯</text>
        </g>
        <g fill="none" stroke="#2bff6a" stroke-width="2.5" stroke-opacity=".8"><path d="M40 60V30H70M960 60V30H930M40 520V550H70M960 520V550H930"/></g>
      </svg>
      <div class="oval-in">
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
          <span><strong class="t">Download bar <span class="tag live">New</span></strong>
          <span class="d">A floating bar like IDM: big files come in 6 parts at once, with pause, resume after closing the tab, and a queue.</span></span>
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

<aside class="dlbar" id="dlbar" aria-label="Download bar" aria-hidden="true">
  <div class="dlbar-head"><b>⇣ Download bar</b><span class="count" id="dlbar-count">empty</span><button type="button" id="dlbar-close" aria-label="Hide the download bar">×</button></div>
  <ul id="dlbar-list"></ul>
</aside>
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
