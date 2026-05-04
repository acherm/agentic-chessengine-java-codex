#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
ENGINE_NAME="${ENGINE_NAME:-JavaBaselineEngine}"

usage() {
  cat >&2 <<'USAGE'
Usage:
  scripts/assess_elo.sh [stockfish_path] [games_even=20] [tc=40/5+0.05] [levels=1320,1520,1720,1920] [out_dir]

Examples:
  scripts/assess_elo.sh
  scripts/assess_elo.sh "$(command -v stockfish)" 40 "40/5+0.05" "1320,1420,1520,1620"
USAGE
}

if [ "${1:-}" = "-h" ] || [ "${1:-}" = "--help" ]; then
  usage
  exit 0
fi

STOCKFISH_BIN="${1:-}"
GAMES="${2:-20}"
TC="${3:-40/5+0.05}"
LEVELS_RAW="${4:-1320,1520,1720,1920}"
OUT_DIR="${5:-$ROOT_DIR/build/matches/assess_$(date +%Y%m%d_%H%M%S)}"

if [ -z "$STOCKFISH_BIN" ]; then
  STOCKFISH_BIN="$(command -v stockfish || true)"
fi

if [ -z "$STOCKFISH_BIN" ]; then
  echo "stockfish not found. Pass explicit path as first argument." >&2
  exit 1
fi

if (( GAMES < 2 || GAMES % 2 != 0 )); then
  echo "games must be an even integer >= 2" >&2
  exit 1
fi

mkdir -p "$OUT_DIR"

LEVELS_SPACE="${LEVELS_RAW//,/ }"
if [ -z "$LEVELS_SPACE" ]; then
  echo "No levels provided" >&2
  exit 1
fi

UCI_ELO_LINE="$(printf 'uci\nquit\n' | "$STOCKFISH_BIN" | grep -m1 'option name UCI_Elo type spin' || true)"
ELO_MIN=0
ELO_MAX=10000
if [ -n "$UCI_ELO_LINE" ]; then
  ELO_MIN="$(printf '%s\n' "$UCI_ELO_LINE" | awk '{for (i = 1; i <= NF; i++) if ($i == "min") {print $(i + 1); exit}}')"
  ELO_MAX="$(printf '%s\n' "$UCI_ELO_LINE" | awk '{for (i = 1; i <= NF; i++) if ($i == "max") {print $(i + 1); exit}}')"
fi

printf "%-8s %-7s %-8s %-10s %-21s %-8s %s\n" "Level" "Games" "W/D/L" "Score%" "EloDiff (95% CI)" "LOS%" "EngineElo"
printf "%-8s %-7s %-8s %-10s %-21s %-8s %s\n" "-----" "-----" "-----" "------" "--------------------" "----" "---------"

best_level=""
best_dist="999999"
best_abs=""

sum_abs="0"
count=0
idx=0

for requested_level in $LEVELS_SPACE; do
  idx=$((idx + 1))
  if ! [[ "$requested_level" =~ ^[0-9]+$ ]]; then
    echo "Invalid level: $requested_level" >&2
    exit 1
  fi

  level="$requested_level"
  if [ "$level" -lt "$ELO_MIN" ]; then
    level="$ELO_MIN"
  fi
  if [ "$level" -gt "$ELO_MAX" ]; then
    level="$ELO_MAX"
  fi

  if [ "$level" != "$requested_level" ]; then
    echo "[assess] Requested level $requested_level adjusted to supported range [$ELO_MIN,$ELO_MAX] -> $level" >&2
  fi

  echo "[assess] Running $GAMES games at Stockfish UCI_Elo=$level (tc=$TC)" >&2

  pgn="$OUT_DIR/$(printf '%02d' "$idx")_sf_${level}.pgn"

  "$ROOT_DIR/scripts/run_stockfish_match.sh" "$STOCKFISH_BIN" "$level" "$GAMES" "$TC" "$pgn" >/dev/null

  tsv="$($ROOT_DIR/scripts/estimate_elo.py "$pgn" --engine-name "$ENGINE_NAME" --tsv)"
  IFS=$'\t' read -r games wins draws losses score_pct elo_diff ci_low ci_high los_pct <<< "$tsv"

  wdl="${wins}/${draws}/${losses}"
  est_abs="$(awk -v lvl="$level" -v d="$elo_diff" 'BEGIN{printf "%.1f", lvl + d}')"
  ci_abs_low="$(awk -v lvl="$level" -v lo="$ci_low" 'BEGIN{printf "%.1f", lvl + lo}')"
  ci_abs_high="$(awk -v lvl="$level" -v hi="$ci_high" 'BEGIN{printf "%.1f", lvl + hi}')"

  printf "%-8s %-7s %-8s %-10.2f %+.1f [%+.1f,%+.1f] %-8.1f %s [%s,%s]\n" \
    "$level" "$games" "$wdl" "$score_pct" "$elo_diff" "$ci_low" "$ci_high" "$los_pct" "$est_abs" "$ci_abs_low" "$ci_abs_high"

  dist="$(awk -v s="$score_pct" 'BEGIN{d=s-50; if (d < 0) d=-d; printf "%.6f", d}')"
  is_better="$(awk -v d="$dist" -v b="$best_dist" 'BEGIN{print (d < b) ? 1 : 0}')"
  if [ "$is_better" -eq 1 ]; then
    best_dist="$dist"
    best_level="$level"
    best_abs="$est_abs"
  fi

  sum_abs="$(awk -v a="$sum_abs" -v b="$est_abs" 'BEGIN{printf "%.6f", a + b}')"
  count=$((count + 1))
done

mean_abs="$(awk -v s="$sum_abs" -v c="$count" 'BEGIN{printf "%.1f", s / c}')"

echo
printf "Assessment complete. PGNs in: %s\n" "$OUT_DIR"
printf "Closest-to-even match level: %s (estimated engine Elo: %s)\n" "$best_level" "$best_abs"
printf "Simple average estimated engine Elo across levels: %s\n" "$mean_abs"
