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

STOCKFISH_BIN="${1:-}"
STOCKFISH_ELO="${2:-1500}"
GAMES="${3:-40}"
TC="${4:-40/5+0.05}"
PGN_OUT="${5:-$ROOT_DIR/build/matches/sf_${STOCKFISH_ELO}_$(date +%Y%m%d_%H%M%S).pgn}"

if [ -z "$STOCKFISH_BIN" ]; then
  echo "Usage: $0 <stockfish_path> [stockfish_elo=1500] [games_even=40] [tc=40/5+0.05] [pgn_out]" >&2
  exit 1
fi

if ! [[ "$STOCKFISH_ELO" =~ ^[0-9]+$ ]]; then
  echo "stockfish_elo must be an integer" >&2
  exit 1
fi

if (( GAMES < 2 || GAMES % 2 != 0 )); then
  echo "games must be an even integer >= 2" >&2
  exit 1
fi

UCI_ELO_LINE="$(printf 'uci\nquit\n' | "$STOCKFISH_BIN" | grep -m1 'option name UCI_Elo type spin' || true)"
if [ -n "$UCI_ELO_LINE" ]; then
  ELO_MIN="$(printf '%s\n' "$UCI_ELO_LINE" | awk '{for (i = 1; i <= NF; i++) if ($i == "min") {print $(i + 1); exit}}')"
  ELO_MAX="$(printf '%s\n' "$UCI_ELO_LINE" | awk '{for (i = 1; i <= NF; i++) if ($i == "max") {print $(i + 1); exit}}')"

  if [ -n "$ELO_MIN" ] && [ "$STOCKFISH_ELO" -lt "$ELO_MIN" ]; then
    echo "Requested Stockfish Elo $STOCKFISH_ELO is below min $ELO_MIN; clamping to $ELO_MIN" >&2
    STOCKFISH_ELO="$ELO_MIN"
  fi
  if [ -n "$ELO_MAX" ] && [ "$STOCKFISH_ELO" -gt "$ELO_MAX" ]; then
    echo "Requested Stockfish Elo $STOCKFISH_ELO is above max $ELO_MAX; clamping to $ELO_MAX" >&2
    STOCKFISH_ELO="$ELO_MAX"
  fi
fi

mkdir -p "$(dirname "$PGN_OUT")"

"$ROOT_DIR/scripts/build.sh"

SELF_ENGINE_ARGS=(-engine name="$ENGINE_NAME" cmd="$ENGINE_CMD")
if [ -n "$ENGINE_ARG" ]; then
  SELF_ENGINE_ARGS+=(arg="$ENGINE_ARG")
fi

cutechess-cli \
  "${SELF_ENGINE_ARGS[@]}" \
  -engine name="Stockfish" cmd="$STOCKFISH_BIN" option.UCI_LimitStrength=true option.UCI_Elo="$STOCKFISH_ELO" \
  -each proto=uci tc="$TC" \
  -games "$GAMES" -repeat \
  -concurrency 1 \
  -pgnout "$PGN_OUT"

echo "Saved PGN to: $PGN_OUT"
