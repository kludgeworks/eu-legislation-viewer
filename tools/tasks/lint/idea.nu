#!/usr/bin/env nu
# SPDX-License-Identifier: MIT
#MISE description="Run IntelliJ IDEA's inspections headless over the Bazel workspace"
#MISE quiet=true
#MISE lock=true
#USAGE include file="$MISE_CONFIG_ROOT/tools/tasks/lint/idea.usage.kdl"

use ../../lib/lint_idea.nu *

const plugins = [org.jetbrains.bazel PythonCore Pythonid]
const exit_code_prefix = "lint_idea::exit::"
const script = path self
const jetbrains_config = "Library/Application Support/JetBrains"
const jetbrains = [$jetbrains_config Library/Caches/JetBrains]

# Runs a command in a new process group with its stderr in its stdout, and sends it the signals of
# the run. At the time limit it stops the group, and at the end it stops what is left of the group.
const limited = '
    my ($secs, $timed, $tries) = (shift, 0, 0);
    my $pid = fork // die "cannot fork: $!";
    if (!$pid) { setpgrp; open STDERR, ">&STDOUT" or die; exec @ARGV or die "cannot run $ARGV[0]: $!" }
    setpgrp $pid, $pid;
    $SIG{$_} = sub { kill $_[0], -$pid } for qw(INT TERM HUP);
    $SIG{ALRM} = sub { kill $timed++ ? "KILL" : "TERM", -$pid; alarm 10 };
    alarm $secs; waitpid $pid, 0; my $status = $?; alarm 0;
    while (kill 0, -$pid) { kill $tries++ < 50 ? "TERM" : "KILL", -$pid; select undef, undef, undef, 0.2 }
    if ($timed) { $SIG{ALRM} = "DEFAULT"; kill "ALRM", $$ }
    exit($status & 127 ? 128 + ($status & 127) : $status >> 8);
'

def say [message: string, pairs: record = {}, --level: string = "info"]: nothing -> nothing {
    if (is-terminal --stderr) and (which gum | is-not-empty) {
        let fields = $pairs | items {|key, value| [$key ($value | into string)] } | flatten
        try { ^gum log --structured --level $level --prefix lint:idea $message ...$fields } catch { print --stderr $message }
    } else {
        print --stderr (message-line $message $pairs)
    }
}

# Ends the run: main exits with the code
def fail [message: string, pairs: record = {}, --code: int = 2]: nothing -> error {
    say --level error $message $pairs
    error make {
        msg: $message
        code: $"($exit_code_prefix)($code)"
    }
}

def print-tail [text: string]: nothing -> nothing {
    $text | lines | last 20 | each {|line| print --stderr $line } | ignore
}

def read-text [file: path]: nothing -> string {
    try {
        open --raw $file | into string
    } catch {|error|
        fail --code 3 $"cannot read ($file)" {reason: $error.msg}
    }
}

def step-failed [run: record, failure: record]: nothing -> error {
    print-tail (read-text $run.log)
    fail --code 3 $failure.message ($failure.pairs? | default {})
}

def test-path [test: string, file: string]: nothing -> bool {
    try {
        ^test $test $file
        true
    } catch {
        false
    }
}

def same-path [one: string, two: string]: nothing -> bool {
    try {
        ^test $one -ef $two
        true
    } catch {
        false
    }
}

def digest [file: path]: nothing -> string {
    try {
        open --raw $file | hash sha256
    } catch {
        ""
    }
}

def default-app []: nothing -> string {
    let own = $env.HOME | path join "Applications/IntelliJ IDEA.app"
    if ($own | path exists) { $own } else { "/Applications/IntelliJ IDEA.app" }
}

