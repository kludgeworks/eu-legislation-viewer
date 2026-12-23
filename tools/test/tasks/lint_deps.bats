#!/usr/bin/env bats
# SPDX-License-Identifier: MIT

load test_helper
bats_require_minimum_version 1.5.0

setup() {
	make_repo
	write "tools/build/maven_install.json" '{"artifacts":{"com.example:demo":{"version":"1.2.3"}}}'
	write "tools/build/osv-scanner.toml" '[[IgnoredVulns]]
id = "GHSA-1111-1111-1111"
effectiveUntil = 2027-03-22
reason = "fixture"
'
}

lint_deps() {
	run env REPO_ROOT="$repo" "$project/tools/tasks/lint/deps.bash" "$@"
}

# An osv-scanner whose JSON scan (the one with --output-file) writes $1 there, with @REPO@ and
# @POM@ replaced by the scanned tree and the Maven pom, and exits $2.
stub_json_scan() {
	stub osv-scanner 'out="" pom="" previous=""
for arg in "$@"; do
	case $previous in
	--output-file) out=$arg ;;
	-L) pom=$arg ;;
	esac
	previous=$arg
done
if [[ -n "$out" ]]; then
	payload='"'$1'"'
	payload=${payload//@REPO@/$PWD}
	printf "%s" "${payload//@POM@/$pom}" >"$out"
	exit '"$2"'
fi
echo "{\"results\":[{\"packages\":[{\"vulnerabilities\":[{\"id\":\"GHSA-1111-1111-1111\"}]}]}]}"'
}

findings='{"results":[{"source":{"path":"@REPO@/pnpm-lock.yaml","type":"lockfile"},"packages":[{"package":{"name":"a"},"vulnerabilities":[{"id":"GHSA-1111-1111-1111"},{"id":"GHSA-2222-2222-2222"}]}]},{"source":{"path":"@POM@","type":"lockfile"},"packages":[{"package":{"name":"b"},"vulnerabilities":[{"id":"GHSA-2222-2222-2222"}]},{"package":{"name":"c"},"vulnerabilities":[]}]}]}'

stub_taplo() {
	local payload=$1
	stub taplo "cat <<'JSON'
$payload
JSON"
}

@test "passes when every exemption matches a detected id or alias in JSON" {
	stub_taplo '{"IgnoredVulns":[{"id":"GHSA-1111-1111-1111","effectiveUntil":"2027-03-22"},{"id":"CVE-2026-2222","effectiveUntil":"2027-03-22"}]}'
	stub osv-scanner 'if [[ "$*" == *"--format json"* ]]; then
	cat <<'"'"'JSON'"'"'
{"results":[{"packages":[{"vulnerabilities":[{"id":"GHSA-1111-1111-1111","aliases":["CVE-2026-2222"]}]}]}]}
JSON
	exit 1
fi
echo "No issues found"'

	lint_deps

	[ "$status" -eq 0 ]
	[[ "$output" = *"No issues found"* ]] || false
}

@test "passes without running the JSON scan when no exemptions exist" {
	stub_taplo '{}'
	stub osv-scanner 'if [[ "$*" == *"--format json"* ]]; then
	echo "unexpected json scan" >&2
	exit 99
fi
echo "No issues found"'

	lint_deps

	[ "$status" -eq 0 ]
	[[ "$output" = *"No issues found"* ]] || false
}

@test "fails when an exemption is absent from structured JSON results" {
	stub_taplo '{"IgnoredVulns":[{"id":"GHSA-0000-0000-0000","effectiveUntil":"2027-03-22"},{"id":"GHSA-1111-1111-1111","effectiveUntil":"2027-03-22"}]}'
	stub osv-scanner 'if [[ "$*" == *"--format json"* ]]; then
	cat <<'"'"'JSON'"'"'
{"results":[{"packages":[{"vulnerabilities":[{"id":"GHSA-1111-1111-1111","aliases":[]}]}]}]}
JSON
	exit 1
fi
echo "No issues found"'

	lint_deps

	[ "$status" -eq 1 ]
	[[ "$output" = *"Outdated exemptions in tools/build/osv-scanner.toml; remove them ids=GHSA-0000-0000-0000"* ]] || false
}

