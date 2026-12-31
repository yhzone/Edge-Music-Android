#!/bin/sh
set -eu
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd -P)
TEST_TMP_ROOT=$(CDPATH= cd -- "${TMPDIR:-/tmp}" && pwd -P)
OUT=$(mktemp -d "${TEST_TMP_ROOT%/}/edgemusic-dynamics.XXXXXXXX")
cleanup() {
  case "$OUT" in
    "${TEST_TMP_ROOT%/}"/edgemusic-dynamics.????????)
      if [ -d "$OUT" ] && [ ! -L "$OUT" ]; then
        RESOLVED_OUT=$(CDPATH= cd -- "$OUT" && pwd -P)
        if [ "$RESOLVED_OUT" = "$OUT" ]; then rm -rf -- "${OUT:?}";
        else printf '%s\n' "Refusing noncanonical output path: $OUT" >&2; fi
      fi ;;
    *) printf '%s\n' "Refusing unexpected output path: $OUT" >&2 ;;
  esac
}
trap cleanup 0
trap 'exit 129' 1
trap 'exit 130' 2
trap 'exit 143' 15
javac --release 8 -encoding UTF-8 -Xlint:all,-options -Werror -d "$OUT" \
  "$ROOT/app/src/main/java/zone/yby/edgemusic/PcmDynamics.java" \
  "$ROOT/tests/PcmDynamicsTest.java"
java -cp "$OUT" PcmDynamicsTest "$OUT/differential.jsonl"
CORE=${EDGEMUSIC_CORE:-"$ROOT/../EdgeMusic-Core"}
if ! command -v node >/dev/null 2>&1 || [ ! -f "$CORE/entry/src/main/ets/playback/Dynamics.ets" ]; then
  printf '%s\n' 'Core Dynamics differential: SKIPPED (local Core or Node unavailable)'
  exit 0
fi
node --input-type=module - "$CORE/entry/src/main/ets/playback/Dynamics.ets" "$OUT/differential.jsonl" <<'JS'
import fs from 'node:fs';
import * as module from 'node:module';
if (typeof module.stripTypeScriptTypes !== 'function') {
  console.log('Core Dynamics differential: SKIPPED (Node built-in type erasure unavailable)');
  process.exit(0);
}
let source = fs.readFileSync(process.argv[2], 'utf8').replace(/^import .*$/gm, '');
source = source.slice(0, source.indexOf('export function monitorAudio'));
const { Dynamics } = await import('data:text/javascript;base64,' + Buffer.from(module.stripTypeScriptTypes(source)).toString('base64'));
const cases = fs.readFileSync(process.argv[3], 'utf8').trim().split('\n');
let probes = 0;
function eq(expected, actual, label) {
  if (!Number.isFinite(actual) || Math.abs(expected - actual) > 1e-11) throw new Error(label + ': ' + expected + ' != ' + actual);
  probes++;
}
for (const [i, line] of cases.entries()) {
  const d = new Dynamics();
  for (const event of JSON.parse(line)) {
    if (event.op === 'subscribe') d.subscribe(event.id, event.active);
    else if (event.op === 'reset') d.reset();
    else if (event.op === 'capture') {
      const bytes = Uint8Array.from(Buffer.from(event.hex, 'hex'));
      d.capture(bytes.buffer, event.bytes, event.format, event.channels, event.rate);
    } else {
      eq(event.pulse, d.tick(), 'case ' + i + ' pulse');
      for (let band = 0; band < 3; band++) eq(event.bands[band], d.bands[band], 'case ' + i + ' band ' + band);
    }
  }
}
console.log('Core Dynamics differential: ' + cases.length + ' numeric scenarios, ' + probes + ' pulse/band probes matched (original Core type erasure)');
JS
