# AGENTS.md — Developer & AI Context for Vesper

This file gives any new coding agent or developer immediate full context on **Vesper** (`com.kio.vesper`, crafted by **kio**).

## 1. Identity & Scope
- **App Name:** Vesper (`com.kio.vesper`)
- **Purpose:** Minimal, security-hardened Android App Lock supporting **PIN (4–8 digits) and Pattern (3×3 grid) ONLY**. Do **not** add biometric/fingerprint or alphanumeric password modes unless explicitly requested by the user.
- **Target Device & Baseline:** Developed and verified on Motorola Edge 20 (Android 13 / API 33, `compileSdk = 34`, `targetSdk = 34`, `minSdk = 26`).

## 2. Local Toolchain (Windows)
- `JAVA_HOME`: `C:\Users\ajha5\Android\jdk-17` (Eclipse Temurin 17)
- `ANDROID_HOME`: `C:\Users\ajha5\AppData\Local\Android\Sdk` (`platforms;android-34`, `build-tools;34.0.0`, `platform-tools`)
- `Gradle`: `8.7` (also bundled via `gradlew.bat`)
- Build release APK: `.\gradlew.bat assembleRelease --no-daemon` -> `release/Vesper.apk`
- R8 Full Mode (`android.enableR8.fullMode=true`) is enabled with `proguard-rules.pro` relying on AAPT2 Manifest keep rules (do **not** re-add a blanket `-keep class com.kio.vesper.** { *; }`).

## 3. Core Architecture & Invariants (Do Not Break)
1. **Never hash on the UI thread:** `LockRepository.verifyCredentialAsync` / `saveCredentialAsync` run `PBKDF2WithHmacSHA256` (100,000 iterations) on `Dispatchers.Default`. Keep `getRemainingLockoutSeconds()` pure/read-only so composition never mutates `StateFlow` or writes prefs.
2. **Lock screen touch responsiveness:** `PinLockPad` uses `triggerOnTouchDown = true` (`awaitFirstDown`) and `PatternLockView` uses `awaitEachGesture { awaitFirstDown ... }` so digits and initial pattern dots register immediately with zero touch-up/touch-slop lag. Do not reintroduce per-frame `Brush` or `RoundedCornerShape` allocations inside draw loops.
3. **Zero-recomposition animations:** `VesperIntroHero`, `VesperSetupWelcome`, `PinLockPad`, `PatternLockView`, `LockGateContent`, `AppsScreen`, and `SettingsScreen` sample animation clocks strictly inside `graphicsLayer` / `Canvas` / `drawBehind` / `drawWithContent` via provider lambdas or `State<Float>`. Avoid dynamic per-frame `Modifier.blur(...)` on full-screen or scrolling containers.
4. **Zero background CPU/battery waste:** `AppLockMonitorService` must cancel `monitorJob` on `ACTION_SCREEN_OFF`, `keyguardLocked`, `lockedPackages.isEmpty()` (`stopSelf()`), and whenever `AppLockAccessibilityService.isConnectedFlow` is `true`. `LiquidGlassBackdrop` pauses background shader drift automatically when Android Battery Saver (`PowerManager.isPowerSaveMode`) is active.
5. **Security invariants:**
   - `LockActivity` uses `FLAG_SECURE`, `launchMode="singleInstance"`, `excludeFromRecents="true"`, separate `taskAffinity="com.kio.vesper.lock"`, and keys `LockGateContent` on `(targetPackageState, launchGeneration)` so `onNewIntent` never leaks unlock state across apps.
   - `MainActivity` sets `FLAG_SECURE` when `setupCompleted && lockSelf`, unmounts `NavHost` while `showSelfLock && !isSelfVerifiedTransitioning`, and re-locks on multi-window focus loss in `IMMEDIATE` mode.
   - Lockout persists `BOOT_COUNT` (`Settings.Global.BOOT_COUNT`) so rebooting does not clear active brute-force lockouts.
6. **UI Aesthetics & Motion:**
   - Smoked dark obsidian theme (`#040507` surface, `#000000` AMOLED launcher icon with `#FFFFFF` vector lines, zero purple/light-blue casts).
   - `LiquidGlassBackdrop` renders the AGSL cloudy shader at `0.25x` (`Modifier.layout` + `CompositingStrategy.Offscreen`, zero `BoxWithConstraints` subcomposition) upscaled 4× on GPU (`animated = false` on scrollable list screens `AppsScreen` & `SettingsScreen`).
   - First-run onboarding (`setupCompleted == false`) opens with `VesperIntroHero` -> `VesperSetupWelcome` (`"Let's set it up."` + `by kio`) -> credential setup -> permissions -> main menu ladder shuffle. Subsequent opens (`setupCompleted == true`) play `VesperIntroHero` -> global ladder lock screen -> hovering-card ladder shuffle into `AppsScreen`.
   - External locked apps (`LockActivity`) skip `VesperIntroHero` and go straight to the global ladder lock screen.
   - `NavHost` uses spatial depth cross-dissolve + vertical cascade (`AppsScreen` <-> `SettingsScreen` <-> `ChangeCredentialScreen`) in both forward and back navigation.
