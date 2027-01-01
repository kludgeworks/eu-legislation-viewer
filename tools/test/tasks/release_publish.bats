#!/usr/bin/env bats
# SPDX-License-Identifier: MIT

load test_helper
bats_require_minimum_version 1.5.0

setup() {
	load_publish
	usage_tag=v2026.11.0 usage_repo=kludgeworks/viewer usage_commit=1111111111111111111111111111111111111111
	fake_gh <<'GH'
"api repos/kludgeworks/viewer/git/tags"*)
	echo 2222222222222222222222222222222222222222 ;;
"api repos/kludgeworks/viewer/git/refs"*) ;;
GH
}

@test "tags the release's commit with an annotated tag, and commits nothing" {
	run main

	[ "$status" -eq 0 ]
	[ "$(cat "$BATS_TEST_TMPDIR/gh.calls")" = "api repos/kludgeworks/viewer/git/tags -f tag=v2026.11.0 -f message=Release v2026.11.0 -f object=1111111111111111111111111111111111111111 -f type=commit --jq .sha
api repos/kludgeworks/viewer/git/refs -f ref=refs/tags/v2026.11.0 -f sha=2222222222222222222222222222222222222222" ]
	[[ "$output" = *"Tagged version=v2026.11.0 commit=1111111111111111111111111111111111111111"* ]] || false
}
