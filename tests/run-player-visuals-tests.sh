#!/bin/sh
set -eu
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd -P)
OUT=$(mktemp -d /tmp/edge-visuals.XXXXXXXX)
cleanup() {
  case "$OUT" in
    /tmp/edge-visuals.????????) if [ "$(realpath "$OUT")" = "$OUT" ] && [ ! -L "$OUT" ]; then rm -rf -- "${OUT:?}"; fi ;;
  esac
}
trap cleanup EXIT
javac --release 8 -encoding UTF-8 -Xlint:all,-options -Werror -d "$OUT" "$ROOT/app/src/main/java/zone/yby/edgemusic/PlayerVisuals.java" "$ROOT/app/src/main/java/zone/yby/edgemusic/MotionRules.java" "$ROOT/tests/PlayerVisualsTest.java"
java -cp "$OUT" zone.yby.edgemusic.PlayerVisualsTest "$OUT/sample.txt" "$OUT/motion.txt"
SPARK=${SPARKUI_ROOT:-"$ROOT/../.tools/spark130"}/library/src/main/ets
if [ -f "$SPARK/components/transition/TransitionSpec.ets" ] && command -v node >/dev/null; then
  node "$ROOT/tests/spark-motion.mjs" "$SPARK" "$OUT/motion.txt"
else
  echo 'SparkUI differential skipped: requires local SparkUI v1.3.0 and Node'
fi
SRC=${EDGEMUSIC_CORE:-"$ROOT/../EdgeMusic-Core"}/entry/src/main/ets/theme/Palette.ets
if [ ! -f "$SRC" ] || ! command -v node >/dev/null; then echo 'Palette differential skipped: requires local Core and Node'; exit 0; fi
node --input-type=module - "$SRC" "$OUT/sample.txt" <<'JS'
import fs from 'node:fs';
import { stripTypeScriptTypes } from 'node:module';
const code = stripTypeScriptTypes(fs.readFileSync(process.argv[2], 'utf8'));
const { palette } = await import('data:text/javascript;base64,'+Buffer.from(code).toString('base64'));
const rgb = v => ({red:v>>16&255,green:v>>8&255,blue:v&255});
const lines = fs.readFileSync(process.argv[3],'utf8').trim().split('\n');
for (const line of lines) {
  const [a,b,light,dark] = line.split(' ').map(Number);
  const picks = [...palette(rgb(a),rgb(b)).matchAll(/--primary: #([\da-f]{6});/g)].map(m=>parseInt(m[1],16)|0xff000000);
  if ((picks[0]??0)!==light || (picks[1]??0)!==dark) throw Error('Palette mismatch: '+line);
}
console.log(`Core Palette differential: ${lines.length} color pairs, light/dark matched (original type-erased Core)`);
JS
