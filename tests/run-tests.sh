#!/usr/bin/env bash
# JVM unit tests for Teaching Studio pure logic (no Android device needed).
set -euo pipefail
cd "$(dirname "$0")/.."
export JAVA_HOME="${JAVA_HOME:-$HOME/workspace/android-tools/jdk17}"
OUT="$(mktemp -d)"
"$JAVA_HOME/bin/javac" -encoding UTF-8 -d "$OUT" \
  tests/stubs/android/graphics/RectF.java \
  tests/stubs/android/graphics/Color.java \
  src/com/praise/teachingstudio/Model.java \
  src/com/praise/teachingstudio/Data.java \
  src/com/praise/teachingstudio/Chem.java \
  src/com/praise/teachingstudio/Analysis.java \
  src/com/praise/teachingstudio/StudioTools.java \
  src/com/praise/teachingstudio/RecorderLogic.java \
  src/com/praise/teachingstudio/FocusModeLogic.java \
  tests/TestMain.java
"$JAVA_HOME/bin/java" -cp "$OUT" com.praise.teachingstudio.TestMain
