#!/usr/bin/env bats
# SPDX-License-Identifier: MIT

load test_helper
bats_require_minimum_version 1.5.0

# The fake IDE app, mise and bazel are in idea_stubs/. No test starts the IDE, Bazel or the network.

setup() {
	make_repo
	write "MODULE.bazel" ""
	write ".idea/inspectionProfiles/Project_Default.xml" "<profile/>"
	write "viewer/src/main/java/a/First.java" "class First {}"
	commit
	stubs=$project/tools/test/tasks/idea_stubs
	app=$BATS_TEST_TMPDIR/IDEA.app
	cp -R "$stubs/IDEA.app" "$app"
	cp -R "$stubs/bin" "$BATS_TEST_TMPDIR/stubbin"
	export HOME=$BATS_TEST_TMPDIR/home
	export XDG_CACHE_HOME=$BATS_TEST_TMPDIR/cache
	state=$XDG_CACHE_HOME/eu-law/idea
	mkdir -p "$HOME"
	export REPO_ROOT=$repo
	export IDEA_STUB_RECORD=$BATS_TEST_TMPDIR/record
	export PATH="$BATS_TEST_TMPDIR/stubbin:$PATH"
	unset IDEA_APP IDEA_LICENSE_FILE MISE_STUB_WHICH_EXIT IDEA_STUB_EXPECTED_KEY IDEA_STUB_WARMUP_LOCK
	unset IDEA_STUB_REPORTS IDEA_STUB_ANALYSED IDEA_STUB_NO_REPORT IDEA_STUB_BAZEL_LOG
	unset IDEA_STUB_WARMUP_OUTPUT IDEA_STUB_WARMUP_SLEEP IDEA_STUB_WARMUP_EXIT
	unset IDEA_STUB_INSPECT_OUTPUT IDEA_STUB_INSPECT_SLEEP IDEA_STUB_INSPECT_EXIT
	unset IDEA_STUB_INSTALLPLUGINS_OUTPUT IDEA_STUB_INSTALLPLUGINS_SLEEP IDEA_STUB_INSTALLPLUGINS_EXIT
}

# Runs the task with the stub IDE. Standard output is $output, standard error is $stderr.
lint_idea() {
	run --separate-stderr "$project/tools/tasks/lint/idea.bash" --idea "$app" "$@"
}

# A report folder from the stubs ($1 empty) or a folder of the test, for the stub inspector.
use_reports() {
	export IDEA_STUB_REPORTS=${1:-$stubs/reports}
}

# The folder that the stub inspector got for its output.
out_folder() {
	sed -n 3p "$IDEA_STUB_RECORD/inspect.args"
}

# One report file with the problems of one inspection, in the folder $1.
report() {
	local folder=$1 name=$2 file=$3 line=$4 severity=$5
	mkdir -p "$folder"
	printf '{"problems":[{"file":"%s","line":%s,"problem_class":{"id":"%s","severity":"%s"},"description":"d"}]}\n' \
		"$file" "$line" "$name" "$severity" >"$folder/$name.json"
}

only_warning() {
	report "$BATS_TEST_TMPDIR/warn" Warn 'file://$PROJECT_DIR$/viewer/src/main/java/a/First.java' 5 WARNING
	use_reports "$BATS_TEST_TMPDIR/warn"
}

@test "no IDE app at --idea exits 2" {
	run --separate-stderr "$project/tools/tasks/lint/idea.bash" --idea "$BATS_TEST_TMPDIR/none.app"
	[ "$status" -eq 2 ]
	[[ $stderr == *"no IDE app"* ]]
}

@test "a missing profile exits 2" {
	lint_idea --profile "$BATS_TEST_TMPDIR/none.xml"
	[ "$status" -eq 2 ]
	[[ $stderr == *"no inspection profile"* ]]
}

@test "mise without bazel exits 2" {
	export MISE_STUB_WHICH_EXIT=1
	lint_idea
	[ "$status" -eq 2 ]
	[[ $stderr == *"no bazel"* ]]
}

@test "idea.properties sets the four paths in the cache folder and the inspector gets it" {
	lint_idea
	[ "$status" -eq 0 ]
	for key in config system log plugins; do
		grep -qx "idea.$key.path=$state/${key}" "$state/idea.properties"
	done
	grep -qx "IDEA_PROPERTIES=$state/idea.properties" "$IDEA_STUB_RECORD/inspect.env"
	grep -qx "IDEA_PROPERTIES=$state/idea.properties" "$IDEA_STUB_RECORD/warmup.env"
}

