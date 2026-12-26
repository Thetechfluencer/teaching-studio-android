# Test report — v1.0
Run in build environment (no emulator/device available):
- Estimator unit tests: 11 passed, 0 failed (tests/run-tests.sh).
- Full compile + d8 + zipalign + apksigner v2/v3 verify: see build output.
- Update feed: version.json + APK base64 SHA-256 verified after GitHub push.
Not run here (needs Galaxy A07): MediaProjection consent + record/pause/resume/stop,
floating button, edit export playback, compress quality check on real lesson (small writing),
HEVC availability, WhatsApp share of compressed file.
Acceptance checklist for Praise: record 2-min board lesson with voice → play it → trim +
title + export → compress a big video with Smart → compare writing zoomed → share to WhatsApp.
