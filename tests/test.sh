#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
tmp=$(mktemp -d);trap 'rm -rf "$tmp"' EXIT
javac -d "$tmp" app/src/main/java/com/arthex/bridge/Routes.java tests/RoutesTest.java app/src/main/java/com/arthex/bridge/UpdatePolicy.java tests/UpdatePolicyTest.java
java -cp "$tmp" com.arthex.bridge.RoutesTest

java -cp "$tmp" com.arthex.bridge.UpdatePolicyTest

javac -d "$tmp" app/src/main/java/com/arthex/bridge/SignalMath.java tests/SignalMathTest.java
java -cp "$tmp" com.arthex.bridge.SignalMathTest

javac -cp "$tmp" -d "$tmp" app/src/main/java/com/arthex/bridge/ContextMath.java tests/ContextMathTest.java
java -cp "$tmp" com.arthex.bridge.ContextMathTest
