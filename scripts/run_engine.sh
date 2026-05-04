#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
OUT_DIR="$ROOT_DIR/build/classes"

usage() {
  cat >&2 <<'USAGE'
Usage:
  scripts/run_engine.sh           # interactive console in terminal
  scripts/run_engine.sh --raw     # raw UCI stdin/stdout mode
USAGE
}

RAW_MODE=0
if [ "${1:-}" = "--raw" ]; then
  RAW_MODE=1
  shift
fi

if [ "$#" -ne 0 ]; then
  usage
  exit 1
fi

if [ ! -d "$OUT_DIR" ]; then
  "$ROOT_DIR/scripts/build.sh"
fi

JAVA_CMD=(java -cp "$OUT_DIR" com.example.chess.UciMain)
IN_FIFO=""

cleanup() {
  if [ -n "${IN_FIFO:-}" ] && [ -e "$IN_FIFO" ]; then
    rm -f "$IN_FIFO"
  fi
}

trap cleanup EXIT

run_raw() {
  exec "${JAVA_CMD[@]}"
}

run_interactive() {
  IN_FIFO="$(mktemp -u /tmp/chess-java-uci-in.XXXXXX)"
  mkfifo "$IN_FIFO"

  "${JAVA_CMD[@]}" < "$IN_FIFO" &
  local engine_pid=$!

  exec 3>"$IN_FIFO"

  # Trigger handshake so the user immediately sees activity.
  printf 'uci\n' >&3
  printf 'isready\n' >&3

  cat >&2 <<'MSG'
[chess-java] Interactive UCI console.
[chess-java] Type commands; use 'quit' to exit.
[chess-java] Example:
  position startpos
  go movetime 1000
MSG

  while true; do
    if ! IFS= read -r -p "uci> " line; then
      printf 'quit\n' >&3 || true
      break
    fi

    if [ -z "$line" ]; then
      continue
    fi

    printf '%s\n' "$line" >&3

    if [ "$line" = "quit" ]; then
      break
    fi
  done

  exec 3>&-
  wait "$engine_pid"
}

if [ "$RAW_MODE" -eq 1 ] || [ ! -t 0 ] || [ ! -t 1 ]; then
  run_raw
else
  run_interactive
fi
