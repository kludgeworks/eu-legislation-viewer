#!/usr/bin/env bats
# SPDX-License-Identifier: MIT

load test_helper
bats_require_minimum_version 1.5.0

setup() {
	load_github_upgrade_pr_text
	export usage_repo=kludgeworks/viewer
	answers="$BATS_TEST_TMPDIR/answers"
	mkdir -p "$answers"
	# As mise 2026.12.22 writes it.
	box='- [ ] <!-- mise rebase --> Tick to have mise redo this pull request from the latest `main`, replacing any commits pushed to its branch'
	noted="$box"' (needs the workflow `mise generate github-action --upgrade-pr` writes)'
	opened='Opened by `mise deps upgrade --pr`.'
	cleaned=$'### Files\n\n- `MODULE.bazel`\n\n'"$opened"$'\n\n<!-- mise upgrade --pr -->'
	merging=$'### Files\n\n- `MODULE.bazel`\n\n'"$opened"$'\n\n> [!NOTE]\n> This pull request merges when it is approved.\n\n<!-- mise upgrade --pr -->'
	body=$'### Files\n\n- `MODULE.bazel`\n\n'"$opened"$' A later run replaces this branch and description.\n\n<!-- mise upgrade --pr -->'
	auto=null
	pulls 217 mise/upgrade-maven
	comments 217 "11:kludgebot[bot]:$noted" "12:someone:$noted" "13:kludgebot[bot]:Looks good"
	reactions eyes
	github
}

