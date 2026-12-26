# Professional Teaching Studio for Android v1.1
Native Android app (Java + Android Canvas, no WebView, no account, offline-first) for Samsung Galaxy A07 + XP-Pen Deco 640.

## Install
Download `Teaching-Studio-Android-v1.1.apk`, tap it, allow install from your browser/files app if Android asks, then open **Teaching Studio**.

In this GitHub repository the APK is stored as base64 text at
`releases/Teaching-Studio-Android-v1.1.apk.b64` (the upload route used is
text-only). Decode it with:
`base64 -d releases/Teaching-Studio-Android-v1.1.apk.b64 > Teaching-Studio-Android-v1.1.apk`
and check it against `releases/SHA256SUMS`.

## Connect Deco 640
1. Plug USB-C cable into Deco 640.
2. Connect to Galaxy A07 with the included USB-to-USB-C OTG adapter (or USB-C to USB-C OTG cable).
3. Open Teaching Studio → Diagnostics. You should see the USB/input device.
4. Draw a test stroke, reopen Diagnostics to see tool type, pressure, tilt and buttons Android actually exposes.
5. If ink is offset, Diagnostics → Calibration.

## Teach
- Bottom bar always shows Pen, Eraser, Colour, Undo, Redo and More. More shows/hides the scrolling row: Fine/Marker/Highlight/Pencil/Brush, Select, Pan, Laser, shapes, Size, Text, pages, zoom. Selected tool is highlighted teal; Colour button shows the current colour.
- Two fingers: pan and pinch-zoom. Pages, Backgrounds, Undo/Redo, Fit.
- Tools: Maths, Physics, Chemistry, periodic table, graphing + scientific calculator, symbols, templates.
- PDF: import pages and write over them. Slides: PDF/images exact; PPTX imports editable slide text only.
- Lessons autosave offline. Export PNG/JPEG/PDF or share.
- Record: screen + microphone MP4 to Movies/TeachingStudio (Android permission + indicator).
- LIVE Meet: enter Live Mode, open Meet, Share screen in Meet, switch back and write.

## Build
Requires local JDK17 + Android SDK build-tools 35 in `~/workspace/android-tools` (as in this workspace):
`TEACHING_STUDIO_KS_PASS=<keystore-password> ./build.sh` → `~/workspace/your_files/Teaching-Studio-Android-v1.1.apk`
Keep `teaching-studio.keystore` private and never commit it; future updates must use same key to install over earlier versions.

## v1.1 fix (26 Dec 2026)
Toolbar no longer hides under the status/navigation bars (safe insets applied); bars sit above/below the board instead of overlaying it; Pen and Eraser are always visible in the fixed bottom bar; high-contrast labelled buttons; landscape auto-hides the secondary row for board height (tap More to bring it back). Same signing key as v1.0, installs over it.
