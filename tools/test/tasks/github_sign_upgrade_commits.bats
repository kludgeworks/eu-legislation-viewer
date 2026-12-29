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
	commit_json 8d2e125d 2af61c1e 1581f9aa "$maven_message" false | jq -s '{commits: .}' >"$answers/compare-8d2e125d.json"
	pulls mise/upgrade-maven 8d2e125d
	github
}

# One commit of a compare answer: sha, parent, tree, message, verified.
commit_json() {
	jq -n --arg sha "$1" --arg parent "$2" --arg tree "$3" --arg message "$4" --argjson verified "$5" \
		'{sha: $sha, parents: [{sha: $parent}], commit: {message: $message, tree: {sha: $tree}, verification: {verified: $verified}}}'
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
# goes to gh.calls; each new commit's fields to commit-<n>; each GraphQL request to graphql.json.
# $refused is a branch whose update GitHub refuses.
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
"api --paginate repos/kludgeworks/viewer/pulls?"*) answer <"\$answers/pulls.json" ;;
"api repos/kludgeworks/viewer/compare/"*) answer <"\$answers/compare-\${2##*...}.json" ;;
"api repos/kludgeworks/viewer/git/commits "*)
	n=\$(( \$(ls "\$dir" | grep -c '^commit-') + 1 ))
	printf '%s\n' "\$@" >"\$dir/commit-\$n"
	echo "{\"sha\": \"signed-\$n\"}" | answer ;;
"api graphql --input - --silent")
	request=\$(cat); echo "\$request" >>"\$dir/graphql.json"
	[[ \$request != *"refs/heads/\${refused:-none}\""* ]] || { echo "GraphQL: Expected the ref to be at 8d2e125d" >&2; exit 1; } ;;
*) echo "unexpected: gh \$*" >&2; exit 1 ;;
esac
GH
}

# The fields that the task gave the n-th new commit, one a line.
commit_fields() {
	cat "$BATS_TEST_TMPDIR/commit-$1"
}

@test "makes the unsigned commit again with its tree, message and parent, then moves the branch from the old head" {
	run main

	[ "$status" -eq 0 ]
	[[ "$output" = *"Re-signed branch=mise/upgrade-maven from=8d2e125d to=signed-1"* ]] || false
	run commit_fields 1
	[[ "$output" = *"tree=1581f9aa"* ]] || false
	[[ "$output" = *"parents[]=2af61c1e"* ]] || false
	[[ "$output" = *"message=$maven_message"* ]] || false
	[[ "$output" != *"author"* && "$output" != *"committer"* ]] || false
	run jq -c '.variables.u' "$BATS_TEST_TMPDIR/graphql.json"
	[ "$output" = '[{"name":"refs/heads/mise/upgrade-maven","afterOid":"signed-1","beforeOid":"8d2e125d","force":true}]' ]
}

@test "makes nothing when each commit is signed" {
	commit_json 8d2e125d 2af61c1e 1581f9aa "$maven_message" true | jq -s '{commits: .}' >"$answers/compare-8d2e125d.json"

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
	} | jq -s '{commits: .}' >"$answers/compare-bbbb2222.json"
	pulls mise/upgrade-two bbbb2222

	run main

	[ "$status" -eq 0 ]
	run commit_fields 1
	[[ "$output" = *"tree=tree0001"*"parents[]=2af61c1e"* ]] || false
	run commit_fields 2
	[[ "$output" = *"tree=tree0002"*"parents[]=signed-1"* ]] || false
	run jq -r '.variables.u[0] | "\(.afterOid) \(.beforeOid)"' "$BATS_TEST_TMPDIR/graphql.json"
	[ "$output" = "signed-2 bbbb2222" ]
}

@test "skips a branch whose update GitHub refuses, and goes on to the next branch" {
	commit_json cccc3333 2af61c1e tree0003 "other" false | jq -s '{commits: .}' >"$answers/compare-cccc3333.json"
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
