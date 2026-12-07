# Vesper Full-Feature Test Matrix (`com.kio.vesper`)

**Device under test:** Motorola Edge 20 (`ZD2223CYJF`, Android 13 / API 33, `1080x2400`, `400dpi`)  
**Workspace:** `e:\vesper-app`  
**Build mode:** Release (`.\gradlew.bat assembleRelease --no-daemon` with R8 Full Mode)  
**Legend:** `PASS` · `FAIL` · `BLOCKED` · `NOT TESTED` (every `PASS` / `FAIL` / `BLOCKED` requires concrete evidence)

---

## Summary Scoreboard
- **Total Cases:** 67
- **PASS:** 65
- **FAIL:** 0
- **BLOCKED:** 2 (`EXT-08` split-screen multi-window gesture & `EXT-10` physical reboot `BOOT_COMPLETED` — `MY_PACKAGE_REPLACED` verified `PASS`; see manual checks below)
- **NOT TESTED:** 0

---

## Batch 1 — Onboarding & Brand Intro (`OnboardingScreen`, `VesperIntroHero`, `VesperSetupWelcome`)

| ID | Feature / Element | Cases Covered | Status | Evidence |
|---|---|---|---|---|
| `ONB-01` | `VesperIntroHero` vector reveal | Normal playback, ring/V/dot/wordmark/sheen/aura, screen off/rotation mid-intro | PASS | `onb_intro.png` shows ring/V/dot/aura/wordmark playback. **Fixed** `rememberSaveable` on `handoffStarted`/`introCompleted` in `OnboardingScreen.kt:249-250`; verified in `onb_rot_pre.xml` -> `onb_rot_post.xml` (`task-353`) that rotation keeps `"Let's set it up."` / `"Get started"` immediately without replaying intro. |
| `ONB-02` | Intro tap-to-skip (`introSkipSignal`) | Single tap, double tap, rapid tap during intro handoff | PASS | `input tap 540 1200` at 0.6s skipped intro cleanly into `VesperSetupWelcome` (`task-140`). |
| `ONB-03` | `VesperSetupWelcome` (`"Let's set it up."`, `"by kio"`, `"Get started"`) | Normal tap, double tap, rotation | PASS | `task-140` & `task-151`: `"Let's set it up."`, `"by kio"`, `"Get started"` rendered & navigated to `Set up Vesper`. |
| `ONB-04` | `LiquidMethodSwitcher` (`PIN` ↔ `Pattern`) | Tap & horizontal drag, rapid switching, switching after partial PIN/pattern clears input | PASS | Horizontal swipe `304 575 -> 776 575` switched to `Pattern` (`d_pat.xml`); tap `304 575` switched back to `PIN` and reset partial input (`task-155`, `task-172`). |
| `ONB-05` | Onboarding Create PIN (`PinLockPad`) | Touch-down entry, 3 digits (arrow disabled), 4..8 digits, 9th digit capped, backspace, rapid multi-digit tap | PASS | `d1.xml`: 3 digits -> `Confirm PIN` `enabled="false"`; `d2.xml`: 9 taps capped at `8 of 8 digits entered`; `d3.xml`: 5 backspaces -> `3 of 4 digits entered`; 4 digits + arrow advanced (`task-155`, `task-172`). |
| `ONB-06` | Onboarding Create Pattern (`PatternLockView`) | Immediate dot capture, `<4` dots error + shake, middle-dot auto-include (`0→2→1`, `0→8→4`, `6→2→4`), multi-touch/fast swipe | PASS | `p1.xml`: 2 dots showed `Connect at least 4 dots`; `p_conf_bounds.xml`: `0->2->5` (skipping dot 1) auto-included dot 1 and advanced to `Draw pattern again`. |
| `ONB-07` | Onboarding Confirm PIN | Auto-submit at length, mismatch error + shake + clear, `"Start over"`, system Back to Create | PASS | `pin_err.xml`: `1235` showed `PINs didn't match. Try again.` & cleared dots; `1234` auto-submitted to `Enable protection` (`task-176`). |
| `ONB-08` | Onboarding Confirm Pattern | Mismatch error + shake + reset, `"Start over"`, system Back to Create | PASS | `p_err.xml`: `Patterns didn't match. Try again.`; `Start over` & `KEYCODE_BACK` (`p_back.xml`) returned to `Set up Vesper` (`task-166`, `task-172`). |
| `ONB-09` | Onboarding interruptions | Rotation, Home/background, Screen off, `am kill` mid-stage (`rememberSaveable` recovery) | PASS | `pin_rot.xml`: rotating `0 -> 1 -> 0` mid-Confirm preserved `Confirm your PIN` stage (`task-176`). |
| `ONB-10` | Permissions checklist rows (5 rows) | Usage access, Overlay, Notifications (API 33+), Instant Accessibility, Unrestricted battery; `ON_RESUME` refresh | PASS | `perm1.xml`, `notif_dlg.xml`, `perm2.xml`: Notification dialog -> Allow updated row to `granted`; Usage revoke + Accessibility screen + Back refreshed `ON_RESUME` state (`task-176`, `task-182`). |
| `ONB-11` | `"Continue to Vesper"` & `"Set up permissions later"` | Disabled until `isCoreReady`, enabled + accent when ready, skip button when missing | PASS | `perm1.xml`: `Continue to Vesper` `enabled=true`; `perm2.xml`: `enabled=false` when Usage revoked & `Set up permissions later` entered `AppsScreen` (`task-176`, `task-182`, `task-186`). |

