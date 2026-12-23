#!/usr/bin/env bash
# SPDX-License-Identifier: MIT
#MISE description="Time the comparison of one large act, three runs, optionally against another commit"
#MISE quiet=true
#USAGE flag "--against <commit>" help="Time this commit too, in a temporary worktree, and print the ratio"
#USAGE flag "--max-ratio <ratio>" help="Exit 1 if the ratio (this commit / the other) is more than this"
# Bash 3.2+ only: that includes the Bash shipped with supported macOS versions.
set -euo pipefail

ui_prefix=perf:comparison-timing
# shellcheck source=tools/lib/ui.bash
source "$(dirname "${BASH_SOURCE[0]}")/../../lib/ui.bash"

root=${REPO_ROOT:-$(cd "$(dirname "$0")/../../.." && pwd)}
cd "$root"

runs=3
against=${usage_against:-}
max_ratio=${usage_max_ratio:-}

if [[ -n "$max_ratio" && -z "$against" ]]; then
	die "--max-ratio needs --against"
fi

# median <n>... prints the median of the numbers (the mean of the middle two for an even count).
median() {
	printf '%s\n' "$@" | sort -n | awk '{ v[NR] = $1 } END { print (NR % 2) ? v[(NR + 1) / 2] : (v[NR / 2] + v[NR / 2 + 1]) / 2 }'
}

# measure <dir> <name> runs the timing 3 times in <dir>, prints its lines, and sets last_median.
measure() {
	local dir=$1 name=$2 i out line values=()
	for ((i = 1; i <= runs; i++)); do
		out=$(cd "$dir" && bazel test //viewer:comparison-timing --test_output=all --cache_test_results=no 2>&1) ||
			{
				printf '%s\n' "$out" >&2
				die "The timing run failed" run "$i" commit "$(git -C "$dir" rev-parse --short HEAD)"
			}
		line=$(printf '%s\n' "$out" | grep -o 'comparison-timing median_ms=[0-9]*' | tail -n 1 || true)
		if [[ -z "$line" ]]; then
			printf '%s\n' "$out" >&2
			die "No median line in the output" run "$i"
		fi
		values+=("${line##*=}")
	done
	echo "$name commit=$(git -C "$dir" rev-parse --short HEAD) medians_ms=${values[*]} median_of_medians_ms=$(median "${values[@]}")"
	echo "$name load=$(uptime | sed 's/.*load averages*: //')"
	last_median=$(median "${values[@]}")
}

measure "$root" this
median_this=$last_median

if [[ -z "$against" ]]; then
	exit 0
fi

tmp_dir=$(mktemp -d)
worktree="$tmp_dir/other"
cleanup() {
	if [[ -d "$worktree" ]]; then
		(cd "$worktree" && bazel shutdown >/dev/null 2>&1) || true
		git -C "$root" worktree remove --force "$worktree" || true
	fi
	rm -rf "$tmp_dir"
}
trap cleanup EXIT

git worktree add --detach "$worktree" "$against" >/dev/null 2>&1 || die "Cannot make a worktree" commit "$against"
measure "$worktree" other
median_other=$last_median

ratio=$(awk -v a="$median_this" -v b="$median_other" 'BEGIN { if (b == 0) print "inf"; else printf "%.3f", a / b }')
echo "median_this_ms=$median_this median_other_ms=$median_other ratio=$ratio"

if [[ -n "$max_ratio" ]]; then
	if awk -v a="$median_this" -v b="$median_other" -v m="$max_ratio" 'BEGIN { exit !(b == 0 || a > m * b) }'; then
		die "The ratio is more than the maximum" ratio "$ratio" max "$max_ratio"
	fi
fi
