# Teaching Studio v2.5 — neat writing

- Adaptive ink stabilization: strong jitter removal when writing slowly, close pen-following when writing fast (Off / Light / Neat / Extra steady)
- Pressure and tilt smoothing so line width stops jumping
- Even point spacing: dense jitter points dropped, long fast gaps filled so strokes are not angular or scattered
- Stroke simplification on pen-up removes near-collinear jitter while keeping real corners for exam symbols
- Handwriting guides on by default: baseline, x-height midline and left margin
- Optional baseline snap: whole stroke shifts (shape unchanged) to sit on a guide line; near-margin strokes align to the margin
- Guide spacing adjustable in Settings
- Deco profiles updated: Best/Exam/Stylus-only use Neat stabilization + guides + snap; Sketch uses Extra steady, guides off
- 108 unit tests passed
