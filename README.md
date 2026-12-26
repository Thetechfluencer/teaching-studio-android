# Professional Teaching Studio for Android v2.1
Native Android app (Java + Android Canvas, no WebView, no account, no subscription, offline-first) for Samsung Galaxy A07 + XP-Pen Deco 640. APK ≈144 KB, min Android 8 (SDK 26), target Android 15 (SDK 35).

## Install / update
Download `Teaching-Studio-Android-v2.1.apk`, tap it, allow install from your browser/files app if Android asks, then open **Teaching Studio**. v2.1 installs over v2.0/v1.2 (same package `com.praise.teachingstudio`, same signing key) and keeps all lessons. The app also checks GitHub `releases/version.json` on open and can download + SHA-256-verify + install updates itself.

In this GitHub repository the APK is stored as base64 text at `releases/Teaching-Studio-Android-v2.1.apk.b64` (the upload route used is text-only). Decode with:
`base64 -d releases/Teaching-Studio-Android-v2.1.apk.b64 > Teaching-Studio-Android-v2.1.apk`
and check it against `releases/SHA256SUMS`.

## Connect Deco 640
1. Plug USB-C cable into Deco 640, connect to Galaxy A07 with the USB-to-USB-C OTG adapter.
2. Open Teaching Studio → **Deco 640 setup** (top bar) and follow the wizard.
3. Write a test stroke, open **Diagnostics** to see the real tool type, pressure, tilt, buttons and hover Android exposes. Nothing is faked.
4. If ink is offset, Diagnostics → Calibration (saved per orientation). Configure stylus button actions, pressure curve, palm rejection and stylus-only writing in Settings.

## Teach
- Bottom bar always shows **Pen, Eraser, Colour, Undo, Redo, More** (insets-safe, never overlays system bars; optional left-handed order and compact mode in Settings). More shows Lasso, Fine/Marker/Highlight/Pencil/Brush, Select, Pan, Laser, shapes, Size, Eraser settings, Selection menu, Text, pages, Background, zoom, Fit, Clear.
- Ink: quadratic smoothing (off/light/strong), pressure curves (off/natural/soft/firm/custom), stroke + pixel eraser modes with adjustable size, palm rejection with stylus priority, optional shape recognition you accept or reject.
- Selection: tap-select with resize/rotate handles, lasso multi-select, group/ungroup, align, distribute, duplicate, lock, layer order. Images: flip, border, caption, crop. Text/graphs editable after insertion.
- Tools: Maths/Physics/Chemistry diagram toolboxes (60+ diagrams), **complete 118-element periodic table** (searchable, full data), multi-graph plotter with roots/intersections/turning points/table/tangent, scientific calculator with history + DEG/RAD, searchable formula library (90+), question bank with subject/exam/topic/difficulty filters, favourites and your own imported questions (JSON/CSV/text), chemical equation balancer (verified atom counts) and chemistry calculation assistant.
- PDF studio: import + annotate, thumbnails, text search (where the PDF has a text layer), bookmarks, rotate, reorder, delete, export all/selected pages, share original PDF. Slides: PDF/images exact; PPTX imports editable slide text only.
- Record: Low/Standard/High presets, pause/resume, elapsed timer, storage estimate; MP4 (screen + microphone) to Movies/TeachingStudio. Voice notes: rename, speed, seek, attach to lesson+page, export M4A.
- v2.1 teaching flow: **Lesson Pack** creates objectives/starter/teach/practice/exit-check pages; **Homework & parent report** copies or sends via WhatsApp/share; **Quick quiz** sets timed questions; **Unit tools** convert length/mass/time/volume/speed/temperature and format significant figures/standard form; **Exam Focus Mode** hides top chrome while keeping Pen/Eraser/Colour/Undo/Redo/More and a visible Exit focus button.
- LIVE Meet: Live Mode keeps a clean board with LIVE indicator, page buttons and timer; open Meet, Share screen, switch back and write.
- Split screen reference with adjustable width and reference zoom; named timers with presets; onboarding + full offline Help.
- Lessons: TS3 format, opens TS1/TS2 lessons from v1.0–v1.2; autosave is atomic, verified before replacing, with backup-copy recovery. See `docs/TS3-FORMAT.md`.

## Build & test
Requires local JDK17 + Android SDK build-tools 35 in `~/workspace/android-tools`:
`TEACHING_STUDIO_KS_PASS=<keystore-password> ./build.sh` → `~/workspace/your_files/Teaching-Studio-Android-v2.1.apk`
Unit tests (parser, balancer, TS1/2/3, graph analysis, recognition, import, update compare): `./tests/run-tests.sh`
Keep `teaching-studio.keystore` private and never commit it; future updates must use the same key to install over earlier versions.

## History
- v1.1: toolbar inset fix; Pen/Eraser always visible in fixed bottom bar.
- v1.2: timer, split screen, formula library, question bank, voice notes, PDF→WhatsApp, XP-Pen shortcuts, auto-update.
- v2.0: see `docs/RELEASE-NOTES-v2.0.md`.
- v2.1: Lesson Pack generator, homework/parent report, quick quiz timer, unit converter/significant figures/standard form, Exam Focus Mode. See `docs/RELEASE-NOTES-v2.1.md`. Honest limits in `docs/LIMITATIONS.md`; device checklist in `docs/TEST-REPORT.md`.
