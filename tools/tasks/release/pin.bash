#!/usr/bin/env bash
# SPDX-License-Identifier: MIT
#MISE description="Pin the deployment's image on main to a released version, as the GitHub App"
#MISE quiet=true
#USAGE include file="$MISE_CONFIG_ROOT/tools/tasks/release/pin.usage.kdl"
# Bash 3.2+ only: that includes the Bash shipped with supported macOS versions.
set -euo pipefail

ui_prefix=release:pin
# shellcheck source=tools/lib/ui.bash
source "$(dirname "${BASH_SOURCE[0]}")/../../lib/ui.bash"

deployment=deploy/k8s/base/viewer.yaml
attempts=3

# Commits one file on main as the token's App, which GitHub signs, only if main is at the head
commit_on_main() {
	local repo=$1 head=$2 message=$3 path=$4 contents=$5
	jq -n \
		--arg repo "$repo" \
		--arg head "$head" \
		--arg message "$message" \
		--arg path "$path" \
		--arg contents "$contents" \
		'{
			query: "mutation($input: CreateCommitOnBranchInput!) { createCommitOnBranch(input: $input) { commit { oid } } }",
			variables: {input: {
				branch: {repositoryNameWithOwner: $repo, branchName: "main"},
				message: {headline: $message},
				expectedHeadOid: $head,
				fileChanges: {additions: [{path: $path, contents: $contents}]}
			}}
		}' |
		gh api graphql --input - --jq '.data.createCommitOnBranch.commit.oid'
}

calver_key() {
	local year month micro
	IFS=. read -r year month micro <<<"$1"
	printf '%04d%02d%06d' "$((10#$year))" "$((10#$month))" "$((10#$micro))"
}

main() {
	local version=${usage_version:?} repo=${usage_repo:?} image=${usage_image:?}
	local attempt head current pinned commit was
	for ((attempt = 1; attempt <= attempts; attempt++)); do
		head=$(gh api "repos/$repo/commits/main" --jq '.sha')
		current=$(gh api "repos/$repo/contents/$deployment?ref=$head" -H "Accept: application/vnd.github.raw+json")
		[[ $(grep -Fc "image: $image:" <<<"$current" || true) = 1 ]] ||
			die "$deployment has no image $image to pin, or more than one" commit "$head"
		was=$(sed -nE "s#.*image: $image:([^[:space:]]*).*#\1#p" <<<"$current")
		if [[ "$was" =~ ^20[0-9]{2}\.[0-9]{2}\.[0-9]+$ ]] && (($(calver_key "$was") > $(calver_key "$version"))); then
			info "main pins a later version already: changed nothing" version "$version" pinned "$was" commit "$head"
			return 0
		fi
		pinned=$(sed -E "s#(image: $image:).*\$#\1$version#" <<<"$current")
		if [[ "$pinned" = "$current" ]]; then
			info "The image is pinned already" version "$version" commit "$head"
			return 0
		fi
		if commit=$(commit_on_main "$repo" "$head" "chore(release): pin the image to v$version" \
			"$deployment" "$(printf '%s\n' "$pinned" | base64 | tr -d '\n')"); then
			info "Pinned the image, signed" version "$version" commit "$commit"
			return 0
		fi
		warn "main moved while the image was pinned: trying again" attempt "$attempt"
	done
	die "could not pin the image on main: main moved each time" attempts "$attempts"
}

if [[ ${BASH_SOURCE[0]} = "$0" ]]; then
	main "$@"
fi
