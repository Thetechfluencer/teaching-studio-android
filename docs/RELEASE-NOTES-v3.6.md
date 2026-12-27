# Teaching Studio v3.6 — Voice Isolation (offline, honest scope)
- Record dialog: Voice Isolation Auto (default, persisted) / Off.
- Auto uses Android VOICE_COMMUNICATION capture for screen+mic recordings and voice notes, so supported phones apply device echo/noise processing offline before AAC encoding. No upload, no cloud, no new permission.
- If that path fails to prepare, recording falls back to basic microphone and says so; it does not silently stop.
- Honest limit: this is device processing, not a neural model and not guaranteed single-speaker extraction. Nearby voices may remain; mic placement matters. A future AudioRecord+RNNoise pipeline would need device A/B tests on Galaxy A07 before replacing the proven MediaRecorder path.
- Physical test still required: quiet room, fan, TV, distant voices, soft/loud speech, 30–60 min, headset.
