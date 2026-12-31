#!/bin/sh
set -eu
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd -P)
OUT=$(mktemp -d /tmp/edge-slider.XXXXXXXX)
cleanup() {
  case "$OUT" in
    /tmp/edge-slider.????????) if [ "$(realpath "$OUT")" = "$OUT" ] && [ ! -L "$OUT" ]; then rm -rf -- "${OUT:?}"; fi ;;
  esac
}
trap cleanup EXIT
javac --release 8 -encoding UTF-8 -Xlint:all,-options -Werror -d "$OUT" \
  "$ROOT/app/src/main/java/zone/yby/edgemusic/SliderRules.java" "$ROOT/tests/SliderRulesTest.java"
java -cp "$OUT" zone.yby.edgemusic.SliderRulesTest "$OUT/positions.txt"

SRC=${SPARKUI_ROOT:-"$ROOT/../.tools/spark130"}/library/src/main/ets/components/slider/SSlider.ets
if [ ! -f "$SRC" ] || ! command -v node >/dev/null || ! node -e 'process.exit(require("node:module").stripTypeScriptTypes ? 0 : 1)'; then
  echo 'SSlider differential skipped: requires local SparkUI v1.3.0 and Node with stripTypeScriptTypes'
  exit 0
fi
node --input-type=module - "$SRC" "$OUT/positions.txt" <<'JS'
import fs from 'node:fs';
import assert from 'node:assert/strict';
import {stripTypeScriptTypes} from 'node:module';
const src = fs.readFileSync(process.argv[2], 'utf8');
const method = name => {
  const start = src.indexOf(`  private ${name}(`);
  assert.notEqual(start, -1);
  return src.slice(start, src.indexOf('\n  }', start) + 4);
};
// Only the zero-based integer tick mapping used by Edge Music. This sparse local checkout
// lacks NumberFieldLogic; sparkDecimalsOf is only asked for the constants 0 and 1 here.
const code = `function sparkDecimalsOf(n) { if (n !== 0 && n !== 1) throw Error(n); return 0; }
  ${src.slice(src.indexOf('const THUMB:'), src.indexOf('export function sparkSnapRange'))}
  export class Slider {
    min = 0; step = 1; vertical = false;
    ${method('ratioOf')} ${method('posOf')} ${method('valueAt')}
    center(value) { return this.posOf(value) + THUMB / 2; }
  }`;
const {Slider} = await import('data:text/javascript;base64,' + Buffer.from(stripTypeScriptTypes(code)).toString('base64'));
const slider = new Slider();
const rows = fs.readFileSync(process.argv[3], 'utf8').trim().split('\n');
for (const line of rows) {
  const [max, width, value, center, x, snapped] = line.split(' ').map(Number);
  slider.max = max; slider.trackLength = width;
  assert.ok(Math.abs(slider.center(value) - center) < 1e-9, line);
  assert.equal(slider.valueAt(x), snapped, line);
}
console.log(`SparkUI SSlider differential: ${rows.length} horizontal integer position and snap samples matched`);
JS
