#!/bin/sh
# Run after assembleDebug. Uses a local Robolectric 4.12.2 runtime and Android 14 instrumented i6.
set -eu
root=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd -P)
runtime=${ROBOLECTRIC_HOME:-"$root/../.tools/measure14"}
build=$root/app/build
classes=${PLAYER_CLASSES:-$build/intermediates/javac/debug/classes}
test -f "$classes/zone/yby/edgemusic/MainActivity.class"
out=$(mktemp -d /tmp/player-framework.XXXXXXXX)
trap 'case "$out" in /tmp/player-framework.????????) if [ "$(realpath "$out")" = "$out" ] && [ ! -L "$out" ]; then rm -rf -- "${out:?}"; fi;; esac' EXIT
mkdir -p "$out/com/android/tools/test_config"
printf 'android_merged_manifest=%s\nandroid_resource_apk=%s\nandroid_custom_package=zone.yby.edgemusic\n' \
  "$build/intermediates/merged_manifests/debug/AndroidManifest.xml" "$build/outputs/apk/debug/app-debug.apk" > "$out/com/android/tools/test_config.properties"
cp="$out:$classes:$build/intermediates/compile_and_runtime_not_namespaced_r_class_jar/debug/R.jar:$root/app/libs/*:$runtime/lib/*:$runtime/*"
javac -proc:none -cp "$cp" -d "$out" "$root/tests/PlayerFrameworkTest.java"
java -Xmx640m -Djava.io.tmpdir="$out" -Duser.home="$out" -Drobolectric.offline=true -Drobolectric.dependency.dir="$runtime" \
  -Dlegacy.player="${LEGACY_PLAYER:-false}" -cp "$cp" org.junit.runner.JUnitCore zone.yby.edgemusic.PlayerFrameworkTest