@test "preserves exact non-zero osv-scanner exit codes such as 127" {
	stub_taplo '{"IgnoredVulns":[{"id":"GHSA-0000-0000-0000"}]}'
	stub osv-scanner 'echo "osv-scanner unavailable" >&2; exit 127'

	run -127 env REPO_ROOT="$repo" "$project/tools/tasks/lint/deps.bash"

	[ "$status" -eq 127 ]
	[[ "$output" = *"osv-scanner unavailable"* ]] || false
}

@test "keeps failure and still reports outdated exemptions when osv-scanner exits 1" {
	stub_taplo '{"IgnoredVulns":[{"id":"GHSA-0000-0000-0000","effectiveUntil":"2027-03-22"}]}'
	stub osv-scanner 'if [[ "$*" == *"--format json"* ]]; then
	echo "{\"results\":[]}"
	exit 0
fi
echo "1 vulnerability found"
exit 1'

	lint_deps

	[ "$status" -eq 1 ]
	[[ "$output" = *"1 vulnerability found"* ]] || false
	[[ "$output" = *"Outdated exemptions in tools/build/osv-scanner.toml; remove them ids=GHSA-0000-0000-0000"* ]] || false
}

@test "fails loudly when the JSON scan errors or changes schema" {
	stub_taplo '{"IgnoredVulns":[{"id":"GHSA-1111-1111-1111","effectiveUntil":"2027-03-22"}]}'
	stub osv-scanner 'if [[ "$*" == *"--format json"* ]]; then
	echo "{\"unexpected\":[]}"
	exit 0
fi
echo "No issues found"'

	lint_deps

	[ "$status" -ne 0 ]
	[[ "$output" = *"Unexpected OSV-Scanner JSON output format"* ]] || false

	stub osv-scanner 'if [[ "$*" == *"--format json"* ]]; then
	echo "bad flag" >&2
	exit 2
fi
echo "No issues found"'

	lint_deps

	[ "$status" -ne 0 ]
	[[ "$output" = *"OSV-Scanner JSON scan failed exit_code=2"* ]] || false
}

@test "fails on an exemption without an expiry date and names it" {
	stub_taplo '{"IgnoredVulns":[{"id":"GHSA-1111-1111-1111"},{"id":"GHSA-3333-3333-3333","effectiveUntil":"2027-03-22"}]}'
	stub osv-scanner 'if [[ "$*" == *"--format json"* ]]; then
	echo "{\"results\":[{\"packages\":[{\"vulnerabilities\":[{\"id\":\"GHSA-1111-1111-1111\",\"aliases\":[\"GHSA-3333-3333-3333\"]}]}]}]}"
	exit 1
fi
echo "No issues found"'

	lint_deps

	[ "$status" -eq 1 ]
	[[ "$output" = *"each exemption needs effectiveUntil ids=GHSA-1111-1111-1111"* ]] || false
	[[ "$output" != *"Outdated exemptions"* ]] || false
}

@test "writes a valid scan for a clean tree" {
	stub_taplo '{}'
	stub_json_scan '{"results":[]}' 0

	lint_deps --json "$BATS_TEST_TMPDIR/scan.json"

	[ "$status" -eq 0 ]
	jq -e '.results == []' "$BATS_TEST_TMPDIR/scan.json"
	[[ "$output" = *"0 advisories in 0 packages"* ]] || false
}

@test "writes the scan with findings, exits 0, and makes its paths comparable" {
	stub_taplo '{"IgnoredVulns":[{"id":"GHSA-1111-1111-1111","effectiveUntil":"2027-03-22"}]}'
	stub_json_scan "$findings" 1

	lint_deps --json "$BATS_TEST_TMPDIR/scan.json"

	[ "$status" -eq 0 ]
	[ "$(jq -c '[.results[].source.path]' "$BATS_TEST_TMPDIR/scan.json")" = '["pnpm-lock.yaml","tools/build/maven_install.json"]' ]
	[[ "$output" = *"2 advisories in 2 packages"* ]] || false
	[ -z "$(find "$BATS_TEST_TMPDIR" -maxdepth 1 -name '.osv-scan.*')" ]
}

