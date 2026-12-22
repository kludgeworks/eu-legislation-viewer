#!/usr/bin/env bash
# SPDX-License-Identifier: MIT
#MISE description="Run IntelliJ IDEA's inspections headless over the Bazel workspace"
#MISE quiet=true
#MISE lock=true
# Bash 3.2+ only: that includes the Bash shipped with supported macOS versions.
set -euo pipefail

ui_prefix=lint:idea
# shellcheck source=tools/lib/ui.bash
source "$(dirname "${BASH_SOURCE[0]}")/../../lib/ui.bash"

root=${REPO_ROOT:-$(cd "$(dirname "${BASH_SOURCE[0]}")/../../.." && pwd)}
state=${XDG_CACHE_HOME:-$HOME/.cache}/eu-law/idea
plugins=(org.jetbrains.bazel PythonCore Pythonid)
failure_messages=("Only one instance" "Already running" "Cannot configure project" "JDK is not configured"
	"Please, specify sdk" "Failed to load project")

usage() {
	cat <<'EOF'
Usage: mise run lint:idea -- [options]

Runs IntelliJ IDEA's inspections headless over this checkout, next to an open IDE. All IDE state is
in ${XDG_CACHE_HOME:-~/.cache}/eu-law/idea. A run syncs the Bazel workspace, which writes
.bazelbsp/ and the Bazel outputs. mise lets one run go at a time; a direct run of the script
skips that lock.

Options:
  --profile PATH       the inspection profile (default .idea/inspectionProfiles/Project_Default.xml)
  --dir DIR            inspect only this folder, relative to the root
  --changes            inspect only the uncommitted changes
  --fail-on LEVEL      error, warning, weak or none: the lowest severity that fails (default weak)
  --json               print the problems as one JSON array
  --keep               keep the raw report folder and print its path
  --timeout SECONDS    stop the IDE after this time, sync and inspection together (default 1800)
  --idea APP           the IDE app (default $IDEA_APP, else ~/Applications or /Applications)
  --license-file PATH  a product key file (default $IDEA_LICENSE_FILE, else the IDE's own idea.key)
  -v                   show the IDE's own output
  --help               print this text

Exit codes: 0 no problem at or above --fail-on; 1 such a problem; 2 usage or setup error;
3 the IDE, the sync or the inspection failed, or the run timed out.
EOF
}

# fail <exit code> <message> [<key> <value>]...
fail() {
	local code=$1
	shift
	log error "$@"
	exit "$code"
}

# The rank of a severity, 1 is the highest. --fail-on gives the largest rank that fails.
severity_rank() {
	case $1 in
	ERROR | error) echo 1 ;;
	WARNING | warning) echo 2 ;;
	"WEAK WARNING" | weak) echo 3 ;;
	none) echo 0 ;;
	*) echo 4 ;;
	esac
}

parse_options() {
	profile=$root/.idea/inspectionProfiles/Project_Default.xml dir="" changes=false fail_on=weak json=false
	keep=false timeout=1800 verbose=false license_file=${IDEA_LICENSE_FILE:-}
	app=${IDEA_APP:-}
	while (($#)); do
		case $1 in
		--profile | --dir | --fail-on | --timeout | --idea | --license-file)
			(($# >= 2)) || fail 2 "$1 needs a value"
			case $1 in
			--profile) profile=$2 ;;
			--dir) dir=$2 ;;
			--fail-on) fail_on=$2 ;;
			--timeout) timeout=$2 ;;
			--idea) app=$2 ;;
			--license-file) license_file=$2 ;;
			esac
			shift 2
			continue
			;;
		--changes) changes=true ;;
		--json) json=true ;;
		--keep) keep=true ;;
		-v) verbose=true ;;
		--help | -h)
			usage
			exit 0
			;;
		*) fail 2 "unknown option, see --help" option "$1" ;;
		esac
		shift
	done
	case $fail_on in
	error | warning | weak | none) ;;
	*) fail 2 "--fail-on takes error, warning, weak or none" value "$fail_on" ;;
	esac
	[[ $timeout =~ ^[1-9][0-9]*$ ]] || fail 2 "--timeout takes a number of seconds" value "$timeout"
	if [[ -z $app ]]; then
		app="$HOME/Applications/IntelliJ IDEA.app"
		[[ -d $app ]] || app="/Applications/IntelliJ IDEA.app"
	fi
}

