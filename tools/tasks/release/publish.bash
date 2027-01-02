#!/usr/bin/env bash
# SPDX-License-Identifier: MIT
#MISE description="Tag a released commit of main, and make its GitHub release, as the GitHub App"
#MISE quiet=true
#USAGE include file="$MISE_CONFIG_ROOT/tools/tasks/release/publish.usage.kdl"
# Bash 3.2+: runs on macOS's own Bash.
set -euo pipefail

ui_prefix=release:publish
# shellcheck source=tools/lib/ui.bash
source "$(dirname "${BASH_SOURCE[0]}")/../../lib/ui.bash"

tagged_commit() {
	local repo=$1 tag=$2 ref
	ref=$(gh api "repos/$repo/git/matching-refs/tags/$tag" \
		--jq ".[] | select(.ref == \"refs/tags/$tag\") | \"\(.object.type) \(.object.sha)\"")
	case $ref in
	"") ;;
	"tag "*) gh api "repos/$repo/git/tags/${ref#tag }" --jq '.object.sha' ;;
	*) echo "${ref#* }" ;;
	esac
}

tag_release() {
	local repo=$1 tag=$2 commit=$3 image=$4 tagged object
	tagged=$(tagged_commit "$repo" "$tag")
	if [[ -n "$tagged" ]]; then
		[[ "$tagged" = "$commit" ]] || die "the tag exists on another commit" version "$tag" tagged "$tagged" commit "$commit"
		info "Tagged already" version "$tag" commit "$commit"
		return 0
	fi
	docker buildx imagetools inspect "$image:${tag#v}" >/dev/null 2>&1 ||
		die "the release's image is gone (release:discard): start a new Release run" image "$image:${tag#v}"
	object=$(gh api "repos/$repo/git/tags" \
		-f tag="$tag" -f message="Release $tag" -f object="$commit" -f type=commit --jq '.sha')
	gh api "repos/$repo/git/refs" -f ref="refs/tags/$tag" -f sha="$object" >/dev/null
	info "Tagged" version "$tag" commit "$commit"
}

create_release() {
	local repo=$1 tag=$2 dist=$3 artifact="$3/kludgeworks-viewer-${2#v}.jar"
	case $(gh release view "$tag" --repo "$repo" --json isDraft --jq '.isDraft' 2>/dev/null || true) in
	false)
		info "The GitHub release exists already" version "$tag"
		return 0
		;;
	true)
		gh release upload "$tag" --repo "$repo" --clobber \
			"$artifact#Application JAR" "$artifact.sha256#SHA-256 Checksum" >/dev/null
		gh release edit "$tag" --repo "$repo" --draft=false >/dev/null
		info "Published the draft GitHub release" version "$tag"
		return 0
		;;
	esac
	gh release create "$tag" --repo "$repo" --verify-tag --title "$tag" \
		--notes-file "$dist/release-notes.md" \
		"$artifact#Application JAR" "$artifact.sha256#SHA-256 Checksum" >/dev/null
	info "Made the GitHub release" version "$tag"
}

emit() {
	[[ -n "${usage_output:-}" ]] || return 0
	printf '%s=%s\n' "$1" "$2" >>"$usage_output"
}

main() {
	local tag=${usage_tag:?} repo=${usage_repo:?} commit=${usage_commit:?} image=${usage_image:?}
	tag_release "$repo" "$tag" "$commit" "$image"
	emit tagged true
	[[ -z "${usage_dist:-}" ]] || create_release "$repo" "$tag" "$usage_dist"
}

if [[ ${BASH_SOURCE[0]} = "$0" ]]; then
	main "$@"
fi
