#!/usr/bin/env bash
# SPDX-License-Identifier: MIT
# Opens, comments on, updates and closes the issues of the dependency workflows. The bot changes
# only its own open issues: an issue is the one for KEY when its body has the line of KEY's marker.
#
#   dependency-issue.bash open --key KEY --title TITLE --body-file FILE [--comment-file FILE] [--label LABEL]
#   dependency-issue.bash close --key KEY --comment TEXT
#
# gh reads GH_TOKEN; GITHUB_REPOSITORY names the repository.
# Bash 3.2+ only: that includes the Bash shipped with supported macOS versions.
set -euo pipefail

ui_prefix=dependency-issue
# shellcheck source=tools/lib/ui.bash
source "$(dirname "${BASH_SOURCE[0]}")/../lib/ui.bash"

bot=app/kludgebot

marker() {
	printf '<!-- dependency-issue: %s -->' "$1"
}

# The bot's open issue for the key, as gh's JSON (number, title, body); nothing when it has none.
find_issue() {
	gh issue list --repo "$GITHUB_REPOSITORY" --state open --author "$bot" --limit 1000 \
		--json number,title,body |
		jq -c --arg marker "$(marker "$1")" \
			'first(.[] | select(.body | split("\n") | map(rtrimstr("\r")) | index($marker))) // empty'
}

has_label() {
	gh label list --repo "$GITHUB_REPOSITORY" --limit 1000 --json name |
		jq -e --arg label "$1" 'any(.[]; .name == $label)' >/dev/null
}

open_issue() {
	local found number body url
	[[ -n "$key" && -n "$title" && -n "$body_file" ]] || die "open needs --key, --title and --body-file"
	body="$(<"$body_file")"$'\n\n'"$(marker "$key")"
	found=$(find_issue "$key")
	if [[ -z "$found" ]]; then
		local labels=()
		if [[ -n "$label" ]] && has_label "$label"; then
			labels=(--label "$label")
		fi
		url=$(printf '%s\n' "$body" |
			gh issue create --repo "$GITHUB_REPOSITORY" --title "$title" --body-file - ${labels[@]+"${labels[@]}"})
		info "Opened" issue "${url##*/}" key "$key" label "${labels[1]:-none}"
		return
	fi
	number=$(jq -r .number <<<"$found")
	if [[ -n "$comment_file" ]]; then
		gh issue comment "$number" --repo "$GITHUB_REPOSITORY" --body-file "$comment_file" >/dev/null
		info "Commented" issue "$number" key "$key"
	elif [[ "$(jq -r .title <<<"$found")" != "$title" || "$(jq -r .body <<<"$found")" != "$body" ]]; then
		printf '%s\n' "$body" |
			gh issue edit "$number" --repo "$GITHUB_REPOSITORY" --title "$title" --body-file - >/dev/null
		info "Updated" issue "$number" key "$key"
	else
		info "Unchanged" issue "$number" key "$key"
	fi
}

close_issue() {
	local found number
	[[ -n "$key" && -n "$comment" ]] || die "close needs --key and --comment"
	found=$(find_issue "$key")
	if [[ -z "$found" ]]; then
		info "None" key "$key"
		return
	fi
	number=$(jq -r .number <<<"$found")
	gh issue close "$number" --repo "$GITHUB_REPOSITORY" --comment "$comment" >/dev/null
	info "Closed" issue "$number" key "$key"
}

[[ -n "${GITHUB_REPOSITORY:-}" ]] || die "GITHUB_REPOSITORY is not set"
command=${1:-}
(($# == 0)) || shift
key='' title='' body_file='' comment_file='' label='' comment=''
while (($# > 0)); do
	(($# >= 2)) || die "a value is missing" flag "$1"
	case $1 in
	--key) key=$2 ;;
	--title) title=$2 ;;
	--body-file) body_file=$2 ;;
	--comment-file) comment_file=$2 ;;
	--label) label=$2 ;;
	--comment) comment=$2 ;;
	*) die "unknown argument" argument "$1" ;;
	esac
	shift 2
done

case $command in
open) open_issue ;;
close) close_issue ;;
*) die "the command is open or close" command "$command" ;;
esac
