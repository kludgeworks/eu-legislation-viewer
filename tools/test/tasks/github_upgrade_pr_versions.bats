#!/usr/bin/env bats
# SPDX-License-Identifier: MIT

load test_helper
bats_require_minimum_version 1.5.0

old=c722c743dbd892aaee8cd40b27c07c71f159aa28
new=a5ec3d509d64a7ab52a24d42140b1d69468bb72d
plain_old=1111111111111111111111111111111111111111
plain_new=2222222222222222222222222222222222222222

setup() {
	load_github_upgrade_pr_versions
	export usage_repo=kludgeworks/viewer
	answers="$BATS_TEST_TMPDIR/answers"
	mkdir -p "$answers"
	# The body of #226 as mise wrote it, cut down, with a row for an action whose pin has no comment.
	body="| Dependency | From | To | File |
| --- | --- | --- | --- |
| jdx/mise-action | $old | $new | \`.github/workflows/ci.yml\` |
| someone/plain | $plain_old | $plain_new | \`.github/workflows/ci.yml\` |

### Files

- \`.github/workflows/ci.yml\`

Opened by \`mise deps upgrade --pr\`. A later run replaces this branch and description.

<!-- mise upgrade --pr -->
"
	# The patch of #226, cut down.
	patch="@@ -36,7 +36,7 @@ jobs:
         run: echo \"version=\$(yq -er '.min_version' mise.toml)\" >> \"\$GITHUB_OUTPUT\"
-      - uses: jdx/mise-action@$old # v5.7.0
+      - uses: jdx/mise-action@$new # v5.7.1
-      - uses: someone/plain@$plain_old
+      - uses: someone/plain@$plain_new
         with:"
	pull 226 mise/upgrade-actions "$body"
	jq -n --arg patch "$patch" '{files: [{filename: ".github/workflows/ci.yml", patch: $patch}]}' >"$answers/compare.json"
	github
}

# The open pull requests: number, head branch and body, from kludgeworks/viewer.
pull() {
	jq -n --argjson number "$1" --arg ref "$2" --arg body "$3" \
		'[{number: $number, body: $body, head: {ref: $ref, sha: "head1", repo: {full_name: "kludgeworks/viewer"}}, base: {sha: "base1"}}]' >"$answers/pulls.json"
}

# gh as GitHub's API answers it, with the answers in $answers. It applies --jq as gh does. Each call
# goes to gh.calls, and the request of each change of a body to patch-<number>.json.
github() {
	stub gh
	cat >"$BATS_TEST_TMPDIR/bin/gh.body" <<GH
dir="$BATS_TEST_TMPDIR" answers="$answers"
printf '%s\n' "\$*" >>"\$dir/gh.calls"
filter=. previous=
for arg in "\$@"; do [[ \$previous != --jq ]] || filter=\$arg; previous=\$arg; done
case "\$*" in
"api --paginate repos/kludgeworks/viewer/pulls?"*) jq -r "\$filter" <"\$answers/pulls.json" ;;
"api repos/kludgeworks/viewer/compare/base1...head1") cat "\$answers/compare.json" ;;
"api -X PATCH repos/kludgeworks/viewer/pulls/"*" --input - --silent") cat >"\$dir/patch-\${4##*/}.json" ;;
*) echo "unexpected: gh \$*" >&2; exit 1 ;;
esac
GH
}

# The body that the task sent for #226.
sent_body() {
	jq -r '.body' "$BATS_TEST_TMPDIR/patch-226.json"
}

@test "writes the versions of an action from the comments of its pins" {
	run main

	[ "$status" -eq 0 ]
	[[ "$output" = *"Added the versions branch=mise/upgrade-actions pull=226"* ]] || false
	run sent_body
	[[ "$output" = *"| jdx/mise-action | v5.7.0 (c722c74) | v5.7.1 (a5ec3d5) | \`.github/workflows/ci.yml\` |"* ]] || false
}

@test "leaves a row whose pins have no comment" {
	run main

	run sent_body
	[[ "$output" = *"| someone/plain | $plain_old | $plain_new | \`.github/workflows/ci.yml\` |"* ]] || false
}

@test "keeps the rest of the body byte for byte, the marker and the last newline included" {
	run main

	[ "$(jq -r '.body' "$BATS_TEST_TMPDIR/patch-226.json" | sed '3d')" = "$(sed '3d' <<<"$body")" ]
	[ "$(jq -r '.body | endswith("<!-- mise upgrade --pr -->\n")' "$BATS_TEST_TMPDIR/patch-226.json")" = true ]
}

@test "changes nothing on a second run" {
	run main
	jq --slurpfile sent "$BATS_TEST_TMPDIR/patch-226.json" '.[0].body = $sent[0].body' "$answers/pulls.json" >"$answers/pulls.tmp"
	mv "$answers/pulls.tmp" "$answers/pulls.json"
	rm "$BATS_TEST_TMPDIR/patch-226.json"

	run main

	[ "$status" -eq 0 ]
	[[ "$output" = *"No versions to add branch=mise/upgrade-actions"* ]] || false
	[ ! -e "$BATS_TEST_TMPDIR/patch-226.json" ]
}

@test "leaves a table of tools, which has versions already" {
	pull 214 mise/upgrade-tools $'| Tool | From | To | Release notes |\n| --- | --- | --- | --- |\n| hk | 2.18.0 | 2.19.0 | [2.19.0](https://example.invalid) |\n\n<!-- mise upgrade --pr -->\n'

	run main

	[ "$status" -eq 0 ]
	[[ "$output" = *"No versions to add branch=mise/upgrade-tools"* ]] || false
	run ! grep -q PATCH "$BATS_TEST_TMPDIR/gh.calls"
}

@test "changes nothing in a dry run" {
	usage_dry_run=true run main

	[ "$status" -eq 0 ]
	[[ "$output" = *"Would write the body branch=mise/upgrade-actions"* ]] || false
	[[ "$output" = *"| jdx/mise-action | v5.7.0 (c722c74) | v5.7.1 (a5ec3d5) |"* ]] || false
	run ! grep -q PATCH "$BATS_TEST_TMPDIR/gh.calls"
}

@test "fails when it cannot list the pull requests" {
	echo 'not json' >"$answers/pulls.json"

	run main

	[ "$status" -ne 0 ]
	[[ "$output" = *"could not list the pull requests repo=kludgeworks/viewer"* ]] || false
}
