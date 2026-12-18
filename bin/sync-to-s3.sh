#!/bin/bash
set -euo pipefail

# Pushes the signed build/lts-staging Maven layout to S3 (runs in the isolated attest job, no Gradle).
#
# Artifacts (jars, poms, sigstore/provenance/sbom/license, .asc, checksums) copy in bulk. The
# artifact-level maven-metadata.xml is handled separately: only the coordinates in the publish
# manifest and the plugin marker manifest (org.http4k.<id>.gradle.plugin) have metadata that Gradle
# merged against S3 (via bin/preseed-metadata.sh), so only those are pushed. Any other metadata was
# written single-version by the local publish and must NOT be pushed, or it would overwrite the
# real multi-version history on S3.
#
# Both pushes are a single recursive `cp`: every artifact path is new per version, so there is
# nothing to compare, and `sync` would list the whole bucket to find that out.

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
LAYOUT="$REPO_ROOT/build/lts-staging"
MANIFEST="$REPO_ROOT/build/publish-manifest.txt"
MARKERS="$REPO_ROOT/build/plugin-marker-manifest.txt"
BUCKET="${HTTP4K_MAVEN_BUCKET:-s3://http4k-maven}"

[ -d "$LAYOUT" ]   || { echo "ERROR: $LAYOUT not found." >&2; exit 1; }
[ -f "$MANIFEST" ] || { echo "ERROR: $MANIFEST not found." >&2; exit 1; }

# 1. Everything except maven-metadata.xml (+ its checksums).
aws s3 cp "$LAYOUT" "$BUCKET" --recursive --exclude '*maven-metadata.xml*' --only-show-errors

# 2. Module-level maven-metadata.xml (Gradle-merged) only, per manifest coordinate, gathered
#    into one dir so they upload in one parallel call.
METADATA="$(mktemp -d)"
trap 'rm -rf "$METADATA"' EXIT

while IFS='|' read -r GROUP ARTIFACT_ID _MODULE_VERSION _BUILD_DIR; do
    MODULE_PATH="${GROUP//.//}/$ARTIFACT_ID"
    meta="$LAYOUT/$MODULE_PATH/maven-metadata.xml"
    if [ -f "$meta" ]; then "$REPO_ROOT/bin/fix-metadata-latest.sh" "$meta"; fi
    for ext in "" .md5 .sha1 .sha256 .sha512; do
        f="$meta$ext"
        if [ -f "$f" ]; then mkdir -p "$METADATA/$MODULE_PATH" && cp "$f" "$METADATA/$MODULE_PATH/"; fi
    done
done < <(cat "$MANIFEST"; [ -f "$MARKERS" ] && cat "$MARKERS")

aws s3 cp "$METADATA" "$BUCKET" --recursive --only-show-errors

echo "S3 sync complete."
