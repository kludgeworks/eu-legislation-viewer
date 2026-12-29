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
	local repo=$1 commits=$2 tip commit
	tip=$(jq -r '.[0].parents[0].sha' <<<"$commits")
	while read -r commit; do
		commit=$(jq -c --arg p "$tip" '. + {parents: [$p]}' <<<"$commit")
		if [[ -n $dry_run ]]; then
			info "Would make again" tree "$(jq -r .tree <<<"$commit")" parent "$tip" message "$(jq -r '.message | split("\n")[0]' <<<"$commit")"
			tip=new-$(jq -r .tree <<<"$commit")
		else
			tip=$(gh api "repos/$repo/git/commits" --input - --jq .sha <<<"$commit") || return 1
			[[ -n $tip ]] || return 1
		fi
	done < <(jq -c '.[] | {message: .commit.message, tree: .commit.tree.sha}' <<<"$commits")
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
	local repo=${usage_repo:?} repo_id branches branch base head compare commits tip failed=0
	dry_run=${usage_dry_run:-}
	[[ $dry_run != false ]] || dry_run=
	repo_id=$(gh api "repos/$repo" --jq .node_id) || die "could not read the repository" repo "$repo"
	branches=$(upgrade_branches "$repo") || die "could not list the pull requests" repo "$repo"
	while read -r branch base head; do
		[[ -n $branch ]] || continue
		compare=$(gh api "repos/$repo/compare/$base...$head") || {
			log error "Failed: could not compare the branch with its base" branch "$branch"
			failed=1
			continue
		}
		commits=$(jq .commits <<<"$compare")
		if [[ $(jq 'all(.commit.verification.verified)' <<<"$commits") == true ]]; then
			info "Already signed" branch "$branch"
			continue
		fi
		# A merge commit, as "Update branch" makes, has a second parent; the compare lists at most 250 commits.
		if ! jq -e '.total_commits == (.commits | length) and all(.commits[]; .parents | length == 1)' <<<"$compare" >/dev/null; then
			warn "Skipped: the branch has a merge commit, or more commits than GitHub lists" branch "$branch"
			continue
		fi
		if ! tip=$(make_again "$repo" "$commits"); then
			log error "Failed: GitHub did not make a commit, see the error above" branch "$branch"
			failed=1
		elif [[ -n $dry_run ]]; then
			info "Would move" branch "$branch" from "$head"
		elif move_branch "$repo_id" "$branch" "$head" "$tip"; then
			info "Re-signed" branch "$branch" from "$head" to "$tip"
		else
			warn "Skipped: GitHub refused the update, the branch moved or see the error above" branch "$branch"
		fi
	done <<<"$branches"
	((failed == 0)) || die "could not sign every branch"
}

if [[ ${BASH_SOURCE[0]} = "$0" ]]; then
	main "$@"
fi
