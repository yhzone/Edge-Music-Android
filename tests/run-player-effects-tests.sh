#!/bin/sh
set -eu
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd -P)
OUT=$(mktemp -d /tmp/edge-effects.XXXXXXXX)
cleanup() {
  case "$OUT" in
    /tmp/edge-effects.????????) if [ "$(realpath "$OUT")" = "$OUT" ] && [ ! -L "$OUT" ]; then rm -rf -- "${OUT:?}"; fi ;;
  esac
}
trap cleanup EXIT
javac --release 8 -encoding UTF-8 -Xlint:all,-options -Werror -d "$OUT" \
  "$ROOT/app/src/main/java/zone/yby/edgemusic/MotionRules.java" \
  "$ROOT/app/src/main/java/zone/yby/edgemusic/PlayerEffectRules.java" \
  "$ROOT/tests/PlayerEffectRulesTest.java"
java -cp "$OUT" zone.yby.edgemusic.PlayerEffectRulesTest
# Guard the production wiring that the pure rules alone cannot observe.
SRC="$ROOT/app/src/main/java/zone/yby/edgemusic"
grep -Fq 'animator.setDuration(PlayerEffectRules.pressDuration(reduced))' "$SRC/PlayerMotion.java" \
  || { echo 'PlayerMotion press duration is not wired to the instant rule' >&2; exit 1; }
grep -Fq 'pane.setAlpha(EASE.getInterpolation(PlayerEffectRules.axisEnterAlpha(t)))' "$SRC/PlayerMotion.java" \
  || { echo 'PlayerMotion shared-axis enter opacity is not wired to the enter segment' >&2; exit 1; }
if grep -Fq 'fading ? MotionRules.segment(t, true) : t' "$SRC/PlayerMotion.java"; then
  echo 'PlayerMotion shared-axis enter opacity still falls back to raw time' >&2; exit 1
fi
grep -Fq 'gradientAlpha = PlayerEffectRules.backdropGradientAlpha(expanded, stage)' "$SRC/PlayerBackdrop.java" \
  || { echo 'PlayerBackdrop gradient is not the constant expanded/stage rule' >&2; exit 1; }
grep -Fq 'PlayerEffectRules.blurRadius(blur, side, displayDp)' "$SRC/PlayerBackdrop.java" \
  || { echo 'PlayerBackdrop blur radius is not using the display-size rule' >&2; exit 1; }
