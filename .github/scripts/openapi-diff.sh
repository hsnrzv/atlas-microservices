#!/usr/bin/env bash
# Compares the committed OpenAPI snapshot with the one at a base commit (API-CONTRACT §10, §11; BE-4.1).
#
# Usage: openapi-diff.sh <base-ref> [allow-breaking]
#   base-ref        commit to compare against (PR base or the previous main commit)
#   allow-breaking  "true" turns breaking changes into warnings (PR label `api-breaking-change`, used for an
#                   `/api/v2` or expand/contract change documented in the PR)
#
# Writes a Markdown changelog to $OUT_DIR/changelog.md (default: target/openapi-diff) and, in GitHub Actions,
# to the job summary. Exit status: 0 compatible or allowed, 1 breaking change, 2 usage or unreadable snapshot.
set -euo pipefail

SPEC=docs/api/openapi.json
BASE_REF=${1:?usage: openapi-diff.sh <base-ref> [allow-breaking]}
ALLOW_BREAKING=${2:-false}
OUT_DIR=${OUT_DIR:-target/openapi-diff}
OASDIFF=${OASDIFF:-oasdiff}
SUMMARY=${GITHUB_STEP_SUMMARY:-/dev/null}

mkdir -p "$OUT_DIR"
base_spec="$OUT_DIR/base-openapi.json"

# The snapshot of this commit must load (every $ref resolves), otherwise nothing below is meaningful.
if ! "$OASDIFF" breaking "$SPEC" "$SPEC" > /dev/null; then
  echo "::error file=$SPEC::The OpenAPI snapshot cannot be loaded by oasdiff"
  exit 2
fi

if ! git cat-file -e "$BASE_REF:$SPEC" 2> /dev/null; then
  echo "::notice::No OpenAPI snapshot at $BASE_REF; nothing to compare"
  echo "No OpenAPI snapshot at \`$BASE_REF\`; nothing to compare." >> "$SUMMARY"
  exit 0
fi
git show "$BASE_REF:$SPEC" > "$base_spec"

# A base snapshot that predates a fix may not load (e.g. the dangling Problem $ref fixed with BE-4.1).
if ! "$OASDIFF" breaking "$base_spec" "$base_spec" > /dev/null 2>&1; then
  echo "::warning::The OpenAPI snapshot at $BASE_REF cannot be loaded; breaking-change check skipped"
  echo "The OpenAPI snapshot at \`$BASE_REF\` cannot be loaded; breaking-change check skipped." >> "$SUMMARY"
  exit 0
fi

"$OASDIFF" changelog "$base_spec" "$SPEC" --format markdown > "$OUT_DIR/changelog.md"
{
  echo "### OpenAPI changes against \`${BASE_REF:0:12}\`"
  echo
  if [ -s "$OUT_DIR/changelog.md" ]; then cat "$OUT_DIR/changelog.md"; else echo "No API changes."; fi
} >> "$SUMMARY"

set +e
if [ "$ALLOW_BREAKING" = "true" ]; then
  # Without --fail-on, oasdiff reports but exits 0; the annotations become warnings.
  "$OASDIFF" breaking "$base_spec" "$SPEC" --format githubactions | sed 's/^::error /::warning /'
  status=${PIPESTATUS[0]}
else
  "$OASDIFF" breaking "$base_spec" "$SPEC" --format githubactions --fail-on ERR
  status=$?
fi
set -e

case "$status" in
  0) exit 0 ;;
  1)
    echo "::error::Breaking API change (API-CONTRACT §10). Use /api/v2 or a documented expand/contract plan and label the PR api-breaking-change."
    exit 1
    ;;
  *)
    echo "::error::oasdiff failed with exit status $status"
    exit 2
    ;;
esac
