#!/usr/bin/env bash
# SPDX-License-Identifier: MIT
#MISE description="Tag a released commit of main as the GitHub App"
#MISE quiet=true
#USAGE include file="$MISE_CONFIG_ROOT/tools/tasks/release/publish.usage.kdl"
# Bash 3.2+ only: that includes the Bash shipped with supported macOS versions.
set -euo pipefail

ui_prefix=release:publish
# shellcheck source=tools/lib/ui.bash
source "$(dirname "${BASH_SOURCE[0]}")/../../lib/ui.bash"

main() {
	local tag=${usage_tag:?} repo=${usage_repo:?} commit=${usage_commit:?} object
	object=$(gh api "repos/$repo/git/tags" \
		-f tag="$tag" -f message="Release $tag" -f object="$commit" -f type=commit --jq '.sha')
	gh api "repos/$repo/git/refs" -f ref="refs/tags/$tag" -f sha="$object" >/dev/null
	info "Tagged" version "$tag" commit "$commit"
}

if [[ ${BASH_SOURCE[0]} = "$0" ]]; then
	main "$@"
fi
