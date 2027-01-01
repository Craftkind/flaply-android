(() => {
  const REPO_API = "https://api.github.com/repos/Craftkind/flaply-android/releases/latest";
  const header = document.getElementById("site-header");
  const scrollFill = document.getElementById("scroll-fill");
  const heroTrack = document.getElementById("hero-track");
  const heroCopy = document.getElementById("hero-copy");
  const heroGlow = document.getElementById("hero-glow");
  const devCenter = document.getElementById("dev-center");
  const devLeft = document.getElementById("dev-left");
  const devRight = document.getElementById("dev-right");
  const focusCaption = document.getElementById("hero-focus-caption");

  function clamp(v, min, max) {
    return Math.max(min, Math.min(max, v));
  }

  // Soft springy easeOutBack for tactile focus lock
  function easeOutBack(t) {
    const c1 = 1.25;
    const c3 = c1 + 1;
    return 1 + c3 * Math.pow(t - 1, 3) + c1 * Math.pow(t - 1, 2);
  }

  let ticking = false;
  function updateScrollChoreography() {
    const scrollY = window.scrollY || window.pageYOffset;
    const docH = Math.max(1, document.documentElement.scrollHeight - window.innerHeight);
    scrollFill.style.width = `${clamp((scrollY / docH) * 100, 0, 100)}%`;

    header.classList.toggle("scrolled", scrollY > 40);

    // Calculate progress inside the sticky hero track (0 -> 1)
    const rect = heroTrack.getBoundingClientRect();
    const scrollable = Math.max(1, heroTrack.offsetHeight - window.innerHeight);
    const p = clamp(-rect.top / scrollable, 0, 1);

    // Phase 1 (0 -> 0.45): Title gracefully lifts & clears out of focus
    const copyFade = clamp(p / 0.42, 0, 1);
    const copyY = -copyFade * 88;
    const copyScale = 1 - copyFade * 0.08;
    const copyBlur = copyFade * 10;
    heroCopy.style.transform = `translate3d(0, ${copyY.toFixed(1)}px, 0) scale(${copyScale.toFixed(3)})`;
    heroCopy.style.opacity = `${(1 - copyFade).toFixed(3)}`;
    heroCopy.style.filter = `blur(${copyBlur.toFixed(1)}px)`;

    // Phase 2 (0.04 -> 0.88): Real demo.mp4 center phone rises, un-blurs, snaps into sharp focus
    const cT = clamp((p - 0.02) / 0.72, 0, 1);
    const cEase = easeOutBack(cT);
    const cScale = 0.70 + 0.30 * Math.min(cEase, 1.035);
    const cY = (1 - cT) * 90;
    const cRotX = (1 - cT) * 16;
    const cBlur = (1 - clamp(cT * 1.35, 0, 1)) * 12;
    const cOpacity = clamp(0.18 + cT * 0.92, 0, 1);

    devCenter.style.transform = `translate3d(0, ${cY.toFixed(1)}px, 0) rotateX(${cRotX.toFixed(2)}deg) scale(${cScale.toFixed(3)})`;
    devCenter.style.filter = `blur(${cBlur.toFixed(1)}px)`;
    devCenter.style.opacity = `${cOpacity.toFixed(3)}`;

    // Phase 3 (0.22 -> 0.95): Left & Right real screenshots un-fan smoothly outward
    const sT = clamp((p - 0.20) / 0.70, 0, 1);
    const sEase = easeOutBack(sT);
    const frameW = devCenter.offsetWidth || 220;
    const spread = window.innerWidth < 600 ? Math.round(frameW * 0.60) : window.innerWidth < 920 ? Math.round(frameW * 0.95) : Math.round(frameW * 1.18);
    const sideX = spread * Math.min(sEase, 1.04);
    const sideY = 16 + (1 - sT) * 72;
    const sideRot = 14 - 7 * sT;
    const sideScale = 0.74 + 0.14 * sT;
    const sideBlur = (1 - clamp(sT * 1.25, 0, 1)) * 8 + 1.2 * (1 - sT);
    const sideOpacity = clamp(sT * 1.15 - 0.06, 0, 0.92);

    devLeft.style.transform = `translate3d(${(-sideX).toFixed(1)}px, ${sideY.toFixed(1)}px, 0) rotate(${(-sideRot).toFixed(2)}deg) scale(${sideScale.toFixed(3)})`;
    devLeft.style.filter = `blur(${sideBlur.toFixed(1)}px)`;
    devLeft.style.opacity = `${sideOpacity.toFixed(3)}`;

    devRight.style.transform = `translate3d(${sideX.toFixed(1)}px, ${sideY.toFixed(1)}px, 0) rotate(${sideRot.toFixed(2)}deg) scale(${sideScale.toFixed(3)})`;
    devRight.style.filter = `blur(${sideBlur.toFixed(1)}px)`;
    devRight.style.opacity = `${sideOpacity.toFixed(3)}`;

    // Ambient glow blooms as hero locks into focus
    heroGlow.style.transform = `scale(${(0.75 + p * 0.45).toFixed(3)})`;
    heroGlow.style.opacity = `${(0.45 + cT * 0.55).toFixed(3)}`;

    // Caption appears gently at lock
    const capOpacity = clamp((p - 0.62) / 0.25, 0, 1);
    focusCaption.style.opacity = `${capOpacity.toFixed(3)}`;
    focusCaption.style.transform = `translate(-50%, ${((1 - capOpacity) * 14).toFixed(1)}px)`;

    ticking = false;
  }

  function onScroll() {
    if (!ticking) {
      ticking = true;
      window.requestAnimationFrame(updateScrollChoreography);
    }
  }

  window.addEventListener("scroll", onScroll, { passive: true });
  window.addEventListener("resize", updateScrollChoreography, { passive: true });
  updateScrollChoreography();

  // Ensure demo.mp4 attempts autoplay smoothly when ready
  const video = document.getElementById("hero-video");
  if (video) {
    video.play().catch(() => {});
  }

  // ---------- Jumpy Spring Scroll Reveals ----------
  const observer = new IntersectionObserver(
    (entries) => {
      entries.forEach((entry) => {
        if (entry.isIntersecting) {
          entry.target.classList.add("in");
          observer.unobserve(entry.target);
        }
      });
    },
    { threshold: 0.06, rootMargin: "0px 0px -12px 0px" }
  );
  document.querySelectorAll(".jump-reveal").forEach((el) => observer.observe(el));

  // ---------- Screenshot Lightbox ----------
  const lightbox = document.getElementById("lightbox");
  const lightboxImg = document.getElementById("lightbox-img");
  const lightboxClose = document.getElementById("lightbox-close");

  document.querySelectorAll(".gallery-item").forEach((item) => {
    item.addEventListener("click", () => {
      const full = item.dataset.full;
      const img = item.querySelector("img");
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

  // ---------- SHA-256 Copy ----------
  const shaBtn = document.getElementById("copy-sha");
  const shaShort = document.getElementById("sha-short");
  shaBtn.addEventListener("click", async () => {
    const full = shaBtn.dataset.sha || "";
    if (!full) return;
    try {
      await navigator.clipboard.writeText(full);
      const prev = shaShort.textContent;
      shaShort.textContent = "Copied!";
      setTimeout(() => (shaShort.textContent = prev), 1400);
    } catch {
      // ignore if clipboard blocked
    }
  });

  // ---------- Live GitHub Releases Sync (Download Button at End!) ----------
  function formatMb(bytes) {
    return `${(bytes / (1024 * 1024)).toFixed(1)} MB`;
  }

  function escapeHtml(str) {
    return str.replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;");
  }

  function parseBullets(md) {
    if (!md) return [];
    const out = [];
    let inSection = false;
    for (const raw of md.split(/\r?\n/)) {
      const line = raw.trim();
      if (/^###\s+What's New/i.test(line)) { inSection = true; continue; }
      if (inSection && /^###\s+/.test(line)) break;
      if (inSection && line.startsWith("- ")) {
        out.push(
          escapeHtml(line.slice(2))
            .replace(/\*\*(.+?)\*\*/g, "<strong>$1</strong>")
            .replace(/`(.+?)`/g, '<code style="font-family:var(--font-mono);font-size:0.86em;">$1</code>')
        );
      }
    }
    return out.slice(0, 5);
  }

  fetch(REPO_API, { headers: { Accept: "application/vnd.github+json" } })
    .then((r) => (r.ok ? r.json() : null))
    .then((data) => {
      if (!data || !data.tag_name) return;
      const apk = (data.assets || []).find((a) => /\.apk$/i.test(a.name || ""));
      if (!apk) return;

      const sizeStr = apk.size ? formatMb(apk.size) : "";
      document.getElementById("download-btn").href = apk.browser_download_url;
      document.getElementById("download-ver").textContent = sizeStr ? `${data.tag_name} · ${sizeStr}` : data.tag_name;
      document.getElementById("release-tag").textContent = data.tag_name;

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

      const bullets = parseBullets(data.body);
      if (bullets.length > 0) {
        document.getElementById("release-bullets").innerHTML = bullets
          .map((b) => `<li><span>${b}</span></li>`)
          .join("");
      }
    })
    .catch(() => {});
})();
