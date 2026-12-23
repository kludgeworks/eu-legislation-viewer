#!/usr/bin/env bash
# SPDX-License-Identifier: MIT
# Scan DIR (default .) with osv-scanner to a JSON file, and fail when the scan is not complete.
# Usage: osv-scan.bash --output FILE --config FILE [DIR]
set -euo pipefail

ui_prefix=osv-scan
# shellcheck source=tools/lib/ui.bash
source "$(dirname "${BASH_SOURCE[0]}")/../lib/ui.bash"

output="" config="" dir=.
while (($# > 0)); do
	case $1 in
	--output) output=$2 && shift ;;
	--config) config=$2 && shift ;;
	-*) die "unknown argument: $1" ;;
	*) dir=$1 ;;
	esac
	shift
done
[[ -n "$output" && -n "$config" ]] || die "usage: osv-scan.bash --output FILE --config FILE [DIR]"

status=0
osv-scanner scan source --format=json --all-packages --output-file="$output" --config="$config" \
	--no-resolve --recursive "$dir" || status=$?
# 127 is a failed extraction or no answer from api.osv.dev. Exit 1 (advisories found) can hide an
# extraction error, so the output must also name each expected source.
((status <= 1)) || die "osv-scanner did not complete the scan" exit_code "$status"
[[ -f "$output" ]] || die "osv-scanner wrote no scan" path "$output"
jq -e '.results | type == "array"' "$output" >/dev/null 2>&1 ||
	die "The scan is not JSON with a results array" path "$output"

# An ecosystem that the config ignores whole (an override with no name) removes its sources.
ignored=$(taplo get -o json -f "$config" | jq -r '.PackageOverrides // [] | .[]
	| select(.ignore == true and has("ecosystem") and (has("name") | not)) | .ecosystem | ascii_downcase')

root=$(cd "$dir" && pwd -P)
found=$(jq -r --arg root "$root/" '.results[].source.path | ltrimstr($root)' "$output")
expected=0
while IFS= read -r path; do
	case $(basename "$path") in
	pnpm-lock.yaml) ecosystem=npm ;;
	uv.lock | requirements*.txt) ecosystem=pypi ;;
	*.cdx.json) ecosystem=maven ;;
	*) continue ;;
	esac
	grep -qxF "$ecosystem" <<<"$ignored" && continue
	grep -qxF "$path" <<<"$found" || die "The scan did not read an expected source" path "$path"
	expected=$((expected + 1))
done < <(git -C "$root" ls-files --cached --others --exclude-standard)

info "Scan completed" sources "$expected" packages "$(jq '[.results[].packages[]?] | length' "$output")" \
	exit_code "$status"
