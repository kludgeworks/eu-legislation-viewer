#!/usr/bin/env bash
# SPDX-License-Identifier: MIT
#MISE description="Make the repository's rulesets on GitHub those of .github/rulesets"
#MISE quiet=true
#USAGE include file="$MISE_CONFIG_ROOT/tools/tasks/rulesets/apply.usage.kdl"
# Bash 3.2+ only: that includes the Bash shipped with supported macOS versions.
set -euo pipefail

ui_prefix=rulesets:apply
# shellcheck source=tools/lib/ui.bash
source "$(dirname "${BASH_SOURCE[0]}")/../../lib/ui.bash"

root=${REPO_ROOT:-$(cd "$(dirname "$0")/../../.." && pwd)}
cd "$root"

# The repository's own rulesets on GitHub, one a line: its id, a tab, its name. Not those that the
# organization gives it.
on_github() {
	local repo=$1
	gh api --paginate "repos/$repo/rulesets?includes_parents=false" --jq '.[] | "\(.id)\t\(.name)"'
}

main() {
	local repo=${usage_repo:?} dir=${usage_dir:?}
	local existing file name id names="" applied=0
	existing=$(on_github "$repo") || die "could not read the rulesets of the repository" repo "$repo"

	for file in "$dir"/*.json; do
		[[ -f "$file" ]] || die "no rulesets found" dir "$dir"
		name=$(jq -er '.name' "$file") || die "a ruleset has no name" file "$file"
		if printf '%s' "$names" | grep -qxF -- "$name"; then
			die "two rulesets have one name" name "$name" file "$file"
		fi
		names="$names$name"$'\n'
	done

	# A ruleset on GitHub is found by its name: a new name is a new ruleset
	for file in "$dir"/*.json; do
		name=$(jq -r '.name' "$file")
		id=$(printf '%s\n' "$existing" | awk -F '\t' -v name="$name" '$2 == name { print $1; exit }')
		if [[ -n "$id" ]]; then
			gh api -X PUT "repos/$repo/rulesets/$id" --input "$file" >/dev/null ||
				die "GitHub did not take the ruleset" name "$name" file "$file"
			info "Updated" name "$name" id "$id"
		else
			gh api -X POST "repos/$repo/rulesets" --input "$file" >/dev/null ||
				die "GitHub did not take the ruleset" name "$name" file "$file"
			info "Created" name "$name"
		fi
		applied=$((applied + 1))
	done

	# A ruleset without a file is not deleted: a person made it, and a person removes it
	printf '%s\n' "$existing" | while IFS=$'\t' read -r id name; do
		[[ -n "$id" ]] || continue
		printf '%s' "$names" | grep -qxF -- "$name" ||
			warn "A ruleset on GitHub has no file; delete it there, or add its file" name "$name" id "$id"
	done
	info "Applied" rulesets "$applied" repo "$repo"
}

if [[ ${BASH_SOURCE[0]} = "$0" ]]; then
	main "$@"
fi