# Arguments: pairs of number and head branch. Each gets $body and $auto.
pulls() {
	while (($# >= 2)); do
		jq -n --argjson n "$1" --arg ref "$2" --arg body "$body" --argjson auto "$auto" \
			'{number: $n, body: $body, auto_merge: $auto, user: {login: "kludgebot[bot]"}, head: {ref: $ref, repo: {full_name: "kludgeworks/viewer"}}}'
		shift 2
	done | jq -s . >"$answers/pulls.json"
}

# $1: pull request; then id:author:body.
comments() {
	local number=$1
	shift
	for comment; do
		jq -n --arg c "$comment" '($c | split(":")) as $f | {id: ($f[0] | tonumber), user: {login: $f[1]}, body: ($f[2:] | join(":"))}'
	done | jq -s . >"$answers/comments-$number.json"
}

# $1: the reaction that POST makes; then id:author:content of the other reactions.
reactions() {
	local made=$1 reaction
	shift
	jq -n --arg c "$made" '{id: 900, content: $c, user: {login: "kludgebot[bot]"}}' >"$answers/made.json"
	for reaction; do
		jq -n --arg r "$reaction" '($r | split(":")) as $f | {id: ($f[0] | tonumber), user: {login: $f[1]}, content: $f[2]}'
	done | jq -s --slurpfile m "$answers/made.json" '$m + .' >"$answers/reactions.json"
}

# Fake gh: comment edits go to edit-<id>, description edits to pull-<number>.
github() {
	fake_gh <<GH
"api --paginate repos/kludgeworks/viewer/pulls?"*) answer <"$answers/pulls.json" ;;
"api --paginate repos/kludgeworks/viewer/issues/comments/"*"/reactions?"*) answer <"$answers/reactions.json" ;;
"api --paginate repos/kludgeworks/viewer/issues/"*"/comments?"*)
	n=\${3#repos/kludgeworks/viewer/issues/}; cat "$answers/comments-\${n%%/*}.json" ;;
"api -X POST repos/kludgeworks/viewer/issues/comments/"*"/reactions -f content="*) answer <"$answers/made.json" ;;
"api -X DELETE repos/kludgeworks/viewer/issues/comments/"*"/reactions/"*" --silent") ;;
"api -X PATCH repos/kludgeworks/viewer/issues/comments/"*" --input - --silent")
	id=\${4##*/}; cat >"\$dir/edit-\$id" ;;
"api -X PATCH repos/kludgeworks/viewer/pulls/"*" --input - --silent")
	n=\${4##*/}; cat >"\$dir/pull-\$n" ;;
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

@test "removes the replace sentence from the description, and changes nothing else" {
	run main

	[ "$status" -eq 0 ]
	[[ "$output" = *"Edited the description pull=217"* ]] || false
	[ "$(jq -c keys "$BATS_TEST_TMPDIR/pull-217")" = '["body"]' ]
	[ "$(jq -r .body "$BATS_TEST_TMPDIR/pull-217")" = "$cleaned" ]
}

@test "adds the merge note before mise's marker when auto-merge is on" {
	auto='{"merge_method": "squash"}'
	pulls 217 mise/upgrade-maven

	run main

	[ "$status" -eq 0 ]
	[ "$(jq -r .body "$BATS_TEST_TMPDIR/pull-217")" = "$merging" ]
}

@test "removes the merge note when auto-merge is off" {
	body=$merging
	pulls 217 mise/upgrade-maven

	run main

	[ "$status" -eq 0 ]
	[ "$(jq -r .body "$BATS_TEST_TMPDIR/pull-217")" = "$cleaned" ]
}

@test "adds no second merge note" {
	auto='{"merge_method": "squash"}'
	body=$merging
	pulls 217 mise/upgrade-maven

	run main

	[ "$status" -eq 0 ]
	run ! grep -q 'PATCH repos/kludgeworks/viewer/pulls/' "$BATS_TEST_TMPDIR/gh.calls"
}

@test "edits nothing when the notes are gone" {
	comments 217 "11:kludgebot[bot]:$box"
	body=$cleaned
	pulls 217 mise/upgrade-maven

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
	[ "$(grep -c 'PATCH repos/kludgeworks/viewer/pulls/' "$BATS_TEST_TMPDIR/gh.calls")" -eq 1 ]
}

@test "reacts eyes to the comment that --react names" {
	usage_react=42 run main

	[ "$status" -eq 0 ]
	[[ "$output" = *"Reacted eyes comment=42"* ]] || false
	grep -qx 'api -X POST repos/kludgeworks/viewer/issues/comments/42/reactions -f content=eyes' "$BATS_TEST_TMPDIR/gh.calls"
	run ! grep -q DELETE "$BATS_TEST_TMPDIR/gh.calls"
}

@test "replaces the App's earlier reaction with +1, and keeps the reactions of others" {
	reactions +1 "901:kludgebot[bot]:eyes" "902:someone:eyes" "903:someone:+1"
	usage_react=42 usage_reaction=+1 run main

	[ "$status" -eq 0 ]
	[[ "$output" = *"Reacted +1 comment=42"* ]] || false
	[ "$(grep DELETE "$BATS_TEST_TMPDIR/gh.calls")" = 'api -X DELETE repos/kludgeworks/viewer/issues/comments/42/reactions/901 --silent' ]
}

@test "replaces the App's earlier reaction with -1" {
	reactions -1 "901:kludgebot[bot]:eyes" "902:someone:-1"
	usage_react=42 usage_reaction=-1 run main

	[ "$status" -eq 0 ]
	grep -qx 'api -X POST repos/kludgeworks/viewer/issues/comments/42/reactions -f content=-1' "$BATS_TEST_TMPDIR/gh.calls"
	[ "$(grep DELETE "$BATS_TEST_TMPDIR/gh.calls")" = 'api -X DELETE repos/kludgeworks/viewer/issues/comments/42/reactions/901 --silent' ]
}

@test "reacts to nothing and edits nothing in a dry run" {
	usage_dry_run=true usage_react=42 run main

	[ "$status" -eq 0 ]
	[[ "$output" = *"Would react eyes comment=42"* ]] || false
	[[ "$output" = *"Would edit the description pull=217"* ]] || false
	[[ "$output" = *"Would remove the note pull=217 comment=11"* ]] || false
	run ! grep -q "POST\|PATCH\|DELETE" "$BATS_TEST_TMPDIR/gh.calls"
}
