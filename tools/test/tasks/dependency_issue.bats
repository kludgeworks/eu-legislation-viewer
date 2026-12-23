#!/usr/bin/env bats
# SPDX-License-Identifier: MIT

load test_helper
bats_require_minimum_version 1.5.0

setup() {
	printf 'Planned updates\n' >"$BATS_TEST_TMPDIR/body.md"
	printf 'Smoke test failed again\n' >"$BATS_TEST_TMPDIR/comment.md"
	issues '[]'
	labels '[{"name":"bug"}]'
	github
}

# The bot's open issues, as gh issue list --author app/kludgebot gives them.
issues() {
	printf '%s' "$1" >"$BATS_TEST_TMPDIR/issues.json"
}

labels() {
	printf '%s' "$1" >"$BATS_TEST_TMPDIR/labels.json"
}

# gh as GitHub answers it. It keeps each call in gh.calls, and the body that a call sent on stdin
# in sent-body.
github() {
	stub gh "$(
		cat <<GH
printf '%s\n' "\$*" >>"$BATS_TEST_TMPDIR/gh.calls"
case "\$1 \$2" in
("issue list") cat "$BATS_TEST_TMPDIR/issues.json" ;;
("label list") cat "$BATS_TEST_TMPDIR/labels.json" ;;
("issue create") cat >"$BATS_TEST_TMPDIR/sent-body"; echo https://github.com/kludgeworks/viewer/issues/7 ;;
("issue edit") cat >"$BATS_TEST_TMPDIR/sent-body" ;;
("issue comment" | "issue close") ;;
(*) echo "unexpected: gh \$*" >&2; exit 1 ;;
esac
GH
	)"
}

dependency_issue() {
	run env GITHUB_REPOSITORY=kludgeworks/viewer "$project/tools/build/dependency-issue.bash" "$@"
}

calls() {
	cat "$BATS_TEST_TMPDIR/gh.calls"
}

open_smoke_test() {
	dependency_issue open --key "smoke-test automation/dependencies-minor" \
		--title "[Dependencies] Smoke test failed: minor updates" --body-file "$BATS_TEST_TMPDIR/body.md" "$@"
}

marked_body='Planned updates\n\n<!-- dependency-issue: smoke-test automation/dependencies-minor -->'

@test "opens an issue with the label and the key's marker in its body" {
	open_smoke_test --label bug

	[ "$status" -eq 0 ]
	grep -qx "issue list --repo kludgeworks/viewer --state open --author app/kludgebot --limit 1000 --json number,title,body" "$BATS_TEST_TMPDIR/gh.calls"
	grep -qx "issue create --repo kludgeworks/viewer --title \[Dependencies\] Smoke test failed: minor updates --body-file - --label bug" "$BATS_TEST_TMPDIR/gh.calls"
	[ "$(cat "$BATS_TEST_TMPDIR/sent-body")" = "$(printf "$marked_body")" ]
	[[ "$output" = *"Opened issue=7 key=smoke-test automation/dependencies-minor label=bug"* ]] || false
}

@test "opens the issue without the label when the repository does not have it" {
	labels '[{"name":"security"}]'

	open_smoke_test --label bug

	[ "$status" -eq 0 ]
	grep -qx "issue create --repo kludgeworks/viewer --title \[Dependencies\] Smoke test failed: minor updates --body-file -" "$BATS_TEST_TMPDIR/gh.calls"
	[[ "$output" = *"Opened issue=7 key=smoke-test automation/dependencies-minor label=none"* ]] || false
}

@test "comments on the open issue of the key" {
	issues '[{"number":41,"title":"[Dependencies] Smoke test failed: minor updates","body":"Old\n\n<!-- dependency-issue: smoke-test automation/dependencies-minor -->"}]'

	open_smoke_test --comment-file "$BATS_TEST_TMPDIR/comment.md"

	[ "$status" -eq 0 ]
	grep -qx "issue comment 41 --repo kludgeworks/viewer --body-file $BATS_TEST_TMPDIR/comment.md" "$BATS_TEST_TMPDIR/gh.calls"
	! grep -q "issue create\|issue edit" "$BATS_TEST_TMPDIR/gh.calls" || false
	[[ "$output" = *"Commented issue=41"* ]] || false
}

@test "replaces the title and the body of the key's issue when they differ" {
	issues '[{"number":41,"title":"[Dependencies] Old title","body":"Old\n\n<!-- dependency-issue: smoke-test automation/dependencies-minor -->"}]'

	open_smoke_test

	[ "$status" -eq 0 ]
	grep -qx "issue edit 41 --repo kludgeworks/viewer --title \[Dependencies\] Smoke test failed: minor updates --body-file -" "$BATS_TEST_TMPDIR/gh.calls"
	[ "$(cat "$BATS_TEST_TMPDIR/sent-body")" = "$(printf "$marked_body")" ]
	[[ "$output" = *"Updated issue=41"* ]] || false
}

@test "leaves the key's issue as it is when its title and body are equal" {
	issues '[{"number":41,"title":"[Dependencies] Smoke test failed: minor updates","body":"'"$marked_body"'"}]'

	open_smoke_test

	[ "$status" -eq 0 ]
	! grep -q "issue edit\|issue create" "$BATS_TEST_TMPDIR/gh.calls" || false
	[[ "$output" = *"Unchanged issue=41"* ]] || false
}

@test "does not take an issue with the same title and no marker for the key's issue" {
	issues '[{"number":12,"title":"[Dependencies] Smoke test failed: minor updates","body":"Made by an earlier run"}]'

	open_smoke_test --comment-file "$BATS_TEST_TMPDIR/comment.md"

	[ "$status" -eq 0 ]
	grep -q "^issue create " "$BATS_TEST_TMPDIR/gh.calls"
	! grep -q "issue comment\|issue edit" "$BATS_TEST_TMPDIR/gh.calls" || false
	[[ "$output" = *"Opened issue=7"* ]] || false
}

@test "closes the key's issue with the comment" {
	issues '[{"number":12,"title":"Other","body":"x\n<!-- dependency-issue: other -->"},{"number":41,"title":"Smoke","body":"'"$marked_body"'"}]'

	dependency_issue close --key "smoke-test automation/dependencies-minor" --comment "Resolved"

	[ "$status" -eq 0 ]
	grep -qx "issue close 41 --repo kludgeworks/viewer --comment Resolved" "$BATS_TEST_TMPDIR/gh.calls"
	[[ "$output" = *"Closed issue=41 key=smoke-test automation/dependencies-minor"* ]] || false
}

@test "closes nothing when the key has no issue" {
	dependency_issue close --key "smoke-test automation/dependencies-minor" --comment "Resolved"

	[ "$status" -eq 0 ]
	! grep -q "issue close" "$BATS_TEST_TMPDIR/gh.calls" || false
	[[ "$output" = *"None key=smoke-test automation/dependencies-minor"* ]] || false
}
