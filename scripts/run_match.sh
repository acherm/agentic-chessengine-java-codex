#!/usr/bin/env bash
set -euo pipefail

if ! command -v cutechess-cli >/dev/null 2>&1; then
  echo "cutechess-cli not found in PATH" >&2
  exit 1
fi

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
ENGINE_CMD="${ENGINE_CMD:-$ROOT_DIR/scripts/run_engine.sh}"
ENGINE_ARG="${ENGINE_ARG:---raw}"
ENGINE_NAME="${ENGINE_NAME:-JavaBaselineEngine}"

OPPONENT_CMD="${1:-}"
GAMES="${2:-40}"
TC="${3:-40/5+0.05}"
PGN_OUT="${4:-$ROOT_DIR/build/matches/match_$(date +%Y%m%d_%H%M%S).pgn}"

if [ -z "$OPPONENT_CMD" ]; then
  echo "Usage: $0 <opponent_cmd> [games_even=40] [tc=40/5+0.05] [pgn_out]" >&2
  exit 1
fi

if (( GAMES < 2 || GAMES % 2 != 0 )); then
  echo "games must be an even integer >= 2" >&2
  exit 1
fi

mkdir -p "$(dirname "$PGN_OUT")"

"$ROOT_DIR/scripts/build.sh"

SELF_ENGINE_ARGS=(-engine name="$ENGINE_NAME" cmd="$ENGINE_CMD")
if [ -n "$ENGINE_ARG" ]; then
  SELF_ENGINE_ARGS+=(arg="$ENGINE_ARG")
fi

cutechess-cli \
  "${SELF_ENGINE_ARGS[@]}" \
  -engine name="Opponent" cmd="$OPPONENT_CMD" \
  -each proto=uci tc="$TC" \
  -games "$GAMES" -repeat \
  -concurrency 1 \
  -pgnout "$PGN_OUT"

echo "Saved PGN to: $PGN_OUT"
