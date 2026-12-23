#!/usr/bin/env bash
# SPDX-License-Identifier: MIT
#MISE description="Scan dependencies for known vulnerabilities with OSV-Scanner"
#MISE quiet=true
#USAGE include file="$MISE_CONFIG_ROOT/tools/tasks/lint/deps.usage.kdl"
# Bash 3.2+ only: that includes the Bash shipped with supported macOS versions.
set -euo pipefail

ui_prefix=lint:deps
# shellcheck source=tools/lib/ui.bash
source "$(dirname "${BASH_SOURCE[0]}")/../../lib/ui.bash"

exemptions_only=${usage_exemptions_only:-false}
# flags as mise passes them, when the script is run itself (CI)
while (($# > 0)); do
	case $1 in
	--exemptions-only) exemptions_only=true ;;
	*) die "unknown argument: $1" ;;
	esac
	shift
done

sbom_filter="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/maven-sbom.jq"
root=${REPO_ROOT:-$(cd "$(dirname "$0")/../../.." && pwd)}
cd "$root"

config_file=tools/build/osv-scanner.toml
lock_files=(tools/build/maven_install.json tools/build/pmd_maven_install.json)
for lock_file in "${lock_files[@]}"; do
	[[ -f "$lock_file" ]] || die "Maven lockfile not found" path "$lock_file"
done

tmp_dir=$(mktemp -d)
trap 'rm -rf "$tmp_dir"' EXIT

# osv-scanner applies the .gitignore files of all parent folders, also outside the repository.
# Thus it ignores nothing itself, and skips the folders that git of this tree ignores.
git ls-files -z --others --ignored --exclude-per-directory=.gitignore --directory --no-empty-directory >"$tmp_dir/ignored"
scope=(--no-resolve --no-ignore -r .)
while IFS= read -r -d '' ignored; do
	scope+=(--x-exclude "$ignored")
done <"$tmp_dir/ignored"
for lock_file in "${lock_files[@]}"; do
	sbom="$tmp_dir/$(basename "$lock_file" .json).cdx.json"
	jq -f "$sbom_filter" "$lock_file" >"$sbom"
	info "Wrote the Maven artifacts as a CycloneDX SBOM" lock "$lock_file" components "$(jq '.components | length' "$sbom")"
	scope+=(-L "$sbom")
done

status=0
if [[ "$exemptions_only" != true ]]; then
	args=(scan source "${scope[@]}")
	if [[ -f "$config_file" ]]; then
		args+=(--config "$config_file")
	fi
	info "Running OSV-Scanner"
	osv-scanner "${args[@]}" || status=$?
fi

if ((status <= 1)) && [[ -f "$config_file" ]]; then
	exemptions=$(taplo get -o json -f "$config_file" | jq -c '.IgnoredVulns // []')
	undated=$(jq -r 'map(select(has("effectiveUntil") | not) | .id // "(no id)") | join(",")' <<<"$exemptions")
	if [[ -n "$undated" ]]; then
		log error "Exemptions without an expiry date in $config_file; each exemption needs effectiveUntil" ids "$undated"
		status=1
	fi
	configured_ids=$(jq -r 'map(.id | select(type == "string" and length > 0)) | unique | .[]' <<<"$exemptions")
	if [[ -n "$configured_ids" ]]; then
		empty_config="$tmp_dir/empty.toml"
		: >"$empty_config"
		json_out="$tmp_dir/osv.json"
		json_err="$tmp_dir/osv.err"
		json_status=0
		osv-scanner scan source "${scope[@]}" --format json --config "$empty_config" >"$json_out" 2>"$json_err" || json_status=$?
		if ((json_status > 1)); then
			cat "$json_err" >&2
			die "OSV-Scanner JSON scan failed" exit_code "$json_status"
		fi
		if ! jq -e 'has("results") and (.results | type == "array")' "$json_out" >/dev/null 2>&1; then
			cat "$json_err" >&2
			die "Unexpected OSV-Scanner JSON output format"
		fi
		unused=$(
			jq -rn --slurpfile report "$json_out" --arg ids "$configured_ids" '
				[
					$report[0].results[]?
					| .packages[]?
					| .vulnerabilities[]?
					| .id, (.aliases[]? // empty)
				] as $seen
				| ($ids | split("\n") | map(select(. != "")))
				| map(select(. as $id | ($seen | index($id)) | not))
				| join(",")
			'
		)
		if [[ -n "$unused" ]]; then
			log error "Outdated exemptions in $config_file; remove them" ids "$unused"
			status=1
		fi
	fi
	((status != 0)) || info "Checked the exemptions" count "$(jq length <<<"$exemptions")"
fi

exit "$status"
