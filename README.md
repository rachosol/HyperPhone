<div align="center">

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
- **Live Protection Status & KPIs:** Instant visibility into active `ROLE_CALL_SCREENING` status alongside Blocked, Suspicious, and Allowed counters.
- **Grouped Call History:** Incoming screened numbers are grouped by phone number and ordered by most recent attempt (`MAX(timestamp) DESC`), showing an attempt-count badge and a full chronological detail sheet per number.
- **Interactive Call Simulator:** Test any phone number, CNAP label, or STIR/SHAKEN verification status directly in-app. Displays the verdict, triggered rule, and AI/local reasoning inline and persists the result to the Filtering history.
- **Outgoing Calls Ignored:** `DIRECTION_OUTGOING` calls are always excluded from screening.

### 2. Rules & Lists
- **Blacklist & Whitelist:** Block repeat spammers or permanently trust important numbers with one tap.
- **Smart Blocking Toggles:** Block hidden/private numbers, international numbers, unknown callers (not in your contacts), and STIR/SHAKEN failed spoofing attempts.
- **Quiet Hours:** Silence unknown callers automatically during configurable sleep/focus schedules.
- **Custom Prefix Rules:** Create wildcard rules (e.g., `+34 902*`, `800*`) with Allow, Warn, or Block actions.

### 3. Settings & HyperOS Optimization
- **One-Tap `ROLE_CALL_SCREENING` Activation:** Request Android's native Caller ID & Spam role cleanly.
- **Optional Gemini AI & Offline Mode:** Toggle AI screening or run completely offline with zero network calls.
- **Xiaomi HyperOS Quick Guide:** Direct shortcuts to Autostart and Battery Saver exclusions so HyperOS keeps `CallScreeningService` responsive in the background.
- **10 Languages Supported:** English, Spanish, Portuguese, French, German, Italian, Simplified Chinese, Japanese, Korean, and Russian.

---

## 🤖 Optional AI Analysis (Free Gemini API Key)

By default, **HyperShield** works **100% offline and free** using its local intelligent rule engine (custom prefixes, Blacklist/Whitelist, hidden/international blocking, STIR/SHAKEN verification, and commercial CNAP keywords).

If you want to optionally enhance contextual spam detection with Gemini AI, you can configure your own free personal key in 3 quick steps:

1. Open [Google AI Studio](https://aistudio.google.com/app/apikey) and sign in with your Google account.
2. Click **"Create API key"** and create it in a new or existing project.
3. Copy the generated key (`AIzaSy...`) and paste it in **Settings → Gemini API Key** inside HyperShield.

> **100% Free & Private:** As long as you do not enable billing (*Set up billing*), Google AI Studio works on the free tier with no credit card required. Your API key is stored **strictly locally on your device** and is never shared with any third party.

---

## Minimal & Transparent Permissions

HyperShield requests only the bare minimum permissions required for silent call screening:

| Permission | Purpose | Required? |
| :--- | :--- | :---: |
| `BIND_SCREENING_SERVICE` (`ROLE_CALL_SCREENING`) | Allows Android to delegate incoming call evaluation to HyperShield silently. | Yes |
| `READ_CONTACTS` | Strictly **read-only** lookup via `ContactsContract.PhoneLookup` so saved contacts are recognized as safe. Never writes or exports contacts. | Recommended |
| `POST_NOTIFICATIONS` | Displays non-intrusive alerts when a suspicious or blocked call is intercepted. | Optional |
| `INTERNET` | Used solely when optional Gemini AI screening is enabled. Not used in offline mode. | Optional |

> **What HyperShield NEVER requests:** No `CALL_PHONE`, no `WRITE_CONTACTS`, no `RECORD_AUDIO`, no `READ_CALL_LOG`, no Accessibility Service, and no foreground call-recording services.

---

## Architecture

```text
app/src/main/java/com/rachosol/hypershield/
├── HyperShieldApp.kt                 # Notification channel setup & app initialization
├── MainActivity.kt                   # Adaptive 3-tab NavigationBar / NavigationRail host
├── ai/
│   ├── AppCheckConfig.kt             # Firebase App Check integration
│   └── GeminiCallRiskClassifier.kt   # Optional Gemini AI (1.5s timeout + offline fallback)
├── data/
│   ├── local/                        # Room DB (CallLogEntity, SmartBlockRuleEntity, SpamReputationEntity)
│   ├── preferences/                  # DataStore PrivacyPreferences
│   └── repository/                   # HyperShieldRepository & 8-step screening pipeline
├── service/
│   └── HyperCallScreeningService.kt  # Official Android CallScreeningService
└── ui/
    ├── HyperShieldViewModel.kt       # Unidirectional state & simulator execution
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
