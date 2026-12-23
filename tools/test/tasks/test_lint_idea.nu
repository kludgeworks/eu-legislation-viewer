# SPDX-License-Identifier: MIT

use std/assert
use std/testing *
use ../../lib/lint_idea.nu *

@before-each
def make-folder []: nothing -> record {
    {folder: (mktemp --directory)}
}

@after-each
def remove-folder []: record -> nothing {
    let folder = $in.folder
    try { rm --recursive --force $folder } catch {|e| error make {msg: $"cannot remove ($folder): ($e.msg)"} }
}

def write-file [folder: path, name: path]: string -> nothing {
    let file = $folder | path join $name
    let text = $in
    try { $text | save $file } catch {|e| error make {msg: $"cannot write ($file): ($e.msg)"} }
}

def write-report [folder: path, name: string]: list -> nothing {
    {problems: $in} | to json | write-file $folder $name
}

def problem [file: string, line?: int, --severity: string = "ERROR", --id: string = "Id"]: nothing -> record {
    {file: $file line: $line problem_class: {id: $id severity: $severity} description: "d"}
}

@test
def "a finding becomes a problem with the path in the root" []: record -> nothing {
    let folder = $in.folder
    [
        {
            file: 'file://$PROJECT_DIR$/viewer/A.java'
            line: 7
            problem_class: {id: "UnusedDeclaration" severity: "WARNING"}
            description: "Field <code>x</code> is never used"
        }
    ] | write-report $folder "Unused.json"
    let merged = merge-reports $folder
    assert equal $merged.problems [
        {path: "viewer/A.java" line: 7 severity: "WARNING" inspection: "UnusedDeclaration" description: "Field x is never used"}
    ]
    assert equal $merged.dropped 0
}

@test
def "the description loses its tags and the loc marks, and its entities are decoded with amp last" []: record -> nothing {
    let folder = $in.folder
    let html = "<b>a</b> #loc &lt;T&gt; &quot;q&quot; &#39;s&apos;&nbsp;x&#160;y &amp;lt;"
    [(problem 'file://$PROJECT_DIR$/A.java' 1 | upsert description $html)] | write-report $folder "Text.json"
    assert equal ((merge-reports $folder).problems | get description) [`a <T> "q" 's' x y &lt;`]
}

@test
def "problems in files outside the root are dropped and counted" []: record -> nothing {
    let folder = $in.folder
    [
        (problem 'file://$PROJECT_DIR$/A.java' 1 --id In)
        (problem 'file:///private/var/tmp/_bazel/external/x/B.java' 2 --id Base)
        (problem 'jar:///lib/c.jar!/C.class' 3 --id Jar)
        (problem '' --id Project)
        ((problem 'file://$PROJECT_DIR$/A.java' 4 --id Bare) | reject file description)
    ] | write-report $folder "Mixed.json"
    let merged = merge-reports $folder
    assert equal ($merged.problems | get inspection) [Project Bare In]
    assert equal $merged.dropped 2
}

@test
def "the problems of listed files, their folders and the root stay" []: nothing -> nothing {
    let problems = [a.py b.py src src/ sr src/x.py other "" . '$PROJECT_DIR$' '$PROJECT_DIR$/'] | wrap path
    assert equal ($problems | keep-paths b.py src/main/C.java | get path) [b.py src src/ "" . '$PROJECT_DIR$' '$PROJECT_DIR$/']
    assert equal ($problems | keep-paths | get path) ["" . '$PROJECT_DIR$' '$PROJECT_DIR$/']
}

@test
def "only the problems in files that git does not ignore stay" []: record -> nothing {
    let folder = $in.folder
    with-env {GIT_CONFIG_GLOBAL: /dev/null GIT_CONFIG_NOSYSTEM: "1"} {
        assert error { kept-paths $folder }
        try {
            ^git -C $folder init --quiet
            mkdir ($folder | path join bench) ($folder | path join real)
            ^ln -s real ($folder | path join link)
        } catch {|e| error make {msg: $"cannot make the repository: ($e.msg)"} }
        "bench/\nforced.py\n" | write-file $folder ".gitignore"
        for file in [bench/ignored.py tracked.py forced.py "new é.py" real/a.py] { "" | write-file $folder $file }
        try { ^git -C $folder add --force tracked.py forced.py } catch {|e| error make {msg: $"cannot add: ($e.msg)"} }
        let paths = [bench/ignored.py tracked.py forced.py "new é.py" link/a.py ""]
        let problems = $paths | wrap path | keep-paths ...(kept-paths $folder)
        assert equal ($problems | get path) [tracked.py forced.py "new é.py" ""]
    }
}

