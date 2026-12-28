#!/usr/bin/env bats
# SPDX-License-Identifier: MIT

load test_helper
bats_require_minimum_version 1.5.0

setup() {
	make_repo
	write mise.toml '[tools]
node = "24"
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
