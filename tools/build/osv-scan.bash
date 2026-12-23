#!/usr/bin/env bash
# SPDX-License-Identifier: MIT
# Scan DIR (default .) with osv-scanner to a JSON file, and fail when the scan is not complete.
# Usage: osv-scan.bash --output FILE --config FILE [--require FILE]... [DIR]
# A --require FILE is relative to DIR. The scan must read it, also when git ignores it.
set -euo pipefail

ui_prefix=osv-scan
# shellcheck source=tools/lib/ui.bash
source "$(dirname "${BASH_SOURCE[0]}")/../lib/ui.bash"

output="" config="" dir=. required=()
while (($# > 0)); do
	case $1 in
	--output) output=$2 && shift ;;
	--config) config=$2 && shift ;;
	--require) required+=("$2") && shift ;;
	-*) die "unknown argument: $1" ;;
	*) dir=$1 ;;
	esac
	shift
done
[[ -n "$output" && -n "$config" ]] || die "usage: osv-scan.bash --output FILE --config FILE [--require FILE]... [DIR]"

root=$(cd "$dir" && pwd -P)
explicit=()
for path in ${required[@]+"${required[@]}"}; do
	[[ -f "$root/$path" ]] || die "A required file is missing" path "$path"
	explicit+=(--lockfile="$root/$path")
done

status=0
# Scan to the file $1, with the targets in the other arguments.
scan() {
	local file=$1 code=0
	shift
	osv-scanner scan source --format=json --all-packages --output-file="$file" --config="$config" \
		--no-resolve "$@" || code=$?
	# 127 is a failed extraction or no answer from api.osv.dev. Exit 1 (advisories found) can hide an
	# extraction error, so the output must also name each expected source.
	((code <= 1)) || die "osv-scanner did not complete the scan" exit_code "$code"
	[[ -f "$file" ]] || die "osv-scanner wrote no scan" path "$file"
	jq -e '.results | type == "array"' "$file" >/dev/null 2>&1 ||
		die "The scan is not JSON with a results array" path "$file"
	((code <= status)) || status=$code
}

scan "$output" --recursive "$dir"
if ((${#explicit[@]} > 0)); then
	# With --recursive, osv-scanner does not read a --lockfile that git ignores: scan it alone.
	tmp=$(mktemp -d)
	trap 'rm -rf "$tmp"' EXIT
	scan "$tmp/required.json" "${explicit[@]}"
	jq --slurpfile extra "$tmp/required.json" '[.results[].source.path] as $read
		| .results += [$extra[0].results[] | select(.source.path | IN($read[]) | not)]' \
		"$output" >"$tmp/merged.json"
	mv "$tmp/merged.json" "$output"
fi

# An ecosystem that the config ignores whole removes its sources. With a name, a version or a group,
# an override is only a filter.
ignored=$(taplo get -o json -f "$config" | jq -r '.PackageOverrides // [] | .[]
	| select(.ignore == true and has("ecosystem") and (has("name") or has("version") or has("group") | not))
	| .ecosystem | ascii_downcase')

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
done < <(git -C "$root" ls-files --cached --others --exclude-standard |
	grep -vxF -f <(printf '%s\n' ${required[@]+"${required[@]}"}))
for path in ${required[@]+"${required[@]}"}; do
	grep -qxF "$path" <<<"$found" || die "The scan did not read a required file" path "$path"
	expected=$((expected + 1))
done

info "Scan completed" sources "$expected" packages "$(jq '[.results[].packages[]?] | length' "$output")" \
	exit_code "$status"