@test "makes the folder of the scan file, relative to the caller's directory" {
	stub_taplo '{}'
	stub_json_scan '{"results":[]}' 0
	mkdir -p "$BATS_TEST_TMPDIR/caller"

	run env REPO_ROOT="$repo" MISE_ORIGINAL_CWD="$BATS_TEST_TMPDIR/caller" "$project/tools/tasks/lint/deps.bash" --json out/scan.json

	[ "$status" -eq 0 ]
	[ -f "$BATS_TEST_TMPDIR/caller/out/scan.json" ]
}

@test "leaves no scan file when osv-scanner fails, also where an older one was" {
	stub_taplo '{}'
	stub_json_scan '{"results":[' 127
	echo '{"results":[]}' >"$BATS_TEST_TMPDIR/scan.json"

	run -127 env REPO_ROOT="$repo" "$project/tools/tasks/lint/deps.bash" --json "$BATS_TEST_TMPDIR/scan.json"

	[ ! -e "$BATS_TEST_TMPDIR/scan.json" ]
	[[ "$output" = *"OSV-Scanner scan failed exit_code=127"* ]] || false
}

@test "leaves no scan file when the output is not the expected JSON" {
	stub_taplo '{}'
	stub_json_scan '{"unexpected":[]}' 0

	lint_deps --json "$BATS_TEST_TMPDIR/scan.json"

	[ "$status" -eq 1 ]
	[ ! -e "$BATS_TEST_TMPDIR/scan.json" ]
	[[ "$output" = *"Unexpected OSV-Scanner JSON output format"* ]] || false
}

@test "keeps the scan file when an exemption is unused" {
	stub_taplo '{"IgnoredVulns":[{"id":"GHSA-0000-0000-0000","effectiveUntil":"2027-03-22"}]}'
	stub_json_scan '{"results":[]}' 0

	lint_deps --json "$BATS_TEST_TMPDIR/scan.json"

	[ "$status" -eq 1 ]
	[ -f "$BATS_TEST_TMPDIR/scan.json" ]
	[[ "$output" = *"Outdated exemptions"*"ids=GHSA-0000-0000-0000"* ]] || false
}

@test "gives the config of --config to osv-scanner" {
	stub_taplo '{}'
	stub_json_scan '{"results":[]}' 0
	write "other/osv.toml" ''

	lint_deps --json "$BATS_TEST_TMPDIR/scan.json" --config "$repo/other/osv.toml"

	[ "$status" -eq 0 ]
	grep -qxF -- "$repo/other/osv.toml" "$BATS_TEST_TMPDIR/osv-scanner.args"
}

@test "skips both exemption checks with --no-exemption-check" {
	stub_taplo '{"IgnoredVulns":[{"id":"GHSA-0000-0000-0000"}]}'
	stub_json_scan '{"results":[]}' 0

	lint_deps --json "$BATS_TEST_TMPDIR/scan.json" --no-exemption-check

	[ "$status" -eq 0 ]
	[ -f "$BATS_TEST_TMPDIR/scan.json" ]
	[[ "$output" != *"Outdated exemptions"* ]] || false
	[[ "$output" != *"effectiveUntil"* ]] || false
}

@test "scans without parent ignore files and skips the folders that git of the tree ignores" {
	stub_taplo '{"IgnoredVulns":[{"id":"GHSA-1111-1111-1111","effectiveUntil":"2027-03-22"}]}'
	stub_json_scan '{"results":[]}' 0
	write ".gitignore" 'out/
'
	write "out/package-lock.json" '{}'
	write "viewer/package-lock.json" '{}'

	lint_deps --json "$BATS_TEST_TMPDIR/scan.json"

	[ "$status" -eq 0 ]
	grep -qxF -- "--no-ignore" "$BATS_TEST_TMPDIR/osv-scanner.args"
	grep -A1 -xF -- "--x-exclude" "$BATS_TEST_TMPDIR/osv-scanner.args" | grep -qxF "out/"
	[ "$(grep -cxF -- "--x-exclude" "$BATS_TEST_TMPDIR/osv-scanner.args")" -eq 1 ]
}
