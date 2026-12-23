# SPDX-License-Identifier: MIT

const failure_messages = [
    "Only one instance"
    "Already running"
    "Cannot configure project"
    "JDK is not configured"
    "Please, specify sdk"
    "Failed to load project"
]

const project_prefix = 'file://$PROJECT_DIR$/'

# The rank of a severity of the IDE: 1 is the highest
export def severity-rank [severity: string]: nothing -> int {
    match $severity {
        ERROR => 1
        WARNING => 2
        "WEAK WARNING" => 3
        _ => 4
    }
}

# The largest rank that fails under a --fail-on value: none gives 0, so no rank fails
export def fail-limit [fail_on: string]: nothing -> int {
    match $fail_on {
        error => 1
        warning => 2
        weak => 3
        none => 0
        _ => { error make {msg: $"--fail-on takes error, warning, weak or none, not ($fail_on)"} }
    }
}

# The exit code for the problems under a --fail-on value: 1 when a problem fails, else 0
export def exit-code [fail_on: string]: list<any> -> int {
    let problems = $in
    let limit = fail-limit $fail_on
    let ranks = $problems | each {|problem| severity-rank ($problem.severity | into string) }
    if ($ranks | is-not-empty) and ($ranks | math min) <= $limit { 1 } else { 0 }
}

def plain-text [html: string]: nothing -> string {
    $html
    | str replace --all --regex '</?[A-Za-z][A-Za-z0-9]*(\s[^<>]*)?/?>' ''
    | str replace --all --regex ' ?#loc' ''
    | str replace --all '&lt;' '<'
    | str replace --all '&gt;' '>'
    | str replace --all '&quot;' '"'
    | str replace --all --regex '&#39;|&apos;' "'"
    | str replace --all --regex '&nbsp;|&#160;' ' '
    | str replace --all '&amp;' '&'
}

def to-problem [problem: record]: nothing -> record {
    let file = match $problem.file? {
        null => ""
        $text => ($text | into string)
    }
    {
        path: (
            $file
            | str replace --regex '^file://\$PROJECT_DIR\$(/|$)' ''
            | str replace --regex '^file://' ''
        )
        line: $problem.line?
        severity: $problem.problem_class?.severity?
        inspection: $problem.problem_class?.id?
        description: (
            match $problem.description? {
                null => ""
                $html => (plain-text ($html | into string))
            }
        )
        outside: (
            $file not-in ["" 'file://$PROJECT_DIR$'] and not ($file starts-with $project_prefix)
        )
    }
}

def read-report [file: path]: nothing -> list<record> {
    let data = try {
        open --raw $file | from json --strict
    } catch {
        error make {msg: $"the report file is not valid JSON: ($file)"}
    }
    if ($data | describe) !~ '^record' or ($data.problems? | describe) !~ '^(list|table)' { return [] }
    $data.problems
    | where {|problem| ($problem | describe) starts-with "record" }
    | each {|problem| to-problem $problem }
}

# Merges the report files of a folder into problems sorted by path and line, without the problems
# in files outside the root. The result also has the count of problems that it dropped.
export def merge-reports [folder: path]: nothing -> record<problems: list<any>, dropped: int> {
    let files = try { ls $folder } catch { error make {msg: $"cannot read the report folder: ($folder)"} }
    | where type == file and ($it.name | str ends-with ".json") and not ($it.name | str ends-with "_aggregate.json")
    mut found = []
    for file in $files {
        $found = $found ++ (read-report $file.name)
    }
    let all = $found | sort-by {|problem| $problem.path } {|problem| $problem.line | default 0 }
    let inside = $all | where not $it.outside | reject outside
    {
        problems: $inside
        dropped: (($all | length) - ($inside | length))
    }
}

# The files of the root that git does not ignore: the tracked files and the new files
export def kept-paths [root: path]: nothing -> list<string> {
    let result = ^git -C $root ls-files -z --cached --others --exclude-standard | complete
    if $result.exit_code != 0 {
        error make {
            msg: $"git cannot list the files of the root: ($result.stderr | str trim)"
        }
    }
    $result.stdout | split row (char nul) | where $it != ""
}

# The problems of a file in the list, of a folder that has a file in the list, and of the root
export def keep-paths [...paths: string]: list<any> -> list<any> {
    where {|problem|
        let path = $problem.path | str trim --right --char "/"
        $path in ["" "." '$PROJECT_DIR$'] or $path in $paths or ($paths | any {|file| $file starts-with $"($path)/" })
    }
}

# One problem as a line: path:line: SEVERITY: description [Id]
export def format-problem [problem: record]: nothing -> string {
    let line = if $problem.line? == null { "" } else { $":($problem.line)" }
    $"($problem.path)($line): ($problem.severity): ($problem.description) [($problem.inspection)]"
}

