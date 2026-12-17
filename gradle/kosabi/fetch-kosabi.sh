#!/usr/bin/env bash
#
# fetch-kosabi.sh <out dir>: downloads the prebuilt Kosabi jars and runtime dependencies
# from Maven Central, verifying every file's sha256.
# Writes <out dir>/plugin-classpath.txt for -Phttp4k.kosabi.plugin=$(cat <out dir>/plugin-classpath.txt).
set -euo pipefail
if command -v sha256sum >/dev/null; then sha256() { sha256sum "$1" | cut -d" " -f1; }
else sha256() { shasum -a 256 "$1" | cut -d" " -f1; }; fi
download() {
  [ -f "$2" ] && return 0
  curl -fsSL --retry 5 --retry-delay 3 --retry-connrefused -o "$2.part" "$1" || {
    echo "fetch-kosabi: could not download $1 (curl exit $?)" >&2; rm -f "$2.part"; exit 1; }
  mv "$2.part" "$2"
}
KOSABI_RELEASE=${KOSABI_RELEASE:-https://github.com/meta/buck2/releases/download/latest}
OUT=$(mkdir -p "${1:?out dir}" && cd "$1" && pwd -P)
HERE=$(cd "$(dirname "$0")" && pwd -P)
INPUTS=${KOSABI_INPUTS:-$HOME/.cache/kosabi-inputs}; mkdir -p "$INPUTS"
get() {
  download "$1" "$2"
  [ "$(sha256 "$2")" = "$3" ] && return 0
  rm -f "$2"
  echo "fetch-kosabi: $1 does not match pinned sha256 $3." >&2
  exit 1
}
grep -v '^#' "$HERE/kosabi-release.sha256" | while read -r sha asset dest; do
  [ -z "${sha:-}" ] && continue
  get "$KOSABI_RELEASE/$asset" "$OUT/$dest" "$sha"
done
grep -v '^#' "$HERE/kosabi-inputs.txt" | while read -r group name version sha url; do
  [ -z "${group:-}" ] && continue
  get "$url" "$INPUTS/$name-$version.jar" "$sha"
done
echo "$OUT/kosabi-gradle-plugin.jar:$INPUTS/kotlin-metadata-jvm-2.4.20.jar:$INPUTS/asm-9.7.jar" > "$OUT/plugin-classpath.txt"
echo "fetch-kosabi: ready in $OUT"