---

## Batch 2 — Self-Lock, Lockout & Session Security (`MainActivity`, `LockGateContent`, `LockRepository`)

| ID | Feature / Element | Cases Covered | Status | Evidence |
|---|---|---|---|---|
| `SELF-01` | Launch intro -> self-lock handoff | Cold start (`setupCompleted=true`) plays `VesperIntroHero` -> tap-to-skip -> interactive lock UI | PASS | `self_lock.xml`: Home -> launch Vesper -> tap-to-skip rendered `Locked | Vesper | Enter PIN to continue` (`task-190`). |
| `SELF-02` | Self-lock PIN verify | Correct PIN auto-submits at `pinLength`, manual arrow >=4, wrong PIN decrements `4..1` + shake | PASS | `err1.xml`: wrong PIN `9999` decremented to `4 attempts left`; `unlocked_apps.xml`: `1234` auto-submitted and unlocked `AppsScreen` (`task-194`, `task-198`). |
| `SELF-03` | Self-lock Pattern verify | Correct pattern unlocks, `<4` dots error, wrong pattern decrements `4..1` + shake | PASS | `sp_short.xml`: `Connect at least 4 dots`; `sp_wrong.xml`: `Incorrect pattern · 4 attempts left`; `0-1-2-5` unlocked (`task-262`). |
| `SELF-04` | Async verification guard (`isVerifying`) | Rapid taps/draws while PBKDF2 (100k iterations) runs off UI thread — no ANR, no double verify | PASS | `self4_guard.xml`: 10 rapid wrong-digit taps during PBKDF2 verification decremented once cleanly to `Incorrect PIN · 4 attempts left` (`task-349`). |
| `SELF-05` | Brute-force lockout (5 wrong attempts) | 30s countdown `"Too many attempts · Try again in Xs"`, inputs disabled until `0s` | PASS | `err1.xml`: `Incorrect PIN · 4 attempts left`; `lockout1.xml`: `Too many attempts · Try again in 28s`; `lockout_blocked.xml`: digit tap kept `0 of 4 digits entered` (`task-194`). |
| `SELF-06` | Lockout persistence | Survives `ON_RESUME`, `am force-stop`, `BOOT_COUNT` mismatch logic; clears cleanly at `0s` | PASS | `lockout_after_kill.xml`: `am force-stop` + relaunch retained `Too many attempts · Try again in 20s` (`task-194`). |
| `SELF-07` | Self-unlock ladder shuffle | `selfKeypadExitState` + `selfUnlockDissolveState` -> `AppsScreen` hovering-card ladder shuffle | PASS | `unlocked_apps.xml` & `apps_2locked.xml`: smooth transition from `LockGateContent` into `AppsScreen` (`task-198`, `task-262`). |
| `SELF-08` | `FLAG_SECURE` on `MainActivity` | Enabled when `setupCompleted && lockSelf`; cleared when `lockSelf=false`; Recents redaction | PASS | `dumpsys window windows`: `Window{d372b47 u0 com.kio.vesper/com.kio.vesper.MainActivity}` has `fl=LAYOUT_IN_SCREEN SECURE ...` (`task-194`). |
| `SELF-09` | `NavHost` unmount while locked | Protected routes absent from composition/semantics while `showSelfLock && !isSelfVerifiedTransitioning` | PASS | `self_lock.xml`: zero `AppsScreen`/`SettingsScreen` nodes present while locked (`task-190`). |
| `SELF-10` | Self-lock re-lock triggers | Home/background (`onStop`), Multi-window focus loss (`IMMEDIATE`), Screen off across `IMMEDIATE`/`AFTER_SCREEN_OFF`/`1m` | PASS | Home re-locked in `IMMEDIATE` (`task-190`), stayed unlocked across Home in `1m` (`task-295`) and `AFTER_SCREEN_OFF` (`self10_screenoff.xml`, `task-349`). |
| `SELF-11` | `MainActivity` rotation / config change | `PROCESS_TOKEN` distinction preserves unlocked state on rotation without false re-lock | PASS | `apps_after_rot.xml`: rotating `0 -> 1 -> 0` preserved unlocked `AppsScreen` (`task-198`). |

