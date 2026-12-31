#!/bin/sh
set -eu
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd -P)
TEST_TMP_ROOT=$(CDPATH= cd -- "${TMPDIR:-/tmp}" && pwd -P)
OUT=$(mktemp -d "${TEST_TMP_ROOT%/}/edgemusic-shell.XXXXXXXX")
cleanup() {
  # Check the absolute, physical mktemp directory before removing anything.
  case "$OUT" in
    "${TEST_TMP_ROOT%/}"/edgemusic-shell.????????)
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
# Suppress only the new-JDK warning that Java 8 itself is obsolete.
javac --release 8 -encoding UTF-8 -Xlint:all,-options -Werror -d "$OUT" \
  "$ROOT/app/src/main/java/zone/yby/edgemusic/LayoutRules.java" \
  "$ROOT/app/src/main/java/zone/yby/edgemusic/ShellPresentation.java" \
  "$ROOT/app/src/main/java/zone/yby/edgemusic/PanelState.java" \
  "$ROOT/tests/ShellPresentationTest.java" \
  "$ROOT/tests/PanelStateTest.java"
java -cp "$OUT" ShellPresentationTest
java -cp "$OUT" PanelStateTest
