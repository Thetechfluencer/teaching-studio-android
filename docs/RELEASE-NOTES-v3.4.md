# Teaching Studio v3.4 — Recording Studio

The screen recorder is rebuilt as a full Recording Studio:

- True 480p / 720p / 1080p / Native presets (short-side scaling; the old
  "720p" actually recorded 720x324 — now 720p is a real 1600x720 on a
  typical landscape phone, so writing is far sharper).
- 24 / 30 / 60 fps, smart bitrate tuned for board writing (sharp text,
  small files), H.264 or HEVC (about 35% smaller, auto-fallback to H.264).
- Microphone on/off, 128 or 192 kbps voice at 48 kHz.
- Countdown (0/3/5/10 s) so the board is ready before capture starts.
- Pause/Resume with a timer that excludes paused time, live elapsed time
  and estimated file size in the status bar, dialog and floating pill.
- Chapter markers (Mark) during recording; after saving, markers are
  listed ready to paste into a YouTube description.
- Floating draggable Pause/Mark/Stop pill over other apps (optional,
  needs "display over other apps" permission).
- Notification controls: Pause/Resume, Mark, Stop & save, with chronometer.
- Auto-stop timer (15-90 min) and low-storage protection: refuses to start
  under 150 MB free, auto-saves safely under 120 MB free.
- Recordings named after the lesson, saved to Movies/TeachingStudio;
  "My recordings" library to play, share (WhatsApp/YouTube) or delete.
- Safety: pending-file recording — a failed or under-2-second recording
  never leaves a corrupt MP4 in the gallery; clear error messages.
- Honest limit unchanged: Meet/Zoom internal audio is not captured by
  Android for this app; the microphone is.
- 178 unit tests passed (15 new recorder tests).