@test "the first run installs the plugins and a second run with the same build does not" {
	lint_idea
	[ "$status" -eq 0 ]
	[ "$(cat "$IDEA_STUB_RECORD/installPlugins.args")" = "$(printf 'org.jetbrains.bazel\nPythonCore\nPythonid')" ]
	[ "$(cat "$state/ide-build")" = "IU-263.1.1" ]
	rm "$IDEA_STUB_RECORD/installPlugins.args"
	lint_idea
	[ "$status" -eq 0 ]
	[ ! -e "$IDEA_STUB_RECORD/installPlugins.args" ]
}

@test "a changed IDE build installs the plugins again" {
	lint_idea
	rm "$IDEA_STUB_RECORD/installPlugins.args"
	echo "IU-1.0" >"$state/ide-build"
	lint_idea
	[ "$status" -eq 0 ]
	[ -e "$IDEA_STUB_RECORD/installPlugins.args" ]
	[ "$(cat "$state/ide-build")" = "IU-263.1.1" ]
}

@test "a failed plugin install exits 2" {
	export IDEA_STUB_INSTALLPLUGINS_EXIT=1 IDEA_STUB_INSTALLPLUGINS_OUTPUT="install broke"
	lint_idea
	[ "$status" -eq 2 ]
	[[ $stderr == *"install broke"* ]] || false
	[[ $stderr == *"the plugin install failed"* ]]
	[ ! -e "$state/ide-build" ]
}

@test "--license-file gives the inspector config/idea.key with mode 600 and the copy is gone after the run" {
	printf 'SECRET-KEY-CONTENT\n' >"$BATS_TEST_TMPDIR/my.key"
	lint_idea --license-file "$BATS_TEST_TMPDIR/my.key"
	[ "$status" -eq 0 ]
	grep -qx "key_mode=600" "$IDEA_STUB_RECORD/inspect.env"
	[ ! -e "$state/config/idea.key" ]
	[[ $output$stderr != *SECRET-KEY-CONTENT* ]]
}

@test "the licence copy is gone after a failed run, and its contents are not printed" {
	printf 'SECRET-KEY-CONTENT\n' >"$BATS_TEST_TMPDIR/my.key"
	export IDEA_STUB_INSPECT_EXIT=1 IDEA_STUB_INSPECT_OUTPUT="inspection broke"
	lint_idea --license-file "$BATS_TEST_TMPDIR/my.key" -v
	[ "$status" -eq 3 ]
	grep -qx "key_mode=600" "$IDEA_STUB_RECORD/inspect.env"
	[ ! -e "$state/config/idea.key" ]
	[[ $output$stderr != *SECRET-KEY-CONTENT* ]]
}

@test "an unreadable licence file exits 2 and nothing is copied" {
	printf 'SECRET-KEY-CONTENT\n' >"$BATS_TEST_TMPDIR/my.key"
	chmod 000 "$BATS_TEST_TMPDIR/my.key"
	lint_idea --license-file "$BATS_TEST_TMPDIR/my.key"
	chmod 600 "$BATS_TEST_TMPDIR/my.key"
	[ "$status" -eq 2 ]
	[[ $stderr == *"cannot read the licence file"* ]] || false
	[ ! -e "$state/config/idea.key" ]
	[ ! -e "$IDEA_STUB_RECORD/inspect.args" ]
}

@test "--license-file wins over IDEA_LICENSE_FILE, which wins over the IDE's own key" {
	local ide_key="$HOME/Library/Application Support/JetBrains/IntelliJIdeaStub/idea.key"
	mkdir -p "$(dirname "$ide_key")"
	printf 'IDE-KEY\n' >"$ide_key"
	printf 'ENV-KEY\n' >"$BATS_TEST_TMPDIR/env.key"
	printf 'OPTION-KEY\n' >"$BATS_TEST_TMPDIR/option.key"
	export IDEA_LICENSE_FILE=$BATS_TEST_TMPDIR/env.key IDEA_STUB_EXPECTED_KEY=$BATS_TEST_TMPDIR/option.key
	lint_idea --license-file "$BATS_TEST_TMPDIR/option.key"
	[ "$status" -eq 0 ]
	grep -qx "key_match=yes" "$IDEA_STUB_RECORD/inspect.env"
	export IDEA_STUB_EXPECTED_KEY=$BATS_TEST_TMPDIR/env.key
	lint_idea
	[ "$status" -eq 0 ]
	grep -qx "key_match=yes" "$IDEA_STUB_RECORD/inspect.env"
	unset IDEA_LICENSE_FILE
	export IDEA_STUB_EXPECTED_KEY=$ide_key
	lint_idea
	[ "$status" -eq 0 ]
	grep -qx "key_match=yes" "$IDEA_STUB_RECORD/inspect.env"
	[[ $output$stderr != *-KEY* ]]
}