# Merges the report files in $1 into one JSON array, sorted by path and line. It drops the problems
# in files outside the root, for example the Bazel output base; -v prints how many.
merge_reports() {
	local files=() file all
	for file in "$1"/*.json; do
		[[ -f $file && $file != *_aggregate.json ]] && files+=("$file")
	done
	if ((${#files[@]} == 0)); then
		echo '[]'
		return
	fi
	all=$(jq -s '
		def text: gsub("</?[A-Za-z][A-Za-z0-9]*(\\s[^<>]*)?/?>"; "") | gsub(" ?#loc"; "")
			| gsub("&lt;"; "<") | gsub("&gt;"; ">") | gsub("&quot;"; "\"") | gsub("&#39;|&apos;"; "'\''")
			| gsub("&nbsp;|&#160;"; " ") | gsub("&amp;"; "&");
		[.[] | select(type == "object" and (.problems | type) == "array") | .problems[] | objects
			| {path: (.file // "" | sub("^file://\\$PROJECT_DIR\\$/"; "") | sub("^file://"; "")),
				line: .line, severity: .problem_class.severity, inspection: .problem_class.id,
				description: (.description // "" | text),
				outside: ((.file // "") != "" and (.file | startswith("file://$PROJECT_DIR$/") | not))}]
		| sort_by(.path, (.line // 0))' "${files[@]}")
	if ${verbose:-false}; then
		info "dropped the problems outside the root" count "$(jq '[.[] | select(.outside)] | length' <<<"$all")"
	fi
	jq '[.[] | select(.outside | not) | del(.outside)]' <<<"$all"
}

# Prints the problems in $1 (a JSON array) as lines: path:line: SEVERITY: description [Id].
format_problems() {
	jq -r '.[] | "\(.path)\(if .line then ":\(.line)" else "" end): \(.severity): \(.description) [\(.inspection)]"' "$1"
}

# The exit code for the problems in $1 under --fail-on.
exit_code_for() {
	local limit worst
	limit=$(severity_rank "$fail_on")
	worst=$(jq -r '[.[].severity] | unique | .[]' "$1" | while IFS= read -r severity; do
		severity_rank "$severity"
	done | sort -n | head -1)
	if [[ -n $worst ]] && ((worst <= limit)); then echo 1; else echo 0; fi
}

summarise() {
	local counts
	counts=$(jq -r 'group_by(.severity) | map("\(.[0].severity | gsub(" "; "_"))=\(length)") | join(" ")' "$1")
	info "problems: $(jq length "$1")${counts:+ $counts}"
}

ide_value() {
	jq -r "$1" "$app/Contents/Resources/product-info.json"
}

prepare_state() {
	mkdir -p "$state/config" "$state/log" "$state/plugins"
	rm -rf "$state/system"
	cat >"$state/lint.bazelproject" <<EOF
import $root/.bazelproject

dot_idea_directory_location: .bazelbsp/lint-idea
EOF
	cat >"$state/idea.properties" <<EOF
idea.config.path=$state/config
idea.system.path=$state/system
idea.log.path=$state/log
idea.plugins.path=$state/plugins
bazel.project.view.file.path=$state/lint.bazelproject
bazel.build.project.on.sync=true
bazel.enable.log=true
EOF
	export IDEA_PROPERTIES=$state/idea.properties
}

install_plugins() {
	local build
	build=$(ide_value '"\(.productCode)-\(.buildNumber)"')
	[[ -f $state/ide-build && $(cat "$state/ide-build") == "$build" ]] && return
	info "installing the IDE plugins" build "$build"
	rm -rf "$state/plugins" "$state/ide-build"
	mkdir -p "$state/plugins"
	if ! "$app/Contents/MacOS/idea" installPlugins "${plugins[@]}" >>"$run_log" 2>&1; then
		tail -20 "$run_log" >&2
		fail 2 "the plugin install failed" plugins "${plugins[*]}"
	fi
	echo "$build" >"$state/ide-build"
}

# Copies the product key into the isolated config. The EXIT trap deletes the copy.
copy_license() {
	local key=$license_file
	if [[ -n $key ]]; then
		[[ -r $key && -f $key ]] || fail 2 "cannot read the licence file" path "$key"
	else
		key="$ide_config/idea.key"
		if [[ ! -r $key ]]; then
			warn "no licence key found, so the run has none; give one with --license-file"
			return
		fi
	fi
	key_copied=true
	(umask 077 && cp "$key" "$state/config/idea.key")
	chmod 600 "$state/config/idea.key"
}

# Refuses a checkout that the user's IDE has open: a run would share its Bazel output base.
refuse_open_checkout() {
	local recent=$ide_config/options/recentProjects.xml key
	[[ -f $recent ]] && pgrep -x idea >/dev/null 2>&1 || return 0
	while IFS= read -r key; do
		key=${key//\$USER_HOME\$/$HOME}
		key=${key%/MODULE.bazel}
		key=${key%/.bazelproject}
		if [[ -d $key && $key -ef $root ]]; then
			fail 2 "the IDE has this checkout open; run lint:idea in a worktree" root "$root"
		fi
	done < <(perl -0ne 'while (/<entry key="([^"]*)">\s*<value>\s*<RecentProjectMetaInfo[^>]*opened="true"/g) { print "$1\n" }' "$recent")
}

# run_step <name> <command>...: runs the command in the root with the mise PATH until the deadline.
# A failure ends the run with exit 3 and the last lines of the output.
run_step() {
	local name=$1 left status=0 message
	shift
	left=$((deadline - $(date +%s)))
	((left > 0)) || fail 3 "the run timed out before the $name" timeout "$timeout"
	echo "== $name: $*" >>"$run_log"
	if $verbose; then
		(cd "$root" && PATH=$mise_path perl -e 'alarm shift; exec @ARGV' "$left" "$@") 2>&1 | tee -a "$run_log" >&2 || status=$?
	else
		(cd "$root" && PATH=$mise_path perl -e 'alarm shift; exec @ARGV' "$left" "$@") >>"$run_log" 2>&1 || status=$?
	fi
	# 142 is 128 plus SIGALRM: the alarm stopped the IDE
	((status == 142)) && step_failed "the $name timed out" timeout "$timeout"
	((status == 0)) || step_failed "the $name failed" exit_code "$status"
	for message in "${failure_messages[@]}"; do
		if grep -qF "$message" "$run_log"; then step_failed "the $name failed" message "$message"; fi
	done
}

step_failed() {
	tail -20 "$run_log" >&2
	fail 3 "$@"
}

# Fails when a build of this run's sync has a non-zero exit code, or when no build completed. The
# log holds all runs, so only the part after $bazel_log_start counts. The buildfiles query exits 3
# also when it is healthy.
check_bazel_log() {
	local log=$state/log/bazel-logs/bazel.log results failed
	[[ -f $log ]] || fail 3 "the sync ran no Bazel build" log "$log"
	results=$(tail -c "+$((bazel_log_start + 1))" "$log" | sed $'s/\x1b\\[[0-9;]*[A-Za-z]//g' | awk '
		/\/bazel [a-z_-]+ / { for (i = 1; i <= NF; i++) if ($i ~ /\/bazel$/) { command = $(i + 1); break } }
		/^exit code: [0-9]+/ && (command == "build" || command == "test") { print command " exit " $3 }')
	failed=$(grep -v ' exit 0$' <<<"$results" || true)
	if [[ -n $failed ]]; then
		tail -c "+$((bazel_log_start + 1))" "$log" | sed $'s/\x1b\\[[0-9;]*[A-Za-z]//g' | grep -E '^(ERROR|exit code)' | tail -20 >&2
		fail 3 "the Bazel sync failed, see $log" builds "$(echo "$failed" | wc -l | tr -d ' ')"
	fi
	grep -qx 'build exit 0' <<<"$results" || fail 3 "the sync ran no Bazel build" log "$log"
}

# The tracked files in the scope of the run that match the pattern $1. With --changes, only the
# changed files that exist.
scope_files() {
	local where=${dir:-.} file
	if $changes; then
		{
			git -C "$root" diff --name-only --diff-filter=d HEAD -- "$where/$1"
			git -C "$root" ls-files --others --exclude-standard -- "$where/$1"
		} | sort -u | while IFS= read -r file; do
			if [[ -f $root/$file ]]; then echo "$file"; fi
		done
	else
		git -C "$root" ls-files -- "$where/$1"
	fi
}

analysed() {
	grep -cE "^Analyzing code in .*\.$1( \[.*\])?\$" "$run_log" || true
}

check_languages() {
	if [[ -n $(scope_files '*.java') ]] && (($(analysed java) == 0)); then
		step_failed "the inspection analysed no Java file, so the sync loaded no source"
	fi
	local pair
	for pair in py:Python js:JavaScript; do
		if [[ -n $(scope_files "*.${pair%%:*}") ]] && (($(analysed "${pair%%:*}") == 0)); then
			warn "the inspection analysed no ${pair#*:} file in the scope"
		fi
	done
}

# The EXIT trap. It keeps the exit status of the run.
cleanup() {
	local status=$?
	if $key_copied; then rm -f "$state/config/idea.key"; fi
	if [[ -n ${lock_before+set} && $(shasum "$root/MODULE.bazel.lock" 2>/dev/null || true) != "$lock_before" ]]; then
		warn "the sync changed MODULE.bazel.lock; commit it as Bazel wrote it"
	fi
	if [[ -n ${work:-} ]]; then
		if $keep; then info "the raw report is kept" path "$work/out"; else rm -rf "$work"; fi
	fi
	exit "$status"
}

main() {
	parse_options "$@"
	[[ -x $app/Contents/bin/inspect.sh && -f $app/Contents/Resources/product-info.json ]] ||
		fail 2 "no IDE app, give one with --idea" app "$app"
	[[ -f $profile ]] || fail 2 "no inspection profile" path "$profile"
	if [[ -n $dir && ! -d $root/$dir ]]; then fail 2 "no such folder in the root" dir "$dir"; fi
	mise_path=$(cd "$root" && mise env --json | jq -r .PATH) || fail 2 "mise cannot give the environment"
	(cd "$root" && PATH=$mise_path mise which bazel >/dev/null 2>&1) || fail 2 "mise has no bazel for this checkout"
	ide_config="$HOME/Library/Application Support/JetBrains/$(ide_value .dataDirectoryName)"
	refuse_open_checkout
	if [[ -n $license_file && $license_file -ef $state/config/idea.key ]]; then
		fail 2 "the licence file is the copy that the run deletes; give the original key" path "$license_file"
	fi

	key_copied=false
	work=$(mktemp -d)
	run_log=$work/output.log
	trap cleanup EXIT
	deadline=$(($(date +%s) + timeout))
	prepare_state
	# A copy that an interrupted run left must not give the IDE an old key.
	rm -f "$state/config/idea.key"
	install_plugins
	copy_license
	local args
	lock_before=$(shasum "$root/MODULE.bazel.lock" 2>/dev/null || true)
	bazel_log_start=0
	if [[ -f $state/log/bazel-logs/bazel.log ]]; then bazel_log_start=$(wc -c <"$state/log/bazel-logs/bazel.log"); fi

	info "syncing the Bazel workspace"
	run_step warmup "$app/Contents/MacOS/idea" warmup "--project-dir=$root/MODULE.bazel"
	check_bazel_log
	# Some inspections read their options from the project profile, not from -profilePath.
	rm -rf "$root/.bazelbsp/lint-idea/inspectionProfiles"
	mkdir -p "$root/.bazelbsp/lint-idea"
	cp -R "$root/.idea/inspectionProfiles" "$root/.bazelbsp/lint-idea/"
	args=("$root/MODULE.bazel" "$profile" "$work/out" -format json -v2 -profilePath "$profile")
	if [[ -n $dir ]]; then args+=(-d "$root/$dir"); fi
	if $changes; then args+=(-changes); fi
	info "inspecting"
	run_step inspection "$app/Contents/bin/inspect.sh" "${args[@]}"
	check_bazel_log
	[[ -d $work/out ]] || step_failed "the inspection wrote no report"
	check_languages

	merge_reports "$work/out" >"$work/problems.json"
	if $json; then jq . "$work/problems.json"; else format_problems "$work/problems.json"; fi
	summarise "$work/problems.json"
	exit "$(exit_code_for "$work/problems.json")"
}

if [[ ${BASH_SOURCE[0]} == "$0" ]]; then
	main "$@"
fi
