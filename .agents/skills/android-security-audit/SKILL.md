---
name: android-security-audit
description: >
  OWASP MASVS Android Security Audit skill tailored for Crankr (direct APK distribution,
  OTA Auto-Update, public GitHub repo, AndroidManifest, FileProvider, Deep Links, Network
  Security, R8/ProGuard, and secret leakage scanning). Use whenever auditing app security,
  checking before public releases, or reviewing network/storage/update code.
---

# Android Security Audit (OWASP MASVS — Crankr Edition)

Focused security review protocol for independently distributed Android APKs with OTA updates
and public source repositories.

## Audit Domains (OWASP MASVS Aligned)

### 1. Secrets, Credentials & Public Repo Hygiene (CRITICAL)
- [ ] Scan tracked files & git history for hardcoded API keys, GitHub PATs (`ghp_`, `github_pat_`), OAuth client secrets, or keystore passwords (`storePassword`, `keyPassword`).
- [ ] Verify `.gitignore` excludes `*.jks`, `*.keystore`, `local.properties`, `keystore.properties`, and `.env` files.
- [ ] Ensure `push_update.ps1` / CI scripts read tokens from environment variables or secure local files, never hardcoded literals.

### 2. OTA Auto-Update Supply-Chain Integrity (CRITICAL)
- [ ] OTA metadata (`version.json`) and APK download URLs MUST strictly enforce `https://` and validate allowed hostnames (e.g., `github.com` / `raw.githubusercontent.com` / `objects.githubusercontent.com`).
- [ ] Prevent arbitrary URL redirection or APK installation from untrusted domains if `version.json` is tampered with.
- [ ] Verify downloaded APK integrity (file size > 0, valid APK / matching package name & signing certificate before triggering `ACTION_VIEW` install).

### 3. Network Security & Cleartext Traffic (HIGH)
- [ ] Audit `android:usesCleartextTraffic="true"` in `AndroidManifest.xml`. Replace blanket cleartext allowance with a strict `network_security_config.xml` (HTTPS by default; allow cleartext only for specific localhost/LAN if strictly required).
- [ ] Ensure no custom `TrustManager` or `HostnameVerifier` blindly accepts all SSL certificates (`TrustAllCerts`).

### 4. Android Component Exposure & IPC (HIGH)
- [ ] Audit every `android:exported="true"` Activity, Service, BroadcastReceiver, and ContentProvider.
- [ ] Validate all incoming Deep Link URI parameters (`spotifyclone://callback`, `spotifyclone://google-callback`) to prevent open redirects or intent spoofing.
- [ ] Audit `FileProvider` (`res/xml/file_paths.xml`): expose ONLY narrow cache subdirectories (`shared/`, `shared_recaps/`, `updates/`), never `<root-path>` or broad `<external-path path=".">`.

### 5. Local Data Storage, Backup & Logging (MEDIUM)
- [ ] Audit `android:allowBackup="true"` — confirm whether sensitive tokens/preferences could be extracted via ADB backup (or restrict with `dataExtractionRules` / `fullBackupContent`).
- [ ] Check for sensitive data (`tokens`, `cookies`, `Authorization` headers, stream URLs) printed via `Log.d` / `Log.e` / `println` in release builds.

### 6. Release Build Hardening (MEDIUM)
- [ ] Check `app/build.gradle.kts` `release` buildType: `isMinifyEnabled`, `isShrinkResources`, `isDebuggable = false`, and proper ProGuard/R8 rules.
- [ ] Verify permanent release keystore signing configuration is intact and never falls back to debug signing.

---

## Reporting Standard
For every issue found, provide:
1. **Severity:** `CRITICAL` | `HIGH` | `MEDIUM` | `LOW` | `PASS`
2. **MASVS Category & Location:** exact file + line number
3. **Exploit / Risk Scenario:** realistic impact on Crankr users
4. **Remediation:** minimal, safe fix that respects Crankr's Zero-Collateral-Damage Policy
