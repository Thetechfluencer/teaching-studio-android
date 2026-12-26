# Test report v1.0 (26 Dec 2026)
Passed in build environment:
- javac compile against Android 35, d8 dex, zipalign, apksigner verify v2+v3 true.
- APK badging: com.praise.teachingstudio v1.0, minSdk 26, targetSdk 35, permissions RECORD_AUDIO/POST_NOTIFICATIONS/FOREGROUND_SERVICE(_MEDIA_PROJECTION).
- Dex contains MainActivity, BoardView, RecordingService.
- Expression engine unit checks: 2x+1 at x=3 → 7; x^2 at -4 → 16; sin(pi/2) → 1; sqrt(144)+3^2 → 21.
Not performed (no physical device here): install/open on Galaxy A07, Deco 640 stroke/pressure/tilt/buttons, Google Meet share, MediaProjection recording playback, large PDF performance, long-session battery. These require Praise's phone test; do not mark passed until then.
