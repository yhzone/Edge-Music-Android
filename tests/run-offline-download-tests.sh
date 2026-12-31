#!/bin/sh
set -eu
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd -P)
SRC="$ROOT/app/src/main/java/zone/yby/edgemusic"
TEST_TMP_ROOT=$(CDPATH= cd -- "${TMPDIR:-/tmp}" && pwd -P)
OUT=$(mktemp -d "${TEST_TMP_ROOT%/}/edgemusic-offline-download.XXXXXXXX")
cleanup() {
  case "$OUT" in
    "${TEST_TMP_ROOT%/}"/edgemusic-offline-download.????????)
      if [ -d "$OUT" ] && [ ! -L "$OUT" ]; then
        RESOLVED_OUT=$(CDPATH= cd -- "$OUT" && pwd -P)
        if [ "$RESOLVED_OUT" = "$OUT" ]; then rm -rf -- "${OUT:?}"; fi
      fi ;;
    *) printf '%s\n' "Refusing unexpected test path: $OUT" >&2 ;;
  esac
}
trap cleanup 0
trap 'exit 129' 1
trap 'exit 130' 2
trap 'exit 143' 15
JSON=${ANDROID_JSON_JAR:-/usr/share/java/com.android.json.jar}
if [ ! -r "$JSON" ]; then JSON="$ROOT/../.tools/android-json-test/extracted/usr/share/java/com.android.json.jar"; fi
if [ ! -r "$JSON" ]; then echo 'OfflineDownloadTest needs libandroid-json-java (set ANDROID_JSON_JAR)' >&2; exit 1; fi
javac --release 8 -encoding UTF-8 -Xlint:all,-options -Werror -cp "$JSON" -d "$OUT" \
  "$SRC/Entry.java" "$SRC/OfflineDownload.java" "$SRC/LyricFiles.java" \
  "$SRC/LyricParser.java" "$SRC/LyricDocument.java" "$SRC/LyricSources.java" \
  "$SRC/CoverSource.java" "$ROOT/tests/OfflineDownloadTest.java"
java -cp "$OUT:$JSON" zone.yby.edgemusic.OfflineDownloadTest
