# Vesper

A minimal, security-hardened Android App Lock crafted by **kio** with **Kotlin**, **Jetpack Compose**, and a custom native **Liquid Glass** UI engine (AGSL shader backdrop + frosted glass surfaces + Apple-inspired fluid animations).

- **Package ID:** `com.kio.vesper`
- **Version:** `1.1.0` (`versionCode = 2`)
- **Min / Compile / Target SDK:** `26` / `34` / `34`
- **Prebuilt APK:** [`release/Vesper.apk`](release/Vesper.apk) (R8 Full Mode minified, `en`-only resources, debug-signed for direct ADB / sideload install)

---

## Features

- **PIN & Pattern Only:**
  - **PIN:** 4–8 digit numeric PIN with instant touch-down circular glass keys (`76dp × 76dp`), dynamic expanding indicator capsule, auto-submit on exact PIN length when unlocking, and haptic feedback.
  - **Pattern:** 3×3 frosted glass grid with instant `ACTION_DOWN` node capture, automatic intermediate dot snapping, glowing path stroke, and shake-on-error feedback.
- **Choreographed Liquid Glass Motion System:**
  - **Vesper Brand Intro (`VesperIntro.kt`):** Precision `PathMeasure` V-seal stroke draw, spring-settled twilight apex dot, staggered `"Vesper"` wordmark with optical tracking compression, and a diagonal liquid-titanium sheen sweep (`CompositingStrategy.Offscreen` + `BlendMode.SrcAtop`).
  - **First-Time Setup Welcome (`VesperSetupWelcome`):** Plays the Vesper intro into a cascading `"Let's set it up."` welcome sequence (`by kio`) before credential creation and permissions, then hands off into the main menu ladder shuffle.
  - **Global Lock Entrance (`LockGateContent.kt`, `PinLockPad.kt`, `PatternLockView.kt`):** Accelerating one-by-one ladder entrance for PIN keys / Pattern grid paired with lock badge, title, and subtitle animations across both Vesper and all external locked apps.
  - **Unlock-to-Menu Ladder Shuffle (`AppsScreen.kt`):** On unlocking Vesper, the lock gate smoothly dissolves upward while app rows emerge as hovering rounded frosted glass cards in a ladder shuffle and dock one-by-one into the unified glass list (with pre-warmed app list and top 12 icons).
  - **Spatial Depth Navigation (`MainActivity.kt`, `SettingsScreen.kt`, `ChangeCredentialScreen.kt`):** Depth cross-dissolves and symmetric forward/back spatial cascades across Main Menu ↔ Settings (featuring a minimal `vesper · by kio` footer) ↔ Change PIN/Pattern.
- **Re-lock Timeouts:**
  - `Immediately` (re-locks the instant you leave the app or open another app/Home/Vesper)
  - `When screen turns off`
  - `1 minute`, `5 minutes`, `15 minutes`, `30 minutes`, `1 hour`
- **Per-App Lock Selector:** Searchable glass capsule bar (`All apps`, `Locked`, `System` classic iOS sliding-lens segmented pill control) with smooth `AnimatedContent` / `animateItem()` transitions and iOS 27 spring toggle switches (`LiquidGlassSwitch`).
- **Real Optical Liquid Glass (`VitroGlass.kt`, `LiquidGlass.kt`):** Vitro-calibrated AGSL `RuntimeShader` on Android 13+ (API 33+) sampling the live scrolling `GraphicsLayer` backdrop for rim refraction, chromatic dispersion, specular highlights, and progressive scroll-edge softening under floating top glass pills, paired with iOS grouped inset cards (`ContinuousRoundedShape`) and colored iOS Settings icon badges.
- **Self-Protection:** Optional lock on Vesper itself (`Lock Vesper itself`, enabled by default) + `FLAG_SECURE` on both `MainActivity` and `LockActivity` to prevent Recents thumbnails and screenshots.
- **Lock Screen Customization:** Maximum brightness boost, toggleable app name & icon visibility on the lock screen, and toggleable haptic feedback.
- **AMOLED Vector Icon:** Pure `#000000` AMOLED black adaptive background with crisp `#FFFFFF` vector V-aperture symbol (`ic_launcher_foreground.xml`).

