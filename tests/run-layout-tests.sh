#!/bin/sh
set -eu
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd -P)
TEST_TMP_ROOT=$(CDPATH= cd -- "${TMPDIR:-/tmp}" && pwd -P)
OUT=$(mktemp -d "$TEST_TMP_ROOT/edgemusic-layout.XXXXXXXX")
cleanup() {
  # Delete only the exact absolute, physical directory returned above by mktemp.
  case "$OUT" in
    "$TEST_TMP_ROOT"/edgemusic-layout.????????)
      if [ -d "$OUT" ] && [ ! -L "$OUT" ]; then
        RESOLVED_OUT=$(CDPATH= cd -- "$OUT" && pwd -P)
        if [ "$RESOLVED_OUT" = "$OUT" ]; then
          rm -rf -- "${OUT:?}"
        else
          printf '%s\n' "Refusing noncanonical test output path: $OUT" >&2
        fi
      fi
      ;;
    *) printf '%s\n' "Refusing unexpected test output path: $OUT" >&2 ;;
  esac
}
trap cleanup 0
trap 'exit 129' 1
trap 'exit 130' 2
trap 'exit 143' 15
# New JDKs warn that release 8 itself is obsolete; retain all source-code lint.
javac --release 8 -encoding UTF-8 -Xlint:all,-options -Werror -d "$OUT" \
  "$ROOT/app/src/main/java/zone/yby/edgemusic/LayoutRules.java" \
  "$ROOT/tests/LayoutRulesTest.java"
java -cp "$OUT" LayoutRulesTest
