#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
classes="$(mktemp -d)"
trap 'rm -rf "$classes"' EXIT
base=app/src/main/java/com/arthex/bridge
javac -d "$classes" "$base/PaperPolicy.java" "$base/HistoricalReplay.java" "$base/SignalMath.java" "$base/SignalReplay.java" "$base/ScanFrames.java" tests/ReplaySmoke.java tests/SignalReplaySmoke.java tests/ScanFramesSmoke.java
java -cp "$classes" com.arthex.bridge.ReplaySmoke
java -cp "$classes" com.arthex.bridge.SignalReplaySmoke
java -cp "$classes" com.arthex.bridge.ScanFramesSmoke
