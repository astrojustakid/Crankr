(() => {
  const VERSION_SOURCES = [
    "https://raw.githubusercontent.com/astrojustakid/Crankr/main/version.json",
    "../version.json"
  ];

  // 1. Live 6-Theme Switcher in Topbar
  const themeDots = document.querySelectorAll("[data-set-theme]");
  const heroScreen = document.getElementById("heroPhoneScreen");

  themeDots.forEach((dot) => {
    dot.addEventListener("click", () => {
      const theme = dot.getAttribute("data-set-theme");
      const nextScreen = dot.getAttribute("data-screen");
      document.documentElement.setAttribute("data-theme", theme);

      themeDots.forEach((d) => {
        const active = d === dot;
        d.classList.toggle("is-active", active);
        d.setAttribute("aria-selected", String(active));
      });

      if (heroScreen && nextScreen && heroScreen.getAttribute("src") !== nextScreen) {
        heroScreen.style.opacity = "0.25";
        setTimeout(() => {
          heroScreen.setAttribute("src", nextScreen);
          heroScreen.style.opacity = "1";
        }, 140);
      }
    });
  });

  // 2. Vinyl Section Mode Toggle (Untuk Pendengar vs Untuk Skena & Indie)
  const vinylPanel = document.getElementById("vinylPanel");
  const vinylHeading = document.getElementById("vinylHeading");
  const vinylText = document.getElementById("vinylText");
  const vinylWatermark = document.getElementById("vinylWatermark");
  const vinylTabs = document.querySelectorAll("[data-vinyl-mode]");

  const vinylCopy = {
    listeners: {
      heading: "Untuk Pendengar",
      text: "Aplikasi musik biasa penuh batasan, iklan, dan tema yang membosankan. Crankr memberimu Now Playing cincin radial, 6 tema glassmorphism instan, lirik sinkron real-time, dan unduhan offline — 100% gratis.",
      watermark: "Listeners"
    },
    scene: {
      heading: "Untuk Skena & Indie",
      text: "Platform besar sering mengubur band independen. Crankr menghadirkan katalog Bandcamp underground, tautan Buy-Only langsung ke halaman resmi musisi, dan Tren Underground untuk menggali karya band favoritmu.",
      watermark: "Artists"
    }
  };

  vinylTabs.forEach((tab) => {
    tab.addEventListener("click", () => {
      const mode = tab.getAttribute("data-vinyl-mode");
      const data = vinylCopy[mode];
      if (!data) return;

      vinylTabs.forEach((t) => {
        const active = t === tab;
        t.classList.toggle("is-active", active);
        t.setAttribute("aria-selected", String(active));
      });

      vinylPanel?.classList.toggle("is-scene", mode === "scene");
      vinylPanel?.classList.toggle("is-listeners", mode === "listeners");
      if (vinylHeading) vinylHeading.textContent = data.heading;
      if (vinylText) vinylText.textContent = data.text;
      if (vinylWatermark) vinylWatermark.textContent = data.watermark;
    });
  });

  // 3. Solid-Accent Accordion + Dual-Phone Preview Swap
  const accItems = document.querySelectorAll("#solidAccordion .s-acc");
  const mainPhone = document.getElementById("featurePhoneMain");
  const subPhone = document.getElementById("featurePhoneSub");

  accItems.forEach((item) => {
    const btn = item.querySelector(".s-acc-btn");
    btn?.addEventListener("click", () => {
      const mSrc = item.getAttribute("data-main");
      const sSrc = item.getAttribute("data-sub");

      accItems.forEach((other) => {
        const open = other === item;
        other.classList.toggle("is-open", open);
        other.querySelector(".s-acc-btn")?.setAttribute("aria-expanded", String(open));
      });

      if (mainPhone && mSrc && mainPhone.getAttribute("src") !== mSrc) {
        mainPhone.style.opacity = "0.25";
        setTimeout(() => {
          mainPhone.setAttribute("src", mSrc);
          mainPhone.style.opacity = "1";
        }, 140);
      }
      if (subPhone && sSrc && subPhone.getAttribute("src") !== sSrc) {
        subPhone.style.opacity = "0.25";
        setTimeout(() => {
          subPhone.setAttribute("src", sSrc);
          subPhone.style.opacity = "1";
        }, 140);
      }
    });
  });

  // 4. Scroll Reveal
  const reveals = document.querySelectorAll(".reveal");
  if ("IntersectionObserver" in window) {
    const io = new IntersectionObserver(
      (entries) => {
        entries.forEach((entry) => {
          if (entry.isIntersecting) {
            entry.target.classList.add("is-visible");
            io.unobserve(entry.target);
          }
        });
      },
      { threshold: 0.1 }
    );
    reveals.forEach((el) => io.observe(el));
  } else {
    reveals.forEach((el) => el.classList.add("is-visible"));
  }

  // 5. Auto-sync version.json
  async function loadLatestRelease() {
    for (const url of VERSION_SOURCES) {
      try {
        const res = await fetch(url, { cache: "no-store" });
        if (!res.ok) continue;
        const data = await res.json();
        if (!data || !data.versionName) continue;

        const ver = `v${data.versionName}`;
        document.querySelectorAll(".js-version-short").forEach((el) => { el.textContent = ver; });
        document.querySelectorAll(".js-version-chip-inline").forEach((el) => { el.textContent = ver; });
        if (data.downloadUrl) {
          document.querySelectorAll(".js-download-link").forEach((el) => {
            el.setAttribute("href", data.downloadUrl);
          });
        }
        const cl = document.getElementById("liveChangelog");
        if (cl && data.changelog) {
          cl.textContent = data.changelog.trim();
        }
        return;
      } catch (_) {}
    }
    const cl = document.getElementById("liveChangelog");
    if (cl) cl.textContent = "Lihat catatan rilis lengkap di GitHub Releases Crankr.";
  }

  const yearEl = document.getElementById("yearNow");
  if (yearEl) yearEl.textContent = String(new Date().getFullYear());

  loadLatestRelease();
})();
