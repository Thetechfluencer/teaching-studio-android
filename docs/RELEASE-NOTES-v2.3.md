# Teaching Studio Android v2.3 — Deco 640 edition (27 Dec 2026)
VersionCode 7, package com.praise.teachingstudio, same signing key (installs over v2.2, lessons kept).

## Deco 640 / Galaxy A07
- One-tap profiles in Settings and setup wizard: Best writing, Exam symbols, Sketch/shading, Stylus-only.
- Tilt is stored with every ink point; tilted pen draws broader for shading, upright stays precise. Exam profile turns tilt off.
- Low-latency ink: unbuffered stylus dispatch, historical/coalesced samples kept and calibration-corrected, finer point spacing, capped translucent prediction segment (never saved).
- Stronger palm rejection: stylus priority, hover-aware guard, large-contact rejection, optional stylus-only; two-finger pan/zoom preserved.
- Hover crosshair cursor where Android reports hover.
- Stylus buttons expanded: pen, next/previous page and fit added to toggle eraser, undo, redo, laser and select.
- Diagnostics now reports real session evidence: stylus/pressure variation/tilt/hover/buttons seen, sample and historical counts, approximate event rate, pressure range, max tilt, eraser-end and rejected-palm counts, Android event-delivery latency, device vendor/product, USB VID/PID/interfaces and input axis ranges.
- Setup wizard adds USB OTG troubleshooting: direct adapter first, reseat, charge phone, restart connected, prove OTG with mouse/flash drive, powered-hub caveat.

## Honest limits
Deco 640 hardware lists 16,384 pressure levels and 60° tilt, but Galaxy A07/Android decides what reaches the app. If Android reports finger/mouse or fixed pressure, the app cannot invent pen data. Prediction reduces perceived lag; it is not pen-to-pixel hardware latency removal. Physical Galaxy A07 + Deco 640 test remains final proof.

## Tests
93 unit checks passed, 0 failed. APK signed v2+v3, badging verified.
