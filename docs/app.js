(() => {
  const VERSION_SOURCES = [
    "https://raw.githubusercontent.com/astrojustakid/Crankr/main/version.json",
    "../version.json"
  ];

  const isFinePointer = window.matchMedia("(pointer: fine) and (hover: hover)").matches;

  function swapScreenWithBlur(imgEl, nextSrc) {
    if (!imgEl || !nextSrc || imgEl.getAttribute("src") === nextSrc) return;
    imgEl.classList.add("is-swapping");
    setTimeout(() => {
      imgEl.setAttribute("src", nextSrc);
      requestAnimationFrame(() => imgEl.classList.remove("is-swapping"));
    }, 150);
  }

  // 1. Live 6-Theme Switcher (Exact Crankr Color.kt palettes + 6 real Home screenshots)
  function initThemeSwitcher() {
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

    try {
      const savedTheme = localStorage.getItem("crankr_web_theme");
      if (savedTheme) {
        const savedDot = document.querySelector(`[data-set-theme="${savedTheme}"]`);
        if (savedDot) applyTheme(savedDot, false);
      }
    } catch (_) {}
  }

  // 2. TRUE 3D CYLINDRICAL HERO ORBITAL CAROUSEL (Matches reference Image 2!)
  function initHero3DOrbit() {
    const stage = document.getElementById("heroOrbitStage");
    const items = Array.from(document.querySelectorAll("#orbit3dRing .orbit-item"));
    if (!items.length) return;

    let angle = 0.42;
    let mouseTiltX = 0;
    let targetTiltX = 0;
    let last = performance.now();

    if (stage && isFinePointer) {
      stage.addEventListener("pointermove", (e) => {
        const rect = stage.getBoundingClientRect();
        targetTiltX = ((e.clientY - rect.top) / rect.height - 0.5) * 14;
      });
      stage.addEventListener("pointerleave", () => { targetTiltX = 0; });
    }

    function renderOrbit(now) {
      const dt = Math.min(0.05, Math.max(0.001, (now - last) / 1000));
      last = now;
      angle += dt * 0.28; // Silky, weighty cinematic revolution
      mouseTiltX += (targetTiltX - mouseTiltX) * 0.06;

      const w = window.innerWidth;
      const radiusX = w < 640 ? 195 : w < 960 ? 315 : 445;
      const radiusZ = w < 640 ? 140 : w < 960 ? 220 : 300;
      const dropY = w < 640 ? 24 : 36;
      const total = items.length;

      for (let i = 0; i < total; i++) {
        const el = items[i];
        const theta = angle + (i / total) * Math.PI * 2;
        const cos = Math.cos(theta);
        const sin = Math.sin(theta); // sin > 0 = FRONT of phone, sin < 0 = BEHIND phone

        const x = cos * radiusX;
        const z = sin * radiusZ;
        // Tilted orbital plane: front cards sweep across lower half of phone, back cards rise slightly behind
        const y = sin * 62 - cos * 38 + dropY + mouseTiltX * sin;

        // True cylindrical tangent rotation: cards at left/right edges genuinely turn ~75deg sideways!
        const rotY = Math.atan2(x, z + radiusZ * 0.35) * (180 / Math.PI) * 1.15;
        const rotZ = -cos * 5.5;
        const rotX = -6 - sin * 3;

        // Smooth depth scaling & cinematic lighting (front cards 100% solid, zero bleed-through!)
        const depthNorm = (sin + 1) / 2; // 0 (far back) -> 1 (front)
        const scale = 0.64 + depthNorm * 0.44;
        const brightness = 0.40 + depthNorm * 0.65;
        const opacity = sin >= -0.05 ? 1 : (0.55 + depthNorm * 0.9);
        const zIndex = sin >= -0.05 ? Math.round(18 + depthNorm * 12) : Math.round(4 + depthNorm * 8);

        el.style.transform = `perspective(1150px) translate3d(${x.toFixed(1)}px, ${y.toFixed(1)}px, 0px) scale(${scale.toFixed(3)}) rotateY(${rotY.toFixed(1)}deg) rotateX(${rotX.toFixed(1)}deg) rotateZ(${rotZ.toFixed(1)}deg)`;
        el.style.zIndex = String(zIndex);
        el.style.opacity = Math.min(1, opacity).toFixed(3);
        el.style.filter = `brightness(${brightness.toFixed(2)})`;
      }

      requestAnimationFrame(renderOrbit);
    }

    requestAnimationFrame(renderOrbit);
  }

  // 2b. CONTINUOUS FLOWING SINE-WAVE ICON STRIP (00:02–00:04 design_1.mp4!)
  function initWavySineStrip() {
    const strip = document.getElementById("wavyArcStrip");
    const tiles = Array.from(document.querySelectorAll("#wavyArcStrip .wave-tile"));
    if (!strip || !tiles.length) return;

    let offset = 0;
    let speed = 58; // px/sec horizontal flow
    let targetSpeed = 58;
    let last = performance.now();

    strip.addEventListener("pointerenter", () => { targetSpeed = 16; });
    strip.addEventListener("pointerleave", () => { targetSpeed = 58; });

    function tickWave(now) {
      const dt = Math.min(0.05, Math.max(0.001, (now - last) / 1000));
      last = now;
      speed += (targetSpeed - speed) * 0.08;
      offset += dt * speed;

      const vw = strip.clientWidth || window.innerWidth;
      const gap = vw < 640 ? 96 : 126;
      const trackLen = Math.max(vw + gap * 2, tiles.length * gap);
      const amplitude = vw < 640 ? 28 : 42;
      const waveCycles = vw < 640 ? 1.6 : 2.3;

      for (let i = 0; i < tiles.length; i++) {
        const el = tiles[i];
        // Seamless horizontal conveyor wrapping
        let x = ((i * gap - offset) % trackLen + trackLen) % trackLen - gap;
        // Normalized 0..1 across viewport -> living sine wave curve!
        const normX = x / Math.max(320, vw);
        const phase = normX * Math.PI * 2 * waveCycles;
        const y = Math.sin(phase) * amplitude;
        const tilt = Math.cos(phase) * 7;

        el.style.transform = `translate3d(${x.toFixed(1)}px, ${y.toFixed(1)}px, 0) rotate(${tilt.toFixed(2)}deg)`;
      }

      requestAnimationFrame(tickWave);
    }

    requestAnimationFrame(tickWave);
  }

  // 3. Solid-Accent Accordion (Sec 5)
  function initSolidAccordion() {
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
  }

  // 4. "Not Just Listening" Photo-Trio Accordion (Sec 7)
  function initNJLAccordion() {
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
  }

  // 5. ZERO-DEPENDENCY 60FPS SCROLL ENGINE (Progress + Shatter + Horizontal Vinyl Wipe + Parallax!)
  function initScrollEngine() {
    const progressBar = document.getElementById("scrollProgress");
    const svStage = document.getElementById("shatterVinylStage");
    const slabTop = document.getElementById("slabTop");
    const slabBottom = document.getElementById("slabBottom");
    const shatterCurtain = document.getElementById("shatterCurtain");
    const vinylWipeLayer = document.getElementById("vinylWipeLayer");
    const dpLeft = document.getElementById("dpLeft");
    const dpRight = document.getElementById("dpRight");
    const fiturSection = document.getElementById("fitur");
    const vibeSection = document.getElementById("vibeCollage");
    const vibeCards = Array.from(document.querySelectorAll("#vibeCollage .v-card"));
    const giantWord = document.getElementById("giantWord");
    const physicsSection = document.getElementById("physicsSection");

    const clamp01 = (v) => Math.max(0, Math.min(1, v));
    const easeInOut = (t) => (t < 0.5 ? 2 * t * t : 1 - Math.pow(-2 * t + 2, 2) / 2);

    // Quick jump buttons on Vinyl Panel
    document.querySelectorAll("[data-jump-vinyl]").forEach((btn) => {
      btn.addEventListener("click", () => {
        if (!svStage) return;
        const rect = svStage.getBoundingClientRect();
        const stageTop = window.scrollY + rect.top;
        const scrollRange = Math.max(1, svStage.offsetHeight - window.innerHeight);
        const idx = btn.getAttribute("data-jump-vinyl");
        const target = stageTop + scrollRange * (idx === "1" ? 0.94 : 0.42);
        window.scrollTo({ top: target, behavior: "smooth" });
      });
    });

    let rafPending = false;
    function updateScroll() {
      rafPending = false;
      const vh = window.innerHeight;
      const vw = window.innerWidth;

      // 5a. Top scroll progress bar
      if (progressBar) {
        const maxScroll = document.documentElement.scrollHeight - vh;
        const ratio = maxScroll > 0 ? clamp01(window.scrollY / maxScroll) : 0;
        progressBar.style.transform = `scaleX(${ratio.toFixed(4)})`;
      }

      // 5b. SIGNATURE SHATTER (00:06–00:07) -> HORIZONTAL VINYL WIPE (00:08–00:11)
      if (svStage && slabTop && slabBottom && vinylWipeLayer) {
        const rect = svStage.getBoundingClientRect();
        const total = Math.max(1, svStage.offsetHeight - vh);
        const p = clamp01(-rect.top / total);

        // Phase 1: 0.02 -> 0.36 shatter slabs slide apart diagonally
        const shatterT = easeInOut(clamp01((p - 0.02) / 0.34));
        slabTop.style.transform = `translate3d(${(-shatterT * 112).toFixed(1)}%, ${(-shatterT * 26).toFixed(1)}%, 0) rotate(${(-shatterT * 6).toFixed(2)}deg)`;
        slabBottom.style.transform = `translate3d(${(shatterT * 112).toFixed(1)}%, ${(shatterT * 26).toFixed(1)}%, 0) rotate(${(shatterT * 6).toFixed(2)}deg)`;
        if (shatterCurtain) {
          shatterCurtain.style.opacity = shatterT >= 0.99 ? "0" : "1";
        }

        // Phase 2: 0.50 -> 0.92 horizontal wipe right-to-left reveals Panel 2
        const wipeT = easeInOut(clamp01((p - 0.50) / 0.42));
        const leftInset = ((1 - wipeT) * 100).toFixed(2);
        vinylWipeLayer.style.clipPath = `inset(0 0 0 ${leftInset}%)`;
      }

      // 5c. Desktop parallax (Dual phones + 360° Vibe Collage)
      if (vw > 960) {
        if (fiturSection && dpLeft && dpRight) {
          const r = fiturSection.getBoundingClientRect();
          const fp = clamp01((vh - r.top) / (vh + r.height));
          const offsetLeft = 34 - fp * 68;
          const offsetRight = -16 + fp * 64;
          dpLeft.style.transform = `translate3d(-36px, ${offsetLeft.toFixed(1)}px, 0) rotate(-3deg)`;
          dpRight.style.transform = `translate3d(0px, ${offsetRight.toFixed(1)}px, 0) rotate(4deg)`;
        }

        if (vibeSection && vibeCards.length) {
          const r = vibeSection.getBoundingClientRect();
          const vp = clamp01((vh - r.top) / (vh + r.height)) - 0.5;
          vibeCards.forEach((card) => {
            const speed = parseFloat(card.getAttribute("data-speed") || "-28");
            const dy = vp * speed * 2.4;
            card.style.marginTop = `${dy.toFixed(1)}px`;
          });
        }
      }

      // 5d. Giant photo-masked CRANKR texture pan
      if (giantWord && physicsSection) {
        const r = physicsSection.getBoundingClientRect();
        const gp = clamp01((vh - r.top) / (vh + r.height));
        giantWord.style.backgroundPosition = `50% ${(18 + gp * 64).toFixed(1)}%`;
      }
    }

    const onScroll = () => {
      if (!rafPending) {
        rafPending = true;
        requestAnimationFrame(updateScroll);
      }
    };

    window.addEventListener("scroll", onScroll, { passive: true });
    window.addEventListener("resize", onScroll, { passive: true });
    updateScroll();
  }

  // 6. REAL 2D GRAVITY PHYSICS PILLS (Matter.js + Built-in Native 2D Physics Fallback!)
  function initPhysicsPills() {
    const stage = document.getElementById("physicsStage");
    const layer = document.getElementById("physicsLayer");
    const pillEls = Array.from(document.querySelectorAll("#physicsLayer .p-pill"));
    if (!stage || !layer || !pillEls.length) return;

    let started = false;

    function startNativePhysics() {
      const rect = stage.getBoundingClientRect();
      const W = Math.max(320, rect.width);
      const H = Math.max(340, rect.height);

      const bodies = pillEls.map((el, idx) => {
        const pw = parseInt(el.getAttribute("data-w") || "130", 10);
        const ph = parseInt(el.getAttribute("data-h") || "48", 10);
        el.style.width = `${pw}px`;
        el.style.height = `${ph}px`;
        return {
          el, pw, ph,
          r: Math.min(pw, ph) * 0.56,
          x: W * 0.14 + ((idx % 6) / 5) * (W * 0.72) + (Math.random() * 20 - 10),
          y: -50 - Math.floor(idx / 4) * 72 - Math.random() * 35,
          vx: (Math.random() - 0.5) * 3.5,
          vy: 0,
          angle: (Math.random() - 0.5) * 0.5,
          va: (Math.random() - 0.5) * 0.04,
          dragging: false
        };
      });

      let dragged = null;
      let lastX = 0;
      let lastY = 0;

      bodies.forEach((b) => {
        b.el.addEventListener("pointerdown", (e) => {
          dragged = b;
          b.dragging = true;
          const r = layer.getBoundingClientRect();
          lastX = e.clientX - r.left;
          lastY = e.clientY - r.top;
          b.el.setPointerCapture(e.pointerId);
        });
      });

      window.addEventListener("pointermove", (e) => {
        if (!dragged) return;
        const r = layer.getBoundingClientRect();
        const nx = e.clientX - r.left;
        const ny = e.clientY - r.top;
        dragged.vx = (nx - lastX) * 0.65;
        dragged.vy = (ny - lastY) * 0.65;
        dragged.x = nx;
        dragged.y = ny;
        lastX = nx;
        lastY = ny;
      });

      window.addEventListener("pointerup", () => {
        if (dragged) {
          dragged.dragging = false;
          dragged = null;
        }
      });

      function step() {
        const curW = layer.clientWidth || W;
        const curH = layer.clientHeight || H;

        for (let i = 0; i < bodies.length; i++) {
          const b = bodies[i];
          if (!b.dragging) {
            b.vy += 0.55; // Gravity
            b.vx *= 0.992;
            b.vy *= 0.994;
            b.va *= 0.97;
            b.x += b.vx;
            b.y += b.vy;
            b.angle += b.va;

            const halfW = b.pw / 2;
            const halfH = b.ph / 2;
            if (b.y + halfH > curH - 6) {
              b.y = curH - 6 - halfH;
              b.vy *= -0.42;
              b.vx *= 0.88;
              b.va *= 0.85;
            }
            if (b.x - halfW < 8) {
              b.x = 8 + halfW;
              b.vx *= -0.5;
            } else if (b.x + halfW > curW - 8) {
              b.x = curW - 8 - halfW;
              b.vx *= -0.5;
            }
          }
        }

        // Pill-to-pill separation & bounce
        for (let i = 0; i < bodies.length; i++) {
          for (let j = i + 1; j < bodies.length; j++) {
            const a = bodies[i];
            const b = bodies[j];
            const dx = b.x - a.x;
            const dy = b.y - a.y;
            const minX = (a.pw + b.pw) * 0.44;
            const minY = (a.ph + b.ph) * 0.48;
            if (Math.abs(dx) < minX && Math.abs(dy) < minY) {
              const ox = minX - Math.abs(dx);
              const oy = minY - Math.abs(dy);
              if (oy < ox) {
                const dir = dy < 0 ? -1 : 1;
                if (!a.dragging) a.y -= dir * oy * 0.5;
                if (!b.dragging) b.y += dir * oy * 0.5;
                const avgVy = (a.vy + b.vy) * 0.45;
                a.vy = avgVy - dir * 0.6;
                b.vy = avgVy + dir * 0.6;
              } else {
                const dir = dx < 0 ? -1 : 1;
                if (!a.dragging) a.x -= dir * ox * 0.5;
                if (!b.dragging) b.x += dir * ox * 0.5;
                const avgVx = (a.vx + b.vx) * 0.45;
                a.vx = avgVx - dir * 0.5;
                b.vx = avgVx + dir * 0.5;
              }
            }
          }
        }

        for (const b of bodies) {
          b.el.style.transform = `translate3d(${(b.x - b.pw / 2).toFixed(1)}px, ${(b.y - b.ph / 2).toFixed(1)}px, 0) rotate(${b.angle.toFixed(3)}rad)`;
        }
        requestAnimationFrame(step);
      }

      requestAnimationFrame(step);
    }

    function startSimulation() {
      if (started) return;
      started = true;

      if (typeof window.Matter === "undefined") {
        startNativePhysics();
        return;
      }

      try {
        const { Engine, World, Bodies, Mouse, MouseConstraint, Runner, Body } = window.Matter;
        const engine = Engine.create({ gravity: { x: 0, y: 1.25 } });
        const rect = stage.getBoundingClientRect();
        const W = Math.max(320, rect.width);
        const H = Math.max(340, rect.height);

        const wallOpts = { isStatic: true, restitution: 0.35, friction: 0.6 };
        World.add(engine.world, [
          Bodies.rectangle(W / 2, H + 26, W + 240, 60, wallOpts),
          Bodies.rectangle(-26, H / 2, 60, H * 2, wallOpts),
          Bodies.rectangle(W + 26, H / 2, 60, H * 2, wallOpts)
        ]);

        const pairs = pillEls.map((el, idx) => {
          const pw = parseInt(el.getAttribute("data-w") || "130", 10);
          const ph = parseInt(el.getAttribute("data-h") || "48", 10);
          el.style.width = `${pw}px`;
          el.style.height = `${ph}px`;

          const startX = W * 0.14 + ((idx % 6) / 5) * (W * 0.72) + (Math.random() * 24 - 12);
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

        const mouse = Mouse.create(layer);
        mouse.element.removeEventListener("mousewheel", mouse.mousewheel);
        mouse.element.removeEventListener("DOMMouseScroll", mouse.mousewheel);
        World.add(engine.world, MouseConstraint.create(engine, {
          mouse,
          constraint: { stiffness: 0.22, render: { visible: false } }
        }));

        Runner.run(Runner.create(), engine);

        function syncDOM() {
          for (const { el, body, pw, ph } of pairs) {
            el.style.transform = `translate3d(${(body.position.x - pw / 2).toFixed(1)}px, ${(body.position.y - ph / 2).toFixed(1)}px, 0) rotate(${body.angle.toFixed(3)}rad)`;
          }
          requestAnimationFrame(syncDOM);
        }
        requestAnimationFrame(syncDOM);
      } catch (_) {
        startNativePhysics();
      }
    }

    if ("IntersectionObserver" in window) {
      const io = new IntersectionObserver((entries) => {
        if (entries.some((e) => e.isIntersecting)) {
          startSimulation();
          io.disconnect();
        }
      }, { threshold: 0.18 });
      io.observe(stage);
    } else {
      startSimulation();
    }
  }

  // 7. Subtle magnetic CTA buttons (desktop fine pointer)
  function initMagneticButtons() {
    if (!isFinePointer) return;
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

  // 8. Auto-sync version.json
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

  // 8b. Accessible Features & Install Modals (Option 2)
  function initModals() {
    let activeModal = null;

    function closeActiveModal() {
      if (!activeModal) return;
      const modal = activeModal;
      activeModal = null;
      modal.classList.remove("is-open");
      document.body.style.overflow = "";
      setTimeout(() => {
        if (!modal.classList.contains("is-open")) modal.hidden = true;
      }, 210);
    }

    function openModal(id) {
      const next = document.getElementById(`modal-${id}`);
      if (!next) return;
      if (activeModal && activeModal !== next) {
        activeModal.classList.remove("is-open");
        activeModal.hidden = true;
      }
      activeModal = next;
      next.hidden = false;
      document.body.style.overflow = "hidden";
      requestAnimationFrame(() => next.classList.add("is-open"));
    }

    document.querySelectorAll("[data-open-modal]").forEach((btn) => {
      btn.addEventListener("click", () => openModal(btn.getAttribute("data-open-modal")));
    });

    document.querySelectorAll("[data-close-modal]").forEach((el) => {
      el.addEventListener("click", closeActiveModal);
    });

    window.addEventListener("keydown", (e) => {
      if (e.key === "Escape" && activeModal) closeActiveModal();
    });

    // Interactive live phone preview on hover/click inside Features modal
    const previewImg = document.getElementById("modalFeaturePreview");
    const previewCap = document.getElementById("modalFeatureCaption");
    const edRows = document.querySelectorAll("#modal-features .ed-row");

    function activateRow(row) {
      const src = row.getAttribute("data-preview");
      const cap = row.getAttribute("data-caption");
      edRows.forEach((r) => r.classList.toggle("is-active", r === row));
      swapScreenWithBlur(previewImg, src);
      if (previewCap && cap) previewCap.textContent = cap;
    }

    edRows.forEach((row) => {
      row.addEventListener("click", () => activateRow(row));
      if (isFinePointer) {
        row.addEventListener("pointerenter", () => activateRow(row));
      }
    });
  }

  function boot() {
    const yearEl = document.getElementById("yearNow");
    if (yearEl) yearEl.textContent = String(new Date().getFullYear());

    initThemeSwitcher();
    initHero3DOrbit();
    initWavySineStrip();
    initSolidAccordion();
    initNJLAccordion();
    initScrollEngine();
    initPhysicsPills();
    initMagneticButtons();
    initModals();
    loadLatestRelease();
  }

  // Reliable boot whether script ran before OR after DOMContentLoaded
  if (document.readyState === "loading") {
    window.addEventListener("DOMContentLoaded", boot, { once: true });
  } else {
    boot();
  }
})();