---

## Design & Optimization Architecture

1. **Quarter-Resolution AGSL Cloudy Backdrop (`LiquidBackdrop.kt`):**
   - On Android 13+ (API 33+), runs `CLOUDY_DARK_GLASS_AGSL` (`RuntimeShader` with fast polynomial falloff) inside a `0.25x` (`Modifier.layout` + `CompositingStrategy.Offscreen`) GPU layer upscaled 4× bilinearly (16× fewer pixel shader invocations, zero `BoxWithConstraints` subcomposition).
   - Throttled to ~15fps only while `Lifecycle.State.RESUMED` on animated screens, static (`animated = false`) on scrollable list screens (`AppsScreen`, `SettingsScreen`), and automatically static when Android Battery Saver (`PowerManager.isPowerSaveMode`) is active.
   - Respects system reduced motion (`ANIMATOR_DURATION_SCALE == 0f`) via `LocalReducedMotion` `ContentObserver`.
2. **Zero-Recomposition Animation & Low-Overdraw Glass (`LiquidGlass.kt`):**
   - All animation clocks and `State<Float>` values are sampled strictly inside `graphicsLayer` / `Canvas` / `drawBehind` / `drawWithContent` lambdas — zero per-frame Compose recompositions or text relayouts, and `withFrameNanos` cold-start alignment prevents Frame 1 drop.
   - `LiquidGlassSurfaceInternal` renders in 2 resting shader passes (3-stop gradient body + unified titanium specular rim) with conditional tap glow.
3. **R8 Full Mode Minification (`proguard-rules.pro`, `gradle.properties`):**
   - Built with `android.enableR8.fullMode=true`, `resourceConfigurations += listOf("en")`, and AAPT2 Manifest keep rules for minimal DEX & APK footprint (`1.28 MB`).
4. **Smoked Obsidian Palette (`Theme.kt`):**
   - Always dark smoked charcoal/titanium (`#040507` surface, `#D6E2F0` silver-titanium primary, `#A4D4D8` subtle accent) across both system light and dark modes.

---

## Security & Background Engine

- **Encrypted Credential Storage (`LockRepository.kt`):**
  - Hashes PIN/Pattern using a 16-byte `SecureRandom` salt + `PBKDF2WithHmacSHA256` (100,000 iterations), verified via constant-time `MessageDigest.isEqual`.
  - Stored in Android Keystore-backed `EncryptedSharedPreferences` (`AES256_GCM` master key).
  - **Brute-Force Lockout:** 5 consecutive failed attempts trigger a persisted 30-second lockout; tracks `Settings.Global.BOOT_COUNT` so rebooting cannot reset an active lockout.
- **Session & Timeout Engine (`AppLockSessionManager.kt`):**
  - Thread-safe session tracking using `SystemClock.elapsedRealtime()` (immune to wall-clock tampering).
  - Supports multi-window / split-screen focus loss (`MainActivity.onWindowFocusChanged`) and `AccessibilityWindowInfo` multi-pane window inspection.
  - Keyed `LockGateContent` by `(targetPackageState, launchGeneration)` inside `LockActivity` (`singleInstance`, isolated `taskAffinity="com.kio.vesper.lock"`, `excludeFromRecents="true"`).
- **Zero-Idle-Waste App Detection (`AppLockMonitorService.kt`, `AppLockAccessibilityService.kt`):**
  - **Dual Mode:** Uses `AppLockAccessibilityService` (`TYPE_WINDOW_STATE_CHANGED`, `canRetrieveWindowContent="false"`, `notificationTimeout="0"`) for instant launch detection when enabled, and falls back to `UsageStatsManager` (`UsageEvents`) foreground service (`specialUse`) when Accessibility is off.
  - **Battery Optimization:** `UsageEvents` polling cancels completely whenever the screen turns off, Keyguard is locked, 0 apps are locked (`stopSelf()`), or `AppLockAccessibilityService` is actively connected.
  - **Bounded Memory (`InstalledAppsLoader.kt`, `AppLockApplication.kt`):** Pre-warms launchable apps & top 12 icons on unlock into a `72`-entry `LruCache`, automatically cleared on `onTrimMemory(TRIM_MEMORY_UI_HIDDEN)`.

