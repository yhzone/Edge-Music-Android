#!/bin/sh
set -eu

root=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
temporary=$(mktemp -d "${TMPDIR:-/tmp}/edgemusic-order.XXXXXXXX")
cleanup() {
    case "$temporary" in
        /*/edgemusic-order.????????) [ ! -d "$temporary" ] || rm -rf -- "${temporary:?}" ;;
        *) printf '%s\n' "Refusing unexpected output path: $temporary" >&2 ;;
    esac
}
trap cleanup EXIT
trap 'exit 1' HUP INT TERM

javac --release 8 -encoding UTF-8 -Xlint:all,-options -Werror -d "$temporary" \
    "$root/app/src/main/java/zone/yby/edgemusic/QueueActions.java" \
    "$root/app/src/main/java/zone/yby/edgemusic/PlaybackOrder.java" \
    "$root/tests/PlaybackOrderTest.java"
java -cp "$temporary" PlaybackOrderTest