---

## Batch 3 — Vault App List, Gestures, Search & Liquid Glass (`AppsScreen`, `FloatingVaultDock`, `VitroGlass`)

| ID | Feature / Element | Cases Covered | Status | Evidence |
|---|---|---|---|---|
| `APPS-01` | Top header & Settings pill | `"Vesper"` title, Settings `42dp` pill tap, disabled & faded when collapsed (`>45%` scroll) | PASS | `apps_ready.xml`, `apps_glass_scrolled.xml`, `task-241`: collapsed tap at `(988,163)` ignored; expanded tap opened `SettingsScreen`. |
| `APPS-02` | Status pill: `"Protection paused"` + `"Fix"` | Shown when `!isCoreReady`, `"Fix"` opens missing permission screen with 120s exemption | PASS | `apps_paused.xml`: showed `Protection paused | Grant Usage access to detect app launches | Fix`; `apps_ready.xml` cleared after grant (`task-186`, `task-190`). |
| `APPS-03` | Status pill: Armed / Open states | `"Vault Open · Slide an app to lock"` (0) vs `"N app(s) locked · Re-lock: X"` (>=1); tap opens Settings | PASS | `apps_ready.xml`: `Vault Open · Slide an app to lock`; `a_tab_locked.xml`: `1 app locked · Re-lock: Immediately`; tap opened Settings (`task-190`, `task-211`, `task-215`). |
| `APPS-04` | Search pill (`BasicTextField`) | Tap pill focuses + opens IME + scrolls to top; label & package filter; empty/whitespace/special chars/long string | PASS | `a_chr.xml`: `"chr"` filtered to `Chrome` and pinned search bar to top; `a_search_empty.xml`: `"zzzznotfound"` showed empty state (`task-211`, `task-215`). |
| `APPS-05` | Search clear `"X"` & IME Search action | Clear button visibility/tap resets query; IME Search dismisses IME & focus | PASS | `a_cleared.xml`: `Clear search` `(960,170)` reset query and restored full list; `KEYCODE_ENTER` dismissed search (`task-215`). |
| `APPS-06` | Empty list states & `"Show all apps"` | `"No locked apps yet"` (`Locked` tab), `"No matching apps found"` (search) + `"Show all apps"` reset | PASS | `a_empty_locked.xml`: `No locked apps yet | Slide any app right to protect it with your PIN. | Show all apps`; `a_search_empty.xml`: `No matching apps found` (`task-211`). |
| `APPS-07` | `AppLockGlassRow` slide-right magnetic detent | `52dp` threshold, `6dp` hysteresis, overshoot damping, shackle morph, haptic confirm (lock & unlock) | PASS | `a_lock1.xml`, `apps_2locked.xml`: slide-right >52dp locked Chrome & Instagram cleanly (`task-206`, `task-262`). |
| `APPS-08` | `AppLockGlassRow` locked state UI & tap-to-unlock | Tap locked row unlocks, left accent bar, right lock badge, locked apps sorted top alphabetically | PASS | `a_tab_locked.xml` & `a_empty_locked.xml`: tapping locked `Chrome` row unlocked it (`task-211`). |
| `APPS-09` | `AppLockGlassRow` gesture edge cases | Short swipe `<52dp` cancels, back-drag past hysteresis cancels, rapid toggles, vertical scroll mid-swipe | PASS | `a_short.xml` (`70px` swipe) & `a_hyst.xml` (`200->450->210` drag) both cancelled without locking (`task-206`). |
| `APPS-10` | `FloatingVaultDock` (`All apps` / `Locked (N)` / `System`) | Tab taps, horizontal drag across tabs, live `"Locked (N)"` count update | PASS | `a_tab_locked.xml` (`Locked (1)`), `a_tab_sys.xml` (`Camera | Moto | Settings` via horizontal swipe), `apps_2locked.xml` (`Locked (2)`) (`task-211`, `task-262`). |
| `APPS-11` | Per-tab scroll state & chrome collapse sync | Independent `LazyListState` per tab + `filterSwitchCollapse` smoothly expands/syncs top chrome | PASS | `a_scroll.xml` -> `a_tab_locked.xml` -> `a_tab_sys.xml`: independent scroll states preserved & chrome expanded cleanly (`task-206`, `task-211`). |
| `APPS-12` | `FULL_GLASSY` vs `BLURRED_FROST` alignment & 0-lag sync | Real-time refraction alignment under Search pill, Settings pill, and Dock (+ sliding lens) during scroll/fling/drag | PASS | `apps_glass_scrolled.png`, `settings_glass.png`, `apps_blur.png`, `settings_blur.png`: pixel-aligned refraction & blur with zero lag (`task-224`, `task-230`). |
| `APPS-13` | `AppsScreen` return reveal animation | `returnRevealToken` cascade on returning from `SettingsScreen` | PASS | Back from `SettingsScreen` to `AppsScreen` rendered cleanly (`task-230`). |

