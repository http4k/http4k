#!/bin/bash
set -euo pipefail

# Runs in the build job before publishAllPublicationsToHttp4kLtsRepository. Downloads each
# published module's and Gradle plugin marker's existing maven-metadata.xml from S3 into the
# build/lts-staging layout so Gradle merges the new release into the historical version list (instead of overwriting it).
#
# Uses per-object access (needs only s3:GetObject, which the publishing creds already have)
# rather than `aws s3 sync` (which would require s3:ListBucket on the whole bucket). The modules
# are independent, so they download in parallel.
#
# SAFETY: a missing object (clean 404) is a brand-new module and is fine — Gradle then writes a
# fresh single-version file. ANY OTHER error (403 / wrong region / network) is fatal: if we
# couldn't read the existing metadata we must NOT proceed, because the later push to S3 would
# overwrite the real multi-version metadata with a single-version one and destroy version history.

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
MANIFEST="$REPO_ROOT/build/publish-manifest.txt"
MARKERS="$REPO_ROOT/build/plugin-marker-manifest.txt"
LAYOUT="$REPO_ROOT/build/lts-staging"
BUCKET="${HTTP4K_MAVEN_BUCKET:-http4k-maven}"
PARALLELISM=16

[ -f "$MANIFEST" ] || { echo "ERROR: $MANIFEST not found (run writePublishManifest first)." >&2; exit 1; }

# $1 = one manifest line (GROUP|ARTIFACT_ID|...)
seed_module() {
    local GROUP ARTIFACT_ID _REST MODULE_PATH KEY err
    IFS='|' read -r GROUP ARTIFACT_ID _REST <<< "$1"
    MODULE_PATH="${GROUP//.//}/$ARTIFACT_ID"
    KEY="$MODULE_PATH/maven-metadata.xml"
    mkdir -p "$LAYOUT/$MODULE_PATH"

    if ! err=$(aws s3 cp "s3://$BUCKET/$KEY" "$LAYOUT/$KEY" --only-show-errors 2>&1); then
        case "$err" in
            *"Not Found"*|*404*) ;;  # brand-new module — fine
            *) echo "ERROR: cannot read s3://$BUCKET/$KEY (not a 404): $err" >&2
               echo "Refusing to continue — publishing would overwrite existing metadata." >&2
               return 1 ;;
        esac
    fi
}
export -f seed_module
export LAYOUT BUCKET

MODULES=$(cat "$MANIFEST"; if [ -f "$MARKERS" ]; then cat "$MARKERS"; fi)

printf '%s\n' "$MODULES" | tr '\n' '\0' \
    | xargs -0 -n 1 -P "$PARALLELISM" bash -euo pipefail -c 'seed_module "$1"' _

seeded=0
new=0
while IFS='|' read -r GROUP ARTIFACT_ID _REST; do
    if [ -f "$LAYOUT/${GROUP//.//}/$ARTIFACT_ID/maven-metadata.xml" ]; then seeded=$((seeded + 1)); else new=$((new + 1)); fi
done <<< "$MODULES"

echo "Pre-seeded existing maven-metadata.xml for $seeded module(s); $new brand-new module(s)."
