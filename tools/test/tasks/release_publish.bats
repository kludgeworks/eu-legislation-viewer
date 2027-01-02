#!/usr/bin/env bats
# SPDX-License-Identifier: MIT

load test_helper
bats_require_minimum_version 1.5.0

setup() {
	load_publish
	usage_tag=v2026.11.0 usage_repo=kludgeworks/viewer usage_commit=1111111111111111111111111111111111111111
	usage_image=ghcr.io/kludgeworks/viewer
	echo '[]' >"$BATS_TEST_TMPDIR/refs.json"
	stub docker '[[ -z "${image_gone:-}" ]]'
	fake_gh <<GH
"api repos/kludgeworks/viewer/git/matching-refs/tags/v2026.11.0"*)
	answer <"$BATS_TEST_TMPDIR/refs.json" ;;
"api repos/kludgeworks/viewer/git/tags/2222222222222222222222222222222222222222"*)
	echo "\${tagged_commit:-1111111111111111111111111111111111111111}" ;;
"api repos/kludgeworks/viewer/git/tags"*)
	echo 2222222222222222222222222222222222222222 ;;
"api repos/kludgeworks/viewer/git/refs"*) ;;
"release view"*) [[ -n "\${draft:-}" ]] && echo "\$draft" ;;
"release create"*|"release upload"*|"release edit"*) ;;
GH
}

# origin has the tag, as an annotated tag object 2222…
tagged() {
	echo '[{"ref":"refs/tags/v2026.11.0","object":{"type":"tag","sha":"2222222222222222222222222222222222222222"}}]' >"$BATS_TEST_TMPDIR/refs.json"
}

@test "tags the release's commit with an annotated tag, and says it is tagged" {
	usage_output="$BATS_TEST_TMPDIR/output" run main

	[ "$status" -eq 0 ]
	grep -qx "api repos/kludgeworks/viewer/git/tags -f tag=v2026.11.0 -f message=Release v2026.11.0 -f object=1111111111111111111111111111111111111111 -f type=commit --jq .sha" "$BATS_TEST_TMPDIR/gh.calls"
	grep -qx "api repos/kludgeworks/viewer/git/refs -f ref=refs/tags/v2026.11.0 -f sha=2222222222222222222222222222222222222222" "$BATS_TEST_TMPDIR/gh.calls"
	[ "$(cat "$BATS_TEST_TMPDIR/output")" = tagged=true ]
	run ! grep -q "^release" "$BATS_TEST_TMPDIR/gh.calls"
}

@test "keeps a tag that is on the release's commit already" {
	tagged

	usage_output="$BATS_TEST_TMPDIR/output" run main

	[ "$status" -eq 0 ]
	[[ "$output" = *"Tagged already version=v2026.11.0"* ]] || false
	run ! grep -q "git/refs -f\|git/tags -f" "$BATS_TEST_TMPDIR/gh.calls"
	[ "$(cat "$BATS_TEST_TMPDIR/output")" = tagged=true ]
}

@test "stops when the tag is on another commit" {
	tagged

	tagged_commit=3333333333333333333333333333333333333333 usage_output="$BATS_TEST_TMPDIR/output" run main

	[ "$status" -ne 0 ]
	[[ "$output" = *"the tag exists on another commit"* ]] || false
	[ ! -s "$BATS_TEST_TMPDIR/output" ]
}

@test "makes the GitHub release with the JAR when given its folder" {
	tagged

	usage_dist=/dist run main

	[ "$status" -eq 0 ]
	grep -qx "release create v2026.11.0 --repo kludgeworks/viewer --verify-tag --title v2026.11.0 --notes-file /dist/release-notes.md /dist/kludgeworks-viewer-2026.11.0.jar#Application JAR /dist/kludgeworks-viewer-2026.11.0.jar.sha256#SHA-256 Checksum" "$BATS_TEST_TMPDIR/gh.calls"
}

@test "keeps a GitHub release that exists already" {
	tagged

	draft=false usage_dist=/dist run main

	[ "$status" -eq 0 ]
	[[ "$output" = *"The GitHub release exists already version=v2026.11.0"* ]] || false
	run ! grep -q "^release create" "$BATS_TEST_TMPDIR/gh.calls"
}

@test "completes a draft GitHub release that an earlier run left" {
	tagged

	draft=true usage_dist=/dist run main

	[ "$status" -eq 0 ]
	grep -qx "release upload v2026.11.0 --repo kludgeworks/viewer --clobber /dist/kludgeworks-viewer-2026.11.0.jar#Application JAR /dist/kludgeworks-viewer-2026.11.0.jar.sha256#SHA-256 Checksum" "$BATS_TEST_TMPDIR/gh.calls"
	grep -qx "release edit v2026.11.0 --repo kludgeworks/viewer --draft=false" "$BATS_TEST_TMPDIR/gh.calls"
	run ! grep -q "^release create" "$BATS_TEST_TMPDIR/gh.calls"
}

@test "makes no tag when the release's image is gone" {
	image_gone=true usage_output="$BATS_TEST_TMPDIR/output" run main

	[ "$status" -ne 0 ]
	[[ "$output" = *"the release's image is gone (release:discard): start a new Release run image=ghcr.io/kludgeworks/viewer:2026.11.0"* ]] || false
	[ "$(args_of docker)" = "buildx
imagetools
inspect
ghcr.io/kludgeworks/viewer:2026.11.0" ]
	run ! grep -q "git/tags -f\|git/refs -f" "$BATS_TEST_TMPDIR/gh.calls"
	[ ! -s "$BATS_TEST_TMPDIR/output" ]
}

@test "keeps a tag on the release's commit without looking for the image" {
	tagged

	image_gone=true run main

	[ "$status" -eq 0 ]
	[[ "$output" = *"Tagged already"* ]] || false
}