@test
def "a problem of the root has no path, with or without the slash" []: record -> nothing {
    let folder = $in.folder
    [(problem 'file://$PROJECT_DIR$' 1) (problem 'file://$PROJECT_DIR$/' 2)] | write-report $folder "Root.json"
    assert equal ((merge-reports $folder).problems | get path) ["" ""]
}

@test
def "the merge sorts by path, then by line with no line as 0" []: record -> nothing {
    let folder = $in.folder
    [(problem 'file://$PROJECT_DIR$/b/B.java' 9)] | write-report $folder "One.json"
    [
        (problem 'file://$PROJECT_DIR$/b/B.java' 3)
        (problem 'file://$PROJECT_DIR$/a/A.java' 5)
        (problem 'file://$PROJECT_DIR$/b/B.java')
    ] | write-report $folder "Two.json"
    let lines = (merge-reports $folder).problems | each {|p| $"($p.path):($p.line)" }
    assert equal $lines ["a/A.java:5" "b/B.java:" "b/B.java:3" "b/B.java:9"]
}

@test
def "the merge reads no aggregate file, no dot file and no file that is not a report" []: record -> nothing {
    let folder = $in.folder
    [(problem 'file://$PROJECT_DIR$/A.java' 1 --id Real)] | write-report $folder "Real.json"
    [(problem 'file://$PROJECT_DIR$/A.java' 2 --id Aggregate)] | write-report $folder "Real_aggregate.json"
    [(problem 'file://$PROJECT_DIR$/A.java' 3 --id Hidden)] | write-report $folder ".Hidden.json"
    '[1, 2]' | write-file $folder "Array.json"
    '{"other": []}' | write-file $folder "Other.json"
    '{"problems": "none"}' | write-file $folder "Text.json"
    assert equal ((merge-reports $folder).problems | get inspection) [Real]
}

@test
def "a report file that is not valid JSON is an error that names it" []: record -> nothing {
    let folder = $in.folder
    for case in [[name text]; [Broken '{"problems": ['] [Trailing '{"problems": [],}']] {
        let reports = $folder | path join $case.name
        try { mkdir $reports } catch {|e| error make {msg: $"cannot make ($reports): ($e.msg)"} }
        $case.text | write-file $reports $"($case.name).json"
        let error = try { merge-reports $reports; "" } catch {|e| $e.msg }
        assert str contains $error $"($case.name).json"
    }
}

@test
def "each severity has its rank" []: nothing -> nothing {
    assert equal ([ERROR WARNING "WEAK WARNING" TYPO] | each {|s| severity-rank $s }) [1 2 3 4]
}

@test
def "each --fail-on value has its limit" []: nothing -> nothing {
    assert equal ([error warning weak none] | each {|f| fail-limit $f }) [1 2 3 0]
}

def codes [severity: string]: nothing -> list<int> {
    [error warning weak none] | each {|f| [{severity: $severity}] | exit-code $f }
}

@test
def "an error fails each --fail-on value but none" []: nothing -> nothing {
    assert equal (codes ERROR) [1 1 1 0]
}

@test
def "a warning fails --fail-on warning and weak" []: nothing -> nothing {
    assert equal (codes WARNING) [0 1 1 0]
}

@test
def "a weak warning fails --fail-on weak only, and another severity fails none" []: nothing -> nothing {
    assert equal (codes "WEAK WARNING") [0 0 1 0]
    assert equal (codes TYPO) [0 0 0 0]
}

@test
def "the best rank of the problems decides, and no problem gives 0" []: nothing -> nothing {
    assert equal ([{severity: TYPO} {severity: WARNING}] | exit-code warning) 1
    assert equal ([] | exit-code weak) 0
}

