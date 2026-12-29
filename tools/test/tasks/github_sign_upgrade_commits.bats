#!/usr/bin/env bats
# SPDX-License-Identifier: MIT

load test_helper
bats_require_minimum_version 1.5.0

setup() {
	load_github_sign_upgrade_commits
	export usage_repo=kludgeworks/viewer
	answers="$BATS_TEST_TMPDIR/answers"
	mkdir -p "$answers"
	# The commit of #217 as GitHub's compare gives it, cut down to the fields that the task reads.
	maven_message=$'chore(deps): update androidx.compose.runtime:runtime-desktop\n\nMise-Upgrade-Update: ["bazel","MODULE.bazel","androidx.compose.runtime:runtime-desktop","1.12.0","1.12.1"]\nMise-Upgrade-Group: maven\nMise-Upgrade-Branch: mise/upgrade-maven\nMise-Upgrade-Tree: 1581f9aad13d791df43d5aae09ce8d912363418d'
	commit_json 8d2e125d 2af61c1e 1581f9aa "$maven_message" false | compare_of 8d2e125d
	pulls mise/upgrade-maven 8d2e125d
	github
}

# One commit of a compare answer: sha, parents (separated by spaces), tree, message, verified.
commit_json() {
	jq -n --arg sha "$1" --arg parents "$2" --arg tree "$3" --arg message "$4" --argjson verified "$5" \
		'{sha: $sha, parents: [$parents | splits(" ") | {sha: .}], commit: {message: $message, tree: {sha: $tree}, verification: {verified: $verified}}}'
}

# The compare answer for the head $1, from the commits on stdin. $2 is total_commits, if not their count.
compare_of() {
	jq -s --argjson total "${2:-null}" '{total_commits: ($total // length), commits: .}' >"$answers/compare-$1.json"
}

# The open pull requests, as pairs of head branch and head sha, all from kludgeworks/viewer on base 2af61c1e.
pulls() {
	while (($# >= 2)); do
		jq -n --arg ref "$1" --arg sha "$2" \
			'{head: {ref: $ref, sha: $sha, repo: {full_name: "kludgeworks/viewer"}}, base: {sha: "2af61c1e"}}'
		shift 2
	done | jq -s . >"$answers/pulls.json"
}

# gh as GitHub's API answers it, with the answers in $answers. It applies --jq as gh does. Each call
# goes to gh.calls; each new commit's request to commit-<n>; each GraphQL request to graphql.json.
# $refused is a branch whose update GitHub refuses, $post_fails a tree that it does not take, and
# $list_fails makes the list of pull requests fail.
github() {
	stub gh
	cat >"$BATS_TEST_TMPDIR/bin/gh.body" <<GH
dir="$BATS_TEST_TMPDIR" answers="$answers"
printf '%s\n' "\$*" | head -1 >>"\$dir/gh.calls"
filter=. previous=
for arg in "\$@"; do [[ \$previous != --jq ]] || filter=\$arg; previous=\$arg; done
answer() { jq -r "\$filter"; }
case "\$*" in
"api repos/kludgeworks/viewer --jq"*) echo '{"node_id": "R_viewer"}' | answer ;;
"api --paginate repos/kludgeworks/viewer/pulls?"*)
	[[ -z "\${list_fails:-}" ]] || { echo "HTTP 502" >&2; exit 1; }
	answer <"\$answers/pulls.json" ;;
"api repos/kludgeworks/viewer/compare/"*) answer <"\$answers/compare-\${2##*...}.json" ;;
"api repos/kludgeworks/viewer/git/commits --input - "*)
	n=\$(( \$(ls "\$dir" | grep -c '^commit-') + 1 ))
	cat >"\$dir/commit-\$n"
	! grep -q "\"tree\":\"\${post_fails:-none}\"" "\$dir/commit-\$n" || { echo "HTTP 500" >&2; exit 1; }
	echo "{\"sha\": \"signed-\$n\"}" | answer ;;
"api graphql --input - --silent")
	request=\$(cat); echo "\$request" >>"\$dir/graphql.json"
	[[ \$request != *"refs/heads/\${refused:-none}\""* ]] || { echo "GraphQL: Expected the ref to be at 8d2e125d" >&2; exit 1; } ;;
*) echo "unexpected: gh \$*" >&2; exit 1 ;;
esac
GH
}

# A field of the request of the n-th new commit, as JSON.
commit_field() {
	jq -c ".$2" "$BATS_TEST_TMPDIR/commit-$1"
}

@test "makes the unsigned commit again with its tree, message and parent, then moves the branch from the old head" {
	run main

	[ "$status" -eq 0 ]
	[[ "$output" = *"Re-signed branch=mise/upgrade-maven from=8d2e125d to=signed-1"* ]] || false
	[ "$(commit_field 1 tree)" = '"1581f9aa"' ]
	[ "$(commit_field 1 parents)" = '["2af61c1e"]' ]
	[ "$(jq -r .message "$BATS_TEST_TMPDIR/commit-1")" = "$maven_message" ]
	[ "$(jq -c 'keys' "$BATS_TEST_TMPDIR/commit-1")" = '["message","parents","tree"]' ]
	run jq -c '.variables.u' "$BATS_TEST_TMPDIR/graphql.json"
	[ "$output" = '[{"name":"refs/heads/mise/upgrade-maven","afterOid":"signed-1","beforeOid":"8d2e125d","force":true}]' ]
}

