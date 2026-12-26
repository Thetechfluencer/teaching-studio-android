# Smart Video Studio (Android)

One app for Praise's teaching videos: **Record Screen → Edit → Compress → Share**.
Native Java, no WebView, no account, no subscription, everything on-device.
Package `com.praise.smartvideo`, minSdk 26, targetSdk 35.

## Install
Download `Smart-Video-Studio-Android-v1.0.apk`, tap it, allow install if Android asks.
Videos save to **Movies/SmartVideoStudio** and appear in Gallery.

## What's inside
- **Recorder:** MediaProjection with Android consent every session, foreground notification
  with Pause/Stop, Teaching Board 720p / 1080p / 480p / Native presets, 24/30/60 fps,
  microphone or no audio, countdown, auto-stop timer, optional floating Pause/Stop button,
  live timer + size estimate, storage warning. Smart bitrate keeps board writing crisp
  without huge files.
- **Editor:** preview with scrubbing, trim, split at playhead, delete segments, join another
  video, speed 0.5–2×, rotate, flip, crop, aspect presets (16:9, 9:16, 1:1, 4:5, letterboxed),
  mute, burned-in title text, undo/redo, draft resume, YouTube/WhatsApp/General export presets.
- **Compressor:** analysis (duration, size, resolution, codec, fps, bitrate), Smart / High /
  Balanced / Smaller / Custom target-size presets, keep-or-downscale resolution, H.264 or
  HEVC where the phone supports it, audio copied without re-encoding, batch queue, progress +
  cancel, before/after sizes with % saved. Original is never overwritten.
- **Library:** thumbnails, search, filter (Recordings/Edited/Compressed/Imported), sort,
  preview/edit/compress/share/rename/delete.
- **Updates:** checks GitHub `smart-video-studio/releases/version.json`, downloads the APK
  (base64), verifies SHA-256, then Android asks you to confirm install. Videos are untouched.

## Compression truth
Lossy compression removes information. Smart mode targets a much smaller file that still
looks excellent for teaching boards — often 50%+ smaller when the source allows — but no app
can guarantee identical quality at half size for every video. Estimates are labelled estimates;
compare the result before deleting any original.

## Build
`./build.sh` (JDK 17 + Android SDK build-tools 35 in `~/workspace/android-tools`).
Signing key `smart-video.keystore` + `.keystore-pass` stay local only — never commit them;
future versions must use the same key so updates install over v1.0 keeping data.

## Tests
`tests/run-tests.sh` — estimator maths (bitrate, size estimate, target round-trip, scaling).
Real-device proof (Galaxy A07 record/edit/compress) is the final check; see docs/TEST-REPORT.md.
