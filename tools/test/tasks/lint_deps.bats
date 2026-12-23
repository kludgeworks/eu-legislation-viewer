#!/usr/bin/env bats
# SPDX-License-Identifier: MIT

load test_helper
bats_require_minimum_version 1.5.0

setup() {
	make_repo
	write "tools/build/maven_install.json" '{"version":"3","artifacts":{"com.example:demo":{"version":"1.2.3"}}}'
	write "tools/build/pmd_maven_install.json" '{"version":"3","artifacts":{"net.sourceforge.pmd:pmd-java":{"version":"7.20.0"}}}'
	write "tools/build/osv-scanner.toml" '[[IgnoredVulns]]
id = "GHSA-1111-1111-1111"
effectiveUntil = 2027-03-22
reason = "fixture"
'
}

lint_deps() {
	run env REPO_ROOT="$repo" "$project/tools/tasks/lint/deps.bash" "$@"
}

# An osv-scanner that copies the files of its -L flags to $BATS_TEST_TMPDIR/sboms.
stub_sbom_scan() {
	stub osv-scanner 'mkdir -p "'"$BATS_TEST_TMPDIR"'/sboms" && previous=""
for arg in "$@"; do
	[[ $previous != -L ]] || cp "$arg" "'"$BATS_TEST_TMPDIR"'/sboms/"
	previous=$arg
done
echo "No issues found"'
}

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

@test "gives osv-scanner the two Maven locks as CycloneDX SBOMs" {
	stub_taplo '{}'
	stub_sbom_scan

	lint_deps

	[ "$status" -eq 0 ]
	[ "$(grep -A1 -xF -- -L "$BATS_TEST_TMPDIR/osv-scanner.args" | grep -vxF -- -L | xargs -n1 basename | tr '\n' ' ')" = "maven_install.cdx.json pmd_maven_install.cdx.json " ]
	jq -e '.bomFormat == "CycloneDX" and .components[0].purl == "pkg:maven/com.example/demo@1.2.3"' "$BATS_TEST_TMPDIR/sboms/maven_install.cdx.json"
	jq -e '.components[0].purl == "pkg:maven/net.sourceforge.pmd/pmd-java@7.20.0"' "$BATS_TEST_TMPDIR/sboms/pmd_maven_install.cdx.json"
}

@test "takes the group and the name of an artifact from the first two parts of its key" {
	stub_taplo '{}'
	stub_sbom_scan
	write "tools/build/maven_install.json" '{"version":"3","artifacts":{"com.example:deps:pom":{"version":"2.0"}}}'

	lint_deps

	[ "$status" -eq 0 ]
	jq -e '.components == [{"type":"library","group":"com.example","name":"deps","version":"2.0","purl":"pkg:maven/com.example/deps@2.0"}]' "$BATS_TEST_TMPDIR/sboms/maven_install.cdx.json"
}

@test "fails with its path when the PMD lock is missing" {
	stub_taplo '{}'
	stub_sbom_scan
	rm "$repo/tools/build/pmd_maven_install.json"

	lint_deps

	[ "$status" -eq 1 ]
	[[ "$output" = *"Maven lockfile not found path=tools/build/pmd_maven_install.json"* ]] || false
	[ ! -e "$BATS_TEST_TMPDIR/osv-scanner.args" ]
}

@test "--exemptions-only passes on an advisory and runs no table scan" {
	stub_taplo '{"IgnoredVulns":[{"id":"GHSA-1111-1111-1111","effectiveUntil":"2027-03-22"}]}'
	stub osv-scanner 'if [[ "$*" != *"--format json"* ]]; then
	touch "'"$BATS_TEST_TMPDIR"'/table-scan"
	exit 1
fi
echo "{\"results\":[{\"packages\":[{\"vulnerabilities\":[{\"id\":\"GHSA-1111-1111-1111\"},{\"id\":\"GHSA-2222-2222-2222\"}]}]}]}"
exit 1'

	lint_deps --exemptions-only

	[ "$status" -eq 0 ]
	[ ! -e "$BATS_TEST_TMPDIR/table-scan" ]
	grep -qxF -- "-L" "$BATS_TEST_TMPDIR/osv-scanner.args"
}

@test "--exemptions-only fails on an exemption without an expiry date" {
	stub_taplo '{"IgnoredVulns":[{"id":"GHSA-1111-1111-1111"}]}'
	stub osv-scanner 'echo "{\"results\":[{\"packages\":[{\"vulnerabilities\":[{\"id\":\"GHSA-1111-1111-1111\"}]}]}]}"
exit 1'

	lint_deps --exemptions-only

	[ "$status" -eq 1 ]
	[[ "$output" = *"each exemption needs effectiveUntil ids=GHSA-1111-1111-1111"* ]] || false
}

@test "--exemptions-only fails on an unused exemption" {
	stub_taplo '{"IgnoredVulns":[{"id":"GHSA-0000-0000-0000","effectiveUntil":"2027-03-22"}]}'
	stub osv-scanner 'echo "{\"results\":[]}"'

	lint_deps --exemptions-only

	[ "$status" -eq 1 ]
	[[ "$output" = *"Outdated exemptions"*"ids=GHSA-0000-0000-0000"* ]] || false
}

@test "--exemptions-only keeps an error of osv-scanner" {
	stub_taplo '{"IgnoredVulns":[{"id":"GHSA-1111-1111-1111","effectiveUntil":"2027-03-22"}]}'
	stub osv-scanner 'echo "bad flag" >&2; exit 2'

	lint_deps --exemptions-only

	[ "$status" -ne 0 ]
	[[ "$output" = *"OSV-Scanner JSON scan failed exit_code=2"* ]] || false
}

@test "scans without parent ignore files and skips the folders that git of the tree ignores" {
	stub_taplo '{"IgnoredVulns":[{"id":"GHSA-1111-1111-1111","effectiveUntil":"2027-03-22"}]}'
	stub osv-scanner 'if [[ "$*" == *"--format json"* ]]; then
	echo "{\"results\":[{\"packages\":[{\"vulnerabilities\":[{\"id\":\"GHSA-1111-1111-1111\"}]}]}]}"
	exit 1
fi
echo "No issues found"'
	write ".gitignore" 'out/
'
	write "out/package-lock.json" '{}'
	write "viewer/package-lock.json" '{}'

	lint_deps

	[ "$status" -eq 0 ]
	grep -qxF -- "--no-ignore" "$BATS_TEST_TMPDIR/osv-scanner.args"
	grep -A1 -xF -- "--x-exclude" "$BATS_TEST_TMPDIR/osv-scanner.args" | grep -qxF "out/"
	[ "$(grep -cxF -- "--x-exclude" "$BATS_TEST_TMPDIR/osv-scanner.args")" -eq 1 ]
}
