# Hardware compatibility report (v2.0)
- XP-Pen Deco 640 (IT640): manufacturer lists Android 10.0 or later, USB-C, 16 cm × 9 cm active area, P01 stylus, 16,384 pressure levels, 60° tilt, 5080 LPI, ≥220 RPS, 5V/1A, USB-to-USB-C adapter in box. Source: https://www.xp-pen.com/store/buy/deco-640.html?variant=49543634302D5050
- Samsung Galaxy A07: Android 15/One UI class device, USB-C with USB OTG listed in specifications. Source: https://findaphone.ng/pcm/phones/samsung-galaxy-a07-4g?ram=4&color=Other
- Conclusion: connection is manufacturer-supported in principle. Actual pressure/tilt/button/hover exposure depends on the Samsung/Android HID driver and must be verified on Praise's phone.

## v2.0 in-app support
- **Deco 640 setup wizard** (top bar): connect → USB detection → movement/hover test → writing test → erasing test → button test → calibration, with honest limits stated at each step.
- **Diagnostics**: last input tool type, pressure, tilt, orientation, button state, source, device name; USB device list (VID/PID); input devices with pressure/tilt motion ranges where Android reports them; storage, battery, settings summary.
- **Ink**: pressure curves (off/natural/soft/firm/custom exponent) applied only to real reported pressure; smoothing off/light/strong; stroke + pixel eraser; eraser-end tool type erases where exposed.
- **Palm rejection**: stylus priority — finger input ignored while stylus is down or within 800 ms of lifting (toggleable); optional stylus-only writing (finger still pans/zooms with two fingers).
- **Stylus buttons**: button 1/2 actions configurable (toggle pen/eraser, undo, redo, laser, select, none) where Android exposes button state; never simulated.
- **Hover**: teal hover cursor drawn only when Android delivers hover events.
- **Calibration**: scale/offset saved per orientation (portrait/landscape separately), applied once to stylus coordinates only.
- Power: phone supplies USB power to the tablet; expect extra battery drain. A powered USB-C OTG hub with pass-through charging may help, but simultaneous charging + OTG data is phone/hub dependent and not guaranteed.
- NOT yet tested on physical Galaxy A07 + Deco 640 in this environment. Praise phone test is final proof (checklist in docs/TEST-REPORT.md).
