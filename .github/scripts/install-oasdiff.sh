#!/usr/bin/env bash
# Installs the pinned oasdiff release (Linux amd64) after verifying its SHA-256 (BE-4.1).
# Requires OASDIFF_VERSION and OASDIFF_SHA256; installs into $RUNNER_TEMP/oasdiff and adds it to the PATH.
set -euo pipefail

: "${OASDIFF_VERSION:?}" "${OASDIFF_SHA256:?}"
dir="${RUNNER_TEMP:-/tmp}/oasdiff"
archive="oasdiff_${OASDIFF_VERSION}_linux_amd64.tar.gz"

mkdir -p "$dir"
curl -fsSL --retry 3 -o "$dir/$archive" \
  "https://github.com/oasdiff/oasdiff/releases/download/v${OASDIFF_VERSION}/${archive}"
echo "${OASDIFF_SHA256}  $dir/$archive" | sha256sum --check --strict
tar -xzf "$dir/$archive" -C "$dir" oasdiff
"$dir/oasdiff" --version

if [ -n "${GITHUB_PATH:-}" ]; then
  echo "$dir" >> "$GITHUB_PATH"
fi
