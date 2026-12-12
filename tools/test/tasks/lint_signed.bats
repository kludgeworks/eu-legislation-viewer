#!/usr/bin/env bats
# SPDX-License-Identifier: MIT

load test_helper
bats_require_minimum_version 1.5.0

setup() {
	make_repo
	write "a.txt" one
	commit
	make_origin
	key known
	key stranger
	printf 'tests@example.invalid %s\n' "$(cat "$BATS_TEST_TMPDIR/known.pub")" >"$BATS_TEST_TMPDIR/allowed"
	git -C "$repo" config gpg.format ssh
	# a person's own git config can name a different program to sign with
	git -C "$repo" config gpg.ssh.program ssh-keygen
	git -C "$repo" config gpg.ssh.allowedSignersFile "$BATS_TEST_TMPDIR/allowed"
}

# An SSH key pair without a passphrase, in $BATS_TEST_TMPDIR/<name> and <name>.pub.
key() {
	ssh-keygen -q -t ed25519 -N '' -C "$1" -f "$BATS_TEST_TMPDIR/$1"
}

# A commit of a new file. With a key name, the key signs it; without one, nothing does.
add_commit() {
	local file=$1 signer=${2:-}
	write "$file" "$file"
	git -C "$repo" add .
	if [[ -n "$signer" ]]; then
		git -C "$repo" -c user.signingkey="$BATS_TEST_TMPDIR/$signer" commit --quiet -S -m "add $file"
	else
		git -C "$repo" commit --quiet -m "add $file"
	fi
}

zeros=0000000000000000000000000000000000000000

# The line that git gives a pre-push hook for the push of a ref. $1 is the commit to push, or empty
# if the push deletes the ref. $2 is the commit that the remote has, or empty for a new ref.
pushed() {
	local to=$zeros from=$zeros
	if [[ -n "${1:-}" ]]; then to=$(git -C "$repo" rev-parse "$1"); fi
	if [[ -n "${2:-}" ]]; then from=$(git -C "$repo" rev-parse "$2"); fi
	printf 'refs/heads/pushed %s refs/heads/pushed %s\n' "$to" "$from"
}

# Runs the check in the repo with $1 on standard input: the lines of a push.
lint_signed() {
	run bash -c 'cd "$1" && "$2" <<<"$3"' -- "$repo" "$project/tools/tasks/lint/signed.bash" "$1"
}

@test "passes when a known key signed each commit that the remote does not have" {
	add_commit b.txt known
	add_commit c.txt known

	lint_signed "$(pushed HEAD origin/main)"

	[ "$status" -eq 0 ]
	[ -z "$output" ]
}

@test "fails and names the commit that has no signature" {
	add_commit b.txt known
	add_commit c.txt
	add_commit d.txt known

	lint_signed "$(pushed HEAD origin/main)"

	[ "$status" -ne 0 ]
	[[ "$output" = *"add c.txt"* ]] || false
	[[ "$output" != *"add b.txt"* ]] || false
	[[ "$output" != *"add d.txt"* ]] || false
	[[ "$output" = *"no good signature"* ]] || false
}

@test "fails for a signature of a key that is not known" {
	add_commit b.txt stranger

	lint_signed "$(pushed HEAD origin/main)"

	[ "$status" -ne 0 ]
	[[ "$output" = *"add b.txt"* ]] || false
}

@test "passes for an unsigned commit that the remote has" {
	add_commit b.txt
	git -C "$repo" push --quiet origin main
	add_commit c.txt known

	lint_signed "$(pushed HEAD)"

	[ "$status" -eq 0 ]
}

@test "checks each commit that no remote has when the ref is new" {
	git -C "$repo" checkout --quiet -b feature
	add_commit b.txt
	add_commit c.txt known

	lint_signed "$(pushed feature)"

	[ "$status" -ne 0 ]
	[[ "$output" = *"add b.txt"* ]] || false
	[[ "$output" != *"add c.txt"* ]] || false
}

@test "checks the commit of the push, not the one that is checked out" {
	git -C "$repo" checkout --quiet -b feature
	add_commit b.txt
	git -C "$repo" checkout --quiet main

	lint_signed "$(pushed feature)"
	[ "$status" -ne 0 ]

	lint_signed "$(pushed main origin/main)"
	[ "$status" -eq 0 ]
}

@test "checks each ref of a push of more than one ref" {
	add_commit b.txt known
	git -C "$repo" checkout --quiet -b feature
	add_commit c.txt

	lint_signed "$(pushed main origin/main)
$(pushed feature)"

	[ "$status" -ne 0 ]
	[[ "$output" = *"add c.txt"* ]] || false
	[[ "$output" != *"add b.txt"* ]] || false
}

@test "passes for a push that deletes a ref" {
	add_commit b.txt

	lint_signed "$(pushed "" origin/main)"

	[ "$status" -eq 0 ]
}

@test "passes for a push of nothing" {
	add_commit b.txt

	lint_signed ""

	[ "$status" -eq 0 ]
}

@test "passes for good signatures when git is set to show the words of the verifier" {
	git -C "$repo" config log.showSignature true
	add_commit b.txt known

	lint_signed "$(pushed HEAD origin/main)"

	[ "$status" -eq 0 ]
}

@test "fails for a commit without a signature when git is set to show the words of the verifier" {
	git -C "$repo" config log.showSignature true
	add_commit b.txt known
	add_commit c.txt

	lint_signed "$(pushed HEAD origin/main)"

	[ "$status" -ne 0 ]
	[[ "$output" = *"add c.txt"* ]] || false
}

@test "fails when git cannot list the commits of the push" {
	add_commit b.txt
	# a remote-tracking ref without its commit: git log stops before it lists a commit
	printf '%s\n' 1111111111111111111111111111111111111111 >"$repo/.git/refs/remotes/origin/dead"

	lint_signed "$(pushed HEAD origin/main)"

	[ "$status" -ne 0 ]
	[[ "$output" = *"cannot list the commits"* ]] || false
}
