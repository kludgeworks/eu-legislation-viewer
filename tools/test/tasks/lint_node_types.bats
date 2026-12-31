#!/usr/bin/env bats
# SPDX-License-Identifier: MIT

load test_helper
bats_require_minimum_version 1.5.0

setup() {
	make_repo
	toml 24.x
}

toml() {
	write mise.toml '[tools]
node = "24"

[upgrade_prs.groups.npm]
allowed_versions = { "@types/node" = "'"$1"'" }
'
}

types() {
	write viewer/package.json '{"devDependencies":{"@types/node":"'"$1"'"}}'
}

check() {
	run env REPO_ROOT="$repo" "$project/tools/tasks/lint/node-types.bash"
}

@test "passes when @types/node has the major of node" {
	types 24.19.5
	check
	[ "$status" -eq 0 ]
}

@test "fails when @types/node has another major" {
	types 26.6.12
	check
	[ "$status" -eq 1 ]
	[[ "$output" = *"@types/node must follow the major of node @types/node=26.6.12 node=24"* ]] || false
}

@test "fails when the cap of @types/node has another major" {
	types 24.19.5
	toml 26.x
	check
	[ "$status" -eq 1 ]
	[[ "$output" = *"must follow the major of node allowed_versions=26.x node=24"* ]] || false
}

@test "fails when mise.toml has no cap of @types/node" {
	types 24.19.5
	write mise.toml '[tools]
node = "24"
'
	check
	[ "$status" -eq 1 ]
	[[ "$output" = *"No allowed_versions for @types/node"* ]] || false
}
