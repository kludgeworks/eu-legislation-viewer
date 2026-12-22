#!/usr/bin/env nu
# SPDX-License-Identifier: MIT
#MISE description="Run IntelliJ IDEA's inspections headless over the Bazel workspace"
#MISE quiet=true
#MISE lock=true
#USAGE include file="$MISE_CONFIG_ROOT/tools/tasks/lint/idea.usage.kdl"

use ../../lib/lint_idea.nu *

const plugins = [org.jetbrains.bazel PythonCore Pythonid]
const exit_code_prefix = "lint_idea::exit::"
# Runs a command with its stderr in its stdout, until an alarm after a number of seconds
const limited = 'open STDERR, ">&STDOUT" or die; alarm shift; exec @ARGV or die "cannot run $ARGV[0]: $!"'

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
    if not ($run.profile | path exists) { fail "no inspection profile" {path: $run.profile} }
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
        ide_config: (
            $env.HOME
            | path join "Library/Application Support/JetBrains" $info.dataDirectoryName
        )
        ide_build: $"($info.productCode)-($info.buildNumber)"
    }
}

def refuse-open-checkout [run: record]: nothing -> nothing {
    let recent = $run.ide_config | path join options/recentProjects.xml
    let running = (^pgrep -x idea | complete).exit_code == 0
    if not ($recent | path exists) or not $running { return }
    let open = try {
        open-checkouts (open --raw $recent) $env.HOME
    } catch {|error|
        fail "cannot read the open checkouts of the IDE" {path: $recent, reason: $error.msg}
    }
    if ($open | any {|folder| same-path $folder $run.root }) {
        fail "the IDE has this checkout open; run lint:idea in a worktree" {root: $run.root}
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
    let installed = try {
        rm --recursive --force ($run.state | path join plugins) $marker
        mkdir ($run.state | path join plugins)
        ^($run.app | path join Contents/MacOS/idea) installPlugins ...$plugins o+e>> $run.log
        $"($run.ide_build)\n" | save --force $marker
        true
    } catch {
        false
    }
    if not $installed {
        print-tail (read-text $run.log)
        fail "the plugin install failed" {
            plugins: ($plugins | str join " ")
        }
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

# Runs the command of a step in the root with the mise PATH until the deadline. A failure ends the run
# with exit 3 and the last lines of the output.
def run-step [run: record, step: record]: nothing -> nothing {
    let left = ($run.deadline - (date now)) / 1sec | math floor
    if $left <= 0 { fail --code 3 $"the run timed out before the ($step.name)" {timeout: $run.timeout} }
    let code = try {
        $"== ($step.name): ($step.command | str join ' ')\n" | save --append $run.log
        cd $run.root
        with-env {PATH: $run.mise_path} {
            if $run.verbose {
                ^perl -e $limited $left ...$step.command
                | tee { save --append $run.log }
                | lines
                | each {|line| print --stderr $line }
                | ignore
            } else {
                ^perl -e $limited $left ...$step.command o>> $run.log
            }
        }
        0
    } catch {|error|
        $error.exit_code? | default 1
    }
    # -14 is SIGALRM: the alarm stopped the IDE
    if $code == -14 {
        step-failed $run {
            message: $"the ($step.name) timed out"
            pairs: {timeout: $run.timeout}
        }
    }
    if $code != 0 {
        step-failed $run {
            message: $"the ($step.name) failed"
            pairs: {exit_code: $code}
        }
    }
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

def copy-profiles [run: record]: nothing -> nothing {
    let target = $run.root | path join .bazelbsp/lint-idea
    try {
        rm --recursive --force ($target | path join inspectionProfiles)
        mkdir $target
        cp --recursive ($run.root | path join .idea/inspectionProfiles) $target
    } catch {|error|
        fail --code 3 "cannot copy the inspection profiles" {reason: $error.msg}
    }
}

def inspect [run: record]: nothing -> int {
    prepare-state $run
    $env.IDEA_PROPERTIES = $run.state | path join idea.properties
    install-plugins $run
    copy-license $run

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
    if $run.verbose { say "dropped the problems outside the root" {count: $merged.dropped} }
    if $run.json {
        print ($merged.problems | to json)
    } else {
        $merged.problems | each {|problem| print (format-problem $problem) } | ignore
    }
    say ($merged.problems | summary)
    $merged.problems | exit-code $run.fail_on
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
    let lock = $run.state | path join run.lock
    try { rm --recursive --force $lock } catch { rm --recursive --force $lock }
}

def lint-idea [given: record]: nothing -> int {
    let setup = $given | merge (check-setup $given)
    refuse-open-checkout $setup
    let key_copy = $setup.state | path join config/idea.key
    if $setup.license_file != null and (same-path $setup.license_file $key_copy) {
        fail "the licence file is the copy that the run deletes; give the original key" {path: $setup.license_file}
    }
    let bazel_log = $setup.state | path join log/bazel-logs/bazel.log
    let lockfile = $setup.root | path join MODULE.bazel.lock
    let work = try {
        mkdir $setup.state
        mktemp --directory --tmpdir
    } catch {|error|
        fail "cannot make the run's folders" {reason: $error.msg}
    }
    let run = $setup | merge {
        key_copy: $key_copy
        work: $work
        log: ($work | path join output.log)
        deadline: ((date now) + ($setup.timeout | into int) * 1sec)
        lockfile: $lockfile
        lock_before: (digest $lockfile)
        bazel_log_start: (try { ls $bazel_log | get 0.size | into int } catch { 0 })
    }
    if not (take-run-lock $run.state $nu.pid) {
        try { rm --recursive --force $work } catch { rm --recursive --force $work }
        fail "another lint:idea run uses the state folder" {state: $run.state}
    }
    try {
        # A copy that an interrupted run left must not give the IDE an old key.
        rm --force $key_copy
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
        lint-idea $given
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
