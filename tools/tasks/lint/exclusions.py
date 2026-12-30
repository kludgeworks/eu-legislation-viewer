#!/usr/bin/env -S uv run --script --quiet
# SPDX-License-Identifier: MIT
# MISE description="Count what each PMD and SpotBugs exclusion hides, or check rules with the target settings"
# USAGE include file="./exclusions.usage.kdl"
# /// script
# requires-python = ">=3.12"
# ///
"""What the exclusions of the static analysis hide (mise run lint:exclusions --help).

The sources and classpaths are those of the build's own lint actions, which bazel aquery prints.
"""

import argparse
import collections
import json
import os
import re
import subprocess
import sys
import tempfile

# The XML is the repository's own, or a report of our tools: no untrusted input.
# nosemgrep: python.lang.security.use-defused-xml.use-defused-xml
import xml.etree.ElementTree as ET
import zipfile
from concurrent.futures import ThreadPoolExecutor
from dataclasses import dataclass, field
from pathlib import Path

NS = "http://pmd.sourceforge.net/ruleset/2.0.0"
ET.register_namespace("", NS)


@dataclass
class Tools:
    pmd: str
    spotbugs: str = ""
    errorprone: str = ""


@dataclass
class Inputs:
    cwd: str
    sources: list[str] = field(default_factory=list)
    classpath: list[str] = field(default_factory=list)  # libraries
    jars: list[str] = field(default_factory=list)  # our classes
    plugins: str = ""


@dataclass(frozen=True)
class Finding:
    rule: str
    path: str
    line: int
    message: str


def run(command, cwd, ok=(0,)):
    done = subprocess.run(command, cwd=cwd, capture_output=True, text=True, check=False)
    if done.returncode not in ok:
        sys.exit(f"{Path(command[0]).name} failed ({done.returncode}):\n{done.stderr[-4000:]}")
    return done


def relative(path, inputs):
    real = os.path.realpath(path)
    for source in inputs.sources:
        if os.path.realpath(os.path.join(inputs.cwd, source)) == real:
            return source
    return path


# PMD


def pmd(tools, inputs, ruleset):
    with tempfile.TemporaryDirectory() as temp:
        rules, listed, report = (Path(temp, n) for n in ("rules.xml", "files.txt", "report.json"))
        ET.ElementTree(ruleset).write(rules, encoding="utf-8", xml_declaration=True)
        listed.write_text(",".join(inputs.sources))
        command = [
            tools.pmd,
            "check",
            "--no-progress",
            "--no-cache",
            "--no-fail-on-violation",
            "-f",
            "json",
            "-R",
            str(rules),
            "--file-list",
            str(listed),
            "--report-file",
            str(report),
        ]
        if inputs.classpath or inputs.jars:
            command += ["--aux-classpath", ":".join(inputs.classpath + inputs.jars)]
        run(command, inputs.cwd)
        result = json.loads(report.read_text())
    errors = result["processingErrors"] + result["configurationErrors"]
    if errors:
        sys.exit(f"PMD could not analyse everything:\n{json.dumps(errors, indent=1)[:4000]}")
    return [
        Finding(v["rule"], path, v["beginline"], v["description"])
        for f in result["files"]
        for path in [relative(os.path.join(inputs.cwd, f["filename"]), inputs)]
        for v in f["violations"]
    ]


def pmd_categories(jar):
    """Rule name to the reference of the rule in its category."""
    found = {}
    with zipfile.ZipFile(jar) as archive:
        for entry in archive.namelist():
            if re.fullmatch(r"category/java/\w+\.xml", entry):
                # nosemgrep: python.lang.security.use-defused-xml-parse.use-defused-xml-parse
                for rule in ET.fromstring(archive.read(entry)).iter(f"{{{NS}}}rule"):
                    if "name" in rule.attrib:
                        found[rule.attrib["name"]] = f"{entry}/{rule.attrib['name']}"
    return found


def excluded_rules(ruleset):
    return [e.attrib["name"] for e in ruleset.iter(f"{{{NS}}}exclude")]


