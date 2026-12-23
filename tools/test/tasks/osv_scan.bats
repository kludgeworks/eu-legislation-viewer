#!/usr/bin/env bats
# SPDX-License-Identifier: MIT

load test_helper
bats_require_minimum_version 1.5.0

setup() {
	make_repo
	write viewer/pnpm-lock.yaml "lockfileVersion: '9.0'"
	write .mise/locks/tool/uv.lock "version = 1"
	commit
	write tools/build/maven_install.cdx.json "{}"
	root=$(cd "$repo" && pwd -P)
	stub taplo "echo '{}'"
}

# An osv-scanner that writes its scan, with these sources, to --output-file and exits with $1.
stub_scan() {
	local code=$1 results="" path
	shift
	for path in "$@"; do
		results+="${results:+,}{\"source\":{\"path\":\"$root/$path\"},\"packages\":[{},{}]}"
	done
	printf '{"results":[%s]}' "$results" >"$BATS_TEST_TMPDIR/scan.json"
	stub osv-scanner 'for arg in "$@"; do [[ $arg != --output-file=* ]] || cp "'"$BATS_TEST_TMPDIR"'/scan.json" "${arg#--output-file=}"; done; exit '"$code"
}

osv_scan() {
	run "$project/tools/build/osv-scan.bash" --output "$BATS_TEST_TMPDIR/out.json" \
		--config osv-scanner.toml "$@" "$repo"
}

all_sources=(viewer/pnpm-lock.yaml .mise/locks/tool/uv.lock tools/build/maven_install.cdx.json)

@test "passes on a full scan with no advisories" {
	stub_scan 0 "${all_sources[@]}"
	osv_scan
	[ "$status" -eq 0 ]
	[[ "$output" = *"Scan completed sources=3 packages=6 exit_code=0"* ]] || false
}

@test "passes on a full scan with advisories" {
	stub_scan 1 "${all_sources[@]}"
	osv_scan
	[ "$status" -eq 0 ]
	[[ "$output" = *"sources=3 packages=6 exit_code=1"* ]] || false
}

@test "fails when osv-scanner exits 127" {
	stub_scan 127 "${all_sources[@]}"
	osv_scan
	[ "$status" -eq 1 ]
	[[ "$output" = *"did not complete the scan exit_code=127"* ]] || false
}

@test "fails and names an expected source that the scan did not read" {
	stub_scan 1 viewer/pnpm-lock.yaml tools/build/maven_install.cdx.json
	osv_scan
	[ "$status" -eq 1 ]
	[[ "$output" = *"did not read an expected source path=.mise/locks/tool/uv.lock"* ]] || false
}

@test "fails on a scan that is not JSON" {
	stub osv-scanner 'for arg in "$@"; do [[ $arg != --output-file=* ]] || echo "not json" >"${arg#--output-file=}"; done'
	osv_scan
	[ "$status" -eq 1 ]
	[[ "$output" = *"not JSON with a results array"* ]] || false
}

@test "does not expect a source of an ecosystem that the config ignores" {
	stub taplo "echo '{\"PackageOverrides\":[{\"ecosystem\":\"npm\",\"ignore\":true},{\"ecosystem\":\"PyPI\",\"name\":\"a\",\"ignore\":true}]}'"
	stub_scan 0 .mise/locks/tool/uv.lock tools/build/maven_install.cdx.json
	osv_scan
	[ "$status" -eq 0 ]
	[[ "$output" = *"sources=2"* ]] || false
}

@test "expects a source of an ecosystem that the config ignores only for a version" {
	stub taplo "echo '{\"PackageOverrides\":[{\"ecosystem\":\"npm\",\"version\":\"1.0.0\",\"ignore\":true}]}'"
	stub_scan 0 .mise/locks/tool/uv.lock tools/build/maven_install.cdx.json
	osv_scan
	[ "$status" -eq 1 ]
	[[ "$output" = *"did not read an expected source path=viewer/pnpm-lock.yaml"* ]] || false
}

@test "fails when the scan does not read a required file that git ignores" {
	write .gitignore "*.cdx.json"
	stub_scan 0 viewer/pnpm-lock.yaml .mise/locks/tool/uv.lock
	osv_scan --require tools/build/maven_install.cdx.json
	[ "$status" -eq 1 ]
	[[ "$output" = *"did not read a required file path=tools/build/maven_install.cdx.json"* ]] || false
}

@test "adds a required file that only the explicit scan reads" {
	write .gitignore "*.cdx.json"
	stub_scan 0 viewer/pnpm-lock.yaml .mise/locks/tool/uv.lock
	mv "$BATS_TEST_TMPDIR/scan.json" "$BATS_TEST_TMPDIR/recursive.json"
	stub_scan 1 tools/build/maven_install.cdx.json
	stub osv-scanner 'scan=scan.json; [[ " $* " != *" --recursive "* ]] || scan=recursive.json
for arg in "$@"; do [[ $arg != --output-file=* ]] || cp "'"$BATS_TEST_TMPDIR"'/$scan" "${arg#--output-file=}"; done'
	osv_scan --require tools/build/maven_install.cdx.json
	[ "$status" -eq 0 ]
	[[ "$output" = *"sources=3 packages=6"* ]] || false
}

@test "fails when a required file is missing on disk" {
	stub_scan 0 "${all_sources[@]}"
	osv_scan --require tools/build/pmd_maven_install.cdx.json
	[ "$status" -eq 1 ]
	[[ "$output" = *"required file is missing path=tools/build/pmd_maven_install.cdx.json"* ]] || false
}
