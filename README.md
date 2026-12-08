# Bazeport Android TV Client

An unofficial, native Android TV client for local-network Bazeport IPTV/VOD servers (`https://bazeport.tv/`), built with Kotlin, Jetpack Compose, and AndroidX Media3 ExoPlayer.

> **Disclaimer:** This is an independent open-source project and is not affiliated with, endorsed by, or supported by Bazeport AS. No proprietary keys, credentials, or brand assets are included in this repository.

## Features

- **Native TV Navigation**: Left navigation rail and D-pad-first focus handling designed for Android TV remotes and game controllers.
- **Dynamic Sections**: Automatically adapts visible tabs to server settings (`disabledApps`), covering Home, Movies, Series, Sports Highlights, Video News, RSS Headlines, Podcasts, Information Portal, Search, Settings, and Live TV / Radio when enabled.
- **Media3 ExoPlayer Playback**:
  - Hardware-accelerated MPEG-DASH, HLS, MP4, and MP3 playback with highest-bitrate track selection.
  - Widevine DRM support for protected Movies and Series via the local Bazeport license endpoint.
  - Multi-language Audio Track and WebVTT Subtitle selection with remembered preferences.
  - Focusable timeline seekbar with adaptive scrubbing (`10s` -> `30s` -> `1m` -> `2m` steps while holding Left/Right).
  - Automatic Next Episode chaining for Series.
- **Local Continue Watching**: Persists playback progress per device and automatically clears completed items (>95% watched).

## Prerequisites

- JDK 17 or newer (Android Studio JBR works)
- Android SDK with platform `android-35` installed
- `adb` (Android SDK Platform-Tools) for sideloading
- Access to a local Bazeport server on your LAN

## Configuration

Copy `local.properties.example` to `local.properties` (excluded from git) and fill in your local values:

```properties
sdk.dir=/path/to/Android/Sdk
bazeport.aesKey=<32-character client login key>
# Optional: override server URL (defaults to https://bazeport.tv)
# bazeport.baseUrl=https://bazeport.tv
```

You can also supply `BAZEPORT_AES_KEY` and `BAZEPORT_BASE_URL` as environment variables instead of placing them in `local.properties`.

The 32-character client authentication key required by your local server is intentionally omitted from this repository and must be supplied locally before building.

## Building and Sideloading

Using the included Gradle wrapper:

**Linux / macOS**

```bash
./gradlew assembleDebug
```

**Windows (PowerShell)**

```powershell
.\gradlew.bat assembleDebug
```

The built APK is written to:

```text
app/build/outputs/apk/debug/app-debug.apk
```

To sideload onto an Android TV device over the network (with USB/Network Debugging enabled on the TV):

```bash
adb connect <TV_IP>:5555
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Tested Device and Compatibility

- **Verified hardware**: Nvidia Shield Android TV (2015, `foster_e`, Android 11 / API 30, `arm64-v8a`), including Widevine L1 hardware-accelerated decoding (`OMX.Nvidia.h264.decode.secure`).
- **General compatibility**: Pure Kotlin/AndroidX build targeting `minSdk = 26` (Android 8.0) through `compileSdk = 35`, compatible with any Android TV or Google TV device running Android 8.0+ (`arm64-v8a`, `armeabi-v7a`, `x86_64`).
- **TV-only manifest**: `app/src/main/AndroidManifest.xml` declares `<uses-feature android:name="android.software.leanback" android:required="true" />` and `<uses-feature android:name="android.hardware.touchscreen" android:required="false" />`. This restricts installation to Android TV / Leanback devices. If you want to sideload onto an Android tablet or phone, change `android.software.leanback` to `android:required="false"` before building (note that the UI is designed for landscape D-pad navigation).

## Limitations

- **Local network required**: Only works on a LAN where a Bazeport server is reachable.
- **No offline Movies or Series**: Bazeport's Widevine license server is typically configured for streaming-only licenses (rejecting `KEY_TYPE_OFFLINE`), so DRM-protected Movies and Series require an active connection to the server.
- **Widevine CDM required for VOD**: Devices without a functioning Widevine CDM cannot play DRM-protected Movies and Series (unencrypted Sports, News, and Podcasts still play).
- **Local-only Continue Watching**: Playback progress is stored locally in `SharedPreferences` (matching the web client) and does not sync across devices.
- **Live TV, Radio, and NetPVR**: Live TV and Radio screens are implemented and activate dynamically when enabled by server settings, but were not exercised against a live server where those modules are disabled.
- **Upstream API changes**: The app communicates with Bazeport's internal web REST endpoints (`/api/restng/...`), which may change in future server updates.
- **Debug signing**: Default builds produce a debug-signed APK. Configure your own local release keystore (excluded from git) before distributing release builds.

## License

Licensed under the [MIT License](LICENSE).