@test "makes nothing when each commit is signed" {
	commit_json 8d2e125d 2af61c1e 1581f9aa "$maven_message" true | compare_of 8d2e125d

	run main

	[ "$status" -eq 0 ]
	[[ "$output" = *"Already signed branch=mise/upgrade-maven"* ]] || false
	[ ! -e "$BATS_TEST_TMPDIR/commit-1" ]
	[ ! -e "$BATS_TEST_TMPDIR/graphql.json" ]
}

@test "puts each new commit on the new commit before it" {
	{
		commit_json aaaa1111 2af61c1e tree0001 "first" false
		commit_json bbbb2222 aaaa1111 tree0002 "second" false
	} | compare_of bbbb2222
	pulls mise/upgrade-two bbbb2222

	run main

	[ "$status" -eq 0 ]
	[ "$(commit_field 1 parents)" = '["2af61c1e"]' ]
	[ "$(commit_field 2 tree)" = '"tree0002"' ]
	[ "$(commit_field 2 parents)" = '["signed-1"]' ]
	run jq -r '.variables.u[0] | "\(.afterOid) \(.beforeOid)"' "$BATS_TEST_TMPDIR/graphql.json"
	[ "$output" = "signed-2 bbbb2222" ]
}

@test "skips a branch whose update GitHub refuses, and goes on to the next branch" {
	commit_json cccc3333 2af61c1e tree0003 "other" false | compare_of cccc3333
	pulls mise/upgrade-maven 8d2e125d mise/upgrade-tools cccc3333

	refused=mise/upgrade-maven run main

	[ "$status" -eq 0 ]
	[[ "$output" = *"Skipped: GitHub refused the update, the branch moved or see the error above branch=mise/upgrade-maven"* ]] || false
	[[ "$output" = *"Re-signed branch=mise/upgrade-tools from=cccc3333 to=signed-2"* ]] || false
}

@test "leaves a pull request from a fork and a branch that is not mise's" {
	jq '[.[0], (.[0] | .head.repo.full_name = "someone/viewer"), (.[0] | .head.ref = "feat/upgrade")]' \
		"$answers/pulls.json" >"$answers/pulls.tmp" && mv "$answers/pulls.tmp" "$answers/pulls.json"

	run main

	[ "$status" -eq 0 ]
	[ "$(grep -c 'compare/' "$BATS_TEST_TMPDIR/gh.calls")" -eq 1 ]
	[ "$(jq -s length "$BATS_TEST_TMPDIR/graphql.json")" -eq 1 ]
}

@test "makes no commit and moves no branch in a dry run" {
	usage_dry_run=true run main

	[ "$status" -eq 0 ]
	[[ "$output" = *"Would make again tree=1581f9aa parent=2af61c1e message=chore(deps): update androidx.compose.runtime:runtime-desktop"* ]] || false
	[[ "$output" = *"Would move branch=mise/upgrade-maven from=8d2e125d"* ]] || false
	run ! grep -q "git/commits\|graphql" "$BATS_TEST_TMPDIR/gh.calls"
}

@test "keeps the message byte for byte, trailing newlines included" {
	commit_json 8d2e125d 2af61c1e 1581f9aa $'subject\n\nbody\n\n' false | compare_of 8d2e125d

	run main

	[ "$status" -eq 0 ]
	[ "$(commit_field 1 message)" = '"subject\n\nbody\n\n"' ]
}

@test "stops a branch whose commit GitHub does not make, goes on, and fails at the end" {
	commit_json cccc3333 2af61c1e tree0003 "other" false | compare_of cccc3333
	pulls mise/upgrade-maven 8d2e125d mise/upgrade-tools cccc3333

	post_fails=1581f9aa run main

	[ "$status" -ne 0 ]
	[[ "$output" = *"Failed: GitHub did not make a commit, see the error above branch=mise/upgrade-maven"* ]] || false
	[[ "$output" = *"Re-signed branch=mise/upgrade-tools from=cccc3333 to=signed-2"* ]] || false
	[[ "$output" = *"could not sign every branch"* ]] || false
	[ "$(jq -s 'map(.variables.u[0].name)' -c "$BATS_TEST_TMPDIR/graphql.json")" = '["refs/heads/mise/upgrade-tools"]' ]
}

@test "fails when it cannot list the pull requests" {
	list_fails=true run main

	[ "$status" -ne 0 ]
	[[ "$output" = *"could not list the pull requests repo=kludgeworks/viewer"* ]] || false
}

@test "leaves a branch with a merge commit" {
	{
		commit_json aaaa1111 2af61c1e tree0001 "first" false
		commit_json bbbb2222 "aaaa1111 9f9f9f9f" tree0002 "Merge branch 'main' into mise/upgrade-maven" false
	} | compare_of bbbb2222
	pulls mise/upgrade-maven bbbb2222

	run main

	[ "$status" -eq 0 ]
	[[ "$output" = *"Skipped: the branch has a merge commit, or more commits than GitHub lists branch=mise/upgrade-maven"* ]] || false
	[ ! -e "$BATS_TEST_TMPDIR/commit-1" ]
	[ ! -e "$BATS_TEST_TMPDIR/graphql.json" ]
}

@test "leaves a branch with more commits than the compare lists" {
	commit_json 8d2e125d 2af61c1e 1581f9aa "$maven_message" false | compare_of 8d2e125d 251

	run main

	[ "$status" -eq 0 ]
	[[ "$output" = *"Skipped: the branch has a merge commit, or more commits than GitHub lists branch=mise/upgrade-maven"* ]] || false
	[ ! -e "$BATS_TEST_TMPDIR/commit-1" ]
}