def check-setup [run: record]: nothing -> record {
    if $"($run.timeout)" !~ '^[1-9][0-9]*$' { fail "--timeout takes a number of seconds" {value: $run.timeout} }
    let product = $run.app | path join Contents/Resources/product-info.json
    if not ((test-path "-x" ($run.app | path join Contents/bin/inspect.sh)) and ($product | path exists)) {
        fail "no IDE app, give one with --idea" {app: $run.app}
    }
    if not ((test-path "-f" $run.profile) and (test-path "-r" $run.profile)) {
        fail "the inspection profile is not a readable file" {path: $run.profile}
    }
    let profile_name = try { profile-name (open --raw $run.profile) } catch {|error| fail $error.msg {path: $run.profile} }
    if $profile_name == null { fail "the inspection profile has no name" {path: $run.profile} }
    if $run.dir != null and not (test-path "-d" ($run.root | path join $run.dir)) {
        fail "no such folder in the root" {dir: $run.dir}
    }
    let mise_path = try {
        cd $run.root
        ^mise env --json | from json | get PATH
    } catch {
        fail "mise cannot give the environment"
    }
    let has_bazel = try {
        cd $run.root
        with-env {PATH: $mise_path} { (^mise which bazel | complete).exit_code == 0 }
    } catch {
        false
    }
    if not $has_bazel { fail "mise has no bazel for this checkout" }
    let info = try { open $product } catch {|error| fail "cannot read the IDE's product-info.json" {reason: $error.msg} }
    {
        mise_path: $mise_path
        profile_name: $profile_name
        ide_config: (
            $env.HOME
            | path join $jetbrains_config $info.dataDirectoryName
        )
        ide_build: $"($info.productCode)-($info.buildNumber)"
    }
}

def refuse-open-checkout [run: record]: nothing -> nothing {
    if (^pgrep -x idea | complete).exit_code != 0 { return }
    let pattern = $env.HOME | path join $jetbrains_config "IntelliJIdea*/options/recentProjects.xml"
    for recent in (glob $pattern) {
        let open = try {
            open-checkouts (open --raw $recent) $env.HOME
        } catch {|error|
            fail "cannot read the open checkouts of the IDE" {path: $recent, reason: $error.msg}
        }
        if ($open | any {|folder| same-path $folder $run.root }) {
            fail "the IDE has this checkout open; run lint:idea in a worktree" {root: $run.root}
        }
    }
}

# The run must not change a file of the IDE, also through a link
def refuse-protected [run: record]: nothing -> nothing {
    let protected = $jetbrains | each {|folder| real-path ($env.HOME | path join $folder) }
    let source_key = $run.ide_config | path join idea.key
    let config = $run.state | path join config
    for file in [$run.state $config $run.key_copy $run.work] {
        if (inside-any (real-path $file) ...$protected) or (same-path $file $source_key) {
            fail "the run would write into the IDE's own files" {path: $file}
        }
    }
}

def prepare-state [run: record]: nothing -> nothing {
    let properties = [
        $"idea.config.path=($run.state)/config"
        $"idea.system.path=($run.state)/system"
        $"idea.log.path=($run.state)/log"
        $"idea.plugins.path=($run.state)/plugins"
        $"bazel.project.view.file.path=($run.state)/lint.bazelproject"
        "bazel.build.project.on.sync=true"
        "bazel.enable.log=true"
        ""
    ]
    try {
        for folder in [config log plugins] { mkdir ($run.state | path join $folder) }
        rm --recursive --force ($run.state | path join system)
        $"import ($run.root)/.bazelproject\n\ndot_idea_directory_location: .bazelbsp/lint-idea\n"
        | save --force ($run.state | path join lint.bazelproject)
        $properties | str join "\n" | save --force ($run.state | path join idea.properties)
    } catch {|error|
        fail "cannot prepare the state folder" {state: $run.state, reason: $error.msg}
    }
}

def install-plugins [run: record]: nothing -> nothing {
    let marker = $run.state | path join ide-build
    if ($marker | path exists) and (read-text $marker | str trim) == $run.ide_build { return }
    say "installing the IDE plugins" {build: $run.ide_build}
    try {
        rm --recursive --force ($run.state | path join plugins) $marker
        mkdir ($run.state | path join plugins)
    } catch {|error|
        fail "cannot prepare the plugin folder" {reason: $error.msg}
    }
    let command = [
        ($run.app | path join Contents/MacOS/idea)
        installPlugins
        ...$plugins
    ]
    let step = {name: "plugin install", command: $command}
    check-code $run ($step | insert code (run-limited $run $step))
    try {
        $"($run.ide_build)\n" | save --force $marker
    } catch {|error|
        fail "cannot write the plugin marker" {reason: $error.msg}
    }
}

