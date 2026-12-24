#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
classes="$(mktemp -d)"
trap 'rm -rf "$classes"' EXIT
base=app/src/main/java/com/arthex/bridge
javac -d "$classes" "$base/PaperPolicy.java" "$base/HistoricalReplay.java" "$base/HistoricalCoverage.java" "$base/SignalMath.java" "$base/SignalReplay.java" "$base/ScanFrames.java" "$base/EventCalendar.java" "$base/GapResearch.java" tests/ReplaySmoke.java tests/SignalReplaySmoke.java tests/ScanFramesSmoke.java tests/ResearchSmoke.java
java -cp "$classes" com.arthex.bridge.ReplaySmoke
java -cp "$classes" com.arthex.bridge.SignalReplaySmoke
java -cp "$classes" com.arthex.bridge.ScanFramesSmoke
java -cp "$classes" com.arthex.bridge.ResearchSmoke
