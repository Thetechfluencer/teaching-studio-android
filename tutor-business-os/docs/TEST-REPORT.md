# Test report — Tutor Business OS v1.0
- Compiled with javac (Java 11) against android-35, dexed with d8 (min-api 26), zipaligned.
- apksigner verify: v2 and v3 true, 1 signer.
- aapt badging: com.praise.tutoros, versionCode 1, versionName 1.0, minSdk 26, targetSdk 35, label "Tutor Business OS".
- APK SHA-256 recorded in releases/SHA256SUMS; releases/version.json carries the same hash for in-app update verification.
- No emulator/physical device in build environment: Praise's Galaxy A07 install/open is final proof
  (add a student, lesson, payment; check dashboard totals, WhatsApp buttons, reminder notification, whiteboard).
