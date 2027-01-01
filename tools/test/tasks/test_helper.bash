#!/usr/bin/env bash
# SPDX-License-Identifier: MIT

# An assertion with [[ ]] ends in || false: macOS's Bash (3.2) doesn't stop a test on a [[ ]] that
# fails, unless it is the test's last command (bats-core's "Gotchas").

project=$(cd "$BATS_TEST_DIRNAME/../../.." && pwd)

# jq from Bazel, not the machine's, so that a new jq runs the tests again.
: "${JQ:?is not set: run the test with Bazel (tools/test/tasks/BUILD.bazel sets it)}"
PATH="$project/$(dirname "$JQ"):$PATH"

make_repo() {
	repo="$BATS_TEST_TMPDIR/repo"
	mkdir -p "$repo"
	git init --quiet --template= --initial-branch=main "$repo"
	# One write, not one git process for each value
	cat >>"$repo/.git/config" <<'CONFIG'
[user]
	email = tests@example.invalid
	name = Task tests
[tag]
	gpgSign = false
[commit]
	gpgSign = false
CONFIG
}

write() {
	local path=$1
	shift
	mkdir -p "$(dirname "$repo/$path")"
	printf '%s' "$*" >"$repo/$path"
}

commit() {
	git -C "$repo" add .
	git -C "$repo" commit --quiet -m fixture
}

# A bare repository as the repo's origin, with main pushed to it. The repo prunes tags on fetch,
# as some people's git does, so a script must not lose a tag that only it has.
make_origin() {
	origin="$BATS_TEST_TMPDIR/origin.git"
	git init --quiet --bare "$origin"
	git -C "$repo" config fetch.prune true
	git -C "$repo" config fetch.pruneTags true
	git -C "$repo" remote add origin "$origin"
	git -C "$repo" push --quiet origin main
	git -C "$repo" fetch --quiet origin
}

# Puts a command on PATH that records its arguments and runs a body: $1 is its name, the rest is the
# body. stub.bash says where the files are; a test can also write the body file itself.
stub() {
	local name=$1
	shift
	mkdir -p "$BATS_TEST_TMPDIR/bin"
	printf '%s\n' "$*" >"$BATS_TEST_TMPDIR/bin/$name.body"
	ln -sf "$project/tools/test/tasks/stub.bash" "$BATS_TEST_TMPDIR/bin/$name"
	PATH="$BATS_TEST_TMPDIR/bin:$PATH"
}

# Stubs gh with the case branches on stdin; logs calls to gh.calls.
fake_gh() {
	stub gh
	{
		printf 'dir=%q\n' "$BATS_TEST_TMPDIR"
		cat <<'GH'
printf '%s\n' "$*" | head -1 >>"$dir/gh.calls"
filter=. previous=
for arg in "$@"; do [[ $previous != --jq ]] || filter=$arg; previous=$arg; done
answer() { jq -r "$filter"; }
case "$*" in
GH
		cat
		cat <<'GH'
*) echo "unexpected: gh $*" >&2; exit 1 ;;
esac
GH
	} >"$BATS_TEST_TMPDIR/bin/gh.body"
}

# git tag -s signs with a stub of gpg: a signed tag, without a key.
fake_signing() {
	stub fake-gpg 'echo "[GNUPG:] SIG_CREATED " >&2; printf -- "-----BEGIN PGP SIGNATURE-----\nfake\n-----END PGP SIGNATURE-----\n"'
	git -C "$repo" config gpg.format openpgp
	git -C "$repo" config gpg.program "$BATS_TEST_TMPDIR/bin/fake-gpg"
	git -C "$repo" config user.signingkey tests@example.invalid
}

# The arguments the stub {name} was called with, one per line.
args_of() {
	cat "$BATS_TEST_TMPDIR/$1.args"
}

load_check() {
	# shellcheck source=/dev/null # the task itself, checked on its own
	REPO_ROOT="$repo" source "$project/tools/tasks/lint/db-migrations.bash"
}

load_release() {
	# shellcheck source=/dev/null # the task itself, checked on its own
	REPO_ROOT="$repo" source "$project/tools/tasks/release.bash"
}

load_prepare() {
	# shellcheck source=/dev/null # the task itself, checked on its own
	REPO_ROOT="$repo" source "$project/tools/tasks/release/prepare.bash"
}

load_land() {
	# shellcheck source=/dev/null # the task itself, checked on its own
	REPO_ROOT="$repo" source "$project/tools/tasks/release/land.bash"
}

load_publish() {
	# shellcheck source=/dev/null # the task itself, checked on its own
	source "$project/tools/tasks/release/publish.bash"
}

load_pin() {
	# shellcheck source=/dev/null # the task itself, checked on its own
	source "$project/tools/tasks/release/pin.bash"
}

load_discard() {
	# shellcheck source=/dev/null # the task itself, checked on its own
	source "$project/tools/tasks/release/discard.bash"
}

load_github_apply_rulesets() {
	# shellcheck source=/dev/null # the task itself, checked on its own
	REPO_ROOT="$repo" source "$project/tools/tasks/github/apply-rulesets.bash"
}

load_github_sign_upgrade_commits() {
	# shellcheck source=/dev/null # the task itself, checked on its own
	source "$project/tools/tasks/github/sign-upgrade-commits.bash"
}

load_github_upgrade_pr_text() {
	# shellcheck source=/dev/null # the task itself, checked on its own
	source "$project/tools/tasks/github/upgrade-pr-text.bash"
}
