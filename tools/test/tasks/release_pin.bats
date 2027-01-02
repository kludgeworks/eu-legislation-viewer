#!/usr/bin/env bats
# SPDX-License-Identifier: MIT

load test_helper
bats_require_minimum_version 1.5.0

setup() {
	load_pin
	usage_version=2026.11.0 usage_repo=kludgeworks/viewer usage_image=ghcr.io/kludgeworks/eu-legislation-viewer
	printf 'containers:\n  - image: ghcr.io/kludgeworks/eu-legislation-viewer:2026.10.0\n' >"$BATS_TEST_TMPDIR/deployment"
	github
}

# gh as GitHub's API answers it: main's head is aaaa… for the first read, then bbbb…; the deployment
# is $BATS_TEST_TMPDIR/deployment. The first $commit_fails commits fail, as when main moved. It keeps
# each commit's input in commit.<n>.json.
github() {
	fake_gh <<GH
"api repos/kludgeworks/viewer/commits/main"*)
	if [[ -f "$BATS_TEST_TMPDIR/read" ]]; then echo bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb; else touch "$BATS_TEST_TMPDIR/read"; echo aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa; fi ;;
"api repos/kludgeworks/viewer/contents/deploy/k8s/base/viewer.yaml?ref="*)
	cat "$BATS_TEST_TMPDIR/deployment" ;;
"api graphql --input -"*)
	n=\$(ls "$BATS_TEST_TMPDIR" | grep -c '^commit\.' || true)
	cat >"$BATS_TEST_TMPDIR/commit.\$((n + 1)).json"
	((n >= \${commit_fails:-0})) || { echo "Expected branch to point to another commit" >&2; exit 1; }
	echo 1111111111111111111111111111111111111111 ;;
GH
}

@test "commits only the pinned image on main's head" {
	run main

	[ "$status" -eq 0 ]
	input=$(jq -c '.variables.input | {branch, message, expectedHeadOid, paths: [.fileChanges.additions[].path]}' "$BATS_TEST_TMPDIR/commit.1.json")
	[ "$input" = '{"branch":{"repositoryNameWithOwner":"kludgeworks/viewer","branchName":"main"},"message":{"headline":"chore(release): pin the image to v2026.11.0"},"expectedHeadOid":"aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa","paths":["deploy/k8s/base/viewer.yaml"]}' ]
	[ "$(jq -r '.variables.input.fileChanges.additions[0].contents' "$BATS_TEST_TMPDIR/commit.1.json" | base64 --decode)" = 'containers:
  - image: ghcr.io/kludgeworks/eu-legislation-viewer:2026.11.0' ]
	[[ "$output" = *"Pinned the image, signed version=2026.11.0 commit=1111111111111111111111111111111111111111"* ]] || false
}

@test "reads main's head again and commits on it when main moved" {
	commit_fails=1 run main

	[ "$status" -eq 0 ]
	[ "$(jq -r '.variables.input.expectedHeadOid' "$BATS_TEST_TMPDIR/commit.2.json")" = bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb ]
	[[ "$output" = *"main moved while the image was pinned: trying again attempt=1"* ]] || false
}

@test "stops after three commits when main moved each time" {
	commit_fails=9 run main

	[ "$status" -ne 0 ]
	[[ "$output" = *"could not pin the image on main: main moved each time attempts=3"* ]] || false
	[ "$(ls "$BATS_TEST_TMPDIR" | grep -c '^commit\.')" = 3 ]
}

@test "commits nothing when main pins the version already" {
	printf 'containers:\n  - image: ghcr.io/kludgeworks/eu-legislation-viewer:2026.11.0\n' >"$BATS_TEST_TMPDIR/deployment"

	run main

	[ "$status" -eq 0 ]
	[[ "$output" = *"The image is pinned already version=2026.11.0"* ]] || false
	[ ! -f "$BATS_TEST_TMPDIR/commit.1.json" ]
}

@test "commits nothing when main pins a later version" {
	printf 'containers:\n  - image: ghcr.io/kludgeworks/eu-legislation-viewer:2026.11.2\n' >"$BATS_TEST_TMPDIR/deployment"

	run main

	[ "$status" -eq 0 ]
	[[ "$output" = *"main pins a later version already: changed nothing version=2026.11.0 pinned=2026.11.2"* ]] || false
	[ ! -f "$BATS_TEST_TMPDIR/commit.1.json" ]
}

@test "does not pin without one image of the viewer in the deployment" {
	printf 'containers:\n  - image: ghcr.io/kludgeworks/other:1\n' >"$BATS_TEST_TMPDIR/deployment"

	run main

	[ "$status" -ne 0 ]
	[[ "$output" = *"has no image ghcr.io/kludgeworks/eu-legislation-viewer to pin, or more than one"* ]] || false
	[ ! -f "$BATS_TEST_TMPDIR/commit.1.json" ]
}
