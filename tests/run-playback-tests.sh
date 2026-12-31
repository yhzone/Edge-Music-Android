#!/bin/sh
set -eu
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
OUT=$(mktemp -d "${TMPDIR:-/tmp}/edgemusic-playback.XXXXXXXX")
cleanup() {
  case "$OUT" in
    /*/edgemusic-playback.????????) [ -d "$OUT" ] && rm -rf -- "${OUT:?}" ;;
    *) printf '%s\n' "Refusing unexpected test output path: $OUT" >&2 ;;
  esac
}
trap cleanup EXIT HUP INT TERM
javac --release 8 -encoding UTF-8 -Xlint:all,-options -Werror -d "$OUT" \
  "$ROOT/app/src/main/java/zone/yby/edgemusic/PlaybackProgress.java" \
  "$ROOT/app/src/main/java/zone/yby/edgemusic/QueueActions.java" \
  "$ROOT/tests/PlaybackRulesTest.java"
java -cp "$OUT" PlaybackRulesTest
