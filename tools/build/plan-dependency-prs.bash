#!/usr/bin/env bash
# SPDX-License-Identifier: MIT
#MISE description="List open update PRs and write the planned GitHub Actions job matrix to GITHUB_OUTPUT"
set -euo pipefail

branches=$(gh api --paginate --slurp "repos/$GITHUB_REPOSITORY/pulls?base=main&state=open&per_page=100" |
	jq -c '[.[][] | select(.head.repo.full_name == .base.repo.full_name) | .head.ref]')

# The scan of this checkout gives the advisories that an update fixes.
scan_checkout() {
	local lock status=0
	for lock in tools/build/maven_install tools/build/pmd_maven_install; do
		if [[ ! -f "$lock.json" ]]; then
			echo "Maven lock not found: $lock.json" >&2
			return 1
		fi
		jq -f tools/tasks/lint/maven-sbom.jq "$lock.json" >"$lock.cdx.json" || return
	done
	osv-scanner scan source --format json --config tools/build/osv-scanner.toml --no-resolve --recursive . >"$1" || status=$?
	# osv-scanner exits with 1 when it finds an advisory.
	((status <= 1)) || return "$status"
}

scan_dir=$(mktemp -d)
trap 'rm -rf "$scan_dir"' EXIT
planner=(python3 tools/build/upgrade_dependencies.py plan "$branches")
if scan_checkout "$scan_dir/scan.json"; then
	planner+=(--scan "$scan_dir/scan.json")
else
	echo "The scan of the checkout failed (exit $?): no update is marked as a security fix" >&2
fi
matrix=$("${planner[@]}")
printf 'matrix=%s\n' "$matrix" >>"$GITHUB_OUTPUT"
