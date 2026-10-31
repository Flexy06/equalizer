# Equalizer

A fast, modern system equalizer for Android (Kotlin + Jetpack Compose, Material 3). ~1 MB release APK, no third-party libraries beyond AndroidX.

## Features
- **Band equalizer** – uses the device's real bands, live response curve, tap/drag vertical sliders
- **Bass boost**, **Loudness booster** (extra gain up to +12 dB, separate from volume) and **Virtualizer** sliders
- **Media volume** slider, kept in sync with hardware volume keys
- 13 built-in **presets** (resampled to your device's bands) plus **save / delete your own**
- Master on/off switch, reset
- **Light, Dark or System** theme
- Works as the system equalizer: music players that open an audio-effect session are attached automatically
- Foreground service keeps effects alive; settings persist

## Build
Requires JDK 17 and the Android SDK (platform 35).
```bash
./gradlew assembleDebug      # app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleRelease
```

## Notes
Effects are applied to the global output mix and to player sessions. Some manufacturers ignore global-mix effects or limit which effects exist; the UI greys out controls the device doesn't support. Test on a real device (emulators have no effect hardware).