def without_exclusions(ruleset):
    for rule in ruleset.findall(f"{{{NS}}}rule"):
        for exclude in rule.findall(f"{{{NS}}}exclude"):
            rule.remove(exclude)
    return ruleset


def only(target, names, categories):
    """A ruleset with these rules alone, as the target configures them; a rule it keeps off stays off."""
    result = ET.Element(f"{{{NS}}}ruleset", {"name": "selected"})
    ET.SubElement(result, f"{{{NS}}}description").text = "selected"
    own = {
        r.attrib["ref"].rsplit("/", 1)[1]: r
        for r in target.findall(f"{{{NS}}}rule")
        if not r.attrib["ref"].endswith(".xml")
    }
    off = set(excluded_rules(target)) - set(own)
    for name in names:
        if name in off:
            print(f"{name}: off in the target settings")
        elif name in own:
            result.append(own[name])
        else:
            ET.SubElement(result, f"{{{NS}}}rule", {"ref": categories[name]})
    return result


# SpotBugs


def spotbugs_codes(jars):
    """Bug pattern to its code."""
    found = {}
    for jar in jars:
        with zipfile.ZipFile(jar) as archive:
            if "findbugs.xml" in archive.namelist():
                # nosemgrep: python.lang.security.use-defused-xml-parse.use-defused-xml-parse
                for bug in ET.fromstring(archive.read("findbugs.xml")).iter("BugPattern"):
                    found[bug.attrib["type"]] = bug.attrib["abbrev"]
    return found


def spotbugs(tools, inputs, exclude=None):
    """Each bug as its XML element."""
    with tempfile.TemporaryDirectory() as temp:
        report, aux = Path(temp, "report.xml"), Path(temp, "aux.txt")
        aux.write_text("\n".join(os.path.join(inputs.cwd, j) for j in inputs.classpath) + "\n")
        command = [
            tools.spotbugs,
            "-textui",
            "-effort:default",
            "-xml:withMessages",
            "-output",
            str(report),
            "-auxclasspathFromFile",
            str(aux),
            "-pluginList",
            inputs.plugins,
        ]
        if exclude:
            command += ["-exclude", str(exclude)]
        done = run(command + inputs.jars, inputs.cwd)
        if "errors occurred during analysis" in done.stderr:
            sys.exit(f"SpotBugs could not analyse everything:\n{done.stderr[-4000:]}")
        # nosemgrep: python.lang.security.use-defused-xml-parse.use-defused-xml-parse
        return ET.parse(report).getroot().findall("BugInstance")


def matches(node, bug):
    """Whether one element of a SpotBugs filter matches the bug."""

    def name(pattern, value):
        if pattern.startswith("~"):
            return re.fullmatch(pattern[1:], value) is not None
        return pattern == value

    primary = bug.find("Class[@primary='true']")
    if primary is None:
        primary = bug.find("Class")
    owner = primary.attrib["classname"]
    if node.tag in ("Match", "And"):
        return all(matches(child, bug) for child in node)
    if node.tag == "Or":
        return any(matches(child, bug) for child in node)
    if node.tag == "Class":
        return name(node.attrib["name"], owner)
    if node.tag == "Package":
        return name(node.attrib["name"], owner.rpartition(".")[0])
    if node.tag == "Source":
        line = primary.find("SourceLine")
        return line is not None and name(node.attrib["name"], line.get("sourcefile", ""))
    if node.tag == "Bug":
        return any(
            bug.attrib[a] in node.get(k, "").split(",")
            for k, a in (("code", "abbrev"), ("pattern", "type"))
        )
    sys.exit(f"Unknown element in the SpotBugs filter: {node.tag}")


def spotbugs_counts(found, bugs):
    """Count behind each exclusion: the bugs that its Match hides and no other Match hides."""
    hidden_by = [{i for i, match in enumerate(found) if matches(match, b)} for b in bugs]
    return [
        (label, sum(1 for b, by in zip(bugs, hidden_by) if by == {i} and test(b)))
        for i, match in enumerate(found)
        for label, test in exclusions(match)
    ]


