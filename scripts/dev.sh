#!/usr/bin/env bash
# Development loop with hot reload: recompiles on every save and relaunches the window,
# resuming where it was. Stop it with Ctrl-C. Extra arguments go to the game, e.g.:
#   scripts/dev.sh --seed 7
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
GRADLE="$ROOT/gradlew"

echo "[dev] compiling..."
"$GRADLE" -p "$ROOT" -q :desktop:classes
INFO="$("$GRADLE" -p "$ROOT" -q :desktop:devClasspath)"
WATCH="$(printf '%s\n' "$INFO" | sed -n 's/^WATCH=//p')"
CLASSPATH_VALUE="$(printf '%s\n' "$INFO" | sed -n 's/^CLASSPATH=//p')"

echo "[dev] recompiling on every save in the background"
"$GRADLE" -p "$ROOT" -q --console=plain -t :desktop:classes &
COMPILER_PID=$!
trap 'kill "$COMPILER_PID" 2>/dev/null || true' EXIT

java -cp "$CLASSPATH_VALUE" worldsim.desktop.DevLauncher \
  --watch "$WATCH" --classpath "$CLASSPATH_VALUE" -- \
  --state "$ROOT/build/dev/view-state.properties" \
  --style "$ROOT/game/src/main/resources/style.properties" \
  "$@"
