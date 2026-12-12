<div align="center">

<img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher_round.png" alt="HyperShield Logo" width="96">

# HyperShield

**Ultra-lightweight Caller ID & Silent Spam Filter (`ROLE_CALL_SCREENING`) for Android & Xiaomi HyperOS**

[![Platform](https://img.shields.io/badge/Platform-Android%2010%2B-3DDC84?logo=android&logoColor=white)](https://developer.android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.0-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)](https://developer.android.com/jetpack/compose)
[![Role](https://img.shields.io/badge/System%20Role-ROLE__CALL__SCREENING-0A66C2)](https://developer.android.com/reference/android/telecom/CallScreeningService)

**English** | [Español](docs/i18n/README.es.md) | [Português](docs/i18n/README.pt.md) | [Français](docs/i18n/README.fr.md) | [Deutsch](docs/i18n/README.de.md) | [Italiano](docs/i18n/README.it.md) | [简体中文](docs/i18n/README.zh-CN.md) | [日本語](docs/i18n/README.ja.md) | [한국어](docs/i18n/README.ko.md) | [Русский](docs/i18n/README.ru.md)

</div>

---

## Overview

**HyperShield** (`com.rachosol.hypershield`) is a privacy-first, ultra-lightweight **Caller ID & Silent Spam Filter** that runs quietly alongside your native Android or Xiaomi HyperOS dialer. Instead of replacing your phone app, HyperShield uses Android's official `CallScreeningService` (`ROLE_CALL_SCREENING`) to evaluate incoming calls in milliseconds before your phone even rings.

- **Zero bloat:** No custom dialer, no contact manager, no call recording, and no Accessibility Services.
- **100% functional offline for free:** Local heuristic engine evaluates Blacklist/Whitelist, read-only contact verification, hidden/private numbers, international prefixes, custom prefix rules, Quiet Hours, STIR/SHAKEN spoofing, and CNAP commercial keywords without needing any API key.
- **Optional Gemini AI boost:** Optionally enable Gemini AI risk classification with a strict 1.5-second timeout and instant automatic fallback to the local rule engine so calls are never delayed.

---

## Screenshots

| Filtering & Grouped History | Rules & Lists | Settings & HyperOS Guide |
| :---: | :---: | :---: |
| ![Filtering](docs/screenshots/01_filtering.png) | ![Rules and Lists](docs/screenshots/02_rules.png) | ![Settings](docs/screenshots/03_settings.png) |

---

## Key Features

### 1. Filtering Dashboard (Main Tab)
- **Live Protection Status & KPIs:** Instant visibility into active `ROLE_CALL_SCREENING` status alongside Blocked, Suspicious, Allowed, and **SMS Alerts** filters.
- **Grouped Call & SMS History:** Incoming screened numbers and detected smishing SMS alerts are grouped cleanly and ordered by most recent event (`MAX(timestamp) DESC`), showing an attempt-count badge and a full chronological detail sheet.
- **Live Floating Call Alert (Overlay):** Optional non-intrusive floating pill over incoming calls (even on lock screen) warning immediately on Medium/High Risk calls.
- **Interactive Call Simulator:** Test any phone number, CNAP carrier label, or STIR/SHAKEN status directly in-app through the exact real pipeline (including 30-day cache, IPQualityScore, and Gemini AI).
- **Outgoing Calls Ignored:** `DIRECTION_OUTGOING` calls are always excluded from screening.

### 2. Rules & Lists
- **Blacklist & Whitelist:** Block repeat spammers or permanently trust important numbers with one tap.
- **Smart Blocking Toggles:** Block hidden/private numbers, international/Wangiri prefixes, STIR/SHAKEN spoofing failures, and optionally Medium Risk suspicious calls.
- **Anti-Smishing SMS Shield (Opt-in):** Lightweight background SMS receiver that ignores saved contacts/whitelist and runs an instant local pre-filter (URLs, shorteners, bank/parcel/government lures). Only suspicious messages are optionally sent to `gemini-3.5-flash-lite` in the background, posting a high-priority warning and logging under **SMS Alerts**.
- **Quiet Hours & Custom Prefix Rules:** Silence unknown callers during sleep schedules and create wildcard prefix rules (`+34 902*`, `800*`).

### 3. Settings & HyperOS Optimization
- **One-Tap `ROLE_CALL_SCREENING` Activation:** Request Android's native Caller ID & Spam role cleanly.
- **Optional Free APIs ($0/month) + 30-Day Local Cache:** Configure your own free Gemini API key (`gemini-3.5-flash-lite`) and/or free IPQualityScore API key (1,000 lookups/month) with a 30-day Room cache so known contacts, lists, and cached numbers consume **0 API calls**.
- **Xiaomi HyperOS Quick Guide:** Direct shortcuts to Autostart, Unrestricted Battery, and Display Over Other Apps permissions.
- **10 Languages Supported:** English, Spanish, Portuguese, French, German, Italian, Simplified Chinese, Japanese, Korean, and Russian.

---

## 🤖 Optional $0/Month Cloud Boosts (Free Gemini & IPQualityScore Keys + 30-Day Cache)

By default, **HyperShield** works **100% offline and free** using its local intelligent rule engine (custom prefixes, Blacklist/Whitelist, hidden/international/Wangiri blocking, STIR/SHAKEN verification, and carrier CNAP labels).

You can optionally add two **100% free (no credit card required)** personal API keys in **Settings** — both are stored **strictly locally on your device**:

### 1. Free Gemini API Key (`gemini-3.5-flash-lite`) — Contextual Call & Anti-Smishing SMS Analysis
1. Open [Google AI Studio](https://aistudio.google.com/app/apikey) and sign in with your Google account.
2. Click **"Create API key"** and create it in a new or existing project.
3. Copy the generated key (`AIzaSy...`) and paste it in **Settings → Gemini API Key** inside HyperShield.
4. **100% Free:** As long as you do not enable billing (*Set up billing*), Google AI Studio works on the free tier with no credit card. Powers both optional call screening (1.5s timeout) and the **Anti-Smishing SMS Shield**.

### 2. Free IPQualityScore API Key (1,000 free lookups/month) + 30-Day Local Room Cache
1. Open [IPQualityScore](https://www.ipqualityscore.com/create-account) and create a free account (no credit card required).
2. Copy your private API Key from the IPQualityScore dashboard (*Phone Number Validation API*).
3. Paste it in **Settings → IPQualityScore API Key** and tap **Test IPQS key** to verify it.
4. **Zero-Waste Cascade & 30-Day Cache:** Contacts, Whitelist, Blacklist, CNAP labels, Wangiri prefixes, and numbers already evaluated within the last **30 days** are decided locally with **0 API calls**. Only unknown uncached numbers query IPQualityScore (2.5-second timeout during real calls, 5-second timeout in the Simulator and manual checks), caching clean and fraudulent/VoIP results locally for 30 days.
5. **Important note for personal email accounts:** If you sign up with a personal email (such as Gmail) and start with `0` credits or see `"insufficient credits"` when testing your key, write to `support@ipqualityscore.com` (or use **Contact Us** in their portal) requesting activation of the **1,000 monthly credits** on the free plan.

---

## Minimal & Transparent Permissions

HyperShield requests only the bare minimum permissions required for silent call screening and optional shields:

| Permission | Purpose | Required? |
| :--- | :--- | :---: |
| `BIND_SCREENING_SERVICE` (`ROLE_CALL_SCREENING`) | Allows Android to delegate incoming call evaluation to HyperShield silently. | Yes |
| `READ_CONTACTS` | Strictly **read-only** lookup via `ContactsContract.PhoneLookup` so saved contacts are recognized as safe. Never writes or exports contacts. | Recommended |
| `POST_NOTIFICATIONS` | Displays non-intrusive alerts when a suspicious call or smishing SMS is detected. | Optional |
| `SYSTEM_ALERT_WINDOW` | Displays the live floating warning pill over incoming calls (including lock screen). | Optional |
| `RECEIVE_SMS` | Requested at runtime **only** if you enable the opt-in **Anti-Smishing SMS Shield** in Rules. Never reads past SMS history (`READ_SMS` is not declared). | Optional |
| `INTERNET` | Used solely when optional Gemini AI or IPQualityScore keys are configured. Not used in offline mode. | Optional |

> **What HyperShield NEVER requests:** No `CALL_PHONE`, no `WRITE_CONTACTS`, no `RECORD_AUDIO`, no `READ_CALL_LOG`, no `READ_SMS`, no Accessibility Service, and no foreground call-recording services.

---

## Architecture

```text
app/src/main/java/com/rachosol/hypershield/
├── HyperShieldApp.kt                 # Notification channels, DB & client initialization
├── MainActivity.kt                   # Adaptive 3-tab NavigationBar / NavigationRail host
├── ai/
│   ├── GeminiCallRiskClassifier.kt   # Optional Gemini AI (gemini-3.5-flash-lite, 1.5s timeout)
│   └── SmsSmishingAnalyzer.kt        # Local zero-cost SMS pre-filter + background Gemini JSON analyzer
├── data/
│   ├── local/                        # Room DB v2 (CallLog, SmartBlockRule, SpamReputation, PhoneReputationCache)
│   ├── network/                      # IpQualityScoreClient (1.2s strict timeout, E.164 normalization)
│   ├── preferences/                  # DataStore PrivacyPreferences (local-only API keys & toggles)
│   └── repository/                   # HyperShieldRepository & zero-waste screening cascade
├── service/
│   ├── HyperCallScreeningService.kt  # Official Android CallScreeningService
│   ├── CallerAlertOverlayService.kt  # Floating live alert pill over incoming calls
│   └── SmsSmishingReceiver.kt        # Opt-in Anti-Smishing SMS BroadcastReceiver
└── ui/
    ├── HyperShieldViewModel.kt       # Unidirectional state, SMS alerts filter & call simulator
    ├── components/                   # Reusable Material 3 cards & DeveloperCreditsFooterCard
    ├── screens/                      # FilteringScreen, RulesAndListsScreen, SettingsScreen
    └── theme/                        # Material 3 Color, Typography & HyperShieldTheme
```

---

## Build & Testing

```bash
# Clone repository
git clone https://github.com/rachosol/HyperShield.git
cd HyperShield

# Restore local debug keystore (required once after cloning)
tr -d '\n\r ' < debug.keystore.base64 | base64 --decode > debug.keystore

# Build debug APK
./gradlew :app:assembleDebug

# Run unit, Robolectric & lint checks
./gradlew :app:testDebugUnitTest :app:lintDebug

# Regenerate README screenshots with Roborazzi
./gradlew :app:recordRoborazziDebug --tests "com.rachosol.hypershield.ScreenshotGeneratorTest"
```

---

## Author & License

Developed by **Ramiro Choperena**
Repository: [https://github.com/rachosol/HyperShield](https://github.com/rachosol/HyperShield)
