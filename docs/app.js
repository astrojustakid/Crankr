(() => {
  const VERSION_SOURCES = [
    "https://raw.githubusercontent.com/astrojustakid/Crankr/main/version.json",
    "../version.json"
  ];

  // 1. Live 6-Theme Switcher (updates CSS variables + swaps hero phone screenshot)
  const themeButtons = document.querySelectorAll("[data-set-theme]");
  const heroScreen = document.getElementById("heroPhoneScreen");

  themeButtons.forEach((btn) => {
    btn.addEventListener("click", () => {
      const theme = btn.getAttribute("data-set-theme");
      const nextScreen = btn.getAttribute("data-screen");
      document.documentElement.setAttribute("data-theme", theme);

      themeButtons.forEach((b) => {
        const active = b === btn;
        b.classList.toggle("is-active", active);
        b.setAttribute("aria-selected", String(active));
      });

      if (heroScreen && nextScreen && heroScreen.getAttribute("src") !== nextScreen) {
        heroScreen.style.opacity = "0.25";
        setTimeout(() => {
          heroScreen.setAttribute("src", nextScreen);
          heroScreen.style.opacity = "1";
        }, 150);
      }
    });
  });

  // 2. Interactive Feature Accordion (swaps featured phone preview)
  const accItems = document.querySelectorAll("#featureAccordion .acc-item");
  const featureScreen = document.getElementById("featurePhoneScreen");

  accItems.forEach((item) => {
    const trigger = item.querySelector(".acc-trigger");
    trigger?.addEventListener("click", () => {
      const preview = item.getAttribute("data-preview");
      accItems.forEach((other) => {
        const open = other === item;
        other.classList.toggle("is-open", open);
        other.querySelector(".acc-trigger")?.setAttribute("aria-expanded", String(open));
      });

      if (featureScreen && preview && featureScreen.getAttribute("src") !== preview) {
        featureScreen.style.opacity = "0.25";
        setTimeout(() => {
          featureScreen.setAttribute("src", preview);
          featureScreen.style.opacity = "1";
        }, 150);
      }
    });
  });

  // 3. Scroll Reveal Observer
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
      { threshold: 0.12 }
    );
    reveals.forEach((el) => io.observe(el));
  } else {
    reveals.forEach((el) => el.classList.add("is-visible"));
  }

  // 4. Auto-sync version badge, changelog & download URL from version.json
  async function loadLatestRelease() {
    for (const url of VERSION_SOURCES) {
      try {
        const res = await fetch(url, { cache: "no-store" });
        if (!res.ok) continue;
        const data = await res.json();
        if (!data || !data.versionName) continue;

        const verText = `v${data.versionName}`;
        const fullChip = `v${data.versionName}${data.versionCode ? ` • Build ${data.versionCode}` : ""}`;

        document.querySelectorAll(".js-version-badge").forEach((el) => {
          el.textContent = `Crankr ${verText}`;
        });
        document.querySelectorAll(".js-version-pill").forEach((el) => {
          el.textContent = verText;
        });
        document.querySelectorAll(".js-version-chip").forEach((el) => {
          el.textContent = fullChip;
        });
        if (data.downloadUrl) {
          document.querySelectorAll(".js-download-link").forEach((el) => {
            el.setAttribute("href", data.downloadUrl);
          });
        }
        const changelogEl = document.getElementById("liveChangelog");
        if (changelogEl && data.changelog) {
          changelogEl.textContent = data.changelog.trim();
        }
        return;
      } catch (_) {
        // try next source
      }
    }
    const changelogEl = document.getElementById("liveChangelog");
    if (changelogEl) {
      changelogEl.textContent = "Lihat catatan rilis lengkap pada halaman GitHub Releases Crankr.";
    }
  }

  const yearEl = document.getElementById("yearNow");
  if (yearEl) {
    yearEl.textContent = String(new Date().getFullYear());
  }

  loadLatestRelease();
})();
