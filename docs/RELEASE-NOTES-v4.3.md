# Teaching Studio Android v4.3 (versionCode 27) — Focus DND board fix
- Removed the Focus DND chip from the board entirely; it no longer obstructs writing or appears in screenshots/recordings.
- Removed the Focus button from the clean-recording overlay bar. No Focus overlay on board or recording.
- Permission now lives only in Menu (Focus DND in the top/menu bar), Settings (Teaching Focus entry) and Recording Studio (status entry plus one-time prompt before recording until granted, with Continue without Focus).
- Allow opens Android's Do Not Disturb access list directly via the verified intent `android.settings.NOTIFICATION_POLICY_ACCESS_SETTINGS` (`Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS`), resolving a handler first. If a phone hides that list, it falls back to Teaching Studio's system app-settings page with exact directions instead of doing nothing.
- Writing, slim side slider, lessons and PC untouched. Same signing key as v4.2, installs over it keeping lessons.
- 227/227 JVM unit tests passed, including exact DND settings action. APK signature v2+v3 and zipalign verified; dex contains the DND action and no "tap to allow permission" chip text.
- Galaxy A07 check: update, confirm no Focus chip on board, open Menu → Focus DND (or Settings / Recording Studio) → Allow permission, turn ON Teaching Studio in Android's list, return, record and confirm no calls/popups obstruct and no Focus overlay in video.