@test "a --license-file that is the run's own copy exits 2 and stays" {
	mkdir -p "$state/config"
	printf 'SECRET-KEY-CONTENT\n' >"$state/config/idea.key"
	lint_idea --license-file "$state/config/idea.key"
	[ "$status" -eq 2 ]
	[[ $stderr == *"the copy that the run deletes"* ]] || false
	[ -e "$state/config/idea.key" ]
	[ ! -e "$IDEA_STUB_RECORD/warmup.args" ]
}

@test "a copy that an earlier run left is gone before the IDE starts" {
	mkdir -p "$state/config"
	printf 'OLD-KEY\n' >"$state/config/idea.key"
	lint_idea
	[ "$status" -eq 0 ]
	grep -qx "key_mode=none" "$IDEA_STUB_RECORD/installPlugins.env"
	grep -qx "key_mode=none" "$IDEA_STUB_RECORD/warmup.env"
	[ ! -e "$state/config/idea.key" ]
}

@test "without --license-file no idea.key exists" {
	lint_idea
	[ "$status" -eq 0 ]
	grep -qx "key_mode=none" "$IDEA_STUB_RECORD/inspect.env"
	[ ! -e "$state/config/idea.key" ]
}

@test "the profile goes to -profilePath and the output is -format json into a new folder" {
	lint_idea --profile "$repo/.idea/inspectionProfiles/Project_Default.xml"
	[ "$status" -eq 0 ]
	args=$(cat "$IDEA_STUB_RECORD/inspect.args")
	[[ $args == *"-format"$'\n'"json"* ]] || false
	[[ $args == *"-profilePath"$'\n'"$repo/.idea/inspectionProfiles/Project_Default.xml"* ]] || false
	cmp "$repo/.idea/inspectionProfiles/Project_Default.xml" "$repo/.bazelbsp/lint-idea/inspectionProfiles/Project_Default.xml"
	[ "$(sed -n 1p "$IDEA_STUB_RECORD/inspect.args")" = "$repo/MODULE.bazel" ]
	[ ! -d "$(out_folder)" ]
	[[ $args != *"-changes"* && $args != *$'\n'"-d"$'\n'* ]]
}

@test "--dir and --changes pass -d and -changes" {
	mkdir -p "$repo/viewer"
	lint_idea --dir viewer --changes
	[ "$status" -eq 0 ]
	args=$(cat "$IDEA_STUB_RECORD/inspect.args")
	[[ $args == *$'\n'"-d"$'\n'"$repo/viewer"* ]] || false
	[[ $args == *$'\n'"-changes" ]]
}

@test "--changes with only a deleted Java file needs no analysed Java file" {
	rm "$repo/viewer/src/main/java/a/First.java"
	export IDEA_STUB_ANALYSED=""
	lint_idea --changes
	[ "$status" -eq 0 ]
}

@test "a checkout that the running IDE has open exits 2" {
	local folder="$HOME/Library/Application Support/JetBrains/IntelliJIdeaStub/options"
	mkdir -p "$folder"
	cat >"$folder/recentProjects.xml" <<XML
<application><component name="RecentProjectsManager"><option name="additionalInfo"><map>
<entry key="$repo/MODULE.bazel"><value><RecentProjectMetaInfo opened="true" /></value></entry>
</map></option></component></application>
XML
	stub pgrep "echo 4242"
	lint_idea
	[ "$status" -eq 2 ]
	[[ $stderr == *"the IDE has this checkout open"* ]] || false
	[ ! -e "$IDEA_STUB_RECORD/inspect.args" ]
	REPO_ROOT="$repo/." lint_idea
	[ "$status" -eq 2 ]
	[ ! -e "$IDEA_STUB_RECORD/warmup.args" ]
}

@test "a checkout listed as open runs when no IDE is running" {
	local folder="$HOME/Library/Application Support/JetBrains/IntelliJIdeaStub/options"
	mkdir -p "$folder"
	printf '<entry key="%s/MODULE.bazel"><value><RecentProjectMetaInfo opened="true" /></value></entry>\n' "$repo" \
		>"$folder/recentProjects.xml"
	stub pgrep "exit 1"
	lint_idea
	[ "$status" -eq 0 ]
}

