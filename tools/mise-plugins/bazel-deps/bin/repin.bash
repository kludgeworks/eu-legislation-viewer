#!/usr/bin/env bash
# SPDX-License-Identifier: MIT
# repin.bash ROOT WORK: pins the lock files of WORK in a disposable copy of ROOT, and never writes ROOT.
set -euo pipefail
root=$1 work=$2
pinned=(MODULE.bazel.lock tools/build/maven_install.json tools/build/pmd_maven_install.json)

copy="" base=""
cleanup() {
	if [[ -n $base ]]; then
		if [[ -n $copy ]]; then
			(cd "$copy" && bazel --output_base="$base" shutdown) >&2 2>/dev/null || true
		fi
		chmod -R u+w "$base" 2>/dev/null || true
		rm -rf "$base"
	fi
	[[ -z $copy ]] || rm -rf "$copy"
}
trap cleanup EXIT
copy=$(mktemp -d "${TMPDIR:-/tmp}/repin-tree.XXXXXX")
base=$(mktemp -d "${TMPDIR:-/tmp}/repin-base.XXXXXX")

# ls-files also lists deleted tracked files: copy only the files that exist.
git -C "$root" ls-files -c -o --exclude-standard -z |
	(cd "$root" && while IFS= read -r -d '' f; do if [[ -e $f || -L $f ]]; then printf '%s\0' "$f"; fi; done) |
	(cd "$root" && tar -c --null -T - -f -) | tar -x -f - -C "$copy"
for f in MODULE.bazel "${pinned[@]}"; do cp "$work/$f" "$copy/$f"; done

cd "$copy"
echo "repin: pinning Maven in $copy" >&2
REPIN=1 bazel --output_base="$base" run @maven//:pin >&2
REPIN=1 bazel --output_base="$base" run @pmd_maven//:pin >&2
bazel --output_base="$base" mod deps --lockfile_mode=update >&2
for f in "${pinned[@]}"; do cp "$copy/$f" "$work/$f"; done
echo "repin: done" >&2
