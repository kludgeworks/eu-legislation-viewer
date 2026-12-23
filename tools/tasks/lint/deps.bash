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

json_file=${usage_json:-}
config_file=${usage_config:-}
exemption_check=true
[[ ${usage_no_exemption_check:-false} != true ]] || exemption_check=false
# flags as mise passes them, when the script is run itself (CI)
while (($# > 0)); do
	case $1 in
	--json) json_file=${2:?--json needs a file} && shift ;;
	--json=*) json_file=${1#*=} ;;
	--config) config_file=${2:?--config needs a path} && shift ;;
	--config=*) config_file=${1#*=} ;;
	--no-exemption-check) exemption_check=false ;;
	*) die "unknown argument: $1" ;;
	esac
	shift
done

caller_dir=${MISE_ORIGINAL_CWD:-$PWD}
if [[ -n "$json_file" && "$json_file" != /* ]]; then
	json_file="$caller_dir/$json_file"
fi
if [[ -n "$config_file" ]]; then
	[[ "$config_file" = /* ]] || config_file="$caller_dir/$config_file"
	[[ -f "$config_file" ]] || die "OSV-Scanner config not found" path "$config_file"
fi

root=${REPO_ROOT:-$(cd "$(dirname "$0")/../../.." && pwd)}
cd "$root"

config_file=${config_file:-tools/build/osv-scanner.toml}
lock_file="tools/build/maven_install.json"

if [[ ! -f "$lock_file" ]]; then
	die "Maven lockfile not found" path "$lock_file"
fi

tmp_dir=$(mktemp -d)
json_part=''
trap 'rm -rf "$tmp_dir" ${json_part:+"$json_part"}' EXIT

tmp_pom="$tmp_dir/pom.xml"

# Generate minimal pom.xml from the Maven lock file artifacts to allow OSV-Scanner to scan Maven dependencies
python3 -c "
import json, sys

with open('$lock_file') as f:
    data = json.load(f)

deps = []
for coord, details in data.get('artifacts', {}).items():
    parts = coord.split(':')
    if len(parts) >= 2:
        g, a = parts[0], parts[1]
        v = details.get('version')
        if v:
            deps.append(f'''    <dependency>
      <groupId>{g}</groupId>
      <artifactId>{a}</artifactId>
      <version>{v}</version>
    </dependency>''')

pom = f'''<project xmlns=\"http://maven.apache.org/POM/4.0.0\">
  <modelVersion>4.0.0</modelVersion>
  <groupId>kludgeworks</groupId>
  <artifactId>eu-legislation-viewer</artifactId>
  <version>1.0.0-SNAPSHOT</version>
  <dependencies>
{chr(10).join(deps)}
  </dependencies>
</project>'''

with open('$tmp_pom', 'w') as out:
    out.write(pom)
"

# osv-scanner applies the .gitignore files of all parent folders, also outside the repository.
# Thus it ignores nothing itself, and skips the folders that git of this tree ignores.
git ls-files -z --others --ignored --exclude-per-directory=.gitignore --directory --no-empty-directory >"$tmp_dir/ignored"
scope=(--no-resolve --no-ignore -r .)
while IFS= read -r -d '' ignored; do
	scope+=(--x-exclude "$ignored")
done <"$tmp_dir/ignored"
scope+=(-L "$tmp_pom")

args=(scan source "${scope[@]}")
if [[ -f "$config_file" ]]; then
	args+=(--config "$config_file")
fi

info "Running OSV-Scanner"
status=0
if [[ -z "$json_file" ]]; then
	osv-scanner "${args[@]}" || status=$?
else
	rm -f "$json_file"
	scan_out="$tmp_dir/scan.json"
	osv-scanner "${args[@]}" --format json --output-file "$scan_out" || status=$?
	if ((status > 1)); then
		log error "OSV-Scanner scan failed" exit_code "$status"
		exit "$status"
	fi
	if ! jq -e 'has("results") and (.results | type == "array")' "$scan_out" >/dev/null 2>&1; then
		die "Unexpected OSV-Scanner JSON output format"
	fi
	json_dir=$(dirname "$json_file")
	mkdir -p "$json_dir"
	json_part=$(mktemp "$json_dir/.osv-scan.XXXXXX")
	jq --arg root "$root/" --arg pom "$tmp_pom" --arg lock "$lock_file" '
		.results[].source.path |= (
			if type != "string" then .
			elif . == $pom then $lock
			elif startswith($root) then .[($root | length):]
			else . end)
	' "$scan_out" >"$json_part"
	mv "$json_part" "$json_file"
	json_part=''
	info "$(jq -r '
		[.results[].packages[]? | select((.vulnerabilities // []) | length > 0)] as $packages
		| "\([$packages[].vulnerabilities[].id] | unique | length) advisories in \($packages | length) packages"
	' "$json_file")" path "$json_file"
	status=0
fi

if [[ "$exemption_check" = true ]] && ((status <= 1)) && [[ -f "$config_file" ]]; then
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
fi

exit "$status"
