#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
DEPTH="${1:-4}"
FEN="${2:-}"

"$ROOT_DIR/scripts/build.sh"

if [ -n "$FEN" ]; then
  exec java -cp "$ROOT_DIR/build/classes" com.example.chess.PerftMain "$DEPTH" "$FEN"
fi

exec java -cp "$ROOT_DIR/build/classes" com.example.chess.PerftMain "$DEPTH"
