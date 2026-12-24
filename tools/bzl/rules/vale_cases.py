# SPDX-License-Identifier: MIT
"""Reads our Vale case files and finds what a rule or a view lacks. No function starts a process."""

import re
from typing import NamedTuple

STYLES = "tools/vale/styles/"
VIEWS = STYLES + "config/views/"
TESTS = "tools/vale/tests/"
KEYS = ("about", "rule", "view", "format", "input", "want")
DELIMITERS = "comments are read by their delimiters"
# In two parts, so that REUSE does not read it as the license of this file
SPDX = "# SPDX" + "-License-Identifier:"
NO_FILE = "no case file"
NO_REPORT = "no case that reports"
NO_SILENCE = "no case that does not report"
NO_TARGET = "a case file with no rule or view of this name"
NESTED = "a file in a subfolder: the layout is flat"
RULE_PATH = re.compile(r"\.\./\.\./styles/(\w+)/(\w+)\.yml")
ALERT = re.compile(r"\d+:\d+:(\w+\.\w+):.+")
KEY = re.compile(r"  (\w+): ?(.*)")


class Case(NamedTuple):
    name: str
    rule: str
    view: str | None
    format: str | None
    want: tuple[str, ...]


def cases_of(text, file):
    """Returns the cases of one case file, and raises with the file and the line for a bad line."""
    cases, case, block, start = [], None, None, 0

    def fail(number, what):
        raise ValueError(f"{file}:{number}: {what}")

    def close():
        if case is None:
            return
        if "rule" not in case:
            fail(start, "a case with no rule")
        if "want" not in case:
            fail(start, "a case with no want")
        if case["want"] == "|" and not case["alerts"]:
            fail(start, "a want block with no alert")
        fields = {k: case.get(k) for k in ("name", "rule", "view", "format")}
        cases.append(Case(**fields, want=tuple(case["alerts"])))

    lines = text.splitlines()
    if not lines or not lines[0].startswith(SPDX):
        fail(1, "line 1 is not the SPDX comment")
    for number, line in enumerate(lines[1:], start=2):
        if block and line.startswith("    "):
            if block == "want":
                if not ALERT.fullmatch(line[4:]):
                    fail(number, "a want line that is not an alert")
                case["alerts"].append(line[4:])
            continue
        if line == "":
            continue
        block = None
        if line.startswith("#"):
            continue
        if line.startswith("- name:"):
            close()
            case, start = {"name": line[len("- name:") :].strip(), "alerts": []}, number
            continue
        match = KEY.fullmatch(line)
        if case is None or not match:
            fail(number, "a line that the layout does not allow")
        key, value = match.groups()
        if key not in KEYS:
            fail(number, f"the key {key} is not of the set {', '.join(KEYS)}")
        if key in case:
            fail(number, f"a second {key} in one case")
        if value.startswith(("[", "{")):
            fail(number, "a flow list or map")
        if key == "rule":
            rule = RULE_PATH.fullmatch(value)
            if not rule:
                fail(number, "a rule that is not ../../styles/<Style>/<Rule>.yml")
            value = ".".join(rule.groups())
        elif key == "want":
            if value not in ("|", "''", '""'):
                fail(number, "a want that is not a block or empty")
            block = "want" if value == "|" else None
        elif key == "input" and value == "|":
            block = "input"
        case[key] = value
    close()
    return cases


def _name(remainder):
    return remainder.removesuffix(".yml").replace("/", ".")


def names_of(kind, paths):
    """Returns the names of the rules (kind "rule") or views (kind "view"), and the nested paths."""
    prefix, depth = (VIEWS, 0) if kind == "view" else (STYLES, 1)
    names, nested = [], []
    for path in paths:
        remainder = path[path.index(prefix) + len(prefix) :]
        flat = remainder.count("/") == depth
        (names if flat else nested).append(_name(remainder) if flat else path)
    return sorted(names), sorted(nested)


def lacks(kind, names, nested, files):
    """Maps each rule or view that is not complete to what it lacks; files maps a path to its text."""
    prefix = VIEWS if kind == "view" else STYLES
    nested_names = {_name(p.split(prefix)[-1]) for p in nested}
    by_name, found = {}, {}
    for path, text in files.items():
        remainder = path.split(TESTS)[-1].removesuffix(".test.yml")
        if kind == "view":
            remainder = remainder.removeprefix("views/")
        name = remainder.replace("/", ".")
        if name in names:
            by_name[name] = cases_of(text, path)
        elif name not in nested_names:
            found[path] = [NO_TARGET]
    for name in names:
        if name not in by_name:
            found[name] = [NO_FILE]
            continue
        if kind == "view":
            own = [c for c in by_name[name] if c.view == name]
            reports = any(c.want for c in own)
        else:
            own = [c for c in by_name[name] if c.rule == name]
            reports = any(a.split(":")[2] == name for c in own for a in c.want)
        missing = [NO_REPORT] if not reports else []
        missing += [NO_SILENCE] if not any(not c.want for c in own) else []
        if missing:
            found[name] = missing
    for path in nested:
        found[path] = [NESTED]
    return found


def grammar_missing(output):
    """True if Vale warned that a grammar is not installed."""
    return DELIMITERS in output


def ini_text():
    """The text of the .vale.ini of the staged tree."""
    return "StylesPath = tools/vale/styles\n"
