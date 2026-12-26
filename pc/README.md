# Teaching Studio for PC (Windows) v1.0

Offline teaching whiteboard for Windows PCs — same Teaching Studio family
as the Android app in this repository. No installation, no account,
no internet needed.

## Download and run (recommended, ~26 KB zip)
1. Download `Teaching-Studio-PC-v1.0.zip` (or clone this repo and open `pc/`).
2. Unzip anywhere, double-click **Start Teaching Studio.bat**.
   It opens as a clean app window in Microsoft Edge.
   Or double-click `Teaching-Studio.html` in any browser.
3. Desktop shortcut: right-click the .bat > Send to > Desktop.

## Features
- Pen / Fine / Marker / Highlighter / Eraser / Text, shapes (line, arrow,
  rectangle, circle, triangle, axes), laser pointer, pan and mouse-wheel zoom,
  undo/redo, colours, sizes. XP-Pen Deco 640 pressure supported on PC.
- Pages (add/duplicate), backgrounds: plain, graph, ruled, dotted,
  coordinate axes, dark board, green board.
- Lesson title, student name, subject header.
- Timer/countdown + stopwatch with big on-board display and beep.
- Formula library (Maths/Physics/Chemistry/constants), original question
  bank with worked solutions on the next page, scientific calculator,
  graph plotter y = f(x), periodic table insert.
- Insert images, autosave + Save/Open lesson files.
- Export PNG and multi-page PDF (built in, offline) to send students.
- Present mode for Google Meet/Zoom screen sharing.
- Keyboard: P/E/L tools, arrows pages, Ctrl+Z/Y/S, +/- zoom.

## Standalone .exe
`src/main.js` + Bun builds a single Windows executable that serves the app
locally and opens the browser:
`bun build --compile --target=bun-windows-x64 src/main.js --outfile Teaching-Studio-PC.exe`
The exe is ~110 MB (embedded runtime), so the small zip above is the
recommended download. Keep the exe's console window open while teaching.

## Notes
Lessons autosave in the browser on that PC; use Save lesson for a portable
file. PDF import is not in PC v1.0 (image insert + PDF export are).