def copy-license [run: record]: nothing -> nothing {
    let given = $run.license_file != null
    let key = if $given {
        $run.license_file
    } else {
        $run.ide_config | path join idea.key
    }
    if $given and not ((test-path "-r" $key) and (test-path "-f" $key)) {
        fail "cannot read the licence file" {path: $key}
    }
    if not $given and not (test-path "-r" $key) {
        say --level warn "no licence key found, so the run has none; give one with --license-file"
        return
    }
    try {
        touch $run.key_copy
        ^chmod 600 $run.key_copy
        open --raw $key | save --raw --force $run.key_copy
    } catch {|error|
        fail "cannot copy the licence key" {reason: $error.msg}
    }
}

# Runs a command in the root with the mise PATH until the deadline, and gives its exit code
def run-limited [run: record, step: record]: nothing -> int {
    let name = $step.name
    let command = $step.command
    let left = ($run.deadline - (date now)) / 1sec | math floor
    if $left <= 0 { fail --code 3 $"the run timed out before the ($name)" {timeout: $run.timeout} }
    try {
        $"== ($name): ($command | str join ' ')\n" | save --append $run.log
        cd $run.root
        with-env {PATH: $run.mise_path} {
            if $run.verbose {
                ^perl -e $limited $left ...$command
                | tee { save --append $run.log }
                | lines
                | each {|line| print --stderr $line }
                | ignore
            } else {
                ^perl -e $limited $left ...$command o>> $run.log
            }
        }
        0
    } catch {|error|
        $error.exit_code? | default 1
    }
}

# A code that is not 0 ends the run with exit 3 and the last lines of the output
def check-code [run: record, step: record]: nothing -> nothing {
    let name = $step.name
    let code = $step.code
    # -14 is SIGALRM: the time limit stopped the step
    if $code == -14 {
        step-failed $run {
            message: $"the ($name) timed out"
            pairs: {timeout: $run.timeout}
        }
    }
    if $code != 0 {
        step-failed $run {
            message: $"the ($name) failed"
            pairs: {exit_code: $code}
        }
    }
}

# Runs the command of a step. A failure ends the run with exit 3 and the last lines of the output.
def run-step [run: record, step: record]: nothing -> nothing {
    check-code $run ($step | insert code (run-limited $run $step))
    let message = failure-message (read-text $run.log)
    if $message != null {
        step-failed $run {
            message: $"the ($step.name) failed"
            pairs: {message: $message}
        }
    }
}

def check-bazel-log [run: record]: nothing -> nothing {
    let log = $run.state | path join log/bazel-logs/bazel.log
    if not ($log | path exists) { fail --code 3 "the sync ran no Bazel build" {log: $log} }
    let text = try {
        open --raw $log | into binary | bytes at ($run.bazel_log_start).. | decode utf-8
    } catch {|error|
        fail --code 3 "cannot read the Bazel log" {log: $log, reason: $error.msg}
    }
    let check = bazel-log-check $text
    if $check.result == failed {
        print-tail (
            $text
            | ansi strip
            | lines
            | where $it =~ '^(ERROR|exit code)'
            | str join "\n"
        )
        fail --code 3 $"the Bazel sync failed, see ($log)" {
            builds: ($check.failed | length)
        }
    }
    if $check.result == "no build" { fail --code 3 "the sync ran no Bazel build" {log: $log} }
}

# The tracked files in the scope of the run that match a pattern. With --changes, only the changed
# files that exist.
def scope-files [run: record, pattern: string]: nothing -> list<string> {
    let where = $"($run.dir | default '.')/($pattern)"
    try {
        cd $run.root
        if $run.changes {
            ^git diff --name-only --diff-filter=d HEAD -- $where
            | lines
            | collect
            | append (
                ^git ls-files --others --exclude-standard -- $where
                | lines
                | collect
            )
            | uniq
            | where {|file| $file | path exists }
        } else {
            ^git ls-files -- $where | lines | collect
        }
    } catch {|error|
        fail --code 3 "git cannot list the files in the scope" {reason: $error.msg}
    }
}

