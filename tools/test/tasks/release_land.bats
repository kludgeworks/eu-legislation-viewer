#!/usr/bin/env bats
# SPDX-License-Identifier: MIT

load test_helper
bats_require_minimum_version 1.5.0

setup() {
	make_repo
	write "viewer/src/main/resources/db/migration/ingest/NEXT_001__ingest_job.sql" $'create table ingest_job ();\n'
	write "deploy/k8s/base/viewer.yaml" $'image: ghcr.io/kludgeworks/eu-legislation-viewer:2026.10.0\n'
	commit
	base=$(git -C "$repo" rev-parse HEAD)
	# A release, prepared as release:prepare does: a rename, staged
	git -C "$repo" mv viewer/src/main/resources/db/migration/ingest/NEXT_001__ingest_job.sql \
		viewer/src/main/resources/db/migration/ingest/V2026_11_0_001__ingest_job.sql
	tree=$(git -C "$repo" write-tree)
	load_land
	usage_tag=v2026.11.0 usage_repo=kludgeworks/viewer usage_base=$base usage_tree=$tree
	github
}

# gh as GitHub's API answers it: the commit's oid, and the commit's tree ($committed_tree, else the
# prepared tree). It keeps what each call was sent in $BATS_TEST_TMPDIR.
# $commit_fails makes the commit fail, as when main moved.
github() {
	fake_gh <<GH
"api graphql --input -"*)
	cat >"$BATS_TEST_TMPDIR/commit.json"
	[[ -z "\${commit_fails:-}" ]] || { echo "Expected branch to point to $base" >&2; exit 1; }
	echo 1111111111111111111111111111111111111111 ;;
"api repos/kludgeworks/viewer/git/commits/1111111111111111111111111111111111111111"*)
	echo "\${committed_tree:-$tree}" ;;
GH
}

decoded() {
	jq -r --arg path "$1" '.variables.input.fileChanges.additions[] | select(.path == $path) | .contents' \
		"$BATS_TEST_TMPDIR/commit.json" | base64 --decode
}

@test "commits the staged release on main, only if main is still at the base" {
	run main

	[ "$status" -eq 0 ]
	input=$(jq -c '.variables.input | {branch, message, expectedHeadOid}' "$BATS_TEST_TMPDIR/commit.json")
	[ "$input" = "{\"branch\":{\"repositoryNameWithOwner\":\"kludgeworks/viewer\",\"branchName\":\"main\"},\"message\":{\"headline\":\"chore(release): prepare v2026.11.0\"},\"expectedHeadOid\":\"$base\"}" ]
	[[ "$output" = *"Committed, signed commit=1111111111111111111111111111111111111111"* ]] || false
}

@test "commits a renamed migration as its old path deleted and its new path added, with its content" {
	main >/dev/null

	[ "$(jq -r '.variables.input.fileChanges.deletions[].path' "$BATS_TEST_TMPDIR/commit.json")" = \
		viewer/src/main/resources/db/migration/ingest/NEXT_001__ingest_job.sql ]
	[ "$(jq -r '.variables.input.fileChanges.additions[].path' "$BATS_TEST_TMPDIR/commit.json")" = \
		viewer/src/main/resources/db/migration/ingest/V2026_11_0_001__ingest_job.sql ]
	[ "$(decoded viewer/src/main/resources/db/migration/ingest/V2026_11_0_001__ingest_job.sql)" = "create table ingest_job ();" ]
}

@test "writes the commit on main for the workflow's later jobs" {
	usage_output="$BATS_TEST_TMPDIR/output" main >/dev/null

	[ "$(cat "$BATS_TEST_TMPDIR/output")" = "commit=1111111111111111111111111111111111111111" ]
}

@test "commits nothing, and writes the base as the release's commit, when nothing is staged" {
	git -C "$repo" mv viewer/src/main/resources/db/migration/ingest/V2026_11_0_001__ingest_job.sql \
		viewer/src/main/resources/db/migration/ingest/NEXT_001__ingest_job.sql
	usage_tree=$(git -C "$repo" write-tree)

	usage_output="$BATS_TEST_TMPDIR/output" run main

	[ "$status" -eq 0 ]
	[ "$(cat "$BATS_TEST_TMPDIR/output")" = "commit=$base" ]
	[ ! -f "$BATS_TEST_TMPDIR/gh.calls" ]
}

@test "does not commit a tree that is not the one release:prepare wrote" {
	write README.md "not prepared\n"
	git -C "$repo" add README.md

	run main

	[ "$status" -ne 0 ]
	[[ "$output" = *"the staged tree is not the one release:prepare wrote"* ]] || false
	[ ! -f "$BATS_TEST_TMPDIR/gh.calls" ]
}

@test "writes no commit when main moved since the release began" {
	commit_fails=true usage_output="$BATS_TEST_TMPDIR/output" run main

	[ "$status" -ne 0 ]
	[[ "$output" = *"could not commit the release to main: main may have moved since the release began"* ]] || false
	[ ! -s "$BATS_TEST_TMPDIR/output" ]
}

@test "writes no commit whose tree is not the prepared tree" {
	committed_tree=3333333333333333333333333333333333333333 usage_output="$BATS_TEST_TMPDIR/output" run main

	[ "$status" -ne 0 ]
	[[ "$output" = *"the commit on main is not the prepared tree"* ]] || false
	[ ! -s "$BATS_TEST_TMPDIR/output" ]
}