def exclusions(match):
    """The exclusions of one Match: a label for each code or pattern, and a test of a bug."""
    where = " ".join(
        f"{n.tag}={n.attrib['name']}"
        for n in match.iter()
        if n.tag in ("Class", "Package", "Source")
    )
    bug = match.find("Bug")
    values = [None] if bug is None else (bug.get("code") or bug.get("pattern")).split(",")
    for value in values:
        label = " ".join(filter(None, [value, where]))
        yield (
            label,
            lambda b, v=value: (
                matches(match, b) and v in (None, b.attrib["abbrev"], b.attrib["type"])
            ),
        )


def spotbugs_finding(bug, inputs):
    line = bug.find("SourceLine")
    if line is None:
        line = bug.find(".//SourceLine")
    source = "" if line is None else line.get("sourcepath", "")
    path = next((s for s in inputs.sources if source and s.endswith("/" + source)), source)
    start = 0 if line is None else int(line.get("start", 0))
    return Finding(
        bug.attrib["abbrev"],
        path,
        start,
        f"{bug.attrib['type']}: {bug.findtext('LongMessage', '')}",
    )


# Error Prone


def errorprone_arguments(action):
    """The arguments of the tool in an ErrorProne action of aquery, which expands the params file."""
    arguments = action["arguments"]
    return arguments[arguments.index("--diagnostics") :]


def errorprone_params(arguments, report, names):
    """The arguments again, with these checks alone as errors and the report at this path."""
    kept = []
    for flag, value in zip(arguments[::2], arguments[1::2]):
        if flag == "--diagnostics":
            value = str(report)
        elif flag == "--javacopt" and re.match(r"-Xep(:|All|Disable|Ignore)|-Werror", value):
            continue
        kept += [flag, value]
    for option in ["-XepDisableAllChecks", *(f"-Xep:{n}:ERROR" for n in names)]:
        kept += ["--javacopt", option]
    return kept


