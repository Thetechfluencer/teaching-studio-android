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

# Test report v2.0 (26 Dec 2026)
Automated JVM tests (`./tests/run-tests.sh`, pure-logic classes + graphics stubs): **68 passed, 0 failed**.
- Expression parser: implicit multiplication, powers, sin/sind, factorial, modulo, scientific notation (1.5e3 vs 2e), DEG/RAD modes, invalid input.
- Periodic table: exactly 118 elements, spot checks (Fe=26, Og=118, Ar Ca), formula search, library/bank sizes.
- Chemistry: formula parsing incl. brackets/hydrates/charges, molar masses, empirical formula, balancer verified on 6 equations (incl. KMnO4+HCl) with exact expected output, unbalanceable equation rejected, subscript formatting.
- Graph analysis: roots of x²−5x+6, intersections x² vs 2x, turning point, asymptote not reported as root, tangent.
- Shape recognition: line/circle/rectangle/triangle recognised; random scribble rejected.
- Serialization: TS3 roundtrip (group/flip/border/caption/crop/bookmark/rotation/page name/stroke points), hand-built TS2 (v1.2) and TS1 (v1.0) fixtures parse, garbage rejected, unknown trailing OBJ tokens ignored.
- Update: version comparison, version.json field parsing, SHA-256 known vector.
- Question import: JSON, quoted CSV, structured text blocks; custom-question serialize roundtrip incl. favourite.
- PDF text extraction on synthetic content stream.
- Layout math: 320dp/360dp portrait primary-bar slot ≥48dp; 800dp portrait board ≥500dp after chrome; 360dp landscape board ≥180dp with secondary row auto-hidden. (Arithmetic checks, not emulator screenshots — no emulator/device in this environment.)
Build: javac (Android 35) → d8 → zipalign → apksigner verify v2+v3 true; badging com.praise.teachingstudio versionCode 4 versionName 2.0, minSdk 26, targetSdk 35; signer certificate SHA-256 identical to v1.2/v1.1/v1.0 (installs over, lessons kept); APK 143,957 bytes.
Not performed (no physical device here): Galaxy A07 install/open, Deco 640 connection/stroke/pressure/tilt/buttons/hover/calibration, palm rejection feel, Meet screen share, recording playback, voice-note playback, WhatsApp send, large-PDF performance, long-session battery. Praise phone check is final proof — do not mark hardware features passed until then.

## Device acceptance checklist (Praise, Galaxy A07 + Deco 640)
A. Installation: [ ] v2.0 installs over v1.2  [ ] lessons intact  [ ] package unchanged  [ ] opens without crash
B. Interface: [ ] no status/nav overlap  [ ] Pen/Eraser/Colour/Undo/Redo/More visible  [ ] portrait + landscape  [ ] no clipped text
C. Deco 640: [ ] OTG connects  [ ] stylus detected (Diagnostics)  [ ] writing  [ ] erasing (stroke+pixel)  [ ] pressure values change  [ ] tilt reported  [ ] buttons reported/configured  [ ] calibration  [ ] disconnect handled
D. Teaching: [ ] new lesson/autosave  [ ] pages/bookmarks/thumbnails  [ ] formula insert  [ ] multi-graph + analysis  [ ] diagrams  [ ] periodic table search  [ ] balancer  [ ] question insert + solution page  [ ] PDF annotate/search/export selected  [ ] slides
E. Recording/comms: [ ] record start/stop, MP4 plays, mic audible  [ ] voice note record/play/rename/export  [ ] WhatsApp export  [ ] Meet share + return without crash
F. Data safety: [ ] old TS1/TS2 lessons open  [ ] new lesson saves/reopens  [ ] backup import  [ ] update preserves lessons
G. Performance: [ ] long handwriting responsive  [ ] large PDF safe  [ ] no critical crashes

## v2.1 verification (26 Dec 2026)
- Unit tests: 79 passed, 0 failed (`./tests/run-tests.sh`), including 11 new StudioTools checks.
- Build: compile/d8/zipalign clean; apksigner v2+v3 verified; badging versionCode 5 / versionName 2.1, minSdk 26, targetSdk 35.
- Signer certificate SHA-256 identical to v2.0, so v2.1 installs over v2.0 keeping lessons.
- APK SHA-256 recorded in `releases/SHA256SUMS` and `releases/version.json`; base64 release file decodes to the same SHA-256.
- Still needs Praise's Galaxy A07 check: Lesson Pack page creation, parent-report WhatsApp share, quick-quiz countdown, unit-tool insert, Exam Focus enter/exit, Deco 640 writing.
