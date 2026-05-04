#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
SRC_DIR="$ROOT_DIR/src/main/java"
OUT_DIR="$ROOT_DIR/build/classes"

rm -rf "$OUT_DIR"
mkdir -p "$OUT_DIR"

if ! command -v javac >/dev/null 2>&1; then
  echo "javac not found in PATH" >&2
  exit 1
fi

SOURCE_LIST="$ROOT_DIR/build/sources.list"
find "$SRC_DIR" -name '*.java' | sort > "$SOURCE_LIST"

javac --release 11 -d "$OUT_DIR" @"$SOURCE_LIST"

echo "Built engine classes in $OUT_DIR"
