#!/usr/bin/env bash
# SPDX-License-Identifier: MIT
# Runs the apply hook for real (network, some minutes): mise deps upgrade bazel in a throwaway copy of
# the project, with the plugin bazel-deps-real-apply, whose plan is test/testdata/fixed_plan.lua.
# Case 1 moves two Maven pins; case 2 breaks Bazel and expects no change. Needs MISE_BIN.
set -euo pipefail
plugin_src=$(cd "$(dirname "$0")/.." && pwd -P)
real=$(git -C "$plugin_src" rev-parse --show-toplevel)
files=(MODULE.bazel MODULE.bazel.lock tools/build/maven_install.json tools/build/pmd_maven_install.json)
name=bazel-deps-real-apply

mode() { stat -f %Lp "$1" 2>/dev/null || stat -c %a "$1"; }
# The sha256 and the mode of each of the four files below $1.
record() { for f in "${files[@]}"; do echo "$(shasum -a 256 <"$1/$f" | cut -d' ' -f1) $(mode "$1/$f") $f"; done; }
fail() {
	echo "real_apply: FAIL: $*" >&2; exit 1
}
# The working tree of $1 (tracked, and untracked not ignored) copied into $2.
copy_tree() {
	git -C "$1" ls-files -c -o --exclude-standard -z |
		(cd "$1" && while IFS= read -r -d '' f; do [[ -e $f || -L $f ]] && printf '%s\0' "$f"; done) |
		(cd "$1" && tar -c --null -T - -f -) | tar -x -f - -C "$2"
}

real_before="$(git -C "$real" status --porcelain)
$(record "$real")"
tmp=$(mktemp -d "${TMPDIR:-/tmp}/real-apply.XXXXXX")
finish() {
	status=$?
	"$MISE_BIN" plugins uninstall "$name" >/dev/null 2>&1 || true
	rm -rf "$tmp"
	real_after="$(git -C "$real" status --porcelain)
$(record "$real")"
	diff <(echo "$real_before") <(echo "$real_after") >&2 || { echo "real_apply: FAIL: the real checkout changed" >&2 && status=1; }
	exit "$status"
}
trap finish EXIT

T=$tmp/project P=$tmp/plugin
mkdir "$T" "$P"
copy_tree "$real" "$T"
config=$(awk '/^\[deps\.bazel\.upgrade\]/ { skip = 1; next } skip && (/^$/ || /^\[/) { skip = 0 } !skip' "$T/mise.toml")
printf '%s\n\n[deps.bazel.upgrade]\nfiles = [%s]\nplugin = "%s"\n' "$config" \
	"$(printf '"%s", ' "${files[@]}" | sed 's/, $//')" "$name" >"$T/mise.toml"
export MISE_TRUSTED_CONFIG_PATHS=$T
selected=$(cd "$T" && "$MISE_BIN" config get deps.bazel.upgrade.plugin)
[[ $selected == "$name" ]] || fail "the copy selects plugin '$selected'"
git -C "$T" init -q && git -C "$T" add -A
git -C "$T" -c commit.gpgSign=false -c core.hooksPath=/dev/null -c user.name=real-apply \
	-c user.email=real-apply@localhost commit -q -m baseline
baseline=$(record "$T")

cp -R "$plugin_src/." "$P"
cp "$plugin_src/test/testdata/fixed_plan.lua" "$P/lib/plan.lua"
"$MISE_BIN" plugins link --force "$name" "$P"

# Two older real releases of each pin; the one that is not the current pin.
older() { if grep -q "\"$1:$2\"" "$T/MODULE.bazel"; then echo "$3"; else echo "$2"; fi; }
nullaway=$(older com.uber.nullaway:nullaway 0.14.3 0.14.2)
saxon12=$(grep -o '"net.sf.saxon:Saxon-HE:12[^"]*"' "$T/MODULE.bazel" | tr -d '"' | cut -d: -f3)
saxon=$(older net.sf.saxon:Saxon-HE 12.9 12.8)
saxon13_line=$(grep '"net.sf.saxon:Saxon-HE:13' "$T/MODULE.bazel")
export FIXED_PLAN="com.uber.nullaway:nullaway=$nullaway net.sf.saxon:Saxon-HE@$saxon12=$saxon"
export TMPDIR=$tmp
upgrade() { (cd "$T" && "$MISE_BIN" deps upgrade bazel --minimum-release-age 0s); }
leftovers() { find "$tmp" -maxdepth 1 -name 'repin-*' | grep . && fail "repin left $1" || true; }

echo "real_apply: case 1, $FIXED_PLAN" >&2
upgrade || fail "case 1: mise exited with $?"
grep -q "\"com.uber.nullaway:nullaway:$nullaway\"" "$T/MODULE.bazel" || fail "nullaway is not $nullaway"
grep -q "\"net.sf.saxon:Saxon-HE:$saxon\"" "$T/MODULE.bazel" || fail "Saxon 12 is not $saxon"
[[ $(grep '"net.sf.saxon:Saxon-HE:13' "$T/MODULE.bazel") == "$saxon13_line" ]] || fail "the Saxon 13 line changed"
for f in maven pmd_maven; do
	git -C "$T" diff --quiet -- "tools/build/${f}_install.json" && fail "${f}_install.json did not change"
done
# A lock file names a version as the resolved version, or as a request that a conflict overrode
# (PMD 7.30.0 asks for Saxon 12.10, so a lower Saxon 12 resolves to 12.10).
names() {
	[[ $(jq -r --arg a "$2" '.artifacts[$a].version' "$T/tools/build/$1") == "$3" ]] ||
		jq -e --arg c "$2:$3" '.conflict_resolution // {} | has($c)' "$T/tools/build/$1" >/dev/null ||
		fail "$1 does not name $2:$3"
}
names maven_install.json com.uber.nullaway:nullaway "$nullaway"
names pmd_maven_install.json net.sf.saxon:Saxon-HE "$saxon"
# Only the four files change. MODULE.bazel.lock keeps its bytes here: it does not record the maven
# extension, so only a change of a bazel_dep changes it.
changed=$(git -C "$T" status --porcelain | cut -c4- | sort | tr '\n' ' ')
[[ $changed =~ ^(MODULE.bazel\ )(MODULE.bazel.lock\ )?(tools/build/maven_install.json\ tools/build/pmd_maven_install.json\ )$ ]] ||
	fail "changed files: $changed"
echo "real_apply: modes before and after" >&2
paste -d' ' <(echo "$baseline" | cut -d' ' -f2) <(record "$T" | cut -d' ' -f2-) >&2
leftovers "after case 1"

echo "real_apply: case 2, a Bazel version that does not exist" >&2
git -C "$T" reset --hard -q HEAD
echo "0.0.0-none" >"$T/.bazelversion"
if upgrade; then fail "case 2: mise exited with 0"; fi
[[ $(record "$T") == "$baseline" ]] || fail "case 2 changed the four files"
leftovers "after case 2"
echo "real_apply: ok" >&2
