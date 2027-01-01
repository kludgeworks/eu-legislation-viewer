#!/usr/bin/env bash
# SPDX-License-Identifier: MIT
#MISE description="React to a ticked rebase box, and remove a needless note from mise's comments on its upgrade pull requests"
#MISE quiet=true
#USAGE include file="$MISE_CONFIG_ROOT/tools/tasks/github/upgrade-pr-comments.usage.kdl"
# Bash 3.2+ only: that includes the Bash shipped with supported macOS versions.
set -euo pipefail

ui_prefix=github:upgrade-pr-comments
# shellcheck source=tools/lib/ui.bash
source "$(dirname "${BASH_SOURCE[0]}")/../../lib/ui.bash"

# mise matches this marker, so it stays.
marker='<!-- mise rebase -->'
# mise writes this note at the end of its rebase box. This repository has that workflow.
# shellcheck disable=SC2016 # the backticks are Markdown
suffix=' (needs the workflow `mise generate github-action --upgrade-pr` writes)'

# The open pull requests from mise/upgrade* branches of the repository, one a line: number, author.
upgrade_pulls() {
	gh api --paginate "repos/$1/pulls?state=open&per_page=100" --jq \
		".[] | select(.head.repo.full_name == \"$1\" and (.head.ref | startswith(\"mise/upgrade\"))) | \"\(.number) \(.user.login)\""
}

# The author's comments on the pull request that have the rebase box and the note, one a line as JSON:
# id and the body without the note.
noted_comments() {
	local repo=$1 number=$2 author=$3
	gh api --paginate "repos/$repo/issues/$number/comments?per_page=100" |
		jq -c --arg a "$author" --arg m "$marker" --arg s "$suffix" \
			'.[] | select(.user.login == $a and (.body | contains($m) and contains($s))) | {id, body: (.body | split($s) | join(""))}'
}

react() {
	local repo=$1 id=$2
	if [[ -n $dry_run ]]; then
		info "Would react +1" comment "$id"
	elif gh api -X POST "repos/$repo/issues/comments/$id/reactions" -f content=+1 --silent; then
		info "Reacted +1" comment "$id"
	else
		log error "Failed: could not react, see the error above" comment "$id"
		return 1
	fi
}

main() {
	local repo=${usage_repo:?} react_to=${usage_react:-} pulls number author comments comment id failed=0
	dry_run=${usage_dry_run:-}
	[[ $dry_run != false ]] || dry_run=
	if [[ -n $react_to ]]; then
		react "$repo" "$react_to" || failed=1
	fi
	pulls=$(upgrade_pulls "$repo") || die "could not list the pull requests" repo "$repo"
	while read -r number author; do
		[[ -n $number ]] || continue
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
