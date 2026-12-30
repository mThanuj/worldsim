#!/bin/sh
# Starts the WorldSim server with the Java runtime that came in this folder. Options: see --help.
DIR="$(cd "$(dirname "$0")" && pwd)"
exec "$DIR/runtime/bin/java" -cp "$DIR/lib/*" worldsim.server.ServerMain "$@"
