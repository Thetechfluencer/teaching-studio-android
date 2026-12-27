# Teaching Studio v3.2 — laptop-like teaching, clean Student view

- **Laptop mode** (top bar / Home / Settings): one tap sets landscape-only,
  full-screen, palm guard/rejection, large writing zoom, professional
  whiteboard (plain white pages become Whiteboard; PDF/graph/dark pages are
  left as they are), Pen ready — then hides every control in Student view.
  "Start Laptop mode + Join Meet" also opens the saved Meet link.
- **Student view**: toolbars, side rail, menus, page controls, LIVE chip and
  status all hide. Students sharing your screen see a clean board like a
  laptop whiteboard. Only a tiny translucent "Show controls" chip (top
  right), a discreet page number, and a running timer (if set) remain.
  Back button also exits Student view.
- Laptop mode menu keeps the full lesson flow one tap away: PDF/slides
  first, lesson timer, recording (screen + microphone), pages, board type.
- Fixed Live Mode state: `setLive` now actually sets the live flag, so the
  LIVE chip/overlay and Back-button exit behave correctly.
- Help gains "Laptop mode & Student view" with the full checklist.
- 158 unit tests passed (6 new). APK signed v2+v3, same key as v3.1.

Honest limits: while sharing in Meet, students see your whole phone screen,
including notifications — use Do Not Disturb. Teaching Studio cannot start
Meet sharing, see chat/participants, mute anyone, or capture Meet internal
audio; Android/Meet control the share confirmation. A phone is smaller than
a laptop: write large and use pages. Galaxy A07 + Deco 640 physical check
remains final proof.
