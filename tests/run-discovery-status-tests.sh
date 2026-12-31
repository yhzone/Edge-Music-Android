#!/bin/sh
set -eu
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd -P)
OUT=$(mktemp -d /tmp/edge-discovery-status.XXXXXXXX)
cleanup() {
  case "$OUT" in
    /tmp/edge-discovery-status.????????) if [ "$(realpath "$OUT")" = "$OUT" ] && [ ! -L "$OUT" ]; then rm -rf -- "${OUT:?}"; fi ;;
  esac
}
trap cleanup EXIT
javac --release 8 -encoding UTF-8 -Xlint:all,-options -Werror -d "$OUT" \
  "$ROOT/app/src/main/java/zone/yby/edgemusic/NetEaseAuth.java" \
  "$ROOT/app/src/main/java/zone/yby/edgemusic/DiscoveryStatus.java" \
  "$ROOT/tests/DiscoveryStatusTest.java"
java -cp "$OUT" zone.yby.edgemusic.DiscoveryStatusTest
