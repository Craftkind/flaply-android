(() => {
  const REPO_API = "https://api.github.com/repos/Craftkind/flaply-android/releases/latest";
  let use24Hour = false;

  // ---------- Accent Theme Switcher ----------
  const swatches = document.querySelectorAll(".swatch");
  swatches.forEach((btn) => {
    btn.addEventListener("click", () => {
      const hex = btn.dataset.accent;
      document.documentElement.style.setProperty("--accent", hex);
      swatches.forEach((s) => s.classList.toggle("active", s === btn));
    });
  });

  // ---------- 12H / 24H Toggle ----------
  const fmtBtn = document.getElementById("fmt-toggle");
  fmtBtn.addEventListener("click", () => {
    use24Hour = !use24Hour;
    fmtBtn.textContent = use24Hour ? "24H" : "12H";
    updateClock(true);
  });

  // ---------- Live 2-Phase Split-Flap Clock ----------
  const units = {
    hours: document.getElementById("flap-hours"),
    minutes: document.getElementById("flap-minutes"),
    seconds: document.getElementById("flap-seconds"),
  };
  const lastValues = { hours: null, minutes: null, seconds: null };

  function flipTo(el, key, nextVal, instant = false) {
    const prevVal = lastValues[key];
    if (prevVal === nextVal) return;

    const staticTop = el.querySelector(".static-top .flap-glyph");
    const staticBottom = el.querySelector(".static-bottom .flap-glyph");

    if (prevVal === null || instant) {
      staticTop.textContent = nextVal;
      staticBottom.textContent = nextVal;
      lastValues[key] = nextVal;
      return;
    }

    // Clear any in-flight layers
    el.querySelectorAll(".flap-fall, .flap-land").forEach((n) => n.remove());

    // Static top reveals new value immediately; static bottom holds old value until landing flap covers it
    staticTop.textContent = nextVal;
    staticBottom.textContent = prevVal;

    const falling = document.createElement("div");
    falling.className = "flap-half top flap-fall";
    falling.innerHTML = `<span class="flap-glyph">${prevVal}</span>`;

    const landing = document.createElement("div");
    landing.className = "flap-half bottom flap-land";
    landing.innerHTML = `<span class="flap-glyph">${nextVal}</span>`;

    el.appendChild(falling);
    el.appendChild(landing);

    lastValues[key] = nextVal;
    window.setTimeout(() => {
      staticBottom.textContent = nextVal;
      falling.remove();
      landing.remove();
    }, 400);
  }

  function pad(n) {
    return String(n).padStart(2, "0");
  }

  function updateClock(instant = false) {
    const now = new Date();
    const rawH = now.getHours();
    const hVal = use24Hour ? rawH : rawH % 12 || 12;
    const meridiem = use24Hour ? "24H" : rawH >= 12 ? "PM" : "AM";

    flipTo(units.hours, "hours", pad(hVal), instant);
    flipTo(units.minutes, "minutes", pad(now.getMinutes()), instant);
    flipTo(units.seconds, "seconds", pad(now.getSeconds()), instant);

    document.getElementById("meridiem-tag").textContent = meridiem;
    document.getElementById("live-date").textContent = now.toLocaleDateString(undefined, {
      weekday: "short",
      month: "short",
      day: "numeric",
    });

    // Live Day Left (default 09:00 -> 23:00 window)
    const end = new Date(now);
    end.setHours(23, 0, 0, 0);
    const diffMs = Math.max(0, end - now);
    const leftH = Math.floor(diffMs / 3600000);
    const leftM = Math.floor((diffMs % 3600000) / 60000);
    document.getElementById("day-left").textContent =
      diffMs > 0 ? `Day left ${pad(leftH)}h ${pad(leftM)}m` : "Day complete";
  }

  updateClock(true);
  setInterval(() => updateClock(false), 1000);

  // ---------- Screenshot Lightbox ----------
  const lightbox = document.getElementById("lightbox");
  const lightboxImg = document.getElementById("lightbox-img");
  const lightboxClose = document.getElementById("lightbox-close");

  document.querySelectorAll(".shot-card").forEach((card) => {
    card.addEventListener("click", () => {
      const full = card.dataset.full;
      const img = card.querySelector("img");
      lightboxImg.src = full;
      lightboxImg.alt = img ? img.alt : "Flaply screenshot";
      lightbox.classList.add("open");
    });
  });

  function closeLightbox() {
    lightbox.classList.remove("open");
  }
  lightboxClose.addEventListener("click", closeLightbox);
  lightbox.addEventListener("click", (e) => {
    if (e.target === lightbox) closeLightbox();
  });
  document.addEventListener("keydown", (e) => {
    if (e.key === "Escape") closeLightbox();
  });

  // ---------- Copy SHA-256 ----------
  const shaBtn = document.getElementById("copy-sha");
  const shaShort = document.getElementById("sha-short");
  shaBtn.addEventListener("click", async () => {
    const fullSha = shaBtn.dataset.sha || "";
    if (!fullSha) return;
    try {
      await navigator.clipboard.writeText(fullSha);
      const prev = shaShort.textContent;
      shaShort.textContent = "Copied!";
      setTimeout(() => (shaShort.textContent = prev), 1400);
    } catch {
      // Clipboard unavailable — ignore quietly
    }
  });

  // ---------- Auto-Update Download Button & Release Notes from GitHub ----------
  function formatMb(bytes) {
    return `${(bytes / (1024 * 1024)).toFixed(1)} MB`;
  }

  function escapeHtml(str) {
    return str
      .replace(/&/g, "&amp;")
      .replace(/</g, "&lt;")
      .replace(/>/g, "&gt;");
  }

  function parseWhatsNewBullets(markdown) {
    if (!markdown) return [];
    const lines = markdown.split(/\r?\n/);
    const bullets = [];
    let inSection = false;
    for (const raw of lines) {
      const line = raw.trim();
      if (/^###\s+What's New/i.test(line)) {
        inSection = true;
        continue;
      }
      if (inSection && /^###\s+/.test(line)) {
        break;
      }
      if (inSection && line.startsWith("- ")) {
        const clean = escapeHtml(line.slice(2))
          .replace(/\*\*(.+?)\*\*/g, "<strong>$1</strong>")
          .replace(/`(.+?)`/g, '<code style="font-family:var(--font-mono);font-size:0.86em;">$1</code>');
        bullets.push(clean);
      }
    }
    return bullets.slice(0, 5);
  }

  fetch(REPO_API, { headers: { Accept: "application/vnd.github+json" } })
    .then((r) => (r.ok ? r.json() : null))
    .then((data) => {
      if (!data || !data.tag_name) return;
      const apk = (data.assets || []).find((a) => /\.apk$/i.test(a.name || ""));
      if (!apk) return;

      const tag = data.tag_name;
      const sizeStr = apk.size ? formatMb(apk.size) : "";
      const url = apk.browser_download_url;

      document.getElementById("nav-download").href = url;
      document.getElementById("hero-download").href = url;
      document.getElementById("hero-download-ver").textContent = sizeStr ? `${tag} · ${sizeStr}` : tag;

      document.getElementById("release-download").href = url;
      document.getElementById("release-tag").textContent = tag;
      document.getElementById("release-asset-size").textContent = sizeStr || "APK";
      document.getElementById("release-filename").textContent = apk.name;
      document.getElementById("release-all-link").href = data.html_url || "https://github.com/Craftkind/flaply-android/releases";

      if (data.published_at) {
        const dt = new Date(data.published_at);
        document.getElementById("release-date").textContent = dt.toLocaleDateString(undefined, {
          year: "numeric",
          month: "short",
          day: "numeric",
        });
      }

      if (apk.digest && apk.digest.startsWith("sha256:")) {
        const sha = apk.digest.slice(7);
        shaBtn.dataset.sha = sha;
        shaShort.textContent = `${sha.slice(0, 8)}…${sha.slice(-4)}`;
      }

      const bullets = parseWhatsNewBullets(data.body);
      if (bullets.length > 0) {
        document.getElementById("release-bullets").innerHTML = bullets
          .map((b) => `<li><span>${b}</span></li>`)
          .join("");
      }
    })
    .catch(() => {
      // Fallback static v1.3.7 details remain cleanly visible
    });
})();
