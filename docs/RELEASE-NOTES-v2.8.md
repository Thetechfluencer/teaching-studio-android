# Teaching Studio v2.8 — natural writing fix
- Fixed from Praise's screenshot: the blue selection box no longer appears after writing. Finished strokes/shapes are never auto-selected; the box shows only with the explicit Select or Lasso tool, and switching to Pen/Eraser clears it.
- Auto-align/baseline snap, handwriting guides overlay and shape-recognition suggestions are OFF by default, and a one-time repair turns them off on existing installs. Writing stays exactly where the pen put it. Align now remains available only when tapped deliberately; helpers can be re-enabled in Settings.
- Deco profiles (Best/Exam/Stylus-only) no longer enable snap/guides; light natural stabilization follows the pen closely, final point is exact, stroke simplification is gentler so letters/symbols are not reshaped.
- 129 unit tests passed. Galaxy A07 + Deco 640 check remains final proof: write several lines — no box, no jumping, no restructuring.
