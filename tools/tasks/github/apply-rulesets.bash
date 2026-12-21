#!/usr/bin/env bash
# SPDX-License-Identifier: MIT
#MISE description="Make the repository's rulesets on GitHub those of .github/rulesets"
#MISE quiet=true
#USAGE include file="$MISE_CONFIG_ROOT/tools/tasks/github/apply-rulesets.usage.kdl"
# Bash 3.2+ only: that includes the Bash shipped with supported macOS versions.
set -euo pipefail

ui_prefix=github:apply-rulesets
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

# Returns 0 when needle matches a full line in newline-delimited names.
# Uses a here-string rather than a pipe because grep -q exits on the first match,
# which can trigger SIGPIPE (141) on the writer under set -o pipefail.
has_name() {
	local names=$1 needle=$2
	[[ -n "$names" && -n "$needle" ]] && grep -qxF -- "$needle" <<<"$names"
}

main() {
	local repo=${usage_repo:?} dir=${usage_dir:?}
	local existing file name id names="" applied=0
	existing=$(on_github "$repo") || die "could not read the rulesets of the repository" repo "$repo"

	for file in "$dir"/*.json; do
		[[ -f "$file" ]] || die "no rulesets found" dir "$dir"
		name=$(jq -er '.name' "$file") || die "a ruleset has no name" file "$file"
		[[ -n "$name" ]] || die "a ruleset has no name" file "$file"
		if has_name "$names" "$name"; then
			die "two rulesets have one name" name "$name" file "$file"
		fi
		names="$names$name"$'\n'
	done

	# A ruleset on GitHub is found by its name: a new name is a new ruleset
	for file in "$dir"/*.json; do
		name=$(jq -r '.name' "$file")
		id=$(awk -F '\t' -v name="$name" '$2 == name { print $1; exit }' <<<"$existing")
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
	while IFS=$'\t' read -r id name; do
		[[ -n "$id" ]] || continue
		has_name "$names" "$name" ||
			warn "A ruleset on GitHub has no file; delete it there, or add its file" name "$name" id "$id"
	done <<<"$existing"
	info "Applied" rulesets "$applied" repo "$repo"
}

if [[ ${BASH_SOURCE[0]} = "$0" ]]; then
	main "$@"
fi