def errorprone(tools, actions, inputs, names):
    """Runs these checks alone, as errors, on the inputs of the errorprone aspect's actions."""

    def one(arguments):
        with tempfile.TemporaryDirectory() as temp:
            report, params = Path(temp, "report.sarif"), Path(temp, "params")
            params.write_text("\n".join(errorprone_params(arguments, report, names)) + "\n")
            done = run([tools.errorprone, f"@{params}"], inputs.cwd)
            results = [
                r for x in json.loads(report.read_text())["runs"] for r in x.get("results", [])
            ]
            text = report.read_text()
            if re.search(r'"executionSuccessful" *: *false', text) and not results:
                sys.exit(f"Error Prone failed:\n{done.stderr[-2000:]}{text[-3000:]}")
        for result in results:
            rule, message = result.get("ruleId", ""), result["message"]["text"]
            if rule not in names:
                if result.get("level") != "error":
                    continue  # a note or a warning of javac itself
                sys.exit(f"Error Prone failed: {message}")
            place = (result.get("locations") or [{}])[0].get("physicalLocation", {})
            yield Finding(
                rule,
                place.get("artifactLocation", {}).get("uri", ""),
                place.get("region", {}).get("startLine", 0),
                message,
            )

    # The first target alone, so that an unknown name stops the run at once.
    found = list(one(actions[0]))
    with ThreadPoolExecutor(max(1, (os.cpu_count() or 2) // 2)) as pool:
        for part in pool.map(lambda a: list(one(a)), actions[1:]):
            found += part
    return found


# Bazel


def bazel(root, *arguments):
    done = subprocess.run(
        ["bazel", *arguments], cwd=root, stdout=subprocess.PIPE, text=True, check=False
    )
    if done.returncode:
        sys.exit(f"bazel {arguments[0]} failed")
    return done.stdout


def aquery(root, mnemonics, *options):
    graph = json.loads(
        bazel(
            root,
            "aquery",
            *options,
            "--include_aspects",
            "--include_file_write_contents",
            "--output=jsonproto",
            f'mnemonic("{mnemonics}", //...)',
        )
    )
    fragments = {f["id"]: f for f in graph.get("pathFragments", [])}

    def path(identifier):
        f = fragments[identifier]
        return (path(f["parentId"]) + "/" if "parentId" in f else "") + f["label"]

    outputs = {a["id"]: a["pathFragmentId"] for a in graph.get("artifacts", [])}
    for action in graph.get("actions", []):
        action["output"] = path(outputs[action["primaryOutputId"]])
    return graph.get("actions", [])


def build(root):
    """Builds the classes and the tools, and reads the inputs of the lint actions."""
    bazel(root, "build", "--norun_validations", "//...")
    # .bazelrc may leave the runfiles links out, and a tool that runs from the shell needs them.
    bazel(
        root,
        "build",
        "--norun_validations",
        "--build_runfile_links",
        "//...",
        "@maven//:com_h3xstream_findsecbugs_findsecbugs_plugin",
        "@maven//:com_mebigfatguy_sb_contrib_sb_contrib",
    )
    execroot = bazel(root, "info", "execution_root").strip()
    actions = aquery(root, "Pmd|SpotBugs|FileWrite")
    written = {
        a["output"]: a.get("fileContents", "") for a in actions if a["mnemonic"] == "FileWrite"
    }
    sources, classpath, jars, plugins = {}, {}, {}, ""
    for action in actions:
        arguments = action.get("arguments", [])
        if action["mnemonic"] == "Pmd":
            listed = arguments[arguments.index("--file-list") + 1]
            sources.update(dict.fromkeys(filter(None, written[listed].split(","))))
            if "--aux-classpath" in arguments:  # absent when the classpath is empty
                classpath.update(
                    dict.fromkeys(arguments[arguments.index("--aux-classpath") + 1].split(":"))
                )
        elif action["mnemonic"] == "SpotBugs":
            at = arguments.index("-pluginList")
            plugins = arguments[at + 1]
            jars.update(dict.fromkeys(a for a in arguments[at + 2 :] if a.endswith(".jar")))
    if not sources or not jars:
        sys.exit("bazel aquery shows no lint actions")
    inputs = Inputs(
        execroot, list(sources), [j for j in classpath if j not in jars], list(jars), plugins
    )
    bin_ = Path(root, "bazel-bin/tools/build")
    tools = Tools(*(str(bin_ / n) for n in ("pmd_cli", "spotbugs_cli", "errorprone_action")))
    return tools, inputs


def pmd_jar(root):
    execroot = bazel(root, "info", "execution_root").strip()
    found = sorted(Path(root, "bazel-bin/tools/build").glob("pmd_cli.runfiles/**/*pmd-java-*.jar"))
    if not found:
        sys.exit(f"No pmd-java jar in the runfiles of pmd_cli ({execroot})")
    return found[0]


# The three modes


def audit(tools, inputs, pmd_file, spotbugs_file):
    """Count behind each exclusion, as (label, count)."""
    # nosemgrep: python.lang.security.use-defused-xml-parse.use-defused-xml-parse
    ruleset = ET.parse(pmd_file).getroot()
    names = excluded_rules(ruleset)
    hidden = collections.Counter(f.rule for f in pmd(tools, inputs, without_exclusions(ruleset)))
    counts = [(f"pmd {n}", hidden[n]) for n in names]
    # nosemgrep: python.lang.security.use-defused-xml-parse.use-defused-xml-parse
    found = ET.parse(spotbugs_file).getroot().findall("Match") if inputs.jars else []
    if found:
        counts += [
            (f"spotbugs {label}", count)
            for label, count in spotbugs_counts(found, spotbugs(tools, inputs))
        ]
    return counts


def report_audit(counts):
    table = "\n".join(f"{count:6}  {label}" for label, count in counts)
    print(table)
    empty = [label for label, count in counts if not count]
    verdict = f"{len(empty)} exclusions hide nothing: {', '.join(empty)}" if empty else ""
    if verdict:
        print(f"\n{verdict}")
    # GitHub shows this file on the page of the run; the log of a scheduled job goes unread.
    if summary := os.environ.get("GITHUB_STEP_SUMMARY"):
        with open(summary, "a", encoding="utf-8") as out:
            out.write("\n\n".join(filter(None, [verdict, f"```text\n{table}\n```"])) + "\n")
    return 1 if empty else 0


def target(root, names, paths, count):
    tools, inputs = build(root)
    categories = pmd_categories(pmd_jar(root))
    plugins = inputs.plugins.split(":")
    jars = [
        os.path.join(inputs.cwd, j)
        for j in plugins + inputs.classpath
        if j in plugins or re.search(r"/(processed_)?spotbugs-\d[^/]*\.jar$", j)
    ]
    jars += map(
        str,
        Path(root, "bazel-bin/tools/build").glob("spotbugs_cli.runfiles/**/*spotbugs-[0-9]*.jar"),
    )
    codes = spotbugs_codes(jars)
    ours = [n for n in names if n in categories]
    bugs = [n for n in names if n in codes or n in codes.values()]
    checks = [n for n in names if n not in ours and n not in bugs]
    found = []
    # Error Prone first: an unknown name must stop the run before the slow analyses.
    if checks:
        bazel(root, "build", "--config=errorprone", "//...")
        actions = [
            errorprone_arguments(a) for a in aquery(root, "ErrorProne", "--config=errorprone")
        ]
        print(f"Error Prone: {', '.join(checks)}", file=sys.stderr)
        found += errorprone(tools, actions, inputs, checks)
    if ours:
        ruleset = only(
            # nosemgrep: python.lang.security.use-defused-xml-parse.use-defused-xml-parse
            ET.parse(Path(root, "tools/build/pmd-target.xml")).getroot(),
            ours,
            categories,
        )
        if ruleset.findall(f"{{{NS}}}rule"):
            found += pmd(tools, inputs, ruleset)
    if bugs:
        for bug in spotbugs(tools, inputs, Path(root, "tools/build/spotbugs-target.xml")):
            if bug.attrib["abbrev"] in bugs or bug.attrib["type"] in bugs:
                finding = spotbugs_finding(bug, inputs)
                name = bug.attrib["type"] if bug.attrib["type"] in bugs else finding.rule
                found.append(Finding(name, finding.path, finding.line, finding.message))
    # XPath sees no path, so the ruleset knows test code only by its file name and imports.
    found = [f for f in found if not (f.rule == "AvoidDuplicateLiterals" and "src/test/" in f.path)]
    under = [os.path.normpath(p) for p in paths]
    found = sorted(
        {
            f
            for f in found
            if not under
            or any(p == "." or f.path == p or f.path.startswith(p + "/") for p in under)
        },
        key=lambda f: (f.path, f.line, f.rule),
    )
    if count:
        totals = collections.Counter(f.rule for f in found)
        for name in names:
            print(f"{totals[name]:6}  {name}")
        return 0
    for f in found:
        print(f"{f.path}:{f.line}: {f.rule}: {f.message}")
    print(f"{len(found)} findings")
    return 1 if found else 0


def main(argv=None):
    parser = argparse.ArgumentParser(prog="mise run lint:exclusions", description=__doc__)
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument("--target", action="store_true", help="findings under the target settings")
    mode.add_argument("--count", action="store_true", help="their counts, and exit 0")
    parser.add_argument("--rule", action="append", default=[], help="rules, codes or checks: A,B")
    parser.add_argument("--path", action="append", default=[], help="only findings under this path")
    options = parser.parse_args(argv)
    names = list(dict.fromkeys(n for r in options.rule for n in r.split(",") if n))
    root = str(Path(__file__).resolve().parents[3])
    if options.target or options.count:
        if not names:
            parser.error("--target and --count need --rule")
        return target(root, names, options.path, options.count)
    if names or options.path:
        parser.error("--rule and --path need --target or --count")
    tools, inputs = build(root)
    return report_audit(
        audit(
            tools,
            inputs,
            Path(root, "tools/build/pmd.xml"),
            Path(root, "tools/build/spotbugs-exclude.xml"),
        )
    )


if __name__ == "__main__":
    sys.exit(main())
