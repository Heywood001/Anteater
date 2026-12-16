// Anteater website: matrix rain, rotating taglines, latest app version.
(function () {
  "use strict";

  // Where the app lives. The download buttons always point at the newest GitHub release.
  var REPO = "Heywood001/Anteater";

  var reduceMotion = window.matchMedia && window.matchMedia("(prefers-reduced-motion: reduce)").matches;

  // ---- Matrix rain (same glyphs and colours as the app) ----
  var canvas = document.getElementById("rain");
  if (canvas && canvas.getContext) {
    var ctx = canvas.getContext("2d");
    var glyphs = "アイウエオカキクケコサシスセソタチツテトナニヌネノハヒフヘホ0123456789ANTEATR<>#$@*";
    var size = 16, drops = [], purple = [], last = 0;
    var resize = function () {
      var ratio = Math.min(window.devicePixelRatio || 1, 2);
      canvas.width = canvas.offsetWidth * ratio;
      canvas.height = canvas.offsetHeight * ratio;
      ctx.setTransform(ratio, 0, 0, ratio, 0, 0);
      ctx.fillStyle = "#050505";
      ctx.fillRect(0, 0, canvas.offsetWidth, canvas.offsetHeight);
      var cols = Math.ceil(canvas.offsetWidth / size);
      drops = []; purple = [];
      for (var i = 0; i < cols; i++) {
        drops.push(-Math.random() * (canvas.offsetHeight / size));
        purple.push(Math.random() < 1 / 7);
      }
    };
    var step = function (t) {
      if (t - last > 60) {
        last = t;
        ctx.fillStyle = "rgba(5,5,5,0.15)";
        ctx.fillRect(0, 0, canvas.offsetWidth, canvas.offsetHeight);
        ctx.font = size + "px monospace";
        var rows = canvas.offsetHeight / size;
        for (var i = 0; i < drops.length; i++) {
          var y = drops[i] * size;
          if (y > 0) {
            ctx.fillStyle = Math.random() < 1 / 12 ? "#d2ffe1" : (purple[i] ? "#8a2be2" : "#2bff6a");
            ctx.fillText(glyphs.charAt(Math.floor(Math.random() * glyphs.length)), i * size, y);
          }
          drops[i] += 1;
          if (drops[i] > rows && Math.random() > 0.975) { drops[i] = 0; purple[i] = Math.random() < 1 / 7; }
        }
      }
      if (!document.hidden) window.requestAnimationFrame(step);
    };
    resize();
    window.addEventListener("resize", resize);
    if (!reduceMotion) {
      window.requestAnimationFrame(step);
      document.addEventListener("visibilitychange", function () { if (!document.hidden) window.requestAnimationFrame(step); });
    } else {
      for (var k = 0; k < 40; k++) step(k * 100);
    }
  }

  // ---- Rotating taglines, typed like a terminal ----
  var tag = document.getElementById("tagline-text");
  if (tag && !reduceMotion) {
    var lines = ["I eat links.", "Feed me a link.", "Links are my favourite snack.", "Tongue out. Video in.", "Slurp. Saved.", "Hungry for URLs."];
    var li = 0, ci = lines[0].length, deleting = true;
    var tick = function () {
      var line = lines[li];
      if (deleting) {
        ci--;
        if (ci <= 0) { deleting = false; li = (li + 1) % lines.length; }
      } else {
        ci++;
        if (ci >= lines[li].length) { deleting = true; tag.textContent = lines[li]; return setTimeout(tick, 2600); }
      }
      tag.textContent = lines[li].slice(0, Math.max(ci, 0));
      setTimeout(tick, deleting ? 35 : 70);
    };
    setTimeout(tick, 2600);
  }

  // ---- Latest app version from GitHub (falls back quietly) ----
  var versionEls = document.querySelectorAll("[data-app-version]");
  if (versionEls.length && window.fetch) {
    fetch("https://api.github.com/repos/" + REPO + "/releases/latest", { headers: { "Accept": "application/vnd.github+json" } })
      .then(function (r) { return r.ok ? r.json() : null; })
      .then(function (rel) {
        if (!rel || !rel.tag_name) return;
        var when = rel.published_at ? new Date(rel.published_at).toLocaleDateString(undefined, { day: "numeric", month: "short", year: "numeric" }) : "";
        versionEls.forEach(function (el) { el.textContent = "Latest: " + rel.tag_name + (when ? " · " + when : ""); });
      })
      .catch(function () {});
  }

  // ---- Year in footer ----
  var y = document.getElementById("year");
  if (y) y.textContent = new Date().getFullYear();
})();
