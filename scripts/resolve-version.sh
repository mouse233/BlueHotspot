#!/usr/bin/env bash
# Deterministic versionName and versionCode resolver for BlueHotspot Android Server releases.
#
# Post-migration scheme (all new beta and stable builds):
#   version_code = MIGRATION_BASE_CODE + commit_count * 2 + channel_offset
#     - MIGRATION_BASE_CODE = 1000 (keeps new codes far above legacy 2/3/4/5)
#     - commit_count        = git rev-list --count <ref> (requires full history)
#     - channel_offset      = 0 for beta, 1 for stable
#
# This guarantees:
#   - Every new Beta overrides all legacy releases (1256+ > 5).
#   - On the same commit, Stable overrides Beta (base + 1 > base).
#   - A future Stable at a later commit always overrides any earlier Beta.
#   - Rebuilding the same commit and channel always produces the same versionCode.
#   - No timestamps, random numbers, or CI run numbers are involved.
#
# Already-published legacy tags keep their exact shipped versionCode (and versionName
# where the tag differed from build.gradle.kts) so re-running an old tag never drifts:
#   v1.0.0      -> 2 (1.0.0)
#   v1.0.1-beta -> 3 (1.0.1)
#   v1.1.0      -> 4 (1.1.0)
#   v1.1.1      -> 5 (1.1.1)
set -euo pipefail

MIGRATION_BASE_CODE=1000
MAX_VERSION_CODE=2147483647

CHANNEL=""
REF="HEAD"
TAG_NAME=""
OVERRIDE_VERSION_NAME=""
OVERRIDE_VERSION_CODE=""
GITHUB_OUTPUT_FILE=""

usage() {
    cat <<'EOF' >&2
Usage: scripts/resolve-version.sh --channel <beta|stable> [options]

Options:
  --channel <beta|stable>   Release channel (required)
  --ref <git-ref>           Commit/ref to inspect (default: HEAD)
  --tag <tag-name>          Git tag name for stable releases (e.g. v1.2.0)
  --version-name <name>     Manual versionName override (leading 'v' stripped)
  --version-code <code>     Manual versionCode override (1..2147483647)
  --github-output <path>    Also append key=value outputs to this file
EOF
}

while [[ $# -gt 0 ]]; do
    case "$1" in
        --channel)
            [[ $# -ge 2 ]] || { echo "error: --channel requires a value" >&2; exit 1; }
            CHANNEL="$2"
            shift 2
            ;;
        --ref)
            [[ $# -ge 2 ]] || { echo "error: --ref requires a value" >&2; exit 1; }
            REF="$2"
            shift 2
            ;;
        --tag)
            [[ $# -ge 2 ]] || { echo "error: --tag requires a value" >&2; exit 1; }
            TAG_NAME="$2"
            shift 2
            ;;
        --version-name)
            [[ $# -ge 2 ]] || { echo "error: --version-name requires a value" >&2; exit 1; }
            OVERRIDE_VERSION_NAME="$2"
            shift 2
            ;;
        --version-code)
            [[ $# -ge 2 ]] || { echo "error: --version-code requires a value" >&2; exit 1; }
            OVERRIDE_VERSION_CODE="$2"
            shift 2
            ;;
        --github-output)
            [[ $# -ge 2 ]] || { echo "error: --github-output requires a value" >&2; exit 1; }
            GITHUB_OUTPUT_FILE="$2"
            shift 2
            ;;
        -h|--help)
            usage
            exit 0
            ;;
        *)
            echo "error: unknown option: $1" >&2
            usage
            exit 1
            ;;
    esac
done

case "$CHANNEL" in
    beta)   CHANNEL_OFFSET=0 ;;
    stable) CHANNEL_OFFSET=1 ;;
    *)
        echo "error: --channel must be 'beta' or 'stable' (got: '$CHANNEL')" >&2
        exit 1
        ;;
esac

if ! git rev-parse --is-inside-work-tree >/dev/null 2>&1; then
    echo "error: must run inside a git repository" >&2
    exit 1
fi

if [[ "$(git rev-parse --is-shallow-repository)" == "true" ]]; then
    echo "error: shallow clone detected; full history (fetch-depth: 0) is required to compute versionCode" >&2
    exit 1
fi

COMMIT_SHA="$(git rev-parse --verify "${REF}^{commit}")"
SHORT_SHA="$(git rev-parse --short=7 "$COMMIT_SHA")"
COMMIT_COUNT="$(git rev-list --count "$COMMIT_SHA")"

if ! [[ "$COMMIT_COUNT" =~ ^[0-9]+$ ]]; then
    echo "error: invalid commit count: '$COMMIT_COUNT'" >&2
    exit 1
fi

BASE_TAG="$(git describe --tags --abbrev=0 --match 'v[0-9]*' "$COMMIT_SHA" 2>/dev/null || true)"

LEGACY="false"
LEGACY_CODE=""
LEGACY_NAME=""
if [[ "$CHANNEL" == "stable" && -n "$TAG_NAME" ]]; then
    case "${TAG_NAME}:${COMMIT_SHA}" in
        v1.0.0:422e0e6df6c6b0c9c296a08128c36362f5ac3b5d)      LEGACY_CODE=2; LEGACY_NAME="1.0.0"; LEGACY="true" ;;
        v1.0.1-beta:bbdc80d409147f14af2b1d857243aae8f2a9520b) LEGACY_CODE=3; LEGACY_NAME="1.0.1"; LEGACY="true" ;;
        v1.1.0:9e1537bae10bc21e56a0911a39405e29b9a5c9c0)      LEGACY_CODE=4; LEGACY_NAME="1.1.0"; LEGACY="true" ;;
        v1.1.1:9e89c3e7b90b69d2739f23811abaf2ba466ee502)      LEGACY_CODE=5; LEGACY_NAME="1.1.1"; LEGACY="true" ;;
    esac