@test "the report merges the files into lines sorted by path and line" {
	use_reports
	lint_idea --fail-on none
	[ "$status" -eq 0 ]
	expected=$(cat <<'TEXT'
tools/build/BUILD.bazel: TYPO: Typo: In word 'Bazle' [unused]
viewer/src/main/java/a/First.java:3: WEAK WARNING: Field 'x' is never used [unused]
viewer/src/main/java/a/First.java:12: ERROR: Condition x < 0 is always "false" [DataFlowIssue]
viewer/src/main/java/b/Second.java:30: WARNING: Method invocation equals will produce NullPointerException [DataFlowIssue]
TEXT
	)
	[ "$output" = "$expected" ]
	[[ $stderr == *"problems: 4"* ]]
}

@test "files without problems are skipped" {
	only_warning
	printf '{"count": 3}\n' >"$BATS_TEST_TMPDIR/warn/notes.json"
	printf '[1, 2]\n' >"$BATS_TEST_TMPDIR/warn/list.json"
	lint_idea --fail-on none
	[ "$status" -eq 0 ]
	[ "$output" = "viewer/src/main/java/a/First.java:5: WARNING: d [Warn]" ]
}

@test "a finding outside the project gives no line" {
	only_warning
	report "$BATS_TEST_TMPDIR/warn" Outside 'file:///elsewhere/external/lib/Other.java' 7 ERROR
	report "$BATS_TEST_TMPDIR/warn" Jar 'jar:///elsewhere/lib.jar!/A.class' 1 ERROR
	lint_idea --fail-on error
	[ "$status" -eq 0 ]
	[ "$output" = "viewer/src/main/java/a/First.java:5: WARNING: d [Warn]" ]
}

@test "--fail-on error with only warnings exits 0" {
	only_warning
	lint_idea --fail-on error
	[ "$status" -eq 0 ]
}

@test "--fail-on warning with a warning exits 1" {
	only_warning
	lint_idea --fail-on warning
	[ "$status" -eq 1 ]
}

@test "--fail-on none with an error exits 0" {
	use_reports
	lint_idea --fail-on none
	[ "$status" -eq 0 ]
}

@test "--fail-on weak fails on a weak warning and --fail-on error on an error" {
	report "$BATS_TEST_TMPDIR/weak" Weak 'file://$PROJECT_DIR$/viewer/src/main/java/a/First.java' 5 "WEAK WARNING"
	use_reports "$BATS_TEST_TMPDIR/weak"
	lint_idea --fail-on warning
	[ "$status" -eq 0 ]
	lint_idea --fail-on weak
	[ "$status" -eq 1 ]
	report "$BATS_TEST_TMPDIR/err" Err 'file://$PROJECT_DIR$/viewer/src/main/java/a/First.java' 5 ERROR
	use_reports "$BATS_TEST_TMPDIR/err"
	lint_idea
	[ "$status" -eq 1 ]
}

@test "the default --fail-on is weak: a weak warning exits 1 and an information exits 0" {
	report "$BATS_TEST_TMPDIR/weak" Weak 'file://$PROJECT_DIR$/viewer/src/main/java/a/First.java' 5 "WEAK WARNING"
	use_reports "$BATS_TEST_TMPDIR/weak"
	lint_idea
	[ "$status" -eq 1 ]
	report "$BATS_TEST_TMPDIR/info" Info 'file://$PROJECT_DIR$/viewer/src/main/java/a/First.java' 5 INFORMATION
	use_reports "$BATS_TEST_TMPDIR/info"
	lint_idea
	[ "$status" -eq 0 ]
}

@test "a bad option or a bad --fail-on value exits 2" {
	lint_idea --nonsense
	[ "$status" -eq 2 ]
	lint_idea --fail-on fatal
	[ "$status" -eq 2 ]
}

@test "each failure message in the output exits 3 and shows the last lines" {
	local message
	for message in "Only one instance of IDEA" "Already running" "Cannot configure project" \
		"JDK is not configured properly" "Please, specify sdk" "Failed to load project"; do
		export IDEA_STUB_INSPECT_OUTPUT="line before
$message
line after"
		lint_idea
		[ "$status" -eq 3 ] || {
			echo "no exit 3 for: $message" >&2; return 1
		}
		[[ $stderr == *"$message"* && $stderr == *"line after"* ]] || {
			echo "no output for: $message" >&2; return 1
		}
	done
}

@test "a failure message in the output of the sync exits 3" {
	export IDEA_STUB_WARMUP_OUTPUT="Failed to load project: boom"
	lint_idea
	[ "$status" -eq 3 ]
	[[ $stderr == *"Failed to load project: boom"* ]] || false
	[ ! -e "$IDEA_STUB_RECORD/inspect.args" ]
}

