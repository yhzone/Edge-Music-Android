#!/bin/sh
set -eu

root=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
temporary=$(mktemp -d "${TMPDIR:-/tmp}/edgemusic-listening.XXXXXXXX")
cleanup() {
    case "$temporary" in
        /*/edgemusic-listening.????????) [ -d "$temporary" ] && rm -rf -- "${temporary:?}" ;;
        *) printf '%s\n' "Refusing unexpected test output path: $temporary" >&2 ;;
    esac
}
trap cleanup EXIT HUP INT TERM

javac --release 8 -encoding UTF-8 -Xlint:all,-options -Werror -d "$temporary" \
    "$root/app/src/main/java/zone/yby/edgemusic/ListeningLedger.java" \
    "$root/tests/ListeningLedgerTest.java"
java -cp "$temporary" zone.yby.edgemusic.ListeningLedgerTest
