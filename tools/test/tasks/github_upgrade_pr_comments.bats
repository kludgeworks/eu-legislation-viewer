#!/usr/bin/env bats
# SPDX-License-Identifier: MIT

load test_helper
bats_require_minimum_version 1.5.0

setup() {
	load_github_upgrade_pr_comments
	export usage_repo=kludgeworks/viewer
	answers="$BATS_TEST_TMPDIR/answers"
	mkdir -p "$answers"
	# mise's comment on its upgrade pull requests, as mise 2026.12.22 writes it.
	box='- [ ] <!-- mise rebase --> Tick to have mise redo this pull request from the latest `main`, replacing any commits pushed to its branch'
	noted="$box"' (needs the workflow `mise generate github-action --upgrade-pr` writes)'
	pulls 217 mise/upgrade-maven
	comments 217 "11:kludgebot[bot]:$noted" "12:someone:$noted" "13:kludgebot[bot]:Looks good"
	github
}

# The open pull requests, as pairs of number and head branch, all from kludgeworks/viewer by kludgebot[bot].
pulls() {
	while (($# >= 2)); do
		jq -n --argjson n "$1" --arg ref "$2" \
			'{number: $n, user: {login: "kludgebot[bot]"}, head: {ref: $ref, repo: {full_name: "kludgeworks/viewer"}}}'
		shift 2
	done | jq -s . >"$answers/pulls.json"
}

# The comments of the pull request $1, each as id:author:body.
comments() {
	local number=$1
	shift
	for comment; do
		jq -n --arg c "$comment" '($c | split(":")) as $f | {id: ($f[0] | tonumber), user: {login: $f[1]}, body: ($f[2:] | join(":"))}'
	done | jq -s . >"$answers/comments-$number.json"
}

# gh as GitHub's API answers it, with the answers in $answers. It applies --jq as gh does. Each call
# goes to gh.calls; each comment edit to edit-<id>.
github() {
	stub gh
	cat >"$BATS_TEST_TMPDIR/bin/gh.body" <<GH
dir="$BATS_TEST_TMPDIR" answers="$answers"
printf '%s\n' "\$*" | head -1 >>"\$dir/gh.calls"
filter=. previous=
for arg in "\$@"; do [[ \$previous != --jq ]] || filter=\$arg; previous=\$arg; done
answer() { jq -r "\$filter"; }
case "\$*" in
"api --paginate repos/kludgeworks/viewer/pulls?"*) answer <"\$answers/pulls.json" ;;
"api --paginate repos/kludgeworks/viewer/issues/"*"/comments?"*)
	n=\${3#repos/kludgeworks/viewer/issues/}; cat "\$answers/comments-\${n%%/*}.json" ;;
"api -X POST repos/kludgeworks/viewer/issues/comments/"*"/reactions -f content=+1 --silent") ;;
"api -X PATCH repos/kludgeworks/viewer/issues/comments/"*" --input - --silent")
	id=\${4##*/}; cat >"\$dir/edit-\$id" ;;
*) echo "unexpected: gh \$*" >&2; exit 1 ;;
esac
GH
}

@test "removes the note from the author's rebase box, and changes nothing else" {
	run main

	[ "$status" -eq 0 ]
	[[ "$output" = *"Removed the note pull=217 comment=11"* ]] || false
	[ "$(jq -r .body "$BATS_TEST_TMPDIR/edit-11")" = "$box" ]
	[ "$(jq -c keys "$BATS_TEST_TMPDIR/edit-11")" = '["body"]' ]
	[ "$(ls "$BATS_TEST_TMPDIR" | grep -c '^edit-')" -eq 1 ]
	run ! grep -q reactions "$BATS_TEST_TMPDIR/gh.calls"
}

@test "keeps the rest of a longer comment byte for byte" {
	comments 217 "11:kludgebot[bot]:"$'Upgrades 2 packages.\n\n'"$noted"$'\n'
	run main

	[ "$status" -eq 0 ]
	[ "$(jq -c .body "$BATS_TEST_TMPDIR/edit-11")" = "$(jq -cn --arg b $'Upgrades 2 packages.\n\n'"$box"$'\n' '$b')" ]
}

@test "edits nothing when the note is gone" {
	comments 217 "11:kludgebot[bot]:$box"

	run main

	[ "$status" -eq 0 ]
	run ! grep -q PATCH "$BATS_TEST_TMPDIR/gh.calls"
}

@test "leaves a pull request from a fork and a branch that is not mise's" {
	jq '[.[0], (.[0] | .number = 300 | .head.repo.full_name = "someone/viewer"), (.[0] | .number = 301 | .head.ref = "feat/upgrade")]' \
		"$answers/pulls.json" >"$answers/pulls.tmp" && mv "$answers/pulls.tmp" "$answers/pulls.json"

	run main

	[ "$status" -eq 0 ]
	[ "$(grep -c '/comments?' "$BATS_TEST_TMPDIR/gh.calls")" -eq 1 ]
	grep -q 'issues/217/comments' "$BATS_TEST_TMPDIR/gh.calls"
}

@test "reacts +1 to the comment that --react names" {
	usage_react=42 run main

	[ "$status" -eq 0 ]
	[[ "$output" = *"Reacted +1 comment=42"* ]] || false
	grep -qx 'api -X POST repos/kludgeworks/viewer/issues/comments/42/reactions -f content=+1 --silent' "$BATS_TEST_TMPDIR/gh.calls"
}

@test "reacts to nothing and edits no comment in a dry run" {
	usage_dry_run=true usage_react=42 run main

	[ "$status" -eq 0 ]
	[[ "$output" = *"Would react +1 comment=42"* ]] || false
	[[ "$output" = *"Would remove the note pull=217 comment=11"* ]] || false
	run ! grep -q "POST\|PATCH" "$BATS_TEST_TMPDIR/gh.calls"
}
