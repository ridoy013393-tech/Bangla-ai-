# Jarvis Voice Assistant (Android)

Native Kotlin + Jetpack Compose bilingual (**বাংলা / English**) AI voice assistant powered by **Gemini Live WebSocket (BYOK)**, offline **Vosk wake word**, **Accessibility screen automation**, **vision & coordinate control**, **smart call/chat auto-reply**, **time-windowed schedules**, **personal memory**, **exact voice reminders**, **If–Then device triggers**, **floating orb bubble**, and **free live weather/prayer/search tools**.

## Build APK & Seamless In-Place Auto-Update (No Uninstall Needed!)

1. Push this repository to GitHub (`main` or `master` branch).
2. Open the **Actions** tab → **Build Jarvis APK**.
3. Every build **automatically increments `versionCode` & `versionName`** (`v1.0.<run_number>`) and reuses a **persistent signing keystore** (cached automatically, or permanent via optional GitHub Secret `DEBUG_KEYSTORE_BASE64`).
4. GitHub Actions automatically publishes a **GitHub Release** with `Jarvis-debug.apk`.
5. Inside **Jarvis → Settings → App Updates**, enter your `username/repo` once and tap **Check for Update** to download and install right over your existing app — **all data, API key, memory, and settings stay intact.**

Or build locally with JDK 17:

```bash
./gradlew :app:assembleDebug :app:testDebugUnitTest
```

## Security Notes

- **No API keys are hardcoded or bundled.** Users enter their own Gemini API key inside **Settings → API Key** (stored only in Android `EncryptedSharedPreferences`).
- `.gitignore` excludes `*.apk`, `*.jks`, `*.keystore`, `debug.keystore`, `.env`, and `local.properties`.
- Banking, wallet, authenticator, password manager apps, and OTP SMS messages are strictly blocked/skipped.

## First-Run Setup on Android

1. Install `Jarvis-debug.apk` (allow unknown sources).
2. Open **Jarvis** → **Settings → API Key** → paste your Gemini API key and tap **Save**.
3. Allow Microphone, Notifications, and Battery Exemption so wake word stays active.
4. Enable **Phone Control** (Accessibility): on Android 13+, open *App Info → ⋯ menu → Allow restricted settings* first if greyed out.
5. Enable **Notification Access** for smart auto-reply, Busy Mode calls, VIP bypass, and voice announcements.
6. Grant optional permissions in **Settings → System Permissions** (Call Log, Read SMS, Camera, Location, Overlay Bubble, Usage Access) as needed.
7. Say **"Hey Jarvis"** or tap the orb!

## Key Capabilities

- **Voice & Screen Control:** Autonomous multi-step execution, Bengali app aliases (টিকটক, ইমু, গ্যালারি, ইউটিউব…), `take_screenshot`, `tap_coordinates` / `swipe_coordinates`, keyboard & global screen actions.
- **Vision & Wallpaper:** One-tap **Camera Vision** (live photo Q&A / text reading) and zero-permission **Photo Picker Wallpaper**.
- **Calls & Smart Auto-Reply:** WhatsApp, WA Business, Messenger, Telegram, imo, and SMS AI replies; Busy Mode call handling; **time-window schedules** (e.g., 08:00–13:00); **VIP & double-call emergency bypass**; **voice caller announcer**; 8-hour digest summary.
- **Brain & Pro Tools:** Persistent **personal memory**, exact **voice reminders** (AlarmManager + TTS), **If–Then device triggers** (charger, low battery, headset), live **device diagnostics** (battery, temp, RAM, storage, network), app usage screen time, call log & safe SMS reader, **floating orb bubble**, plus live **weather**, **prayer times**, and **web search**.
