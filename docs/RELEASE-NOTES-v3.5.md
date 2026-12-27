# Teaching Studio v3.5 — unstoppable, large & clear recording

Praise's direction: recording must not stop; file large and clear;
efficient codec so no compressor is needed afterwards.

- Quality-first default (one-time migration): 1080p, 30 fps, HEVC
  efficient codec (same clarity, ~35% smaller than H.264, automatic
  H.264 fallback), 192 kbps voice. Quality-first bitrate: 1080p HEVC
  records at about 6.6 Mbps (~50 MB/min) — large, very clear, and
  already efficient, so no compression step is needed after teaching.
- Recording never auto-stops by default (auto-stop stays optional, off).
- Wake lock held while recording; foreground service declares
  mediaProjection + microphone types so Android does not kill it.
- "Keep recording unstoppable" button requests unrestricted battery so
  battery saver cannot stop a lesson.
- Seamless Part rollover every 30 minutes: a new Part file starts on
  the same mirrored screen before the old part is finalised, so the
  lesson never stops and a crash/battery death can only affect the
  current part. If rollover ever fails, recording simply continues.
- Storage: quality files need room — start requires 400 MB free with a
  clear message; during recording it warns at 800 MB free and only
  save-and-stops at the last 40 MB, never cutting a lesson early.
- After saving, long lessons list all Part files.
- 180 unit tests passed.
