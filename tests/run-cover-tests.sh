#!/bin/sh
set -eu
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd -P)
SRC="$ROOT/app/src/main/java/zone/yby/edgemusic"
OUT=$(mktemp -d /tmp/edge-cover-test.XXXXXXXX)
cleanup() {
  case "$OUT" in
    /tmp/edge-cover-test.????????) if [ "$(realpath "$OUT")" = "$OUT" ] && [ ! -L "$OUT" ]; then rm -rf -- "${OUT:?}"; fi ;;
  esac
}
trap cleanup EXIT
JSON=${ANDROID_JSON_JAR:-/usr/share/java/com.android.json.jar}
if [ ! -r "$JSON" ]; then JSON="$ROOT/../.tools/android-json-test/extracted/usr/share/java/com.android.json.jar"; fi
if [ ! -r "$JSON" ]; then echo 'CoverTest needs libandroid-json-java (set ANDROID_JSON_JAR)' >&2; exit 1; fi
javac --release 8 -encoding UTF-8 -Xlint:all,-options -Werror -cp "$JSON" -d "$OUT" \
    "$SRC/CoverSource.java" "$SRC/CoverTransport.java" "$SRC/CoverRequests.java" \
    "$SRC/Entry.java" "$SRC/OmspClient.java" "$SRC/NetEaseClient.java" "$SRC/PlaylistRows.java" "$SRC/NetEaseAuth.java" \
    "$SRC/QrAttempt.java" "$SRC/StreamRequest.java" "$ROOT/tests/CoverTest.java"
java -cp "$OUT:$JSON" zone.yby.edgemusic.CoverTest