@test
def "a problem prints as a line and the problems as a summary" []: nothing -> nothing {
    let problems = [
        {path: "A.java" line: 3 severity: "WEAK WARNING" inspection: "Weak" description: "w"}
        {path: "B.java" line: null severity: "ERROR" inspection: "Err" description: "e"}
        {path: "C.java" line: 1 severity: "ERROR" inspection: "Err" description: "f"}
    ]
    assert equal ($problems | each {|p| format-problem $p }) [
        "A.java:3: WEAK WARNING: w [Weak]"
        "B.java: ERROR: e [Err]"
        "C.java:1: ERROR: f [Err]"
    ]
    assert equal ($problems | summary) "problems: 3 ERROR=2 WEAK_WARNING=1"
}

@test
def "the open checkouts come from the entries that are opened" []: nothing -> nothing {
    let xml = '<application><component name="RecentProjectsManager"><option name="additionalInfo"><map>
        <entry key="$USER_HOME$/src/R&amp;D/MODULE.bazel"><value><RecentProjectMetaInfo opened="true"/></value></entry>
        <entry key="/work/closed"><value><RecentProjectMetaInfo opened="false"/></value></entry>
        <entry key="/work/view/.bazelproject"><value><RecentProjectMetaInfo frameTitle="v" opened="true"/></value></entry>
    </map></option></component></application>'
    assert equal (open-checkouts $xml "/Users/me") ["/Users/me/src/R&D" "/work/view"]
}

@test
def "a failed build fails the Bazel log check, and a query that exits 3 does not" []: nothing -> nothing {
    let log = "\e[32mINFO\e[0m /opt/bin/bazel query buildfiles(//...)\nexit code: 3
/opt/bin/bazel build //viewer:all\n\e[31mERROR\e[0m: no such target\nexit code: 1
/opt/bin/bazel test //tools/...\nexit code: 0\n"
    assert equal (bazel-log-check $log) {result: "failed" failed: ["build exit 1"]}
}

@test
def "the Bazel log check needs a build that ends with 0" []: nothing -> nothing {
    assert equal (bazel-log-check "/opt/bin/bazel test //x\nexit code: 0\n").result "no build"
    assert equal (bazel-log-check "/opt/bin/bazel build //x\nexit code: 0\n") {result: "ok" failed: []}
}

@test
def "the IDE log gives the analysed files of an extension and the first failure message" []: nothing -> nothing {
    let log = "Analyzing code in A.java\nAnalyzing code in B.java [module]\nAnalyzing code in c.py
Failed to load project\nOnly one instance of IDEA can run\n"
    assert equal (analysed $log java) 2
    assert equal (failure-message $log) "Only one instance"
    assert equal (failure-message "all good") null
}

@test
def "a message has the plain form of the task scripts" []: nothing -> nothing {
    assert equal (message-line "the run failed" {exit_code: 3 path: "a b"}) "lint:idea: the run failed exit_code=3 path=a b"
    assert equal (message-line "inspecting" {}) "lint:idea: inspecting"
}

@test
def "a path through a link into a protected folder is in it, also before its end exists" []: record -> nothing {
    let folder = $in.folder
    let protected = $folder | path join JetBrains
    try {
        mkdir ($protected | path join IntelliJIdea) ($folder | path join other)
        ^ln -s ($protected | path join IntelliJIdea) ($folder | path join state)
    } catch {|e| error make {msg: $"cannot make the folders: ($e.msg)"} }
    let root = real-path $protected
    assert (inside-any (real-path ($folder | path join state/config/idea.key)) $root)
    assert (inside-any (real-path ($folder | path join jetbrains)) $root)
    assert not (inside-any (real-path ($folder | path join other/config)) $root)
    assert not (inside-any (real-path ($folder | path join JetBrains-other)) $root)
}

@test
def "an inspection profile has the name of its myName option" []: nothing -> nothing {
    let xml = '<component name="InspectionProjectProfileManager"><profile version="1.0">
        <option name="myName" value="Strict &amp; Clean"/><inspection_tool class="X" enabled="true"/></profile></component>'
    assert equal (profile-name $xml) "Strict & Clean"
    assert equal (profile-name '<component><profile/></component>') null
}
