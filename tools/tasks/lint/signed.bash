#!/usr/bin/env bash
# SPDX-License-Identifier: MIT
#MISE description="Fail if a commit that no remote has yet is not signed"
#MISE quiet=true
# hk's pre-push hook gives this the lines that git gives a pre-push hook, on standard input. Each
# line is one ref of the push: "<local ref> <local commit> <remote ref> <remote commit>". Run by
# hand in a terminal, it checks HEAD. A commit can be made without a signature when the signing
# key is locked, but it must not leave this machine like that.
# Bash 3.2+ only: that includes the Bash shipped with supported macOS versions.
set -euo pipefail

ui_prefix=lint:signed
# shellcheck source=tools/lib/ui.bash
source "$(dirname "${BASH_SOURCE[0]}")/../../lib/ui.bash"

# Prints the commits up to $1 that no remote has and that have no good signature. $2 is the commit
# that the remote has for the ref, or empty. %G? is G only for a good signature from a known key.
# It fails if git cannot list the commits: a list that is empty because git failed is not a pass.
unsigned_up_to() {
	local commits range=("$1" --not --remotes)
	if [[ -n "$2" ]] && git rev-parse --verify --quiet "$2^{commit}" >/dev/null; then
		range=("$1" "^$2" --not --remotes)
	fi
	# log.showSignature adds the words of the verifier to the list: --no-show-signature keeps them out
	commits=$(git log --no-show-signature --format='%G? %h %s' "${range[@]}") || return 1
	if [[ -n "$commits" ]]; then
		# grep exits with 1 when each commit has a good signature
		printf '%s\n' "$commits" | grep -v '^G ' || [[ $? -eq 1 ]]
	fi
}

cannot_list="git cannot list the commits of the push, so their signatures are not checked. Repair the repository, then push"
unsigned=""
if [[ -t 0 ]]; then
	unsigned=$(unsigned_up_to HEAD "") || die "$cannot_list"
else
	while read -r _ local_commit _ remote_commit; do
		# git gives zeros for a commit that does not exist: the push deletes the ref, or the ref is new
		if [[ -z "$local_commit" || "$local_commit" =~ ^0+$ ]]; then
			continue
		fi
		if [[ "$remote_commit" =~ ^0+$ ]]; then
			remote_commit=""
		fi
		found=$(unsigned_up_to "$local_commit" "$remote_commit") || die "$cannot_list"
		unsigned+=$found$'\n'
	done
	unsigned=$(printf '%s' "$unsigned" | sort -u | sed '/^$/d')
fi

if [[ -n "$unsigned" ]]; then
	printf '%s\n' "$unsigned" >&2
	die "These commits have no good signature. Sign them again, then push: git rebase --exec 'git commit --amend --no-edit -S' <the commit before the first one>"
fi
