#!/usr/bin/env bash
# SPDX-License-Identifier: MIT
#MISE description="Apply the fixes of Error Prone's checks and of Refaster's rules, or list the open findings"
#MISE quiet=true
#USAGE include file="$MISE_CONFIG_ROOT/tools/tasks/fix/errorprone.usage.kdl"
# Bazel's JavaBuilder reports Error Prone's findings but ignores its patch mode. So the checks' fixes
# run javac again outside Bazel (tools/build/epfix.py), and Refaster's run Error Prone as a javac
# plugin in a build. Bash 3.2+ only: that includes the Bash shipped with supported macOS versions.
set -euo pipefail

ui_prefix=fix:errorprone
# shellcheck source=tools/lib/ui.bash
source "$(dirname "${BASH_SOURCE[0]}")/../../lib/ui.bash"
here=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)
root=$(cd "$here/../../.." && pwd)
cd "$root"
eval "checks=(${usage_check:-})"
eval "paths=(${usage_path:-})"
refaster=${usage_refaster:-false}
if ((${#checks[@]} == 0)) && [[ $refaster != true ]]; then
	# shellcheck disable=SC2207 # the names are single words
	checks=($(sed -n '/^ERROR_PRONE_CHECKS = \[/,/^]/s/^ *"\([A-Za-z0-9]*\)",$/\1/p' tools/build/BUILD.bazel))
fi
((${#paths[@]} == 0)) || { paths=("${paths[@]#"$root"/}") && paths=("${paths[@]#./}"); }
# error_prone_core for Refaster's javac plugin: keep it equal to the Error Prone version that
# MODULE.bazel pins beside Picnic's artifacts (the one in rules_java's JavaBuilder)
ep_core_version=2.50.0
unit=$(date +%s)
work=$(mktemp -d)
restore() { [[ ! -f $work/backup.tar ]] || tar -xf "$work/backup.tar" -C "$root"; }
trap 'restore; rm -rf "$work"' EXIT
trap 'exit 130' INT

java_files() { git ls-files -co --exclude-standard -- ${paths[@]+"${paths[@]}"} | grep '\.java$' || true; }
snapshot() { java_files >"$work/list" && paste -d ' ' <(git hash-object --stdin-paths <"$work/list") "$work/list"; }
targets() {
	if ((${#paths[@]} == 0)); then echo //... && return; fi
	local files
	files=$(java_files | tr '\n' ' ')
	[[ -n $files ]] || return 0
	echo "kind(rule, rdeps(//..., set($files), 1))" >"$work/query"
	bazel query --keep_going --noshow_progress --ui_event_filters=-info,-debug,-warning --query_file="$work/query" || (($? == 3))
}
targets=$(targets)
[[ -n $targets ]] || die "no Java target under ${paths[*]}"

# in_bazel <log> <command> <arg>...: Bazel's status, its output in the log; Bazel exits 8 on Ctrl-C
in_bazel() {
	local log=$1 status=0
	shift
	bazel "$@" >"$log" 2>&1 || status=$?
	((status != 8)) || exit 130
	return "$status"
}

# findings <findings.py option>...: build with the selected checks at WARN, then read the log. A
# command-line -Xep comes before the strict package configuration's, and its -Werror makes a warning
# fail: so the build uses an edited copy of that configuration.
findings() {
	local check levels='' status=0
	for check in ${checks[@]+"${checks[@]}"}; do levels+="        \"-Xep:$check:WARN\","$'\n'; done
	[[ $refaster != true ]] || levels+='        "-Xep:Refaster:WARN",'$'\n'
	info "Building with the checks at WARN, to collect the findings"
	tar -cf "$work/backup.tar" tools/build/BUILD.bazel
	LEVELS=$levels perl -0pi -e 's/^ *"-Werror",\n//m && s/^( *"-XepOpt:Refaster:NamePattern=.*\n)/$1$ENV{LEVELS}/m or die' \
		tools/build/BUILD.bazel || die "the strict package configuration has changed: edit findings()"
	# shellcheck disable=SC2086 # one target a word
	in_bazel "$work/build.log" build --keep_going "--javacopt=-XepOpt:Unit=$unit-$1" $targets || status=$?
	restore && rm "$work/backup.tar"
	if ((status != 0)); then
		grep -E '\.java:[0-9]+: error: |^ERROR: ' "$work/build.log" >&2 || true
		log error "The build failed, not on a finding of the selected checks" status "$status"
		exit 2
	fi
	local args=(--format "${usage_format:-text}" "${@:2}") path
	for check in ${checks[@]+"${checks[@]}"}; do args+=(--check "$check"); done
	for path in ${paths[@]+"${paths[@]}"}; do args+=(--path "$path"); done
	[[ $refaster != true ]] || args+=(--refaster)
	[[ -z ${usage_output:-} ]] || args+=(--output "$usage_output")
	python3 -I "$here/findings.py" "$work/build.log" "${args[@]}"
}

if [[ ${usage_list:-false} == true ]]; then
	findings list
	exit
fi

before=$(snapshot)
if ((${#checks[@]} > 0)); then
	findings checks --epfix "$work/epfix.txt" >/dev/null || true
	bazel aquery --noshow_progress --ui_event_filters=-info,-debug,-warning --output=jsonproto "mnemonic(Javac, $(paste -sd '+' - <<<"$targets"))" >"$work/aq.json"
	for check in "${checks[@]}"; do
		! grep -q "^$check " "$work/epfix.txt" || python3 -I tools/build/epfix.py "$check" "$work/epfix.txt" "$work/aq.json" >&2 ||
			warn "javac failed" check "$check"
	done
fi
if [[ $refaster == true ]]; then
	tar -cf "$work/backup.tar" MODULE.bazel MODULE.bazel.lock tools/build/BUILD.bazel tools/build/*maven_install.json
	V=$ep_core_version perl -pi -e '$_ .= qq(        "com.google.errorprone:error_prone_core:$ENV{V}",\n) if /refaster-runner:/' MODULE.bazel
	printf '\njava_plugin(\n    name = "errorprone_javac_plugin",\n    deps = ["@maven//:com_google_errorprone_error_prone_core"],\n)\n' >>tools/build/BUILD.bazel
	mise run pin >"$work/pin.log" 2>&1 || die "mise run pin failed" log "$(tail -5 "$work/pin.log")"
	pattern=$(sed -n 's/^ *"-XepOpt:Refaster:NamePattern=\(.*\)",$/\1/p' tools/build/BUILD.bazel)
	excluded='(.*/)?(external|_javac)/.*'
	((${#paths[@]} == 0)) || excluded="(?!(?:.*/)?(?:$(printf '%s|' "${paths[@]%/}" | sed 's/\./[.]/g; s/|$//'))).*"
	plugin="-Xplugin:ErrorProne -XepDisableAllChecks -XepExcludedPaths:$excluded -Xep:Refaster:WARN"
	plugin+=" -XepOpt:Refaster:NamePattern=$pattern -XepOpt:Unit=$unit -XepPatchChecks:Refaster -XepPatchLocation:IN_PLACE"
	# one job, as two jobs that compile one source at one time corrupt it; no disk cache, as a cached
	# action writes no fix; passes until none writes a fix, as a fix can open a finding
	for pass in 1 2 3 4 5; do
		# shellcheck disable=SC2086 # one target a word
		in_bazel "$work/refaster.log" build --keep_going --jobs=1 --disk_cache= \
			--plugin=//tools/build:errorprone_javac_plugin "--javacopt='$plugin'" $targets || true
		fixed=$(grep -c 'Refactoring changes were successfully applied' "$work/refaster.log" || true)
		info "Refaster pass" pass "$pass" files "$fixed"
		((fixed > 0)) || break
	done
	((fixed == 0)) || warn "Refaster still wrote fixes in its last pass: run the task again" passes "$pass"
	restore && rm "$work/backup.tar"
fi
changed=$(comm -13 <(echo "$before" | sort) <(snapshot | sort) | cut -d ' ' -f 2-)
if [[ -n $changed ]]; then
	echo "$changed" | tr '\n' '\0' | xargs -0 mise exec -- google-java-format -i
	info "Changed files"
	echo "$changed" >&2
fi
findings open
