---
name: android-qa-review
description: >
  Pre-release Android QA & Code Review architect tailored for Crankr (Kotlin, Jetpack Compose,
  Media3/ExoPlayer, SQLite/Room, OkHttp/Coil). Use before building a release APK, after adding
  a new screen/feature, or when hunting crashes, state race conditions, memory leaks, layout
  overflows, offline/network edge cases, and regressions.
---

# Android QA-Review (Crankr Engineering Gate)

A structured, zero-fluff QA review checklist designed specifically for Crankr's Android stack
(Jetpack Compose, Media3/ExoPlayer, Coroutines/StateFlow, SQLite, OTA Updater).

## Core Principles
1. **Zero Collateral Damage:** Never break locked/stable modules (`PlayerViewModel`, `ArtistViewModel`, `ListeningHistoryDatabaseHelper`, `Theme/Color/Type`) when reviewing or fixing a target screen.
2. **Evidence Over Guesswork:** Every finding MUST cite exact file path, line number, failure scenario, and minimal safe fix.
3. **Device Reality:** Test mentally against 360dp small screens, Android 8.0 (API 26) through Android 15 (API 35), airplane/offline mode, slow 3G, and rapid user tapping.

---

## 7-Point Pre-Release QA Checklist

### 1. Lifecycle, Coroutines & Concurrency
- [ ] No `GlobalScope.launch` or leaked `CoroutineScope` outside `viewModelScope` / `rememberCoroutineScope`.
- [ ] Async state updates guard against stale responses (e.g., rapid track skip / screen switch race conditions).
- [ ] Heavy I/O (bitmap decoding, SQLite queries, file writes, HTTP calls) strictly runs on `Dispatchers.IO` or `Dispatchers.Default`, never on `Dispatchers.Main`.
- [ ] `DisposableEffect` / `LaunchedEffect` keys are accurate and clean up listeners/receivers in `onDispose`.

### 2. Jetpack Compose UI & Layout Resilience
- [ ] Small screen safety (`360dp` width, `640dp` height): no clipped buttons, no unreadable text, proper `statusBarsPadding()` and `navigationBarsPadding()`.
- [ ] No nested scrollable containers fighting touch input (`verticalScroll` inside `verticalScroll` or `LazyColumn` inside `verticalScroll`).
- [ ] All 6 Crankr live themes (`Velvet Crimson`, `Aura Liquid`, `Midnight Jade`, `Sunset Amber`, `Solaris Gold`, `Kinetic Mono`) preserve high text contrast (`OnPrimary` on `Primary`, never hardcoded `TextWhite` on bright accents).
- [ ] Empty states, loading states, and long track/artist titles (`maxLines`, `TextOverflow.Ellipsis`) handled gracefully.

### 3. Media3 / Playback & Background Service Stability
- [ ] Playback state transitions (`BUFFERING`, `READY`, `PAUSED`, `ENDED`, `ERROR`) stay consistent between UI and `MediaSession` notification.
- [ ] No ANR risk in `Service.onStartCommand` or broadcast receivers.
- [ ] Audio focus loss / headphone unplug / network drop recover cleanly without infinite retry loops.

### 4. Offline, Network & Error Handling
- [ ] Null/empty API responses, HTTP 403/404/429/500, and socket timeouts fail gracefully with user-friendly Indonesian feedback (never silent crash or stuck spinner).
- [ ] Cached/downloaded tracks play cleanly in airplane mode.

### 5. Memory & Bitmap Hygiene
- [ ] Exported high-res bitmaps (`1080×1920`) and Coil cover loads do not retain references in static fields or ViewModels.
- [ ] Large lists use `LazyColumn` / `LazyRow` with stable keys where applicable.

### 6. Build & Release Integrity
- [ ] `:app:testDebugUnitTest` passes 100%.
- [ ] Signed Release APK (`assembleRelease`) succeeds and outputs `app/build/outputs/apk/release/crankr.apk`.
- [ ] `version.properties` incremented cleanly; no debug-only artifacts or leftover scratch files tracked in Git.

---

## Output Format
Report findings grouped by severity (**CRITICAL**, **HIGH**, **MEDIUM**, **LOW**) with:
- **File & Line** (clickable link)
- **Bug / Edge Case** (exact trigger)
- **Recommended Fix** (minimal, zero-collateral-damage change)
