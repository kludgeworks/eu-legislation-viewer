#!/usr/bin/env bash
# SPDX-License-Identifier: MIT
#MISE description="Make the commits of mise's open upgrade pull requests again through the API, so that GitHub signs them"
#MISE quiet=true
#USAGE include file="$MISE_CONFIG_ROOT/tools/tasks/github/sign-upgrade-commits.usage.kdl"
# Bash 3.2+ only: that includes the Bash shipped with supported macOS versions.
set -euo pipefail

ui_prefix=github:sign-upgrade-commits
# shellcheck source=tools/lib/ui.bash
source "$(dirname "${BASH_SOURCE[0]}")/../../lib/ui.bash"

move="mutation(\$id: ID!, \$u: [RefUpdate!]!) { updateRefs(input: {repositoryId: \$id, refUpdates: \$u}) { clientMutationId } }"

# The open pull requests from mise/upgrade* branches of the repository, one a line: branch, base, head.
upgrade_branches() {
	gh api --paginate "repos/$1/pulls?state=open&per_page=100" --jq \
		".[] | select(.head.repo.full_name == \"$1\" and (.head.ref | startswith(\"mise/upgrade\"))) | \"\(.head.ref) \(.base.sha) \(.head.sha)\""
}

# Makes each commit from base to head again on the new parent and prints the new head. GitHub signs
# a commit that the App makes with no custom author or committer.
make_again() {
	local repo=$1 commits=$2 tip tree msg
	tip=$(jq -r '.[0].parents[0].sha' <<<"$commits")
	while read -r tree && read -r msg; do
		msg=$(jq -r . <<<"$msg")
		if [[ -n $dry_run ]]; then
			info "Would make again" tree "$tree" parent "$tip" message "${msg%%$'\n'*}"
			tip=new-$tree
		else
			tip=$(gh api "repos/$repo/git/commits" -f message="$msg" -f tree="$tree" -f "parents[]=$tip" --jq .sha)
		fi
	done < <(jq -r '.[] | .commit.tree.sha, (.commit.message | tojson)' <<<"$commits")
	echo "$tip"
}

# GitHub refuses the update if the branch is no longer at the old head, so a new push is not lost.
move_branch() {
	local repo_id=$1 branch=$2 head=$3 tip=$4 request
	request=$(jq -n --arg q "$move" --arg id "$repo_id" --arg n "refs/heads/$branch" --arg a "$tip" --arg b "$head" \
		'{query: $q, variables: {id: $id, u: [{name: $n, afterOid: $a, beforeOid: $b, force: true}]}}')
	gh api graphql --input - --silent <<<"$request"
}

main() {
	local repo=${usage_repo:?} repo_id branch base head commits tip
	dry_run=${usage_dry_run:-}
	[[ $dry_run != false ]] || dry_run=
	repo_id=$(gh api "repos/$repo" --jq .node_id)
	while read -r branch base head; do
		commits=$(gh api "repos/$repo/compare/$base...$head" --jq .commits)
		if [[ $(jq 'all(.commit.verification.verified)' <<<"$commits") == true ]]; then
			info "Already signed" branch "$branch"
			continue
		fi
		tip=$(make_again "$repo" "$commits")
		if [[ -n $dry_run ]]; then
			info "Would move" branch "$branch" from "$head"
		elif move_branch "$repo_id" "$branch" "$head" "$tip"; then
			info "Re-signed" branch "$branch" from "$head" to "$tip"
		else
			warn "Skipped: GitHub refused the update, the branch moved or see the error above" branch "$branch"
		fi
	done < <(upgrade_branches "$repo")
}

if [[ ${BASH_SOURCE[0]} = "$0" ]]; then
	main "$@"
fi