---

## Project Structure

```text
vesper-app/
├── AGENTS.md
├── README.md
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
├── gradlew / gradlew.bat
├── gradle/wrapper/
├── release/
│   └── Vesper.apk
└── app/
    ├── build.gradle.kts
    ├── proguard-rules.pro
    └── src/main/
        ├── AndroidManifest.xml
        ├── res/
        │   ├── drawable/
        │   │   ├── ic_launcher_background.xml   # #000000 AMOLED background
        │   │   ├── ic_launcher_foreground.xml   # White geometric V-seal vector
        │   │   └── ic_lock_notification.xml     # Status bar V-seal vector
        │   ├── mipmap-anydpi-v26/
        │   ├── values/ & values-night/
        │   └── xml/
        │       ├── accessibility_service_config.xml
        │       └── data_extraction_rules.xml
        └── java/com/kio/vesper/
            ├── AppLockApplication.kt
            ├── MainActivity.kt
            ├── data/LockModels.kt
            ├── security/
            │   ├── LockRepository.kt
            │   └── AppLockSessionManager.kt
            ├── service/
            │   ├── AppLockMonitorService.kt
            │   ├── AppLockAccessibilityService.kt
            │   └── BootReceiver.kt
            ├── ui/
            │   ├── components/
            │   │   ├── AppIconImage.kt
            │   │   ├── LiquidBackdrop.kt
            │   │   ├── LiquidGlass.kt
            │   │   ├── PatternLockView.kt
            │   │   ├── PinLockPad.kt
            │   │   ├── VesperIntro.kt
            │   │   └── VitroGlass.kt
            │   ├── lock/
            │   │   ├── LockActivity.kt
            │   │   └── LockGateContent.kt
            │   ├── screens/
            │   │   ├── AppsScreen.kt
            │   │   ├── ChangeCredentialScreen.kt
            │   │   ├── OnboardingScreen.kt
            │   │   └── SettingsScreen.kt
            │   └── theme/Theme.kt
            └── util/
                ├── InstalledAppsLoader.kt
                └── PermissionHelper.kt
```

---

## Build & Install

### Requirements
- **JDK 17** (`JAVA_HOME`)
- **Android SDK** (`ANDROID_HOME`) with Platform `android-34` and Build-Tools `34.0.0`
- **Gradle 8.7** (included via `./gradlew`)

### Commands

```powershell
# Build R8-minified release APK (currently signed with debug keystore for sideload/ADB testing)
.\gradlew.bat assembleRelease --no-daemon

# Install onto connected Android device
adb install -r -d release\Vesper.apk

# Launch Vesper
adb shell am start -n com.kio.vesper/.MainActivity
```

### Publishing / Production Signing Note
In `app/build.gradle.kts`, the `release` build type currently sets `signingConfig = signingConfigs.getByName("debug")` for convenient ADB testing. Before publishing to a public release / GitHub Releases or store, configure a dedicated release keystore via `signingConfigs.create("release")` (keeping the `.jks` file and passwords outside Git).

---

## Required Android Permissions

1. **Usage Access (`PACKAGE_USAGE_STATS`):** Required to detect foreground app transitions when Accessibility is off.
2. **Display Over Other Apps (`SYSTEM_ALERT_WINDOW`):** Required for launching `LockActivity` reliably from background services on Android 10–14.
3. **Instant Accessibility Guard (`BIND_ACCESSIBILITY_SERVICE`, optional but recommended):** Enables instant launch detection and multi-window checking without polling (`canRetrieveWindowContent="false"`).
4. **Notifications (`POST_NOTIFICATIONS`, Android 13+):** Keeps the protection foreground service notification visible when polling fallback is active.
5. **Unrestricted Battery (recommended):** Prevents OEM battery managers from suspending background protection.
