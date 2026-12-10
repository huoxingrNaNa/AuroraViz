# Aurora Viz

[简体中文](README.md) | English

[![release](https://img.shields.io/github/v/release/huoxingrNaNa/AuroraViz?label=release&color=orange)](https://github.com/huoxingrNaNa/AuroraViz/releases/latest)
[![docs](https://img.shields.io/badge/docs-GitHub%20Pages-2ea44f)](https://huoxingrnana.github.io/AuroraViz/)
[![license](https://img.shields.io/github/license/huoxingrNaNa/AuroraViz?label=license&color=orange)](https://github.com/huoxingrNaNa/AuroraViz/blob/main/LICENSE)

A native Android audio visualizer with **two render targets**: a floating overlay on top of other apps, and an in-app preview. Pure Java, drawn with Canvas — no third-party graphics engine, no network permission, no ads or analytics.

**Latest:** v8.10.13 (versionCode 229) · Android 8.0+ · ~163 KB · MIT

[Download the latest APK](https://github.com/huoxingrNaNa/AuroraViz/releases/latest) · [Report an issue](https://github.com/huoxingrNaNa/AuroraViz/issues)

<img src="docs/screenshot.jpg" width="340" alt="Aurora Viz screenshot">

---

## What it does

Aurora Viz reads audio from the microphone or from Android's system audio capture, analyzes it in real time, and draws the result either inside the app or in a small always-on-top overlay. It was built for people who want a visualizer while music is playing in another app, without leaving the app they are already using.

The UI is currently **Simplified Chinese only**. See [English UI / feedback](#english-ui--feedback) if that matters to you.

## Features

### Visual styles

| Feature | Details |
|---|---|
| **6 modes** | Bars with a dB axis · oscilloscope with zero-line grid · 96-bar radial · triple-layer radial waveform · 64-point particle cloud · 56-petal polar disc |
| **Palettes** | 6 built-in (Neon / Silver / Rainbow / Ocean / Sunset / Minimal) plus a fully custom palette |
| **Custom color** | HSV picker, hue bar, and a three-stop gradient (start / middle / end) with live preview |
| **Peak behavior** | 500 ms hold + 750 ms fade, time-driven so it does not depend on frame rate or sensitivity |
| **Peak styles** | Glowing particles / thin line / off |
| **Idle animation** | Four-layer sine synthesis with breathing, optional |
| **Full-screen preview** | Hides system bars, supports landscape, keeps the screen awake, temporarily hides the overlay and restores its position afterwards |

### Audio

| Feature | Details |
|---|---|
| **Microphone** | `AudioRecord` + 2048-point Hann-window FFT, 48 logarithmic bands from 40–16000 Hz, 192-point waveform |
| **System audio** | `AudioPlaybackCapture` on Android 10+; Android 14+ lets you choose the entire screen or a single app |
| **Smoothing** | Fast attack / slow release (0.75 / 0.87) with a thread-private buffer |
| **Beat detection** | Low-band energy above 1.25× a moving average, with a 180 ms minimum interval |

### Floating overlay

- Drag to move, with position memory and on-screen clamping
- Double-tap to switch modes
- Pinch to resize (160–660 dp)
- Long-press to hide without stopping capture
- Opacity from 25% to 100%
- Transparent background mode: only the visualizer, no card behind it
- Close button hides the overlay but keeps listening
- Can run independently of the in-app preview

### Video export

- Import a local audio file: mp3 / wav / flac / m4a / ogg
- Or record the current listening source without importing a file
- Duration: 15 / 30 / 60 seconds or the whole track (capped at 600 seconds)
- Output: 720p or 1080p, 30 / 50 / 60 fps, 8 / 12 / 20 Mbps H.264, with AAC-LC audio
- Saved to `Movies/AuroraViz/aurora_yyyyMMdd_HHmmss.mp4` and visible in the gallery
- The export screen states whether the result contains an audio track; it will not silently produce a mute video

### Extras

- Ongoing notification with the current track, plus Android 16 live-update notification support where the OEM implements it
- Up to 20 local presets (mode + palette + sensitivity + smoothing + stereo + peak + frame rate)
- Optional **Shizuku** integration for one-tap permission setup and foreground-app detection
- Real-time diagnostics line: frames, level, silence duration

## Install

1. Download the latest `AuroraViz-*.apk` from [Releases](https://github.com/huoxingrNaNa/AuroraViz/releases/latest).
2. Allow installation from unknown sources for your browser/file manager.
3. Open the app and grant the permissions you want to use:
   - **Microphone** for mic input
   - **Display over other apps** for the floating overlay
   - **Notifications** for the ongoing media card (Android 13+)
   - **Notification access** to read the current media session (song title / playback state)
4. For system audio, start listening and accept Android's screen/audio capture dialog.

No root is required for normal use. Shizuku is optional: it automates permission setup and helps detect the foreground app for auto-hide behavior; everything still works without it.

## Permissions

| Permission | Why |
|---|---|
| `RECORD_AUDIO` | Microphone input and audio playback capture |
| `SYSTEM_ALERT_WINDOW` | Floating overlay |
| `FOREGROUND_SERVICE` + `MICROPHONE` / `MEDIA_PROJECTION` | Keep capture running |
| `POST_NOTIFICATIONS` | Ongoing media card on Android 13+ |
| `WAKE_LOCK` | Keep capture alive with the screen off |
| `moe.shizuku.manager.permission.API_V23` | Optional one-tap permission setup; also foreground-app detection for auto-hide |

With Shizuku, the app runs the equivalent of:

```sh
appops set <pkg> SYSTEM_ALERT_WINDOW allow
pm grant <pkg> android.permission.RECORD_AUDIO
pm grant <pkg> android.permission.POST_NOTIFICATIONS
cmd notification allow_listener <pkg>/<pkg>.MediaWatcherService
```

After granting, the app re-checks the system state and tells you where to go manually if something did not stick.

## Known limitations

**System audio capture cannot record apps that opt out.** If the target app declares `android:allowAudioPlaybackCapture="false"` (some music apps do), Android emits no audio frames. The UI will show `0 frames` and a hint. This is a platform-level restriction; Shizuku, adb, or reinstalling will not bypass it. Root + `REMOTE_SUBMIX` would be required.

How to tell the two cases apart:

| Diagnostics | Meaning |
|---|---|
| `0 frames · level -∞ dB` | The target app forbids capture |
| `669 frames · level -15 dB · silence 0.0 s` | Capture is working |

**Video export needs an audible source.** If the listening source is blocked as above, the exported file will contain video only; the export screen will say so.

**Other limitations**

- The UI is Simplified Chinese only for now.
- Android 16 live-notification support depends on the OEM; tested on ColorOS.
- Tested mainly on a OnePlus PLQ110 running ColorOS V16 (Android 16). Other ROMs may behave differently.
- No iOS, desktop, or web version.

## Compatibility

| Item | Requirement |
|---|---|
| Minimum | Android 8.0 (API 26) |
| Compile / target | compileSdk 36 · targetSdk 36 |
| Live notification card | Android 16 (API 36)+ with OEM support |
| Tested on | OnePlus PLQ110 · ColorOS V16.0.0 (Android 16) |

## Build from source

Requirements: JDK 17, Android SDK Platform 36 with matching Build-Tools, Gradle 8.9 (wrapper included).

```bash
git clone https://github.com/huoxingrNaNa/AuroraViz.git
cd AuroraViz
./gradlew :app:assembleDebug
# Output: app/build/outputs/apk/debug/app-debug.apk
```

Install with adb:

```bash
adb push app/build/outputs/apk/debug/app-debug.apk /data/local/tmp/av.apk
adb shell pm install -r /data/local/tmp/av.apk
```

Notes:

- The Gradle wrapper points to a Tencent mirror. If it is slow or blocked from your network, change `distributionUrl` in `gradle/wrapper/gradle-wrapper.properties` to `https://services.gradle.org/distributions/gradle-8.9-bin.zip`.
- Release builds use a private signing key configured in `local.properties`. Without those entries the build falls back to the debug key, so a clone still builds.
- On some devices, installing directly from `/sdcard` fails because of the FUSE context. Pushing to `/data/local/tmp` first avoids that.

## English UI / feedback

The app UI is Simplified Chinese only at the moment. I did not want to ship a half-translated interface, and localisation is a maintenance commitment rather than a one-off translation.

If you would actually use Aurora Viz in English, please open an issue titled **“English UI”** or add a 👍 to an existing one:

[Open an English UI / feedback issue](https://github.com/huoxingrNaNa/AuroraViz/issues/new?title=English%20UI)

Real feedback will decide whether an English UI is worth doing. Bug reports and ROM compatibility reports are welcome in any language.

## Privacy and license

- The app does **not** request the `INTERNET` permission.
- No analytics, no ads, no account, no uploads.
- Audio analysis and rendering happen entirely on the device.
- Exported videos are written to `Movies/AuroraViz`.
- Licensed under the MIT License; see [LICENSE](LICENSE).
- Uses the [Shizuku API](https://github.com/RikkaApps/Shizuku-API) (Apache-2.0). Shizuku is an independent project and does not endorse this app.

---

[简体中文 README](README.md) · [Releases](https://github.com/huoxingrNaNa/AuroraViz/releases) · [Issues](https://github.com/huoxingrNaNa/AuroraViz/issues)