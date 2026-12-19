#!/usr/bin/env bats
# SPDX-License-Identifier: MIT

load test_helper
bats_require_minimum_version 1.5.0

setup() {
	make_repo
	write "tools/build/maven_install.json" '{"artifacts":{"com.example:demo":{"version":"1.2.3"}}}'
	write "tools/build/osv-scanner.toml" '[[IgnoredVulns]]
id = "GHSA-1111-1111-1111"
reason = "fixture"
'
}

lint_deps() {
	run env REPO_ROOT="$repo" "$project/tools/tasks/lint/deps.bash"
}

stub_taplo() {
	local payload=$1
	stub taplo "cat <<'JSON'
$payload
JSON"
}

@test "passes when every exemption matches a detected id or alias in JSON" {
	stub_taplo '{"IgnoredVulns":[{"id":"GHSA-1111-1111-1111"},{"id":"CVE-2026-2222"}]}'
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
	stub_taplo '{"IgnoredVulns":[{"id":"GHSA-0000-0000-0000"},{"id":"GHSA-1111-1111-1111"}]}'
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
	stub_taplo '{"IgnoredVulns":[{"id":"GHSA-0000-0000-0000"}]}'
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
	stub_taplo '{"IgnoredVulns":[{"id":"GHSA-1111-1111-1111"}]}'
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
