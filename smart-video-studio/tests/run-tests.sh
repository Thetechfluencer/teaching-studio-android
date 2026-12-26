#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
export JAVA_HOME="$HOME/workspace/android-tools/jdk17"
rm -rf /tmp/svs-test && mkdir -p /tmp/svs-test
"$JAVA_HOME/bin/javac" -d /tmp/svs-test src/com/praise/smartvideo/Estimator.java tests/TestMain.java
"$JAVA_HOME/bin/java" -cp /tmp/svs-test TestMain
