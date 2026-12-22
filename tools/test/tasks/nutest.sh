#!/usr/bin/env bash
# SPDX-License-Identifier: MIT
# Runs a nutest suite on copies of its declared files, in the layout of the repository, so that
# the suite cannot read the source tree. Arguments: nu, nutest's mod.nu, then the suite and the
# files that it uses, as paths in the runfiles.
set -euo pipefail
nu=$1 nutest=$2 suite=$3
shift 2
root=$TEST_TMPDIR/root
for file in "$@"; do
	mkdir -p "$root/$(dirname "$file")"
	cp -L "$file" "$root/$file"
done
export HOME=$TEST_TMPDIR
exec "$nu" --no-config-file --commands "use $nutest run-tests; run-tests --path '$root/$suite' --fail --display terminal --report {type: junit, path: '$XML_OUTPUT_FILE'}"