@test "a failed Bazel build in this run's sync exits 3 and an old failure or a failed query does not" {
	local log="$state/log/bazel-logs"
	mkdir -p "$log"
	printf 'Executing: /usr/bin/bazel build //old:target\nexit code: 1\n' >"$log/bazel.log"
	export IDEA_STUB_BAZEL_LOG=$'Executing: /usr/bin/bazel query buildfiles(//...)\nexit code: 3\nExecuting: /usr/bin/bazel build //viewer:x\nexit code: 0'
	lint_idea
	[ "$status" -eq 0 ]
	export IDEA_STUB_BAZEL_LOG=$'Executing: /usr/bin/bazel build //viewer:x\nERROR: no such package\nexit code: 1'
	lint_idea
	[ "$status" -eq 3 ]
	[[ $stderr == *"the Bazel sync failed"* && $stderr == *"no such package"* ]]
}

@test "a sync without a completed Bazel build exits 3" {
	export IDEA_STUB_BAZEL_LOG=""
	lint_idea
	[ "$status" -eq 3 ]
	[[ $stderr == *"the sync ran no Bazel build"* ]] || false
	[ ! -e "$IDEA_STUB_RECORD/inspect.args" ]
	export IDEA_STUB_BAZEL_LOG=$'Executing: /usr/bin/bazel query buildfiles(//...)\nexit code: 3'
	lint_idea
	[ "$status" -eq 3 ]
	[[ $stderr == *"the sync ran no Bazel build"* ]]
}

@test "a failed run that changed MODULE.bazel.lock warns and keeps exit 3" {
	export IDEA_STUB_WARMUP_LOCK=1 IDEA_STUB_INSPECT_EXIT=1
	lint_idea
	[ "$status" -eq 3 ]
	[[ $stderr == *"changed MODULE.bazel.lock"* ]]
}

@test "a non-zero exit of the inspector exits 3 and shows its last lines" {
	export IDEA_STUB_INSPECT_EXIT=7 IDEA_STUB_INSPECT_OUTPUT="the inspector broke"
	lint_idea
	[ "$status" -eq 3 ]
	[[ $stderr == *"the inspector broke"* && $stderr == *"exit_code=7"* ]]
}

@test "a missing output folder exits 3" {
	export IDEA_STUB_NO_REPORT=1
	lint_idea
	[ "$status" -eq 3 ]
	[[ $stderr == *"wrote no report"* ]]
}

@test "a sync that loads no source module, with an empty report, exits 3 and not 0" {
	export IDEA_STUB_ANALYSED=""
	lint_idea
	[ "$status" -eq 3 ]
	[[ $stderr == *"analysed no Java file"* ]]
}

@test "--timeout 1 with a slow inspector exits 3" {
	export IDEA_STUB_INSPECT_SLEEP=5
	lint_idea --timeout 1
	[ "$status" -eq 3 ]
	[[ $stderr == *"timed out"* ]]
}

@test "Python or JavaScript files that the inspection did not analyse give a warning that names the language" {
	write "tools/a.py" "x = 1"
	write "viewer/src/main/web/a.js" "let x"
	commit
	lint_idea
	[ "$status" -eq 0 ]
	[[ $stderr == *"analysed no Python file"* ]] || false
	[[ $stderr == *"analysed no JavaScript file"* ]] || false
	export IDEA_STUB_ANALYSED=$'Example.java\na.py\na.js'
	lint_idea
	[ "$status" -eq 0 ]
	[[ $stderr != *"analysed no"* ]]
}

@test "the script header holds lock=true" {
	grep -qx '#MISE lock=true' "$project/tools/tasks/lint/idea.bash"
}

@test "the output folder is removed, unless --keep gives it back with its path" {
	lint_idea
	[ ! -d "$(out_folder)" ]
	lint_idea --keep
	[ "$status" -eq 0 ]
	[ -d "$(out_folder)" ]
	[[ $stderr == *"$(out_folder)"* ]] || false
	rm -rf "$(dirname "$(out_folder)")"
}

@test "--json prints one valid JSON array with the same problems" {
	use_reports
	lint_idea --json --fail-on none
	[ "$status" -eq 0 ]
	echo "$output" | jq -e 'type == "array" and length == 4 and .[0].path == "tools/build/BUILD.bazel"
		and .[2].line == 12 and .[2].inspection == "DataFlowIssue"'
	lint_idea --fail-on none
	[ "$(echo "$output" | wc -l | tr -d ' ')" -eq 4 ]
}
