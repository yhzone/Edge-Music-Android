#!/bin/sh
set -eu
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd -P)
OUT=$(mktemp -d /tmp/edge-appearance.XXXXXXXX)
cleanup() {
  case "$OUT" in
    /tmp/edge-appearance.????????) if [ "$(realpath "$OUT")" = "$OUT" ] && [ ! -L "$OUT" ]; then rm -rf -- "${OUT:?}"; fi ;;
  esac
}
trap cleanup EXIT
javac --release 8 -encoding UTF-8 -Xlint:all,-options -Werror -d "$OUT" \
  "$ROOT/app/src/main/java/zone/yby/edgemusic/AppearanceRules.java" "$ROOT/tests/AppearanceRulesTest.java"
java -cp "$OUT" zone.yby.edgemusic.AppearanceRulesTest
