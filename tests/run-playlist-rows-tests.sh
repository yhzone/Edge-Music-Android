#!/bin/sh
set -eu
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd -P)
OUT=$(mktemp -d /tmp/edge-playlist-rows.XXXXXXXX)
cleanup() {
  case "$OUT" in
    /tmp/edge-playlist-rows.????????) if [ "$(realpath "$OUT")" = "$OUT" ] && [ ! -L "$OUT" ]; then rm -rf -- "${OUT:?}"; fi ;;
  esac
}
trap cleanup EXIT
javac --release 8 -encoding UTF-8 -Xlint:all,-options -Werror -d "$OUT" \
  "$ROOT/tests/stubs/zone/yby/edgemusic/Entry.java" \
  "$ROOT/app/src/main/java/zone/yby/edgemusic/PlaylistRows.java" \
  "$ROOT/tests/PlaylistRowsTest.java"
java -cp "$OUT" zone.yby.edgemusic.PlaylistRowsTest
