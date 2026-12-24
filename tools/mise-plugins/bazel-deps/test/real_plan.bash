#!/usr/bin/env bash
# SPDX-License-Identifier: MIT
# Runs the plan hook for real (network), in throwaway copies of the project: case 1 with real release
# dates, case 2 the upgrade groups on the plan of test/testdata/fixed_plan.lua. Needs MISE_BIN.
set -euo pipefail
plugin_src=$(cd "$(dirname "$0")/.." && pwd -P)
real=$(git -C "$plugin_src" rev-parse --show-toplevel)
origin=$(git -C "$real" remote get-url origin)
name=bazel-deps-real-plan
saxon=12.8 # older than the 12.x pin, with later 12.x releases older than 3 days
export HK=0 MISE_GLOBAL_CONFIG_FILE=/nonexistent
fail() { echo "real_plan: FAIL: $*" >&2 && exit 1; }
tmp=$(mktemp -d "${TMPDIR:-/tmp}/real-plan.XXXXXX")
trap '"$MISE_BIN" plugins uninstall "$name" >/dev/null 2>&1; rm -rf "$tmp"' EXIT

# A copy of the working tree of the project (tracked, and untracked not ignored) in $1, with git.
copy() {
	mkdir "$1"
	git -C "$real" ls-files -c -o --exclude-standard -z |
		(cd "$real" && while IFS= read -r -d '' f; do [[ -e $f || -L $f ]] && printf '%s\0' "$f"; done) |
		(cd "$real" && tar -c --null -T - -f -) | tar -x -f - -C "$1"
	git -C "$1" init -q && git -C "$1" remote add origin "$origin"
}
commit() {
	git -C "$1" add -A
	git -C "$1" -c commit.gpgSign=false -c core.hooksPath=/dev/null -c user.name=real-plan \
		-c user.email=real-plan@localhost commit -q -m baseline
}

A=$tmp/dates && copy "$A"
perl -pi -e "s/\"net.sf.saxon:Saxon-HE:12[^\"]*\"/\"net.sf.saxon:Saxon-HE:$saxon\"/" "$A/MODULE.bazel"
commit "$A" && export MISE_TRUSTED_CONFIG_PATHS=$A
plan() { (cd "$A" && "$MISE_BIN" deps upgrade bazel --dry-run --json --minimum-release-age "$1" | tee /dev/stderr) || fail "$1: mise exited with $?"; }

echo "real_plan: case 1, the real hook, Saxon 12 at $saxon, release age 3d" >&2
rows=$(plan 3d)
s="net.sf.saxon:Saxon-HE@$saxon"
echo "$rows" | jq -e --arg s "$s" 'any(.[]; .name == $s and (.to | startswith("12.")))' >/dev/null || fail "no 12.x row for $s"
echo "$rows" | jq -e --arg s "$s" 'any(.[]; .name == $s and (.to | startswith("13."))) | not' >/dev/null || fail "a 13.x row for $s"
echo "$rows" | jq -e 'any(.[]; .name | startswith("com.github.luben:zstd-jni")) | not' >/dev/null || fail "a row for zstd-jni"
echo "$rows" | jq -e 'all(.[]; .path == "MODULE.bazel" and .from != .to)' >/dev/null || fail "a row with another path or from == to"
[[ $(plan 36500d | jq -c .) == "[]" ]] || fail "36500d gives rows"
plan 0s | jq -e --arg s "$s" 'any(.[]; .name == $s)' >/dev/null || fail "0s gives no row for $s"

B=$tmp/groups && copy "$B"
cp "$plugin_src/test/testdata/fixed_plan.lua" "$B/tools/mise-plugins/bazel-deps/lib/plan.lua"
config=$(awk '/^\[upgrade_prs\.groups\.(maven|bazel)\]/ { skip = 1; next } skip && (/^$/ || /^\[/) { skip = 0 } !skip' "$B/mise.toml" |
	sed "s/^plugin = \"bazel-deps\"\$/plugin = \"$name\"/")
group() { printf '\n[upgrade_prs.groups.%s]\nbazel = ["%s"]\nminimum_release_age = "0s"\nbreaking = "separate"\n' "$1" "$2"; }
{ echo "$config" && group maven '*:*' && group bazel '*'; } >"$B/mise.toml"
commit "$B" && export MISE_TRUSTED_CONFIG_PATHS=$B
"$MISE_BIN" plugins link --force "$name" "$B/tools/mise-plugins/bazel-deps"
saxon12=$(grep -o '"net.sf.saxon:Saxon-HE:12[^"]*"' "$B/MODULE.bazel" | tr -d '"' | cut -d: -f3)
export FIXED_PLAN="com.uber.nullaway:nullaway=0.14.3 net.sf.saxon:Saxon-HE@$saxon12=12.9 rules_java=9.8.0 rules_shell=0.8.0!"
echo "real_plan: case 2, the groups, $FIXED_PLAN" >&2
entries=$(cd "$B" && "$MISE_BIN" upgrade --pr --dry-run --json) || fail "case 2: mise exited with $?"
echo "$entries" | jq -c '.[] | select(.group == "maven" or .group == "bazel")' >&2
# The branch of group $1 without the suffix of a breaking change, and the names in it.
own() { echo "$entries" | jq -r --arg g "$1" '[.[] | select(.group == $g) | .branch | select(contains("--") | not)][0]'; }
names() { echo "$entries" | jq -c --arg b "$(own "$1")" '[.[] | select(.branch == $b) | .packages[].name] | sort'; }
[[ $(names maven) == "[\"com.uber.nullaway:nullaway\",\"net.sf.saxon:Saxon-HE@$saxon12\"]" ]] || fail "group maven: $(names maven)"
[[ $(names bazel) == '["rules_java"]' ]] || fail "group bazel: $(names bazel)"
echo "$entries" | jq -e --arg b "$(own bazel)--bazel/" 'any(.[]; (.branch | startswith($b)) and ([.packages[].name] == ["rules_shell"]))' >/dev/null ||
	fail "rules_shell is not alone in a breaking entry of group bazel"
echo "$entries" | jq -e '[.[].packages[] | select(.provider == "bazel") | .name] | length == (unique | length)' >/dev/null ||
	fail "a name is in two entries"
echo "real_plan: ok" >&2
