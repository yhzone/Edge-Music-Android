#!/bin/sh
set -eu
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd -P)
SRC="$ROOT/app/src/main/java/zone/yby/edgemusic"
OUT=$(mktemp -d /tmp/edge-stream-test.XXXXXXXX)
cleanup() {
  case "$OUT" in
    /tmp/edge-stream-test.????????) if [ "$(realpath "$OUT")" = "$OUT" ] && [ ! -L "$OUT" ]; then rm -rf -- "${OUT:?}"; fi ;;
  esac
}
trap cleanup EXIT
javac --release 8 -encoding UTF-8 -Xlint:all,-options -Werror -d "$OUT" "$SRC/NetEaseAuth.java" "$SRC/QrAttempt.java" "$SRC/StreamRequest.java" "$SRC/PlaybackDeadline.java" "$ROOT/tests/StreamRequestTest.java"
java -cp "$OUT" zone.yby.edgemusic.StreamRequestTest
JSON=${ANDROID_JSON_JAR:-/usr/share/java/com.android.json.jar}
if [ ! -r "$JSON" ]; then JSON="$ROOT/../.tools/android-json-test/extracted/usr/share/java/com.android.json.jar"; fi
if [ ! -r "$JSON" ]; then echo 'StreamTransportTest needs libandroid-json-java (set ANDROID_JSON_JAR)' >&2; exit 1; fi
javac --release 8 -encoding UTF-8 -cp "$OUT:$JSON" -d "$OUT" "$SRC/Entry.java" "$SRC/CoverSource.java" "$SRC/ArtworkRecovery.java" "$SRC/OmspClient.java" "$SRC/NetEaseClient.java" "$SRC/PlaylistRows.java" "$SRC/StreamResolver.java" "$SRC/SessionScope.java" "$ROOT/tests/StreamTransportTest.java"
java -cp "$OUT:$JSON" zone.yby.edgemusic.StreamTransportTest
