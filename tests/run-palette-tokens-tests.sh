#!/bin/sh
set -eu
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd -P)
OUT=$(mktemp -d /tmp/edge-palette.XXXXXXXX)
cleanup() {
  case "$OUT" in
    /tmp/edge-palette.????????) if [ "$(realpath "$OUT")" = "$OUT" ] && [ ! -L "$OUT" ]; then rm -rf -- "${OUT:?}"; fi ;;
  esac
}
trap cleanup EXIT
javac --release 8 -encoding UTF-8 -Xlint:all,-options -Werror -d "$OUT" \
  "$ROOT/app/src/main/java/zone/yby/edgemusic/Palette.java" "$ROOT/tests/PaletteTokensTest.java"
java -cp "$OUT" zone.yby.edgemusic.PaletteTokensTest "$OUT/samples.txt"

SPARK=${SPARKUI_ROOT:-"$ROOT/../.tools/spark130"}/library
CORE=${EDGEMUSIC_CORE:-"$ROOT/../EdgeMusic-Core"}/entry/src/main
if [ -f "$SPARK/src/main/ets/theme/SparkThemeController.ets" ] && [ -f "$CORE/ets/theme/Appearance.ets" ] &&
   command -v node >/dev/null && node -e 'process.exit(typeof require("node:module").stripTypeScriptTypes === "function" ? 0 : 1)'; then
  node "$ROOT/tests/palette-tokens.mjs" "$SPARK" "$CORE" "$OUT/samples.txt"
else
  echo 'Palette source differential skipped: requires local SparkUI v1.3.0, Core and Node 22.13+'
fi