# The summary of the problems: their count and the count for each severity
export def summary []: list<any> -> string {
    let problems = $in
    let counts = $problems
    | group-by {|problem| $problem.severity | into string }
    | items {|severity, group| {severity: $severity count: ($group | length)} }
    | sort-by severity
    | each {|it| $"($it.severity | str replace --all ' ' '_')=($it.count)" }
    [$"problems: ($problems | length)"] | append $counts | str join " "
}

def elements [node: record]: nothing -> list<record> {
    $node.content
    | where {|child| ($child | describe) starts-with "record" and $child.tag != null }
    | each {|child| elements $child }
    | reduce --fold [$node] {|found, all| $all ++ $found }
}

def children [node: record, tag: string]: nothing -> list<record> {
    $node.content | where {|child| ($child | describe) starts-with "record" and $child.tag == $tag }
}

def is-open [entry: record]: nothing -> bool {
    children $entry value
    | each {|value| children $value RecentProjectMetaInfo }
    | flatten
    | any {|info| $info.attributes.opened? == "true" }
}

# The checkouts that the IDE has open, from the text of its recentProjects.xml
export def open-checkouts [xml: string, home: string]: nothing -> list<string> {
    let document = try {
        $xml | from xml
    } catch {
        error make {msg: "recentProjects.xml is not valid XML"}
    }
    elements $document
    | where tag == entry
    | where {|entry| is-open $entry }
    | each {|entry|
        $entry.attributes.key
        | str replace --all '$USER_HOME$' $home
        | str replace --regex '/(MODULE\.bazel|\.bazelproject)$' ''
    }
}

def bazel-command [line: string]: nothing -> any {
    if $line !~ '/bazel [a-z_-]+ ' { return null }
    let fields = $line | str trim | split row --regex '\s+'
    let at = $fields | enumerate | where {|it| $it.item ends-with "/bazel" } | get --optional 0.index
    if $at == null {
        null
    } else {
        $fields | get --optional ($at + 1)
    }
}

# The result of the Bazel builds in the text of a run's part of bazel.log: ok, failed (with the
# failed builds) or no build (no build ended with exit code 0). Only build and test count: the
# buildfiles query exits 3 also when it is healthy.
export def bazel-log-check [log: string]: nothing -> record<result: string, failed: list<string>> {
    let results = $log
    | str replace --all --regex '\x1b\[[0-9;]*[A-Za-z]' ''
    | lines
    | reduce --fold {command: null results: []} {|line, state|
        let command = bazel-command $line | default $state.command
        let code = $line | parse --regex '^exit code: (?<code>[0-9]+)'
        if ($code | is-not-empty) and $command in [build test] {
            {command: $command results: ($state.results | append $"($command) exit ($code.0.code)")}
        } else {
            {command: $command results: $state.results}
        }
    }
    | get results
    let failed = $results | where not ($it ends-with " exit 0")
    if ($failed | is-not-empty) {
        {result: "failed", failed: $failed}
    } else if "build exit 0" not-in $results {
        {
            result: "no build"
            failed: []
        }
    } else {
        {
            result: "ok"
            failed: []
        }
    }
}

# The count of the files with an extension that the inspection analysed, from its log text
export def analysed [log: string, extension: string]: nothing -> int {
    let pattern = '^Analyzing code in .*\.' + $extension + '( \[.*\])?$'
    $log | lines | where $it =~ $pattern | length
}

# The first failure message of the IDE in a log text, or null
export def failure-message [log: string]: nothing -> oneof<string, nothing> {
    $failure_messages | where {|message| $log | str contains $message } | get --optional 0
}

# A message in the plain form of the task scripts: "lint:idea: <message> key=value"
export def message-line [message: string, pairs: record]: nothing -> string {
    [$"lint:idea: ($message)"] | append ($pairs | items {|key, value| $"($key)=($value)" }) | str join " "
}

# The real path of a path whose end may not exist yet: the real path of its nearest folder that
# exists, with the rest of the path added
export def real-path [file: path]: nothing -> string {
    mut head = $file | path expand --no-symlink
    mut tail = []
    while not ($head | path exists) and $head != "/" {
        $tail = [
            ($head | path basename)
        ] ++ $tail
        $head = $head | path dirname
    }
    [
        ($head | path expand)
    ] ++ $tail | path join
}

# True when a real path is one of the real folders or is in one of them. Case does not count, as
# on the disk of a Mac.
export def inside-any [file: string, ...folders: string]: nothing -> bool {
    let file = $file | str lowercase
    $folders | each { str lowercase } | any {|folder| $file == $folder or ($file starts-with $"($folder)/") }
}

# The name of an inspection profile from the text of its file, or null
export def profile-name [xml: string]: nothing -> oneof<string, nothing> {
    let document = try {
        $xml | from xml
    } catch {
        error make {msg: "the inspection profile is not valid XML"}
    }
    elements $document | where tag == option and $it.attributes.name? == myName | get --optional 0.attributes.value
}
