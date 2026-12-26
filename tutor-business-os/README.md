# Tutor Business OS (Android)

Offline tutor business manager for Effiong Praise Edet / Next-Gen Scholars Academy.
The student-facing Next-Gen app is separate; this app runs the business.

## Features
- Dashboard: students, lessons today, income this month, unpaid/owing, pending and overdue assignments, quick actions, upcoming lessons, who owes money
- Students: add/edit/search/delete, subject, level/exam, parent, WhatsApp, fee and currency (NGN/USD/GBP), notes, one-tap WhatsApp and progress report
- Lessons: timetable, Google Meet links, attendance (Scheduled/Done/Cancelled), notes, whiteboard shortcut
- Money: payments paid/unpaid, mark paid, WhatsApp payment reminder to parent, monthly income report
- Assignments: due dates, overdue highlighting, scores, WhatsApp reminders
- Reports: per-student parent progress report (attendance, assignments, average score, balance) — view, copy, share, or send to parent on WhatsApp; monthly income report
- Reminders: phone notifications at the set date/time
- Whiteboard: opens Teaching Studio if installed (download link if not) plus a built-in quick sketch board
- Offline: all data stored on the phone (JSON), no account, no subscription; export/import backup file
- Auto-update: checks GitHub releases/version.json on open; downloads are SHA-256 verified before install

## Install
Download Tutor-Business-OS-Android-v1.0.apk and install it. The copy in releases/ is base64 text
(GitHub snapshot route is text-only); decode with:
`base64 -d releases/Tutor-Business-OS-Android-v1.0.apk.b64 > Tutor-Business-OS-Android-v1.0.apk`

## Build
`./build.sh` (needs the local Android SDK/JDK under ~/workspace/android-tools).
Signing keystore and password stay local and are never committed; keep them for updates.

Package: com.praise.tutoros • minSdk 26 • targetSdk 35 • v1.0 (versionCode 1)
