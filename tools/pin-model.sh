#!/usr/bin/env bash
# Prints the exact size and sha256 of a model file, for pinning a ModelCatalog entry.
# Usage: tools/pin-model.sh <download-url>
# Downloads the whole file to a temporary folder (several GB for a language model).
set -euo pipefail
url="${1:?usage: $0 <download-url>}"
dir="$(mktemp -d)"
trap 'rm -rf "$dir"' EXIT
echo "Server headers (Hugging Face's x-linked-etag is the file's sha256):"
curl -sIL "$url" | grep -i -E '^(x-linked-etag|x-linked-size):' || echo "  (none reported)"
curl -fL --retry 3 -o "$dir/model" "$url"
echo "sizeBytes = $(stat -c %s "$dir/model" 2>/dev/null || stat -f %z "$dir/model")L"
echo "sha256    = \"$( (sha256sum "$dir/model" 2>/dev/null || shasum -a 256 "$dir/model") | cut -d' ' -f1)\""
