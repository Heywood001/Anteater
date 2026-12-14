# Anteater for Android

Paste a video link (or share one from another app) and Anteater downloads it
on the phone itself, using yt-dlp and ffmpeg bundled through
[youtubedl-android](https://github.com/yausername/youtubedl-android).
No server is needed. Files land in **Downloads/Anteater**.

## Build

GitHub builds the app on every push that touches `android/`
(see `.github/workflows/android.yml`). Download the `anteater-apk` artifact
from the Actions run:

- `anteater-arm64.apk` for most phones
- `anteater-armv7.apk` for older 32-bit phones

To build locally you need the Android SDK (platform 34) and Gradle 8.9+:

    cd android
    gradle assembleDebug

Only download videos you have the right to save.
