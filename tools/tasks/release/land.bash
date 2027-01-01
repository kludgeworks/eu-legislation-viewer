#!/usr/bin/env bash
# SPDX-License-Identifier: MIT
#MISE description="Commit a prepared release to main as the GitHub App, signed"
#MISE quiet=true
#USAGE include file="$MISE_CONFIG_ROOT/tools/tasks/release/land.usage.kdl"
# Bash 3.2+ only: that includes the Bash shipped with supported macOS versions.
set -euo pipefail

ui_prefix=release:land
# shellcheck source=tools/lib/ui.bash
source "$(dirname "${BASH_SOURCE[0]}")/../../lib/ui.bash"

root=${REPO_ROOT:-$(cd "$(dirname "$0")/../../.." && pwd)}
cd "$root"

# The staged changes from the base, as createCommitOnBranch's fileChanges: each added or changed
# file with its staged content in Base64, and each deleted path. A rename is both.
file_changes() {
	local base=$1 status path
	git diff --cached -z --name-status --no-renames "$base" |
		while IFS= read -r -d '' status && IFS= read -r -d '' path; do
			if [[ $status = D ]]; then
				jq -cn --arg path "$path" '{deletions: [{path: $path}]}'
			else
				git show ":$path" | base64 | tr -d '\n' |
					jq -cR --arg path "$path" '{additions: [{path: $path, contents: .}]}'
			fi
		done |
		jq -cs '{additions: (map(.additions // []) | add // []), deletions: (map(.deletions // []) | add // [])}'
}

# Commits the staged changes on main as the token's App, which GitHub signs. It fails, changing
# nothing, if main is no longer at the base: the release was prepared on the base.
commit_on_main() {
	local repo=$1 base=$2 message=$3
	jq -n \
		--arg repo "$repo" \
		--arg base "$base" \
		--arg message "$message" \
		--argjson changes "$(file_changes "$base")" \
		'{
			query: "mutation($input: CreateCommitOnBranchInput!) { createCommitOnBranch(input: $input) { commit { oid } } }",
			variables: {input: {
				branch: {repositoryNameWithOwner: $repo, branchName: "main"},
				message: {headline: $message},
				expectedHeadOid: $base,
				fileChanges: $changes
			}}
		}' |
		gh api graphql --input - --jq '.data.createCommitOnBranch.commit.oid'
}

# name=value, for the workflow's later jobs (GITHUB_OUTPUT), when --output names a file
emit() {
	[[ -n "${usage_output:-}" ]] || return 0
	printf '%s=%s\n' "$1" "$2" >>"$usage_output"
}

main() {
	local tag=${usage_tag:?} repo=${usage_repo:?} base=${usage_base:?} tree=${usage_tree:?}
	local prepared commit committed
	prepared=$(git write-tree)
	[[ "$prepared" = "$tree" ]] ||
		die "the staged tree is not the one release:prepare wrote" staged "$prepared" prepared "$tree"

	if git diff --cached --quiet "$base"; then
		info "Nothing to commit: the release is the base" commit "$base"
		emit commit "$base"
		return 0
	fi

	commit=$(commit_on_main "$repo" "$base" "chore(release): prepare $tag") ||
		die "could not commit the release to main: main may have moved since the release began" base "$base"
	[[ -n "$commit" ]] || die "GitHub returned no commit for the release"
	committed=$(gh api "repos/$repo/git/commits/$commit" --jq '.tree.sha')
	[[ "$committed" = "$tree" ]] ||
		die "the commit on main is not the prepared tree" commit "$commit" prepared "$tree"
	info "Committed, signed" commit "$commit" message "chore(release): prepare $tag"
	emit commit "$commit"
}

if [[ ${BASH_SOURCE[0]} = "$0" ]]; then
	main "$@"
fi
