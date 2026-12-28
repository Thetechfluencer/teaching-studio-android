# Teaching Studio v3.7 — Compress while recording
- New Compression setting in Record, default Efficient: the phone's hardware encoder compresses every frame as you teach (HEVC, up to 24 fps, 96 kbps mono voice, board-tuned bitrate), so the saved MP4 is already small — no compressor afterwards, no second pass.
- Typical size on a 1600x720 landscape phone: about 7 MB/minute in Efficient, versus about 22 MB/minute at the old quality-first rate (roughly 70% smaller). A 30-minute Part is about 210 MB instead of about 670 MB. Actual size varies with screen motion; the Record dialog now estimates from your real screen size.
- Balanced (more headroom for fast panning/simulations, 128 kbps voice) and Maximum quality (old largest-file rate) remain one tap away; your fps/audio choices return outside Efficient.
- Fallback chain: if voice enhancement or HEVC cannot start, recording continues with basic mic and/or efficient H.264 instead of failing. Storage needed to start lowered to 200 MB free. Pause/Mark/Stop, 30-minute Part rollover, wake lock and never-auto-stop are unchanged.
- Honest limit: very fast screen motion (simulations, rapid panning) can soften in Efficient — use Balanced for those lessons. Final proof is a real lesson recording on Galaxy A07 + Deco 640: check handwriting sharpness, voice clarity, file size per minute, and Meet use.
- 189 unit tests passed.
