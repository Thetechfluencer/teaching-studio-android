# Remaining limitations v1.0
- Native Java/Android Canvas chosen over Kotlin/Compose because no Kotlin/Compose toolchain/dependencies are available offline in this environment; genuine native APK, no WebView.
- Deco 640 pressure/tilt/shortcut keys depend on Android driver exposure; Diagnostics reports actual values, calibration provided.
- PDF: pages rendered for annotation + annotated PDF export; PDF text search/highlight-by-text not in v1.0.
- PPTX: slide text import only (layout/images not preserved); use PDF slides for exact appearance.
- Recording: screen + microphone; other apps' protected/Meet internal audio not captured. Pause/resume via MediaRecorder where device supports it.
- Selection is tap-select + drag/resize/rotate/duplicate/lock/layer; lasso multi-select not in v1.0.
- Image crop/flip/border/caption not in v1.0; insert/move/resize/rotate/duplicate/lock/annotate work.
