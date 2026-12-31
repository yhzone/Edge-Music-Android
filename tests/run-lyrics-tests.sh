#!/bin/sh
set -eu
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd -P)
TEST_TMP_ROOT=$(CDPATH= cd -- "${TMPDIR:-/tmp}" && pwd -P)
OUT=$(mktemp -d "${TEST_TMP_ROOT%/}/edgemusic-lyrics.XXXXXXXX")
cleanup() {
  case "$OUT" in
    "${TEST_TMP_ROOT%/}"/edgemusic-lyrics.????????)
      if [ -d "$OUT" ] && [ ! -L "$OUT" ]; then
        RESOLVED_OUT=$(CDPATH= cd -- "$OUT" && pwd -P)
        if [ "$RESOLVED_OUT" = "$OUT" ]; then rm -rf -- "${OUT:?}";
        else printf '%s\n' "Refusing noncanonical test output path: $OUT" >&2; fi
      fi ;;
    *) printf '%s\n' "Refusing unexpected test output path: $OUT" >&2 ;;
  esac
}
trap cleanup 0
trap 'exit 129' 1
trap 'exit 130' 2
trap 'exit 143' 15
javac --release 8 -encoding UTF-8 -Xlint:all,-options -Werror -d "$OUT" \
  "$ROOT/app/src/main/java/zone/yby/edgemusic/LyricParser.java" \
  "$ROOT/app/src/main/java/zone/yby/edgemusic/SweepTiming.java" \
  "$ROOT/tests/LyricParserTest.java"
java -cp "$OUT" LyricParserTest
CORE_ROOT=${EDGE_MUSIC_CORE_ROOT:-/root/workspace/EdgeMusic-Core}
CORE_SOURCE="$CORE_ROOT/entry/src/main/ets/music/Lyrics.ets"
# Node 24 has a built-in TypeScript type eraser; no tsc/package install or network is needed.
if command -v node >/dev/null 2>&1 && [ -f "$CORE_SOURCE" ] && \
  node -e 'process.exit(typeof require("node:module").stripTypeScriptTypes === "function" ? 0 : 1)' ; then
  java -cp "$OUT" LyricParserTest --dump-differential > "$OUT/vectors.json"
  node --disable-warning=ExperimentalWarning --input-type=module - "$CORE_SOURCE" "$OUT/vectors.json" <<'JS'
import fs from 'node:fs';
import {stripTypeScriptTypes} from 'node:module';
import {isDeepStrictEqual} from 'node:util';
const source = fs.readFileSync(process.argv[2], 'utf8');
const javascript = stripTypeScriptTypes(source, {mode: 'strip'});
const original = await import('data:text/javascript;base64,' + Buffer.from(javascript).toString('base64'));
const cases = JSON.parse(fs.readFileSync(process.argv[3], 'utf8'));
let points = 0;
for (let index = 0; index < cases.length; index++) {
  const item = cases[index];
  const lines = item.op === 'parse' ? original.parseCues(item.input, item.relative) : original.buildLyrics(item.input);
  const result = {lines, standard: original.standardLyrics(lines), positions: item.actual.positions.map(({at}) => ({
    at, active: original.lineAt(lines, at), held: lines.indexOf(original.heldCue(lines, at))
  }))};
  if (!isDeepStrictEqual(item.actual, result)) {
    console.error('Core differential mismatch at case', index, JSON.stringify(item));
    console.error('Original result:', JSON.stringify(result));
    process.exit(1);
  }
  points += result.positions.length;
}
console.log(`Core Lyrics differential: ${cases.length} invented cases, ${points} position probes matched (Node built-in type erasure)`);
JS
else
  printf '%s\n' 'Core differential skipped: needs local Core checkout and Node built-in stripTypeScriptTypes; hand-written Java assertions still ran.'
fi