def check-languages [run: record]: nothing -> nothing {
    let output = read-text $run.log
    if (scope-files $run "*.java" | is-not-empty) and (analysed $output java) == 0 {
        step-failed $run {
            message: "the inspection analysed no Java file, so the sync loaded no source"
        }
    }
    for language in [[extension, name]; [py, Python] [js, JavaScript]] {
        if (scope-files $run $"*.($language.extension)" | is-not-empty) and (analysed $output $language.extension) == 0 {
            say --level warn $"the inspection analysed no ($language.name) file in the scope"
        }
    }
}

def option-element [name: string, value: string]: nothing -> record {
    {
        tag: option
        attributes: {name: $name, value: $value}
        content: []
    }
}

# The profile of the run becomes the project profile of the generated project
def copy-profiles [run: record]: nothing -> nothing {
    let target = $run.root | path join .bazelbsp/lint-idea/inspectionProfiles
    let settings = {
        tag: component
        attributes: {name: InspectionProjectProfileManager}
        content: [
            {
                tag: settings
                attributes: {}
                content: [
                    (option-element PROJECT_PROFILE $run.profile_name)
                    (option-element USE_PROJECT_PROFILE "true")
                ]
            }
        ]
    }
    try {
        rm --recursive --force $target
        mkdir $target
        cp $run.profile ($target | path join ($run.profile | path basename))
        $settings | to xml | save --force ($target | path join profiles_settings.xml)
    } catch {|error|
        fail --code 3 "cannot copy the inspection profiles" {reason: $error.msg}
    }
}

def inspect [run: record]: nothing -> int {
    prepare-state $run
    $env.IDEA_PROPERTIES = $run.state | path join idea.properties
    install-plugins $run
    copy-license $run

    let bazel_log = $run.state | path join log/bazel-logs/bazel.log
    let run = $run | insert bazel_log_start (
        try {
            ls $bazel_log | get 0.size | into int
        } catch {
            0
        }
    )
    say "syncing the Bazel workspace"
    run-step $run {
        name: warmup
        command: [
            ($run.app | path join Contents/MacOS/idea)
            warmup
            $"--project-dir=($run.root)/MODULE.bazel"
        ]
    }
    check-bazel-log $run
    # Some inspections read their options from the project profile, not from -profilePath.
    copy-profiles $run
    let out = $run.work | path join out
    let scope = if $run.dir == null {
        []
    } else {
        [
            -d
            ($run.root | path join $run.dir)
        ]
    }
    let changes = if $run.changes { [-changes] } else { [] }
    let arguments = [
        ($run.root | path join MODULE.bazel)
        $run.profile
        $out
        -format
        json
        -v2
        -profilePath
        $run.profile
    ]
    say "inspecting"
    run-step $run {
        name: inspection
        command: (
            [
                ($run.app | path join Contents/bin/inspect.sh)
            ] ++ $arguments ++ $scope ++ $changes
        )
    }
    check-bazel-log $run
    if not ($out | path exists) { step-failed $run {message: "the inspection wrote no report"} }
    check-languages $run

    let merged = try { merge-reports $out } catch {|error| fail --code 3 $error.msg }
    let kept = try {
        kept-paths $run.root
    } catch {|error|
        fail --code 3 $error.msg
    }
    let problems = $merged.problems | keep-paths ...$kept
    if $run.verbose {
        say "dropped the problems outside the root" {count: $merged.dropped}
        say "dropped the problems in ignored files" {
            count: (($merged.problems | length) - ($problems | length))
        }
    }
    if $run.json {
        print ($problems | to json)
    } else {
        $problems | each {|problem| print (format-problem $problem) } | ignore
    }
    say ($problems | summary)
    $problems | exit-code $run.fail_on
}

def clean-up [run: record]: nothing -> nothing {
    try { rm --force $run.key_copy } catch { rm --force $run.key_copy }
    if (digest $run.lockfile) != $run.lock_before {
        say --level warn "the sync changed MODULE.bazel.lock; commit it as Bazel wrote it"
    }
    if $run.keep {
        say "the raw report is kept" {
            path: ($run.work | path join out)
        }
    } else {
        try { rm --recursive --force $run.work } catch { rm --recursive --force $run.work }
    }
}

