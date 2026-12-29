#!/usr/bin/env bash
# SPDX-License-Identifier: MIT
#MISE description="Add the versions of the actions to the tables of mise's open upgrade pull requests"
#MISE quiet=true
#USAGE include file="$MISE_CONFIG_ROOT/tools/tasks/github/upgrade-pr-versions.usage.kdl"
# Bash 3.2+ only: that includes the Bash shipped with supported macOS versions.
set -euo pipefail

ui_prefix=github:upgrade-pr-versions
# shellcheck source=tools/lib/ui.bash
source "$(dirname "${BASH_SOURCE[0]}")/../../lib/ui.bash"

filter="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/upgrade-pr-versions.jq"

# The open pull requests from mise/upgrade* branches of the repository, one a line as JSON:
# number, branch, base, head and body.
upgrade_pulls() {
	gh api --paginate "repos/$1/pulls?state=open&per_page=100" --jq \
		".[] | select(.head.repo.full_name == \"$1\" and (.head.ref | startswith(\"mise/upgrade\"))) | {number, branch: .head.ref, base: .base.sha, head: .head.sha, body: (.body // \"\")} | tojson"
}

main() {
	local repo=${usage_repo:?} dry_run=${usage_dry_run:-} pulls pull number branch compare body failed=0
	[[ $dry_run != false ]] || dry_run=
	pulls=$(upgrade_pulls "$repo") || die "could not list the pull requests" repo "$repo"
	while read -r pull; do
		[[ -n $pull ]] || continue
		number=$(jq -r .number <<<"$pull")
		branch=$(jq -r .branch <<<"$pull")
		compare=$(gh api "repos/$repo/compare/$(jq -r .base <<<"$pull")...$(jq -r .head <<<"$pull")") || {
			log error "Failed: could not compare the branch with its base" branch "$branch"
			failed=1
			continue
		}
		# JSON strings, so that the body keeps its last newlines.
		body=$(jq -n -c --argjson pull "$pull" --argjson compare "$compare" \
			'{body: $pull.body, patches: [$compare.files[]?.patch // empty]}' | jq -c -f "$filter")
		if [[ $body == "$(jq -c .body <<<"$pull")" ]]; then
			info "No versions to add" branch "$branch"
		elif [[ -n $dry_run ]]; then
			info "Would write the body" branch "$branch"
			jq -r . <<<"$body"
		elif jq -n --argjson body "$body" '{body: $body}' | gh api -X PATCH "repos/$repo/pulls/$number" --input - --silent; then
			info "Added the versions" branch "$branch" pull "$number"
		else
			log error "Failed: GitHub did not take the body, see the error above" branch "$branch"
			failed=1
		fi
	done <<<"$pulls"
	((failed == 0)) || die "could not write every body"
}

if [[ ${BASH_SOURCE[0]} = "$0" ]]; then
	main "$@"
fi
