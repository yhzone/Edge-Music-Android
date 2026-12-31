#!/bin/sh
# Offline JVM tests using the explicitly marked Entry test stub, not Android/org.json.
set -eu
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
OUT=$(mktemp -d "${TMPDIR:-/tmp}/edgemusic-recommendation.XXXXXXXX")
cleanup() {
    # Verify this absolute, mktemp-created target before deleting compiled test output.
    case "$OUT" in
        /*/edgemusic-recommendation.????????) [ -d "$OUT" ] && rm -rf -- "$OUT" ;;
        *) printf '%s\n' "Refusing unexpected test output path: $OUT" >&2 ;;
    esac
}
trap cleanup EXIT HUP INT TERM
javac --release 8 -encoding UTF-8 -Xlint:all,-options -Werror -d "$OUT" \
    "$ROOT/tests/stubs/zone/yby/edgemusic/Entry.java" \
    "$ROOT/app/src/main/java/zone/yby/edgemusic/Recommendation.java" \
    "$ROOT/tests/RecommendationTest.java"
java -ea -cp "$OUT" zone.yby.edgemusic.RecommendationTest
