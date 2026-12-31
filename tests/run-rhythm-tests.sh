#!/bin/sh
set -eu
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd -P)
OUT=$(mktemp -d /tmp/edge-rhythm.XXXXXXXX)
cleanup() {
  case "$OUT" in
    /tmp/edge-rhythm.????????) if [ "$(realpath "$OUT")" = "$OUT" ] && [ ! -L "$OUT" ]; then rm -rf -- "${OUT:?}"; fi ;;
  esac
}
trap cleanup EXIT
javac --release 8 -encoding UTF-8 -Xlint:all,-options -Werror -d "$OUT" \
  "$ROOT/app/src/main/java/zone/yby/edgemusic/RhythmRules.java" \
  "$ROOT/app/src/main/java/zone/yby/edgemusic/RhythmPermission.java" \
  "$ROOT/tests/RhythmRulesTest.java"
java -cp "$OUT" zone.yby.edgemusic.RhythmRulesTest
# Guard the production wiring that the pure rules alone cannot observe.
grep -Fq 'android.permission.RECORD_AUDIO' "$ROOT/app/src/main/AndroidManifest.xml" \
  || { echo 'AndroidManifest is missing RECORD_AUDIO for the Visualizer FFT capture' >&2; exit 1; }
grep -Fq 'RhythmPermission.effective(savedRhythm, rhythmGranted)' "$ROOT/app/src/main/java/zone/yby/edgemusic/MainActivity.java" \
  || { echo 'MainActivity does not keep the saved rhythm switch off without permission' >&2; exit 1; }
grep -Fq 'requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQUEST_RECORD_AUDIO)' "$ROOT/app/src/main/java/zone/yby/edgemusic/MainActivity.java" \
  || { echo 'MainActivity does not request RECORD_AUDIO from the rhythm switch' >&2; exit 1; }
grep -Fq 'lyricsPane.setRhythmGateListener(this::syncRhythmVisualizer)' "$ROOT/app/src/main/java/zone/yby/edgemusic/MainActivity.java" \
  || { echo 'LyricsPane gate is not wired to the Visualizer lifecycle' >&2; exit 1; }
grep -Fq 'VisualizerRhythm' "$ROOT/app/src/main/java/zone/yby/edgemusic/MainActivity.java" \
  || { echo 'MainActivity does not own a VisualizerRhythm source' >&2; exit 1; }
