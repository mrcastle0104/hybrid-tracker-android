# Hybrid Tracker — Native Android App

A full-fledged native Android app (**Kotlin + Jetpack Compose + Material 3 + Room DB**) built from [power-cardio-trainer.web.app](https://power-cardio-trainer.web.app/) (**14-Week Half Marathon & Hypertrophy**) with persistent multi-user accounts, custom regimen/plan creation, native background services, GPS tracking, and Android Health Connect sync.

## Features

### Full Web App Parity (`power-cardio-trainer.web.app`)
- **14-Week Half Marathon & Hypertrophy Flagship Plan** (`215.7 mi` across `41 runs`, Dec 14, 2026 – Sat Mar 20, 2027) with Runna-style splits, zero-calf/low-back-safe cable-ready strength routine, W6/W7/W8/W10/W12 mobility swaps, W13 optional light lower flush, and W14 Light Upper Flush + Race Day.
- **Daniels & Gilbert Earned-VDOT Pace Engine:** W8 5K Time Trial recalibrator dynamically scales W9–W14 paces with optional `≤12:05/mi` Easy Guardrail, Outdoor vs. Treadmill (`mph`) pace conversion, and `RPE` mode toggle.
- **W14 Race-Day Pace Band, Fueling & Gear Checklist:** Interactive `NEGATIVE SPLIT` (time-neutral `+12s` CTRL / `HMP` / KICK) vs `EVEN SPLITS` mile-by-mile pace band, 35-min Gel & Carb schedule with interpolated mile markers, and 8-item Pre-Race Gear Checklist.
- **`kg` Plate Calculator Modal:** Synced `lbs`/`kg` inputs, Bar/Pin Tare (`20kg`, `25kg Spec`, `15kg`, `0kg Pin`), `PER SIDE (×2)` + `2.5kg Collars` vs `SINGLE PIN (×1)`, color-coded greedy plate decomposition (`1.25 kg` step), and automatic `-15%` back-off plate breakdown.
- **Strength Tracking & Swaps:** 12 movement-pattern swap pools + custom exercises, automatic `-15%` back-off weight calculation (rounded to nearest `5 lbs`), W-1 previous-week ghost sets, and Add/Edit/Move/Delete/Restore sessions.
- **Coach & Data Analytics:** Runna-style VDOT race estimates (HM / 10K / 5K), tappable 14-week mileage load bar chart, pace zone tiles, running shoe mileage tracker (`REPLACE SOON` alert at ≥85%), 14-Week Bodyweight Trend chart (daily scatter + 7-day rolling avg + `TARGET -2.0/WK` rate), weekday + Sat/Sun weigh-ins, Weekly Readiness sliders, and copyable Weekly Coach Report.
- **Dark & Light Themes + UI Customization:** Exact dark (`#0b0f19`) and light (`#f1f5f9`) palettes, Transition Speed presets & sliders with live preview, and Quick-Edit global labels.

### Multi-User Memory, Google SSO, Custom Regimens & Native Android Upgrades
- **Google Single Sign-On (Android Credential Manager):** Tap **Continue with Google** in the profile switcher or Settings to sign in with any Google account on your phone. Automatically creates/switches to a Google-linked profile (with a `GOOGLE` badge) and auto-authenticates Firebase Firestore sync (`users/{uid}/hybridTracker/state`) if your Firebase config is set.
- **Multi-User Athlete Accounts (Room SQLite):** Create multiple isolated profiles (Google SSO or local offline with optional 4-digit PIN and custom avatar color). Each athlete has persistent local memory for their own regimens, logs, weigh-ins, shoes, and settings.
- **Custom Regimen / Plan Builder:** Create personalized 4–24 week training regimens (Half Marathon Hybrid, 10K Hybrid, 5K Speed, or Strength-First Hybrid) with custom race targets, start dates, base VDOT, and bodyweight goals, and switch regimens anytime.
- **Background Rest Timer Foreground Service:** Persistent live countdown notification with `-15s`, `+15s`, and `Skip` actions, plus a 3-pulse 880 Hz audio chime and haptic pulse waveform on completion — even with the screen off.
- **Live GPS Run Tracker Foreground Service:** Records live GPS coordinates, Haversine distance, pace, and elevation gain, draws the live route map on Canvas, and saves directly into the day's Post-Run Log with a route preview.
- **Android Health Connect Sync:** Two-way sync for morning weigh-ins (`WeightRecord`) and running workouts (`ExerciseSessionRecord`, `DistanceRecord`, `HeartRateRecord`).
- **Intervals.icu Run Sync:** Pulls running activities from `https://intervals.icu/api/v1/athlete/0/activities` via Personal API Key into scheduled Post-Run Logs and Extra Run cards.
- **JSON Backup & Restore (Android SAF):** Export/import JSON files or copy/paste JSON — 100% compatible with `power-cardio-trainer.web.app` `hybrid_tracker_v14_state` backups.
- **Optional Firebase Cloud Sync:** Offline-first Firestore sync at `users/{uid}/hybridTracker/state` with `lastModified` Timestamp Overwrite Guard.

## Google Single Sign-On (SSO) Setup

1. Open your Google Cloud Console (**APIs & Services → Credentials**) or Firebase Console (**Project Settings → Your apps → Add Android app**).
2. Register an **Android OAuth 2.0 Client** with:
   - **Package name:** `com.hybridtracker.app`
   - **Debug APK SHA-1:** `6E:19:A6:8A:02:EC:81:8A:8B:2C:AF:32:DA:07:1D:73:90:12:43:F8` *(also viewable & 1-tap copyable inside the app under **Accounts → Google SSO Setup** for any build)*
3. Copy your **Web application OAuth 2.0 Client ID** (`*.apps.googleusercontent.com`) and paste it into **Accounts → Google SSO Setup → Google Web OAuth Client ID** (or set `GOOGLE_WEB_CLIENT_ID=...` in `local.properties` when building from source).

## Building from Source

```bash
./gradlew testDebugUnitTest assembleDebug
```

The debug APK is output at `app/build/outputs/apk/debug/app-debug.apk`.
