#!/usr/bin/env bash
# SPDX-License-Identifier: MIT
# Runs a Lua test of the plugin with the plugin's lib/ on the module path. Arguments: the Lua
# interpreter and the test file, as paths in the runfiles. Bazel starts it in the runfiles root.
set -euo pipefail
lua=$1 test=$2
export LUA_PATH="tools/mise-plugins/bazel-deps/lib/?.lua;;"
export HOME=$TEST_TMPDIR
exec "$lua" "$test"