# Checks the setup, then runs this script again under the run lock of the state folder
def start-run [given: record]: nothing -> int {
    let setup = $given | merge (check-setup $given)
    refuse-open-checkout $setup
    let run = $setup | merge {
        key_copy: ($setup.state | path join config/idea.key)
        work: ($env.TMPDIR? | default /tmp | path join $"lint-idea.(random chars --length 10)")
    }
    refuse-protected $run
    if $run.license_file != null and (same-path $run.license_file $run.key_copy) {
        fail "the licence file is the copy that the run deletes; give the original key" {path: $run.license_file}
    }
    let lock = $run.state | path join run.lock
    try { mkdir $run.state } catch {|error| fail "cannot make the state folder" {reason: $error.msg} }
    let code = try {
        with-env {LINT_IDEA_RUN: ($run | to json --raw)} {
            ^/usr/bin/lockf -s -k -t 0 $lock $nu.current-exe --no-config-file $script
        }
        0
    } catch {|error|
        $error.exit_code? | default 1
    }
    # 75 is EX_TEMPFAIL: another process holds the lock
    if $code == 75 {
        let holder = try {
            open --raw $lock | str trim
        } catch {
            ""
        }
        fail "another lint:idea run uses the state folder" {state: $run.state, pid: $holder}
    }
    $code
}

# The run under the lock. The work folder and the key copy have their paths before the run makes
# them, so the clean-up can remove them at each point.
def lint-idea [given: record]: nothing -> int {
    try {
        $"($nu.pid)\n" | save --force ($given.state | path join run.lock)
    } catch {|error|
        fail "cannot write the run lock" {reason: $error.msg}
    }
    let lockfile = $given.root | path join MODULE.bazel.lock
    let run = $given | merge {
        log: ($given.work | path join output.log)
        deadline: ((date now) + ($given.timeout | into int) * 1sec)
        lockfile: $lockfile
        lock_before: (digest $lockfile)
    }
    try {
        mkdir $run.work
        # A copy that an interrupted run left must not give the IDE an old key.
        rm --force $run.key_copy
        inspect $run
    } finally {
        clean-up $run
    }
}

# Run IDEA's inspections; mise run lint:idea --help gives the options
def main [
    --profile: string
    --dir: string
    --changes
    --fail-on: string
    --json
    --keep
    --timeout: string
    --idea: string
    --license-file: string
    --verbose(-v)
]: nothing -> nothing {
    # A default and a value from the environment come only in the usage_ variables of mise.
    let root = $env.REPO_ROOT? | default ($env.FILE_PWD | path join ../../.. | path expand)
    let given = {
        root: $root
        state: (
            $env.XDG_CACHE_HOME?
            | default ($env.HOME | path join .cache)
            | path join eu-law idea
        )
        profile: (
            match $profile { null => $env.usage_profile?, $value => $value }
            | default ($root | path join .idea/inspectionProfiles/Project_Default.xml)
            | path expand
        )
        dir: (match $dir {
            null => $env.usage_dir?
            $value => $value
        })
        changes: ($env.usage_changes? == "true" or $changes)
        fail_on: (match $fail_on {
            null => $env.usage_fail_on?
            $value => $value
        })
        json: ($env.usage_json? == "true" or $json)
        keep: ($env.usage_keep? == "true" or $keep)
        timeout: (match $timeout {
            null => $env.usage_timeout?
            $value => $value
        })
        app: (
            match $idea { null => $env.usage_idea?, $value => $value }
            | default (default-app)
        )
        license_file: (
            match $license_file { null => $env.usage_license_file?, $value => $value }
        )
        verbose: ($env.usage_v? == "true" or $verbose)
    }
    let code = try {
        match $env.LINT_IDEA_RUN? {
            null => (start-run $given)
            $run => (lint-idea ($run | from json))
        }
    } catch {|error|
        let ours = $error.details?.code? | default none | parse $"($exit_code_prefix){code}" | get --optional 0.code
        if $ours == null {
            print --stderr $error.rendered
            1
        } else {
            $ours | into int
        }
    }
    exit $code
}
