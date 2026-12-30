#!/usr/bin/env bash
# Development loop with hot reload. Start it once and leave it running; stop it with Ctrl-C.
#   - Save a source file: it recompiles and the window reopens where you were.
#   - Save scripts/dev.properties (the seed): the window reopens on a fresh world.
#   - Close the window: the loop keeps running and reopens it on your next save.
#   - Everything it prints is also written to build/dev/dev.log (the run before is dev.previous.log).
# Optional arguments go to the game and override the settings file, e.g.: scripts/dev.sh --seed 7
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
GRADLE="$ROOT/gradlew"

# Everything below (compiler output, the launcher's [dev] lines and the game's own output) goes to the
# screen and to build/dev/dev.log. The previous run's log is kept as dev.previous.log. The logger
# ignores Ctrl-C so the last lines are written before it ends.
LOG="$ROOT/build/dev/dev.log"
mkdir -p "$ROOT/build/dev"
if [ -f "$LOG" ]; then mv -f "$LOG" "$ROOT/build/dev/dev.previous.log"; fi
exec > >(trap '' INT; exec tee -a "$LOG") 2>&1
echo "[dev] started $(date '+%Y-%m-%d %H:%M:%S'); logging to $LOG"

echo "[dev] compiling..."
"$GRADLE" -p "$ROOT" -q :desktop:classes
INFO="$("$GRADLE" -p "$ROOT" -q :desktop:devClasspath)"
WATCH="$(printf '%s\n' "$INFO" | sed -n 's/^WATCH=//p')"
CLASSPATH_VALUE="$(printf '%s\n' "$INFO" | sed -n 's/^CLASSPATH=//p')"

echo "[dev] recompiling on every save in the background; edit scripts/dev.properties to change the seed"
"$GRADLE" -p "$ROOT" -q --console=plain -t :desktop:classes &
COMPILER_PID=$!
trap 'kill "$COMPILER_PID" 2>/dev/null || true' EXIT

# The start screen is for people who start the game by hand. The dev loop goes straight into a solo
# world unless you pass --solo, --host or --join yourself.
MODE_ARG=(--solo)
for argument in "$@"; do
  case "$argument" in
    --solo|--host|--join) MODE_ARG=() ;;
  esac
done

java -cp "$CLASSPATH_VALUE" worldsim.desktop.DevLauncher \
  --watch "$WATCH" --classpath "$CLASSPATH_VALUE" \
  --settings "$ROOT/scripts/dev.properties" -- \
  --state "$ROOT/build/dev/view-state.properties" \
  --style "$ROOT/game/src/main/resources/style.properties" \
  ${MODE_ARG[@]+"${MODE_ARG[@]}"} \
  "$@"
