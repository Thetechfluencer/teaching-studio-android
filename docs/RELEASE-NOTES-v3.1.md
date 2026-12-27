# Teaching Studio v3.1 — landscape, large writing

- Opens in landscape by default and stays there: manifest `sensorLandscape`
  plus a runtime orientation request, re-asserted on resume (e.g. after Meet).
  Both landscape sides work, so the USB-C/OTG cable can point either way.
- Writing is large: the board opens at a large default zoom (1.35x on a
  typical phone-width landscape screen, up to 1.45x wider) instead of 1.0x.
  "Large writing" in More restores it any time; pinch zoom and Fit still work.
- Slim side rail (68dp, right or left for left-handed) with Pen / Mark /
  Eraser / Colour / Undo / Redo / More, so the canvas gets almost the full
  width and the full height. Title/status rows stay hidden in landscape and
  the More bars are slimmer (44dp), keeping height for writing.
- Natural pen guaranteed on upgrade: light stabilization, no auto-select box,
  no auto-align/guides/shape suggestions restructuring writing, full-screen
  writing, auto-hide overlays and palm guard on. Deco pen always writes.
- Escape hatch: Settings → "Landscape only — large writing board" can release
  rotation if portrait is ever needed; turning it back on re-locks landscape.
- 152 unit tests passed. Galaxy A07 + Deco 640 physical check remains final
  proof: open the app upright — it should turn landscape with a large board,
  write several lines with the Deco, rest palm, flip the phone to the other
  landscape side.
