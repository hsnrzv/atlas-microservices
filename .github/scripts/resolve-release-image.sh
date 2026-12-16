#!/usr/bin/env bash
# Finds the image a release ships (atlas-infra ADR-0007 §2: release the bytes tested on test, never rebuild) and writes
# tag=main-<sha12> and digest=sha256:… to $GITHUB_OUTPUT.
#
# The image is the one test runs for REGISTRY_IMAGE (TEST_KUSTOMIZATION, atlas-infra environments/test on main). It
# qualifies only if it was built from RELEASE_SHA, or from an ancestor of it followed only by documentation changes
# (which publish no image, see detect-code-changes.sh). Needs a checkout with full history and origin/main.
#
#   RELEASE_SHA=<sha> REGISTRY_IMAGE=ghcr.io/hsnrzv/<name> TEST_KUSTOMIZATION=<file> resolve-release-image.sh
set -euo pipefail

# Same pattern as detect-code-changes.sh: paths whose changes publish no new image.
DOCS_ONLY='^(docs/|\.github/ISSUE_TEMPLATE/|LICENSE)|\.md$'

die() {
  echo "::error::$*"
  exit 1
}

: "${RELEASE_SHA:?}" "${REGISTRY_IMAGE:?}" "${TEST_KUSTOMIZATION:?}"
release="$(git rev-parse --verify "$RELEASE_SHA^{commit}")" || die "unknown release commit $RELEASE_SHA"
git merge-base --is-ancestor "$release" origin/main || die "release commit ${release::12} is not on main; release from main"

# newTag and digest of REGISTRY_IMAGE in the `images:` list.
read -r tag digest < <(awk -v want="$REGISTRY_IMAGE" '
  /^images:/ { in_images = 1; next }
  in_images && /^[^ #]/ { in_images = 0 }
  !in_images { next }
  /^  - name: / { name = $3; next }
  name == want && /^    newTag: / { tag = $2 }
  name == want && /^    digest: / { digest = $2 }
  END { printf "%s %s\n", (tag == "" ? "-" : tag), (digest == "" ? "-" : digest) }
' "$TEST_KUSTOMIZATION")
[[ "$tag" =~ ^main-[0-9a-f]{12}$ ]] || die "test runs '$tag' for $REGISTRY_IMAGE, not a main-<sha> image"
[[ "$digest" =~ ^sha256:[0-9a-f]{64}$ ]] || die "test has no digest for $REGISTRY_IMAGE"
tested="$(git rev-parse --verify --quiet "${tag#main-}^{commit}")" || die "test's $tag is not a commit of this repository"

if [[ "$tested" != "$release" ]]; then
  git merge-base --is-ancestor "$tested" "$release" ||
    die "test runs $tag, which is newer than the release commit ${release::12}; release ${tested::12} or a later commit"
  code="$(git diff --name-only "$tested" "$release" | grep -vE "$DOCS_ONLY" || true)"
  if [[ -n "$code" ]]; then
    printf 'Changed since %s:\n%s\n' "$tag" "$code"
    die "test runs $tag, but ${release::12} changes the image since then; wait until test runs main-${release::12} (bump PR merged, synced, e2e green), then re-run this workflow"
  fi
  echo "Release ${release::12} differs from $tag only in documentation"
fi

echo "Release ${release::12} ships $REGISTRY_IMAGE:$tag@$digest (running on test)"
{
  echo "tag=$tag"
  echo "digest=$digest"
} >> "${GITHUB_OUTPUT:-/dev/null}"
