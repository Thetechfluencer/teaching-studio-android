# Teaching Studio Android v4.2 (versionCode 26) — Teaching Focus (Do Not Disturb)
- While teaching/recording (Clean Recording, Live, Student view, Laptop mode, Exam Focus), Teaching Focus automatically turns on Android Do Not Disturb total silence: no calls, notifications or heads-up popups obstruct the board. Immersive fullscreen is forced and the screen stays awake.
- One-time permission: Android requires Do Not Disturb access granted once in Settings (app guides him; asked once before first recording, never nags). After that nothing to set each lesson.
- Previous Do Not Disturb mode is restored when teaching/recording ends; a manual DND change during the lesson is never overridden. If the app is killed mid-lesson, the previous mode is restored on next launch.
- Clear toggle/status: Focus DND button in top bar, status chip while active, Focus button in clean-recording bar, status line in Recording Studio.
- Emergency bypass option (off by default): priority-only DND so starred/repeat callers can still reach him.
- Optional extra call blocking: set Teaching Studio as Caller ID & spam (call screening) app to silently reject screened calls while teaching. Honest limit: Android may not screen saved contacts/emergency calls; no app can guarantee blocking every carrier call without being the phone app.
- Writing, slim slider, lessons and PC untouched. Same signing key, installs over v4.1 keeping lessons.
- 226/226 JVM unit tests passed (12 new Focus tests). Galaxy A07 physical check still required: grant DND access once, record, call/message the phone from another phone, confirm nothing obstructs, stop and confirm previous mode restored.
