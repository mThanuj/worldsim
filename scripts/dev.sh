#!/usr/bin/env bash
# Development loop with hot reload. Start it once and leave it running; stop it with Ctrl-C.
#   - Save a source file: it recompiles and the window reopens where you were.
#   - Save scripts/dev.properties (the seed): the window reopens on a fresh world.
#   - Close the window: the loop keeps running and reopens it on your next save.
# Optional arguments go to the game and override the settings file, e.g.: scripts/dev.sh --seed 7
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
GRADLE="$ROOT/gradlew"

echo "[dev] compiling..."
"$GRADLE" -p "$ROOT" -q :desktop:classes
INFO="$("$GRADLE" -p "$ROOT" -q :desktop:devClasspath)"
WATCH="$(printf '%s\n' "$INFO" | sed -n 's/^WATCH=//p')"
CLASSPATH_VALUE="$(printf '%s\n' "$INFO" | sed -n 's/^CLASSPATH=//p')"

echo "[dev] recompiling on every save in the background; edit scripts/dev.properties to change the seed"
"$GRADLE" -p "$ROOT" -q --console=plain -t :desktop:classes &
COMPILER_PID=$!
trap 'kill "$COMPILER_PID" 2>/dev/null || true' EXIT

java -cp "$CLASSPATH_VALUE" worldsim.desktop.DevLauncher \
  --watch "$WATCH" --classpath "$CLASSPATH_VALUE" \
  --settings "$ROOT/scripts/dev.properties" -- \
  --state "$ROOT/build/dev/view-state.properties" \
  --style "$ROOT/game/src/main/resources/style.properties" \
  "$@"
