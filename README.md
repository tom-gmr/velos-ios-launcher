# Velos Dark — iOS 18 Dark Android Launcher

A lightweight native Android launcher (`minSdk 26` / Android 8.0+, `targetSdk 35` / Android 15) that transforms your phone's **home screen, app logos, dock, App Library drawer, search, and clock/battery widgets** into an **iOS 18 Dark Mode** aesthetic.

## Features
- **Automatic iOS 18 Dark Icon Converter** (`IconEngine`):
  - Masks **every installed app icon** into an iOS squircle with obsidian dark backing and specular edge rim.
  - Live switchable modes inside **Theme Studio**:
    1. **iOS Dark** (vibrant logo inside dark obsidian squircle)
    2. **Tinted** (iOS 18 monochrome tint in Silver, Ice Blue, Emerald, Amber, Coral, or Rose)
    3. **OLED Pure** (ultra-minimal pure black tile)
- **iOS 18 Home Screen & Dock**:
  - Side-by-side **Clock & Date Widget** (3 styles: *iOS*, *Thin*, *Bold*) and live **Battery Ring Widget**.
  - 4-column squircle app grid with toggleable labels (turn off for iOS 18 Large Icons!).
  - Frosted obsidian 4-app **iOS Dock** (long-press any app to pin/unpin, hide, or view App Info).
- **iOS App Library Drawer**: Swipe **UP** (or tap **App Library**) to browse auto-categorized folders (*Social*, *Study & Work*, *Media*, *Utilities*, *Games*, *Other*) or search A–Z.
- **iOS Spotlight Search**: Swipe **DOWN** (or tap **Search**) for instant app filtering + quick web search.
- **Dark Wallpaper Presets**: *Pure OLED Black*, *Midnight*, *Charcoal*, *Forest*.

## Install on Your Android Phone
1. Download **`VelosDark-iOS18-Launcher.apk`** from the GitHub **Releases** tab.
2. Tap the downloaded APK → allow **Install unknown apps** if prompted → tap **Install**.
3. Open **Velos Dark** → tap **Theme** → **Set as Default Home App** (or Android **Settings → Apps → Default apps → Home app → Velos Dark**).

> **Note:** Android allows launchers to transform your home screen, app icons, dock, widgets, and app drawer without root. It cannot change the internal buttons or screens inside third-party apps (like WhatsApp or Instagram).

## Build from Source
```bash
./build.sh
```
Requires OpenJDK 11+ and Android SDK 35 (`aapt2`, `d8`, `zipalign`, `apksigner`).