fi

if [[ -n "$OVERRIDE_VERSION_NAME" ]]; then
    VERSION_NAME="${OVERRIDE_VERSION_NAME#v}"
elif [[ "$LEGACY" == "true" && -n "$LEGACY_NAME" ]]; then
    VERSION_NAME="$LEGACY_NAME"
elif [[ "$CHANNEL" == "stable" ]]; then
    if [[ -n "$TAG_NAME" ]]; then
        VERSION_NAME="${TAG_NAME#v}"
    elif [[ -n "$BASE_TAG" ]]; then
        VERSION_NAME="${BASE_TAG#v}"
    else
        echo "error: stable channel requires --tag or --version-name when no v* tag is reachable" >&2
        exit 1
    fi
else
    # Use --long so even a beta built directly on a release tag gets -0-g<hash>
    # and stays visually distinct from the stable release.
    DESCRIBED="$(git describe --tags --long --match 'v[0-9]*' --abbrev=7 "$COMMIT_SHA" 2>/dev/null || true)"
    if [[ -n "$DESCRIBED" ]]; then
        VERSION_NAME="${DESCRIBED#v}"
    else
        VERSION_NAME="0.0.0-${COMMIT_COUNT}-g${SHORT_SHA}"
    fi
fi

if [[ -z "$VERSION_NAME" ]]; then
    echo "error: resolved versionName is empty" >&2
    exit 1
fi

if [[ -n "$OVERRIDE_VERSION_CODE" ]]; then
    if ! [[ "$OVERRIDE_VERSION_CODE" =~ ^[0-9]+$ ]] || [[ "$OVERRIDE_VERSION_CODE" -lt 1 ]]; then
        echo "error: version_code override must be a positive integer (got: '$OVERRIDE_VERSION_CODE')" >&2
        exit 1
    fi
    VERSION_CODE=$((10#$OVERRIDE_VERSION_CODE))
elif [[ "$LEGACY" == "true" ]]; then
    VERSION_CODE="$LEGACY_CODE"
else
    VERSION_CODE=$((MIGRATION_BASE_CODE + COMMIT_COUNT * 2 + CHANNEL_OFFSET))
fi

if [[ "$VERSION_CODE" -lt 1 || "$VERSION_CODE" -gt "$MAX_VERSION_CODE" ]]; then
    echo "error: versionCode $VERSION_CODE out of valid range 1..$MAX_VERSION_CODE" >&2
    exit 1
fi

emit() {
    local line="$1"
    printf '%s\n' "$line"
    if [[ -n "$GITHUB_OUTPUT_FILE" ]]; then
        printf '%s\n' "$line" >> "$GITHUB_OUTPUT_FILE"
    fi
}

emit "channel=$CHANNEL"
emit "version_name=$VERSION_NAME"
emit "version_code=$VERSION_CODE"
emit "commit_sha=$COMMIT_SHA"
emit "short_sha=$SHORT_SHA"
emit "commit_count=$COMMIT_COUNT"
emit "base_tag=$BASE_TAG"
emit "legacy=$LEGACY"
