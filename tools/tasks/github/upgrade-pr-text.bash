#!/usr/bin/env bash
# SPDX-License-Identifier: MIT
#MISE description="Show the state of a rebase box redo as a reaction, and remove needless notes from mise's upgrade pull requests"
#MISE quiet=true
#USAGE include file="$MISE_CONFIG_ROOT/tools/tasks/github/upgrade-pr-text.usage.kdl"
# Bash 3.2+ only: that includes the Bash shipped with supported macOS versions.
set -euo pipefail

ui_prefix=github:upgrade-pr-text
# shellcheck source=tools/lib/ui.bash
source "$(dirname "${BASH_SOURCE[0]}")/../../lib/ui.bash"

marker='<!-- mise rebase -->'
# shellcheck disable=SC2016 # the backticks are Markdown
suffix=' (needs the workflow `mise generate github-action --upgrade-pr` writes)'
sentence=' A later run replaces this branch and description.'
merges=$'> [!NOTE]\n> This pull request merges when it is approved.'

# One JSON line each: number, author, body, and the body it must have.
upgrade_pulls() {
	gh api --paginate "repos/$1/pulls?state=open&per_page=100" |
		jq -c --arg r "$1" --arg s "$sentence" --arg n "$merges" --arg m '<!-- mise ' '
			def without($x): split($x) | join("");
			def noted: split($m) as $p
				| if ($p | length) > 1 then $p[0] + $n + "\n\n" + $m + ($p[1:] | join($m)) else . + "\n\n" + $n end;
			.[] | select(.head.repo.full_name == $r and (.head.ref | startswith("mise/upgrade")))
			| (.body // "") as $b
			| ($b | without($s) | without($n + "\n\n") | without("\n\n" + $n)) as $plain
			| {number, author: .user.login, body: $b, wanted: (if .auto_merge then $plain | noted else $plain end)}'
}

# One JSON line each: id, body without the note.
noted_comments() {
	local repo=$1 number=$2 author=$3
	gh api --paginate "repos/$repo/issues/$number/comments?per_page=100" |
		jq -c --arg a "$author" --arg m "$marker" --arg s "$suffix" \
			'.[] | select(.user.login == $a and (.body | contains($m) and contains($s))) | {id, body: (.body | split($s) | join(""))}'
}

# One ID each: the other reactions of the user who made $3.
earlier_reactions() {
	local repo=$1 id=$2 mine=$3
	gh api --paginate "repos/$repo/issues/comments/$id/reactions?per_page=100" |
		jq -r --argjson r "$mine" '.[] | select(.user.login == $r.user.login and .id != $r.id) | .id'
}

# The App's other reactions go, so that the comment shows one state.
react() {
	local repo=$1 id=$2 reaction=$3 mine old reaction_id
	if [[ -n $dry_run ]]; then
		info "Would react $reaction" comment "$id"
		return
	fi
	mine=$(gh api -X POST "repos/$repo/issues/comments/$id/reactions" -f content="$reaction") || {
		log error "Failed: could not react, see the error above" comment "$id"
		return 1
	}
	old=$(earlier_reactions "$repo" "$id" "$mine") || {
		log error "Failed: could not read the reactions" comment "$id"
		return 1
	}
	while read -r reaction_id; do
		[[ -n $reaction_id ]] || continue
		gh api -X DELETE "repos/$repo/issues/comments/$id/reactions/$reaction_id" --silent || {
			log error "Failed: could not remove an earlier reaction, see the error above" comment "$id"
			return 1
		}
	done <<<"$old"
	info "Reacted $reaction" comment "$id"
}

edit_description() {
	local repo=$1 pull=$2 number
	number=$(jq -r .number <<<"$pull")
	jq -e '.body != .wanted' <<<"$pull" >/dev/null || return 0
	if [[ -n $dry_run ]]; then
		info "Would edit the description" pull "$number"
	elif jq '{body: .wanted}' <<<"$pull" | gh api -X PATCH "repos/$repo/pulls/$number" --input - --silent; then
		info "Edited the description" pull "$number"
	else
		log error "Failed: could not edit the pull request, see the error above" pull "$number"
		return 1
	fi
}

main() {
	local repo=${usage_repo:?} react_to=${usage_react:-} reaction=${usage_reaction:-eyes} pulls pull number author comments comment id failed=0
	dry_run=${usage_dry_run:-}
	[[ $dry_run != false ]] || dry_run=
	if [[ -n $react_to ]]; then
		react "$repo" "$react_to" "$reaction" || failed=1
	fi
	pulls=$(upgrade_pulls "$repo") || die "could not list the pull requests" repo "$repo"
	while read -r pull; do
		[[ -n $pull ]] || continue
		number=$(jq -r .number <<<"$pull")
		author=$(jq -r .author <<<"$pull")
		edit_description "$repo" "$pull" || failed=1
		comments=$(noted_comments "$repo" "$number" "$author") || {
			log error "Failed: could not read the comments" pull "$number"
			failed=1
			continue
		}
		while read -r comment; do
			[[ -n $comment ]] || continue
			id=$(jq -r .id <<<"$comment")
			if [[ -n $dry_run ]]; then
				info "Would remove the note" pull "$number" comment "$id"
			elif jq '{body}' <<<"$comment" | gh api -X PATCH "repos/$repo/issues/comments/$id" --input - --silent; then
				info "Removed the note" pull "$number" comment "$id"
			else
				log error "Failed: could not edit the comment, see the error above" pull "$number" comment "$id"
				failed=1
			fi
		done <<<"$comments"
	done <<<"$pulls"
	((failed == 0)) || die "could not do each change"
}

if [[ ${BASH_SOURCE[0]} = "$0" ]]; then
	main "$@"
fi
