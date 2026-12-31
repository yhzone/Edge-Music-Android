#!/bin/sh
set -eu
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd -P)
TEST_TMP_ROOT=$(CDPATH= cd -- "${TMPDIR:-/tmp}" && pwd -P)
OUT=$(mktemp -d "${TEST_TMP_ROOT%/}/edgemusic-lyric-document.XXXXXXXX")
cleanup() {
  case "$OUT" in
    "${TEST_TMP_ROOT%/}"/edgemusic-lyric-document.????????)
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
  "$ROOT/app/src/main/java/zone/yby/edgemusic/LyricDocument.java" \
  "$ROOT/tests/LyricDocumentTest.java"
java -cp "$OUT" LyricDocumentTest
CORE_ROOT=${EDGE_MUSIC_CORE_ROOT:-/root/workspace/EdgeMusic-Core}
if command -v node >/dev/null 2>&1 && [ -f "$CORE_ROOT/entry/src/main/ets/music/Lyrics.ets" ] && \
  [ -f "$CORE_ROOT/entry/src/main/ets/music/Sidecars.ets" ] && \
  node -e 'process.exit(typeof require("node:module").stripTypeScriptTypes === "function" ? 0 : 1)'; then
  java -cp "$OUT" LyricDocumentTest --dump > "$OUT/vectors.json"
  node --disable-warning=ExperimentalWarning --input-type=module - "$CORE_ROOT" "$OUT/vectors.json" <<'JS'
import fs from 'node:fs';
import {stripTypeScriptTypes} from 'node:module';
import {isDeepStrictEqual} from 'node:util';
const root = process.argv[2] + '/entry/src/main/ets/music/';
const lyrics = fs.readFileSync(root + 'Lyrics.ets', 'utf8');
const sidecars = fs.readFileSync(root + 'Sidecars.ets', 'utf8');
const start = sidecars.indexOf('export function cleanLyrics(');
const end = sidecars.indexOf('\nexport async function readWords(', start);
if (start < 0 || end < 0) throw new Error('Original cleanLyrics source boundary not found');
const source = stripTypeScriptTypes(lyrics + '\n' + sidecars.slice(start, end), {mode: 'strip'});
const original = await import('data:text/javascript;base64,' + Buffer.from(source).toString('base64'));
const keys = ['normal', 'wordforword', 'wordTranslation', 'wordTransliteration', 'translation', 'transliteration'];
const cases = JSON.parse(fs.readFileSync(process.argv[3], 'utf8'));
for (let i = 0; i < cases.length; i++) {
  const item = cases[i]; let result = null;
  try {
    const cleaned = original.cleanLyrics(item.op === 'decode' ? JSON.parse(item.input) : item.input);
    result = item.op === 'decode' ? keys.map(key => cleaned[key] ?? '') : JSON.stringify(cleaned);
  } catch { /* Both codecs reject invalid document/cues. */ }
  if (!isDeepStrictEqual(result, item.actual)) {
    console.error('Core Sidecars differential mismatch', i, JSON.stringify(item), JSON.stringify(result)); process.exit(1);
  }
}
console.log(`Core LyricDocument differential: ${cases.length} invented decode/encode cases matched (original cleanLyrics + Lyrics)`);
JS
else
  printf '%s\n' 'Core LyricDocument differential skipped: needs Core checkout and Node stripTypeScriptTypes.'
fi
