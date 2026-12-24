#!/usr/bin/env bash
# SPDX-License-Identifier: MIT
# Bazel starts the test in the runfiles root, so LUA_PATH is relative.
set -euo pipefail
lua=$1 test=$2
export LUA_PATH="tools/mise-plugins/bazel-deps/lib/?.lua;;"
export HOME=$TEST_TMPDIR
exec "$lua" "$test"
