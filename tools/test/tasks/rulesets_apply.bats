#!/usr/bin/env bats
# SPDX-License-Identifier: MIT

load test_helper
bats_require_minimum_version 1.5.0

setup() {
	make_repo
	write ".github/rulesets/main-history.json" '{"name": "main: history", "enforcement": "active"}'
	write ".github/rulesets/release-tags.json" '{"name": "release tags", "enforcement": "active"}'
	load_rulesets_apply
	usage_repo=kludgeworks/viewer usage_dir=.github/rulesets
	github
}

# gh as GitHub's API answers it: the repository's rulesets ($rulesets, one a line: id, tab, name),
# and nothing for a ruleset that it takes. It keeps each call, and the file a call sent, in
# $BATS_TEST_TMPDIR. $refused is the name of a file that GitHub does not take.
github() {
	mkdir -p "$BATS_TEST_TMPDIR/bin"
	cat >"$BATS_TEST_TMPDIR/bin/gh" <<GH
#!/usr/bin/env bash
printf '%s\n' "\$*" >>"$BATS_TEST_TMPDIR/gh.calls"
case "\$*" in
"api --paginate repos/kludgeworks/viewer/rulesets?includes_parents=false"*)
	[[ -z "\${list_fails:-}" ]] || { echo "HTTP 403" >&2; exit 1; }
	printf '%s' "\${rulesets:-}" ;;
"api -X PUT repos/kludgeworks/viewer/rulesets/"* | "api -X POST repos/kludgeworks/viewer/rulesets --input"*)
	[[ "\$*" != *"\${refused:-no file}" ]] || { echo "HTTP 422: Invalid rule" >&2; exit 1; } ;;
*) echo "unexpected: gh \$*" >&2; exit 1 ;;
esac
GH
	chmod +x "$BATS_TEST_TMPDIR/bin/gh"
	PATH="$BATS_TEST_TMPDIR/bin:$PATH"
}

@test "creates each ruleset that GitHub does not have" {
	run main

	[ "$status" -eq 0 ]
	grep -qx "api -X POST repos/kludgeworks/viewer/rulesets --input .github/rulesets/main-history.json" "$BATS_TEST_TMPDIR/gh.calls"
	grep -qx "api -X POST repos/kludgeworks/viewer/rulesets --input .github/rulesets/release-tags.json" "$BATS_TEST_TMPDIR/gh.calls"
	[[ "$output" = *"Applied rulesets=2 repo=kludgeworks/viewer"* ]] || false
}

@test "updates the ruleset on GitHub that has the name of the file" {
	rulesets=$'41\trelease tags\n' run main

	[ "$status" -eq 0 ]
	grep -qx "api -X PUT repos/kludgeworks/viewer/rulesets/41 --input .github/rulesets/release-tags.json" "$BATS_TEST_TMPDIR/gh.calls"
	grep -qx "api -X POST repos/kludgeworks/viewer/rulesets --input .github/rulesets/main-history.json" "$BATS_TEST_TMPDIR/gh.calls"
	[[ "$output" = *"Updated name=release tags id=41"* ]] || false
}

@test "warns of a ruleset on GitHub that has no file, and does not delete it" {
	rulesets=$'41\trelease tags\n77\tmade by hand\n' run main

	[ "$status" -eq 0 ]
	[[ "$output" = *"A ruleset on GitHub has no file; delete it there, or add its file name=made by hand id=77"* ]] || false
	[[ "$output" != *"no file"*"name=release tags"* ]] || false
	run ! grep -q "DELETE" "$BATS_TEST_TMPDIR/gh.calls"
}

@test "stops at a ruleset that GitHub does not take" {
	refused=main-history.json run main

	[ "$status" -ne 0 ]
	[[ "$output" = *"GitHub did not take the ruleset name=main: history file=.github/rulesets/main-history.json"* ]] || false
	run ! grep -q "release-tags.json" "$BATS_TEST_TMPDIR/gh.calls"
}

@test "changes nothing when two files have one name" {
	write ".github/rulesets/second.json" '{"name": "main: history", "enforcement": "active"}'

	run main

	[ "$status" -ne 0 ]
	[[ "$output" = *"two rulesets have one name name=main: history"* ]] || false
	run ! grep -q "PUT\|POST" "$BATS_TEST_TMPDIR/gh.calls"
}

@test "changes nothing when it cannot read the rulesets of the repository" {
	list_fails=true run main

	[ "$status" -ne 0 ]
	[[ "$output" = *"could not read the rulesets of the repository repo=kludgeworks/viewer"* ]] || false
	run ! grep -q "PUT\|POST" "$BATS_TEST_TMPDIR/gh.calls"
}