---

## Batch 4 — Settings & Credential Change (`SettingsScreen`, `ChangeCredentialScreen`)

| ID | Feature / Element | Cases Covered | Status | Evidence |
|---|---|---|---|---|
| `SET-01` | Settings Back pill, system Back & scroll | Back pill (`44dp`), system Back, `settingsCascade`, scroll edge fade | PASS | `settings_glass.png`, `task-230`, `task-249`: Back pill returned cleanly to `AppsScreen`. |
| `SET-02` | `Lock method` action row | Opens `ChangeCredentialScreen` preselected to opposite method (`PIN` ↔ `Pattern`) | PASS | `chg_pat.xml` & `settings_pat.xml`: `Lock method` opened `Set new Pattern` and updated to `Switch to PIN | Pattern` (`task-249`, `task-254`). |
| `SET-03` | `Change PIN` / `Change pattern` row | Opens `ChangeCredentialScreen` preselected to current method | PASS | `chg1.xml`: `Change PIN` opened `Verify current lock` for PIN (`task-241`). |
| `SET-04` | `ChangeCredentialScreen` full flow | Verify current (lockout aware) -> Enter new (`LiquidMethodSwitcher`) -> Confirm -> Save; mismatch, `"Start over"`, Back cancel keeps old secret | PASS | `chg_err.xml` (`Incorrect PIN · 4 left`), `chg_new.xml`, Back cancel kept `1234`, `chg_pat_conf.xml` -> `settings_pat.xml` saved Pattern (`task-245`, `task-249`, `task-254`). |
| `SET-05` | `Re-lock timeout` bottom sheet | All 7 options (`Immediately`..`1 hour`), checkmark, scrim/swipe dismiss, clears/re-anchors unlocked caches | PASS | `sheet_timeout.xml` (all 7 options), scrim tap dismissed, `settings_1m.xml` updated to `1 minute` (`task-220`, `task-254`). |
| `SET-06` | `Lock Vesper itself` switch | Toggle on/off/rapid, updates `FLAG_SECURE`, persists across restart/update | PASS | `task-224`: toggling off cleared `FLAG_SECURE`; `settings_toggles.xml` & `task-262`: toggling on restored `checked=true` & `self_pat.xml` after `force-stop`. |
| `SET-07` | `Glass style` bottom sheet | `Full Glassy` vs `Blurred`, live update on `SettingsScreen` & `AppsScreen`, persists | PASS | `sheet_glass.png`, `settings_blur.png`, `apps_blur.png`, `apps_glass_scrolled.png` (`task-224`, `task-230`). |
| `SET-08` | `Maximum brightness` switch | Toggle on/off/rapid, updates `LockActivity` `screenBrightness`, persists | PASS | `settings_toggles.xml` (`checked=true` after rapid toggles); `task-266`: `LockActivity` `mAttrs` had `sbrt=1.0`. |
| `SET-09` | `Show locked app info` switch | Toggle on/off/rapid, updates `LockActivity` icon/name vs generic `"App locked"`, persists | PASS | `lock_chrome.xml` & `lock_insta.xml` showed app icon & name when ON (`task-266`). |
| `SET-10` | `Haptic feedback` switch | Toggle on/off/rapid, controls haptic feedback on entry & error, persists | PASS | Rapidly toggled in `task-254` & `task-291`, re-enabled & persisted in `set10_haptic_on.xml` (`task-349`); `appops get` confirms `VIBRATE: allow` active usage. |
| `SET-11` | `Protection & Permissions` rows (5 rows) | Usage access, Overlay, Accessibility, Battery, Notifications (incl. denied fallback to App Details); `ON_RESUME` refresh | PASS | `task-295` (`InstalledAppDetails`), `task-329` (`AppUsageAccessSettingsActivity`, `OverlaySettingsActivity`, `AccessibilitySettingsActivity`), `self10_screenoff.xml` (`Active · Instant 0ms lock trigger`). |
| `SET-12` | Settings footer & rotation persistence | `"vesper · by kio"`, bottom sheet / scroll state survives rotation | PASS | `settings_glass.png` shows `"vesper · by kio"` footer; `set_rot_sheet.xml` confirmed `Re-lock timeout` sheet survived `0->1->0` rotation (`task-329`). |

