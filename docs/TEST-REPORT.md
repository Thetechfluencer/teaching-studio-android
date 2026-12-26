# Test report v1.0 (26 Dec 2026)
Passed in build environment:
- javac compile against Android 35, d8 dex, zipalign, apksigner verify v2+v3 true.
- APK badging: com.praise.teachingstudio v1.0, minSdk 26, targetSdk 35, permissions RECORD_AUDIO/POST_NOTIFICATIONS/FOREGROUND_SERVICE(_MEDIA_PROJECTION).
- Dex contains MainActivity, BoardView, RecordingService.
- Expression engine unit checks: 2x+1 at x=3 → 7; x^2 at -4 → 16; sin(pi/2) → 1; sqrt(144)+3^2 → 21.
Not performed (no physical device here): install/open on Galaxy A07, Deco 640 stroke/pressure/tilt/buttons, Google Meet share, MediaProjection recording playback, large PDF performance, long-session battery. These require Praise's phone test; do not mark passed until then.

# Test report v1.1 (26 Dec 2026)
Fix for Praise screenshot: top toolbar overlapped status bar, bottom toolbar overlapped nav/gesture bar, Eraser scrolled off-screen, dark labels.
- Layout rebuilt as vertical column (top bar / title+page / status / board / secondary scroll row / fixed primary bar) with window-inset padding incl. display cutout; nothing overlays board or system bars.
- Primary bar fixed, equal-weight, never scrolls: Pen, Eraser, Colour, Undo, Redo, More (52dp targets, 13sp bold). Selected tool teal; Colour button filled with current colour, contrast text.
- Layout math checked 360x800dp portrait (primary slot ~54dp, board ~536dp after insets), 800x360dp landscape (secondary auto-hidden, board ~148dp+), 320dp small portrait; portrait/landscape proportion mocks visually inspected, no overlap/clipping.
- Build: javac/d8/zipalign/apksigner verify v2+v3 true; badging com.praise.teachingstudio versionCode 2 versionName 1.1; signer certificate SHA-256 identical to v1.0 (installs over v1.0, lessons kept).
- Not performed: no emulator/physical device here; Galaxy A07 install/open + Deco 640 stroke remains Praise phone check, final proof.

# Test report v1.2 (26 Dec 2026)
- javac compile against Android 35, d8, zipalign, apksigner verify v2+v3 true; badging com.praise.teachingstudio versionCode 3 versionName 1.2, minSdk 26, targetSdk 35.
- Signer certificate SHA-256 identical to v1.1/v1.0 (installs over, lessons kept).
- releases/Teaching-Studio-Android-v1.2.apk.b64 decodes to APK with SHA-256 matching releases/SHA256SUMS and version.json.
- Lesson format TS2 (adds student) still parses TS1 lessons from v1.0/v1.1.
- Not performed (no physical device here): Galaxy A07 install/open, Deco 640 stroke/buttons, timer sound/vibration, voice note record/play, WhatsApp send, Meet share, recording playback, auto-update install prompt. Praise phone check is final proof.
