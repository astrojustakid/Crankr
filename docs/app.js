(() => {
  const VERSION_SOURCES = [
    "https://raw.githubusercontent.com/astrojustakid/Crankr/main/version.json",
    "../version.json"
  ];

  const prefersReducedMotion = window.matchMedia("(prefers-reduced-motion: reduce)").matches;
  const isFinePointer = window.matchMedia("(pointer: fine) and (hover: hover)").matches;

  function swapScreenWithBlur(imgEl, nextSrc) {
    if (!imgEl || !nextSrc || imgEl.getAttribute("src") === nextSrc) return;
    imgEl.classList.add("is-swapping");
    setTimeout(() => {
      imgEl.setAttribute("src", nextSrc);
      requestAnimationFrame(() => imgEl.classList.remove("is-swapping"));
    }, 150);
  }

  // 1. Live 6-Theme Switcher (swaps Hero + Split Card Home screens + exact Crankr Color.kt palette)
  const themeDots = document.querySelectorAll("[data-set-theme]");
  const heroScreen = document.getElementById("heroPhoneScreen");
  const splitRightPhone = document.getElementById("splitRightPhone");
  const activeThemeName = document.getElementById("activeThemeName");

  function applyTheme(dot, animateSwap = true) {
    if (!dot) return;
    const theme = dot.getAttribute("data-set-theme");
    const label = dot.getAttribute("data-theme-label");
    const nextScreen = dot.getAttribute("data-screen");
    document.documentElement.setAttribute("data-theme", theme);
    if (activeThemeName && label) activeThemeName.textContent = label;
    try { localStorage.setItem("crankr_web_theme", theme); } catch (_) {}

    themeDots.forEach((d) => {
      const active = d === dot;
      d.classList.toggle("is-active", active);
      d.setAttribute("aria-selected", String(active));
    });

    if (animateSwap) {
      swapScreenWithBlur(heroScreen, nextScreen);
      swapScreenWithBlur(splitRightPhone, nextScreen);
    } else if (nextScreen) {
      if (heroScreen) heroScreen.setAttribute("src", nextScreen);
      if (splitRightPhone) splitRightPhone.setAttribute("src", nextScreen);
    }
  }

  themeDots.forEach((dot) => {
    dot.addEventListener("click", () => applyTheme(dot, true));
  });

  // Restore saved theme if user previously picked one
  try {
    const savedTheme = localStorage.getItem("crankr_web_theme");
    if (savedTheme) {
      const savedDot = document.querySelector(`[data-set-theme="${savedTheme}"]`);
      if (savedDot) applyTheme(savedDot, false);
    }
  } catch (_) {}

  // 2. TRUE 3D REVOLVING HERO ORBITAL CAROUSEL (00:00–00:01)
  function initHero3DOrbit() {
    const items = Array.from(document.querySelectorAll("#orbit3dRing .orbit-item"));
    if (!items.length) return;

    let angle = 0.35;
    let tiltOffset = 0;

    function renderOrbit() {
      const w = window.innerWidth;
      const radiusX = w < 640 ? 185 : w < 960 ? 290 : 410;
      const radiusY = w < 640 ? 48 : 74;
      const total = items.length;

      items.forEach((el, i) => {
        const theta = angle + (i / total) * Math.PI * 2;
        const cos = Math.cos(theta);
        const sin = Math.sin(theta); // sin > 0 = FRONT of phone, sin < 0 = BEHIND phone

        const x = cos * radiusX;
        const y = sin * radiusY - cos * 38 + tiltOffset;
        const scale = 0.72 + ((sin + 1) / 2) * 0.36; // 0.72 back -> 1.08 front
        const rotateY = -cos * 28;
        const rotateZ = cos * -7;
        const zIndex = sin >= 0 ? Math.round(18 + sin * 10) : Math.round(6 + (sin + 1) * 6);
        const opacity = 0.42 + ((sin + 1) / 2) * 0.58;

        el.style.transform = `translate3d(${x.toFixed(1)}px, ${y.toFixed(1)}px, 0) scale(${scale.toFixed(3)}) rotateY(${rotateY.toFixed(1)}deg) rotateZ(${rotateZ.toFixed(1)}deg)`;
        el.style.zIndex = String(zIndex);
        el.style.opacity = opacity.toFixed(3);
      });
    }

    renderOrbit();
    if (prefersReducedMotion) return;

    let last = performance.now();
    function tick(now) {
      const dt = Math.min(0.05, (now - last) / 1000);
      last = now;
      angle += dt * 0.38; // Smooth continuous 3D orbit revolution
      renderOrbit();
      requestAnimationFrame(tick);
    }
    requestAnimationFrame(tick);
  }

  // 3. Solid-Accent Accordion (Sec 5)
  const accItems = document.querySelectorAll("#solidAccordion .s-acc");
  const mainPhone = document.getElementById("featurePhoneMain");
  const subPhone = document.getElementById("featurePhoneSub");

  accItems.forEach((item) => {
    item.querySelector(".s-acc-btn")?.addEventListener("click", () => {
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

  // 4. "Not Just Listening" Photo-Trio Accordion (Sec 7)
  const njlItems = document.querySelectorAll("#njlList .njl-item");
  njlItems.forEach((item) => {
    item.querySelector(".njl-head")?.addEventListener("click", () => {
      const willOpen = !item.classList.contains("is-open");
      njlItems.forEach((other) => {
        const open = other === item && willOpen;
        other.classList.toggle("is-open", open);
        other.querySelector(".njl-head")?.setAttribute("aria-expanded", String(open));
      });
    });
  });

  // 5. Scroll progress bar (compositor-only scaleX)
  const progressBar = document.getElementById("scrollProgress");
  if (progressBar && !prefersReducedMotion) {
    let ticking = false;
    const updateProgress = () => {
      const max = document.documentElement.scrollHeight - window.innerHeight;
      const ratio = max > 0 ? Math.min(1, Math.max(0, window.scrollY / max)) : 0;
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

  // 6. GSAP + ScrollTrigger Choreography (Shatter -> Horizontal Vinyl Wipe -> Parallax)
  function initGSAPChoreography() {
    if (prefersReducedMotion || typeof window.gsap === "undefined") {
      // If reduced motion / no GSAP, allow clicking vinyl toggle pills manually
      const wipeLayer = document.getElementById("vinylWipeLayer");
      const shatterCurtain = document.getElementById("shatterCurtain");
      if (shatterCurtain) shatterCurtain.style.display = "none";
      document.querySelectorAll("[data-jump-vinyl]").forEach((btn) => {
        btn.addEventListener("click", () => {
          const idx = btn.getAttribute("data-jump-vinyl");
          if (wipeLayer) wipeLayer.style.clipPath = idx === "1" ? "inset(0 0 0 0%)" : "inset(0 0 0 100%)";
        });
      });
      return;
    }

    const gsap = window.gsap;
    if (typeof window.ScrollTrigger !== "undefined") {
      gsap.registerPlugin(window.ScrollTrigger);
    }

    // 6a. Hero entrance
    const heroTl = gsap.timeline({ defaults: { ease: "power3.out" } });
    heroTl
      .from(".js-hero-line", { yPercent: 105, opacity: 0, duration: 0.72, stagger: 0.09, clearProps: "transform" })
      .from("#heroPhone", { y: 40, scale: 0.94, opacity: 0, duration: 0.75, ease: "power4.out", clearProps: "opacity" }, "-=0.45");

    if (typeof window.ScrollTrigger === "undefined") return;

    // 6b. Wavy strip & tilted sticker pop-in
    gsap.from("#wavyArcStrip .wave-tile", {
      scale: 0.85,
      opacity: 0,
      duration: 0.55,
      stagger: { each: 0.04, from: "center" },
      ease: "back.out(1.4)",
      clearProps: "opacity",
      scrollTrigger: { trigger: "#wavyArcStrip", start: "top 85%", once: true }
    });

    gsap.from("#tiltedSticker", {
      y: 24,
      scale: 0.92,
      opacity: 0,
      duration: 0.6,
      ease: "back.out(1.6)",
      clearProps: "opacity",
      scrollTrigger: { trigger: "#tiltedSticker", start: "top 88%", once: true }
    });

    // 6c. SIGNATURE MOMENT (00:06–00:11): PINNED SHATTER CURTAIN -> HORIZONTAL WIPE VINYL PANEL!
    const pinStage = document.getElementById("shatterVinylStage");
    if (pinStage) {
      const svTl = gsap.timeline({
        scrollTrigger: {
          trigger: "#shatterVinylStage",
          start: "top top",
          end: "+=230%",
          pin: "#shatterVinylPin",
          scrub: 0.75,
          anticipatePin: 1
        }
      });

      // Phase 1 (00:06->00:07): Black curtain splits & slides apart into angled slabs!
      svTl
        .to("#slabTop", { xPercent: -108, yPercent: -24, rotation: -6, duration: 1.0, ease: "power2.inOut" }, 0.15)
        .to("#slabBottom", { xPercent: 108, yPercent: 24, rotation: 6, duration: 1.0, ease: "power2.inOut" }, 0.15)
        .set("#shatterCurtain", { autoAlpha: 0 }, 1.15)
        // Hold briefly on "Untuk Pendengar" vinyl panel (00:08)
        // Phase 2 (00:09->00:10): Horizontal Wipe right-to-left reveals "Untuk Skena & Indie"!
        .fromTo("#vinylWipeLayer",
          { clipPath: "inset(0 0 0 100%)" },
          { clipPath: "inset(0 0 0 0%)", duration: 1.1, ease: "none" },
          1.55
        );

      // Quick jump buttons on the vinyl panel smoothly scroll to Panel 1 or Panel 2
      document.querySelectorAll("[data-jump-vinyl]").forEach((btn) => {
        btn.addEventListener("click", () => {
          const st = svTl.scrollTrigger;
          if (!st) return;
          const idx = btn.getAttribute("data-jump-vinyl");
          const targetY = idx === "1" ? st.end - 10 : st.start + (st.end - st.start) * 0.45;
          window.scrollTo({ top: targetY, behavior: "smooth" });
        });
      });
    }

    // 6d. Dual-phone parallax + chevron pop (Sec 5)
    gsap.from("#connectArrow", {
      x: -24,
      opacity: 0,
      duration: 0.55,
      ease: "back.out(1.8)",
      scrollTrigger: { trigger: "#fitur", start: "top 80%", once: true }
    });

    const mm = gsap.matchMedia();
    mm.add("(min-width: 961px)", () => {
      gsap.fromTo("#dpLeft", { y: 32 }, { y: -32, ease: "none", scrollTrigger: { trigger: "#fitur", start: "top bottom", end: "bottom top", scrub: 0.9 } });
      gsap.fromTo("#dpRight", { y: -14 }, { y: 46, ease: "none", scrollTrigger: { trigger: "#fitur", start: "top bottom", end: "bottom top", scrub: 0.9 } });

      // "Satukan Vibe" 360° photo collage independent parallax speeds
      document.querySelectorAll("#vibeCollage .v-card").forEach((card) => {
        const speed = parseFloat(card.getAttribute("data-speed") || "-24");
        gsap.fromTo(card,
          { y: -speed },
          { y: speed, ease: "none", scrollTrigger: { trigger: "#vibeCollage", start: "top bottom", end: "bottom top", scrub: 0.85 } }
        );
      });
    });

    // 6e. Giant photo-masked CRANKR texture pan
    gsap.fromTo("#giantWord",
      { backgroundPosition: "50% 20%" },
      { backgroundPosition: "50% 80%", ease: "none", scrollTrigger: { trigger: "#physicsSection", start: "top bottom", end: "bottom top", scrub: 0.8 } }
    );

    // 6f. Concentric Outro rings
    gsap.from("#outroRings span", {
      scale: 0.86,
      opacity: 0,
      duration: 0.85,
      stagger: 0.09,
      ease: "power3.out",
      clearProps: "transform,opacity",
      scrollTrigger: { trigger: "#outroSection", start: "top 82%", once: true }
    });
  }

  // 7. REAL 2D GRAVITY PHYSICS PILLS (00:26–00:28 via Matter.js!)
  function initPhysicsPills() {
    const stage = document.getElementById("physicsStage");
    const layer = document.getElementById("physicsLayer");
    const pillEls = Array.from(document.querySelectorAll("#physicsLayer .p-pill"));
    if (!stage || !layer || !pillEls.length) return;

    if (prefersReducedMotion || typeof window.Matter === "undefined") {
      layer.classList.add("is-static");
      return;
    }

    let started = false;
    function startSimulation() {
      if (started) return;
      started = true;

      const { Engine, World, Bodies, Mouse, MouseConstraint, Runner, Body } = window.Matter;
      const engine = Engine.create({ gravity: { x: 0, y: 1.25 } });
      const rect = stage.getBoundingClientRect();
      const W = rect.width;
      const H = rect.height;

      // Invisible walls (floor, left, right)
      const wallOpts = { isStatic: true, restitution: 0.35, friction: 0.6 };
      const floor = Bodies.rectangle(W / 2, H + 26, W + 200, 60, wallOpts);
      const leftWall = Bodies.rectangle(-26, H / 2, 60, H * 2, wallOpts);
      const rightWall = Bodies.rectangle(W + 26, H / 2, 60, H * 2, wallOpts);
      World.add(engine.world, [floor, leftWall, rightWall]);

      // Spawn each DOM pill as a rigid body dropping from above!
      const pairs = pillEls.map((el, idx) => {
        const pw = parseInt(el.getAttribute("data-w") || "130", 10);
        const ph = parseInt(el.getAttribute("data-h") || "48", 10);
        el.style.width = `${pw}px`;
        el.style.height = `${ph}px`;

        const startX = (W * 0.14) + ((idx % 6) / 5) * (W * 0.72) + (Math.random() * 24 - 12);
        const startY = -60 - Math.floor(idx / 4) * 76 - Math.random() * 40;

        const body = Bodies.rectangle(startX, startY, pw, ph, {
          chamfer: { radius: Math.min(pw, ph) / 2 - 2 },
          restitution: 0.42,
          friction: 0.35,
          frictionAir: 0.012,
          angle: (Math.random() - 0.5) * 0.6
        });
        Body.setAngularVelocity(body, (Math.random() - 0.5) * 0.08);
        World.add(engine.world, body);
        return { el, body, pw, ph };
      });

      // Interactive mouse grab & toss!
      const mouse = Mouse.create(layer);
      // Allow normal page scrolling over the physics canvas
      mouse.element.removeEventListener("mousewheel", mouse.mousewheel);
      mouse.element.removeEventListener("DOMMouseScroll", mouse.mousewheel);
      const mouseConstraint = MouseConstraint.create(engine, {
        mouse,
        constraint: { stiffness: 0.22, render: { visible: false } }
      });
      World.add(engine.world, mouseConstraint);

      const runner = Runner.create();
      Runner.run(runner, engine);

      function syncDOM() {
        for (const { el, body, pw, ph } of pairs) {
          const x = body.position.x - pw / 2;
          const y = body.position.y - ph / 2;
          el.style.transform = `translate3d(${x.toFixed(1)}px, ${y.toFixed(1)}px, 0) rotate(${body.angle.toFixed(3)}rad)`;
        }
        requestAnimationFrame(syncDOM);
      }
      requestAnimationFrame(syncDOM);
    }

    // Trigger gravity drop when user scrolls to the giant CRANKR word
    if ("IntersectionObserver" in window) {
      const io = new IntersectionObserver((entries) => {
        if (entries.some((e) => e.isIntersecting)) {
          startSimulation();
          io.disconnect();
        }
      }, { threshold: 0.28 });
      io.observe(stage);
    } else {
      startSimulation();
    }
  }

  // 8. Subtle magnetic CTA buttons (desktop fine pointer only)
  function initMagneticButtons() {
    if (prefersReducedMotion || !isFinePointer) return;
    document.querySelectorAll(".js-magnetic").forEach((el) => {
      el.addEventListener("pointermove", (e) => {
        const rect = el.getBoundingClientRect();
        const dx = ((e.clientX - rect.left) / rect.width - 0.5) * 10;
        const dy = ((e.clientY - rect.top) / rect.height - 0.5) * 8;
        if (el.classList.contains("center-bridge-cta")) {
          el.style.transform = `translate(calc(-50% + ${dx}px), calc(-50% + ${dy}px)) scale(1.05)`;
        } else {
          el.style.transform = `translate(${dx}px, ${dy}px) scale(1.02)`;
        }
      });
      el.addEventListener("pointerleave", () => { el.style.transform = ""; });
    });
  }

  // 9. Auto-sync version.json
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
          document.querySelectorAll(".js-download-link").forEach((el) => { el.setAttribute("href", data.downloadUrl); });
        }
        const cl = document.getElementById("liveChangelog");
        if (cl && data.changelog) cl.textContent = data.changelog.trim();
        return;
      } catch (_) {}
    }
    const cl = document.getElementById("liveChangelog");
    if (cl) cl.textContent = "Lihat catatan rilis lengkap di GitHub Releases Crankr.";
  }

  const yearEl = document.getElementById("yearNow");
  if (yearEl) yearEl.textContent = String(new Date().getFullYear());

  window.addEventListener("DOMContentLoaded", () => {
    initHero3DOrbit();
    initGSAPChoreography();
    initPhysicsPills();
    initMagneticButtons();
    loadLatestRelease();
  });
})();