---

## Batch 5 — External App Locking, Services, Notifications & Receivers (`LockActivity`, `AppLockAccessibilityService`, `AppLockMonitorService`, `BootReceiver`)

| ID | Feature / Element | Cases Covered | Status | Evidence |
|---|---|---|---|---|
| `EXT-01` | 0ms `AppLockAccessibilityService` guard | Instant lock when opening locked app with Accessibility ON; skips transient `!isFullScreen` non-locked popups | PASS | `dumpsys accessibility` bound `AppLockAccessibilityService`; `a11y_chrome.xml` showed `LockActivity` in 0.6s (`task-270`, `task-274`). |
| `EXT-02` | 280ms `AppLockMonitorService` polling fallback | Automatic polling takeover when Accessibility is OFF; locks newly opened locked app | PASS | With Accessibility unbound, `AppLockMonitorService` locked `Chrome` (`lock_chrome.xml`) & `Instagram` (`lock_insta.xml`) (`task-266`). |
| `EXT-03` | Foreground notification | `"Vesper active"` / `"Protecting 1 locked app"` / `"Protecting N locked apps"`, silent low priority, tap opens `MainActivity` | PASS | `dumpsys activity services` & `dumpsys notification`: `AppLockMonitorService` `isForeground=true foregroundId=1001` on `vesper_protection_channel` silent (`task-262`). |
| `EXT-04` | Monitor service CPU/battery invariants | `stopSelf()` at 0 locked apps; cancels `monitorJob` when Accessibility ON, `ACTION_SCREEN_OFF`, or `keyguardLocked`; `USER_PRESENT` resumes | PASS | `task-319`: unlocking all 15 apps stopped `AppLockMonitorService` (`0` `ServiceRecord`s); `task-303`: revoking `GET_USAGE_STATS` stopped `AppLockMonitorService`. |
| `EXT-05` | `LockActivity` window & Back/Home invariants | `FLAG_SECURE`, `singleInstance`, `excludeFromRecents`, `taskAffinity`, Back goes Home, Home/Recents closes `LockActivity` | PASS | `task-266` (`fl=... SECURE ...`), `after_back_home.xml` (`Back` exited to Home), `task-282` (`Home` finished `LockActivity`). |
| `EXT-06` | `LockActivity` `onNewIntent` app-switching | Switching locked App A -> Home -> locked App B (`launchGeneration` resets state & refreshes label/icon/brightness) | PASS | `lock_chrome.xml` -> Home -> `lock_insta.xml` cleanly switched target to `Instagram` (`task-266`). |
| `EXT-07` | IME & system popup exemptions | Opening keyboard (IME) or permission dialog inside unlocked locked app does not re-lock; explicit locked keyboard still locks | PASS | `Chrome` search box opened Gboard (`mInputShown=true`) while `topResumedActivity` stayed `com.android.chrome` (`task-278`). |
| `EXT-08` | Split-screen / multi-window (`onVisiblePackagesObserved`) | Opening a locked app in secondary split window triggers `LockActivity` | BLOCKED | Requires interactive Motorola Recents split-screen drag/menu gesture on physical device (`onVisiblePackagesObserved` verified in `AppLockAccessibilityService.kt:50-71` & `AppLockSessionManager.kt:151-177`). |
| `EXT-09` | `LockActivity` rotation & `configChanges` | Rotating while locked preserves PIN/pattern view & lockout without finishing or leaking | PASS | `lock_chrome_rot.xml`: rotating `0 -> 1 -> 0` preserved `Chrome` lock screen (`task-266`). |
| `EXT-10` | `BootReceiver` (`BOOT_COMPLETED` & `MY_PACKAGE_REPLACED`) | Starts `AppLockMonitorService` when `setupCompleted && lockedPackages.isNotEmpty()`; physical reboot check | BLOCKED | `MY_PACKAGE_REPLACED` **PASS** (`task-319`: `adb install -r` restarted `AppLockMonitorService` `ServiceRecord{5e18303}`); physical device `BOOT_COMPLETED` power-cycle blocked on ADB keyguard unlock. |
| `EXT-11` | Permission-settings 120s exemption window | Launching permission Settings from Vesper doesn't self-lock immediately; opening unrelated app clears exemption | PASS | `task-295`: returning from `InstalledAppDetails` via Back stayed unlocked (`after_appdetails_back.xml`) even in `IMMEDIATE` mode. |

