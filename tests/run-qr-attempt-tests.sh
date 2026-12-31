#!/bin/sh
set -eu
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd -P)
SRC="$ROOT/app/src/main/java/zone/yby/edgemusic"
OUT=$(mktemp -d /tmp/edge-qr-test.XXXXXXXX)
cleanup() {
  case "$OUT" in
    /tmp/edge-qr-test.????????) if [ "$(realpath "$OUT")" = "$OUT" ] && [ ! -L "$OUT" ]; then rm -rf -- "${OUT:?}"; fi ;;
  esac
}
trap cleanup EXIT
javac --release 8 -encoding UTF-8 -Xlint:all,-options -Werror -d "$OUT" "$SRC/NetEaseAuth.java" "$SRC/QrAttempt.java" "$ROOT/tests/QrAttemptTest.java"
java -cp "$OUT" QrAttemptTest
