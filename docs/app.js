(() => {
  const VERSION_SOURCES = [
    "https://raw.githubusercontent.com/astrojustakid/Crankr/main/version.json",
    "../version.json"
  ];

  const prefersReducedMotion = window.matchMedia("(prefers-reduced-motion: reduce)").matches;
  const isFinePointer = window.matchMedia("(pointer: fine) and (hover: hover)").matches;

  // Helper: Blur-bridge image swap (emil-design-eng)
  function swapScreenWithBlur(imgEl, nextSrc) {
    if (!imgEl || !nextSrc || imgEl.getAttribute("src") === nextSrc) return;
    imgEl.classList.add("is-swapping");
    setTimeout(() => {
      imgEl.setAttribute("src", nextSrc);
      requestAnimationFrame(() => imgEl.classList.remove("is-swapping"));
    }, 150);
  }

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

      swapScreenWithBlur(heroScreen, nextScreen);
    });
  });

  // 2. Vinyl Section Mode Toggle with blur-bridge copy transition
  const vinylPanel = document.getElementById("vinylPanel");
  const vinylContent = document.getElementById("vinylContent");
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

      if (vinylContent) {
        vinylContent.classList.add("is-swapping");
        setTimeout(() => {
          if (vinylHeading) vinylHeading.textContent = data.heading;
          if (vinylText) vinylText.textContent = data.text;
          if (vinylWatermark) vinylWatermark.textContent = data.watermark;
          requestAnimationFrame(() => vinylContent.classList.remove("is-swapping"));
        }, 140);
      }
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

      swapScreenWithBlur(mainPhone, mSrc);
      swapScreenWithBlur(subPhone, sSrc);
    });
  });

  // 4. Compositor-only top scroll progress bar
  const progressBar = document.getElementById("scrollProgress");
  if (progressBar && !prefersReducedMotion) {
    let ticking = false;
    const updateProgress = () => {
      const maxScroll = document.documentElement.scrollHeight - window.innerHeight;
      const ratio = maxScroll > 0 ? Math.min(1, Math.max(0, window.scrollY / maxScroll)) : 0;
      progressBar.style.transform = `scaleX(${ratio})`;
      ticking = false;
    };
    window.addEventListener("scroll", () => {
      if (!ticking) {
        ticking = true;
        requestAnimationFrame(updateProgress);
      }
    }, { passive: true });
    updateProgress();
  }

  // 5. GSAP + ScrollTrigger Choreography (Desktop & Mobile adaptive, respects reduced motion)
  function initChoreography() {
    if (prefersReducedMotion || typeof window.gsap === "undefined") return;
    const gsap = window.gsap;
    if (typeof window.ScrollTrigger !== "undefined") {
      gsap.registerPlugin(window.ScrollTrigger);
    }

    // 5a. Hero Entrance Timeline (snappy, non-blocking, never scale(0))
    const heroTl = gsap.timeline({ defaults: { ease: "power3.out" } });
    heroTl
      .from(".js-hero-line", {
        yPercent: 105,
        opacity: 0,
        duration: 0.72,
        stagger: 0.09,
        clearProps: "transform"
      })
      .from("#heroPhone", {
        y: 44,
        scale: 0.94,
        opacity: 0,
        duration: 0.78,
        ease: "power4.out",
        clearProps: "opacity"
      }, "-=0.45")
      .from(".js-orbit-card", {
        scale: 0.9,
        opacity: 0,
        y: 28,
        duration: 0.65,
        stagger: { each: 0.055, from: "center" },
        clearProps: "opacity"
      }, "-=0.52")
      .from(".js-hero-fade", {
        y: 18,
        opacity: 0,
        duration: 0.55,
        clearProps: "transform,opacity"
      }, "-=0.35");

    if (typeof window.ScrollTrigger === "undefined") return;

    // 5b. Section reveals (subtle translateY + opacity, fire once)
    gsap.utils.toArray(".js-section-reveal").forEach((sec) => {
      gsap.from(sec, {
        y: 34,
        opacity: 0,
        duration: 0.75,
        ease: "power3.out",
        clearProps: "transform,opacity",
        scrollTrigger: {
          trigger: sec,
          start: "top 86%",
          once: true
        }
      });
    });

    // 5c. Scroll-scrubbed Vinyl Record (rotates faster + rises slightly on scroll)
    const vinylWrap = document.getElementById("vinylDiscWrap");
    if (vinylWrap) {
      gsap.fromTo(vinylWrap,
        { y: 42, rotate: -35 },
        {
          y: -18,
          rotate: 55,
          ease: "none",
          scrollTrigger: {
            trigger: "#vinylStage",
            start: "top bottom",
            end: "bottom top",
            scrub: 0.9
          }
        }
      );
    }

    // 5d. Giant Photo-Masked "CRANKR" texture pan + staggered genre pills
    const giantWord = document.getElementById("giantWord");
    if (giantWord) {
      gsap.fromTo(giantWord,
        { backgroundPosition: "50% 18%" },
        {
          backgroundPosition: "50% 78%",
          ease: "none",
          scrollTrigger: {
            trigger: "#giantWordSection",
            start: "top bottom",
            end: "bottom top",
            scrub: 0.8
          }
        }
      );
    }

    gsap.from("#scatteredPills .s-pill", {
      y: 26,
      scale: 0.92,
      opacity: 0,
      duration: 0.55,
      stagger: 0.045,
      ease: "back.out(1.4)",
      clearProps: "opacity",
      scrollTrigger: {
        trigger: "#scatteredPills",
        start: "top 88%",
        once: true
      }
    });

    // 5e. Concentric Outro Rings breathing reveal
    gsap.from("#outroRings span", {
      scale: 0.86,
      opacity: 0,
      duration: 0.85,
      stagger: 0.09,
      ease: "power3.out",
      clearProps: "transform,opacity",
      scrollTrigger: {
        trigger: "#outroSection",
        start: "top 82%",
        once: true
      }
    });

    // 5f. Desktop-only depth parallax (skip heavy parallax on mobile per micro-interactions budget)
    const mm = gsap.matchMedia();
    mm.add("(min-width: 961px)", () => {
      // Hero orbit cards scroll drift
      gsap.to(".oc-left-far",  { y: -64, ease: "none", scrollTrigger: { trigger: "#heroSection", start: "top top", end: "bottom top", scrub: 0.8 } });
      gsap.to(".oc-left-near", { y: -32, ease: "none", scrollTrigger: { trigger: "#heroSection", start: "top top", end: "bottom top", scrub: 0.8 } });
      gsap.to(".oc-right-near",{ y: -36, ease: "none", scrollTrigger: { trigger: "#heroSection", start: "top top", end: "bottom top", scrub: 0.8 } });
      gsap.to(".oc-right-far", { y: -70, ease: "none", scrollTrigger: { trigger: "#heroSection", start: "top top", end: "bottom top", scrub: 0.8 } });

      // Dual phones opposing vertical parallax in Features section
      gsap.fromTo("#dpLeft",
        { y: 28 },
        { y: -28, ease: "none", scrollTrigger: { trigger: "#fitur", start: "top bottom", end: "bottom top", scrub: 0.9 } }
      );
      gsap.fromTo("#dpRight",
        { y: -12 },
        { y: 42, ease: "none", scrollTrigger: { trigger: "#fitur", start: "top bottom", end: "bottom top", scrub: 0.9 } }
      );
    });
  }

  // 6. Subtle Damped Mouse Parallax (Hero Orbit Cards + Magnetic CTAs — Desktop fine pointer only)
  function initPointerPolish() {
    if (prefersReducedMotion || !isFinePointer) return;

    // 6a. Subtle magnetic pull on primary download pills (max 6px)
    document.querySelectorAll(".js-magnetic").forEach((el) => {
      el.addEventListener("pointermove", (e) => {
        const rect = el.getBoundingClientRect();
        const relX = (e.clientX - rect.left) / rect.width - 0.5;
        const relY = (e.clientY - rect.top) / rect.height - 0.5;
        const dx = relX * 10;
        const dy = relY * 8;
        if (el.classList.contains("center-bridge-cta")) {
          el.style.transform = `translate(calc(-50% + ${dx}px), calc(-50% + ${dy}px)) scale(1.05)`;
        } else {
          el.style.transform = `translate(${dx}px, ${dy}px) scale(1.02)`;
        }
      });
      el.addEventListener("pointerleave", () => {
        el.style.transform = "";
      });
    });

    // 6b. Smooth spring-like cursor parallax on Hero Orbit Cards
    const heroStage = document.getElementById("heroOrbitStage");
    const orbitCards = document.querySelectorAll(".js-orbit-card");
    if (heroStage && orbitCards.length && typeof window.gsap !== "undefined") {
      heroStage.addEventListener("pointermove", (e) => {
        const rect = heroStage.getBoundingClientRect();
        const nx = (e.clientX - rect.left) / rect.width - 0.5;
        const ny = (e.clientY - rect.top) / rect.height - 0.5;
        orbitCards.forEach((card) => {
          const depth = parseFloat(card.getAttribute("data-depth") || "1");
          window.gsap.to(card, {
            x: nx * 18 * depth,
            duration: 0.65,
            ease: "power2.out",
            overwrite: "auto"
          });
        });
      });
      heroStage.addEventListener("pointerleave", () => {
        orbitCards.forEach((card) => {
          window.gsap.to(card, { x: 0, duration: 0.8, ease: "power3.out", overwrite: "auto" });
        });
      });
    }
  }

  // 7. Auto-sync version.json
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

  // Initialize everything once DOM & deferred GSAP are ready
  window.addEventListener("DOMContentLoaded", () => {
    initChoreography();
    initPointerPolish();
    loadLatestRelease();
  });
})();