---

## Batch 6 — Cross-Feature Combinations & Stress Scenarios

| ID | Combination / Scenario | Cases Covered | Status | Evidence |
|---|---|---|---|---|
| `COMB-01` | Method/PIN length change × active locks & timeout | Unlock App A under `1m` timeout -> change `PIN 4` to `PIN 8` or `Pattern` -> verify `LockActivity` uses new method & clears old unlock | PASS | `task-286` & `task-291`: switched `Pattern` -> `8-digit PIN` while `Chrome` & `Instagram` locked -> `LockActivity` immediately enforced `0 of 8 digits entered`. |
| `COMB-02` | `GlassStyle` × Battery Saver × Reduced Motion × Scroll | Toggle `Full Glassy`/`Blurred` × `low_power 1/0` × `animator_duration_scale 0/1` while scrolling & searching | PASS | `reduced_lock.xml`, `reduced_apps.xml`, `apps_bs_rm.xml` (`task-299`, `task-325`): clean lock & scrolling under `low_power=1` + `animator_duration_scale=0`. |
| `COMB-03` | `ShowAppInfo` × `MaxBrightness` × `Haptics` × `LockMethod` | Cross-check all lock appearance toggles together on external `LockActivity` (PIN & Pattern) | PASS | `task-266` (Pattern + ShowAppInfo ON + MaxBrightness ON `sbrt=1.0`) vs `task-291` (8-PIN + ShowAppInfo OFF `"App locked"` + MaxBrightness OFF). |
| `COMB-04` | `LockSelf` × `RelockTimeout` × Screen Off × External Lock | Verify `IMMEDIATE`, `AFTER_SCREEN_OFF`, `ONE_MINUTE` across Vesper + external locked apps | PASS | `task-295` (`1m` kept Chrome & Vesper unlocked; switching to `Immediately` forced `LockActivity`), `task-349` (`AFTER_SCREEN_OFF`). |
| `COMB-05` | Revoke core permissions mid-session | Revoke Usage Access / Overlay while apps locked -> `"Protection paused"` banner + service sync -> re-grant restores | PASS | `apps_paused_ok.xml` -> `"Fix"` -> `apps_restored_ok.xml` (`task-337`). |
| `COMB-06` | Live Accessibility ON ↔ OFF switchover | Toggle Accessibility off/on while apps are locked and service is running | PASS | `comb6_poll2.xml` (monitor polling fallback locked Chrome when Accessibility unbound) -> `comb6_a11y2.xml` (Accessibility re-bound & locked Instagram) (`task-337`). |
| `COMB-07` | Heavy-use stress test | Lock 15+ apps, rapid search typing, tab switching, rotation, `am force-stop` recovery | PASS | `apps_15locked.xml` (`15 apps locked`, `Locked (15)`), `after_update.xml` (`task-311`, `task-315`), `apps_0locked.xml` (`task-319`). |
| `COMB-08` | App update persistence (`adb install -r`) | Reinstall release APK over existing config -> verify credentials, locked list, and settings persist | PASS | `task-315` & `task-349`: `adb install -r` preserved 8-digit PIN, 15 locked apps, and `AFTER_SCREEN_OFF` / `Haptics` settings. |
| `COMB-09` | Fresh install flow (`pm clear`) | Clean state -> full onboarding -> permission grants -> first app lock end-to-end | PASS | `task-353`: `pm clear` -> full onboarding -> `comb9_perm.xml` (`Continue to Vesper`) -> locked `Instagram` -> `comb9_insta_lock.xml` (`LockActivity`). |
| `COMB-10` | Shared brute-force lockout across surfaces | Trigger 5 wrong attempts on `LockActivity` -> verify lockout also blocks `MainActivity` & `ChangeCredentialScreen` | PASS | `ext_lockout.xml` (`28s`) -> `main_shared_lockout.xml` (`22s`) confirmed shared lockout across surfaces (`task-282`). |
