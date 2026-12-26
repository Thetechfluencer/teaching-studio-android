# Teaching Studio Android v2.0 — release notes (26 Dec 2026)
VersionCode 4, package com.praise.teachingstudio, same signing key as v1.0–v1.2 (installs over, lessons kept). APK ≈144 KB.

## Ink & input
- Quadratic ink smoothing (off/light/strong), pressure curves (off/natural/soft/firm/custom exponent), stroke + pixel eraser modes with adjustable size.
- Palm rejection with stylus priority + optional stylus-only writing; hover cursor where Android reports hover.
- Deco 640 setup wizard, expanded diagnostics (tool/pressure/tilt/orientation/buttons/USB/input ranges), per-orientation calibration, configurable stylus button actions.
- Optional shape recognition (line/circle/rectangle/triangle/parabola) with accept/reject — never auto-converts.

## Board & objects
- Lasso multi-select, group/ungroup, align (6 ways), distribute, duplicate/lock/layer for selections; resize/rotate handles.
- Images: flip H/V, border, caption, crop. Green/dark/light boards added. Offscreen-object culling for large lessons.
- UI polish: navy/teal theme, high-contrast mode, colour-blind-safe palette, compact toolbar, left-handed primary bar, content descriptions, onboarding + offline Help. Fixed Pen/Eraser/Colour/Undo/Redo/More bar and inset safety preserved.

## Maths / Physics / Chemistry
- Calculator: history, DEG/RAD mode, sec/csc/cot, inverse-trig degree variants, scientific notation.
- Graphing: multiple coloured graphs, adjustable x-range, roots marked + reported, intersections, turning points, y-intercept, table of values, tangent line insertion.
- Searchable formula library (90+ entries with variables/conditions/examples). 60+ diagrams across Maths/Physics/Chemistry toolboxes.
- Complete periodic table: all 118 elements, searchable, with mass/group/period/block/configuration/oxidation states/category.
- Chemical equation editor + balancer verified by atom (and charge) recount; chemistry calculation assistant (molar mass/% composition, moles, concentration, dilution, empirical formula, % yield, gas law, titration, pH/pOH, electrolysis, limiting reactant, Kc) with worked solutions insertable on the board.
- Question bank: subject/exam/topic/difficulty filters + search, favourites, import your own JSON/CSV/text questions, edit/delete custom questions. Built-ins are original exam-style practice, not official past questions.

## Documents, recording, teaching
- PDF studio: thumbnails, text search (text-layer PDFs), bookmarks, page rename/rotate/reorder/delete, export all/selected pages, share original PDF.
- Recording presets (Low/Standard/High with fps/bitrate), elapsed timer, storage estimate. Voice notes: rename, playback speed, seek/position, attach to lesson+page, export/share.
- Live Mode polish: LIVE indicator, on-board page navigation + timer. Split screen adjustable width + reference zoom. Named timers with 5–60 min presets.

## Data & updates
- TS3 lesson format (docs/TS3-FORMAT.md), opens TS1/TS2, atomic verified autosave with backup recovery, unknown-field tolerant.
- Auto-update compares versionCode and SHA-256-verifies the downloaded APK before installing.

## Deferred honestly (see docs/LIMITATIONS.md)
Handwriting-to-text recognition, Google Meet internal audio capture, full-fidelity PPTX rendering, simultaneous dual-board writing, PC-side TS3 import. Physical Galaxy A07 + Deco 640 acceptance test remains Praise's final proof.
