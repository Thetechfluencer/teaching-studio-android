# Limitations (honest, v1.0)
- Internal/device audio (other apps' sound) is not captured: Android restricts it and many
  apps block it. Microphone or no audio only. Call student voices are heard only via speaker.
- Touch indicators rely on Android's own developer setting; the app cannot toggle it.
- Floating Pause/Stop button needs "display over other apps" permission and will appear in
  the recording while visible.
- Editor: single video track + joined clips; no transitions, stickers, waveform, volume/fade
  automation or separate music track in v1.0. Speed change scales audio timestamps (pitch
  shifts at extreme speeds); mute is offered.
- Compressor audio is copied as-is (no re-encode) unless muted; very unusual audio codecs
  may fail export — the original stays safe and the error is shown.
- HEVC only where the phone has a hardware encoder; H.264 is the compatible default. No AV1.
- No emulator/device was available in the build environment: compile, signing, estimator
  tests and update-feed checks were verified here; Galaxy A07 recording/encoding is final proof.
- Kotlin/Compose/Media3/FFmpeg were not used: the offline toolchain has no dependency access,
  so v1.0 is native Java + MediaCodec/MediaMuxer/OpenGL ES, consistent with Praise's other apps.
