#!/bin/sh
set -eu
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd -P)
TEST_TMP_ROOT=$(CDPATH= cd -- "${TMPDIR:-/tmp}" && pwd -P)
OUT=$(mktemp -d "${TEST_TMP_ROOT%/}/edgemusic-lyric-sources.XXXXXXXX")
cleanup() {
  case "$OUT" in
    "${TEST_TMP_ROOT%/}"/edgemusic-lyric-sources.????????)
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
javac --release 8 -encoding UTF-8 -Xlint:all,-options -Werror -d "$OUT" \
  "$ROOT/app/src/main/java/zone/yby/edgemusic/LyricParser.java" \
  "$ROOT/app/src/main/java/zone/yby/edgemusic/LyricSources.java" \
  "$ROOT/app/src/main/java/zone/yby/edgemusic/LyricDocument.java" \
  "$ROOT/app/src/main/java/zone/yby/edgemusic/LyricFiles.java" \
  "$ROOT/app/src/main/java/zone/yby/edgemusic/LyricPlaybackSample.java" \
  "$ROOT/tests/LyricSourcesTest.java"
java -cp "$OUT" LyricSourcesTest
