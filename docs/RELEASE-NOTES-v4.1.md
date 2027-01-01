# Teaching Studio Android v4.1 (versionCode 25) — urgent writing fix
- Bug: v4.0 continuous mode stole one-finger writing (finger only scrolled), palm rules could reject finger writing after stylus use, and auto-scroll shifted the board on every move near the bottom. Writing could stop completely.
- Fix: finger and Deco pen (including pen reported as finger/mouse) always write, in page and long-board mode, Preparation and Clean Recording. Palm finger is ignored only while the stylus is actually down. No auto-scroll while writing. One-time migration resets only writing blockers (continuous mode, stylus-only, palm guard, split, white-on-white pen, tool=pen); lessons kept.
- Big Scroll Up / Scroll Down / Top buttons removed. New very slim side slider (30dp touch strip, thin track, small round thumb) at the right edge: drag thumb down = further down the board without a new page (unlimited), drag up = previous steps, tap track = one screen, long-press = top. Does not obstruct writing space.
- Clean-recording bar: Pen/Eraser/Undo/Redo/pages/+ Board/Reveal/Pause/Stop. Board-direct recording never captures controls or slider.
- PC untouched. Same signing key, installs over v4.0 keeping lessons.
- 214/214 JVM unit tests passed. Galaxy A07 + Deco 640 physical check still required.
