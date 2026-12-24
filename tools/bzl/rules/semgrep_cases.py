# SPDX-License-Identifier: MIT
"""Read the output of `semgrep test --json` and `semgrep show dump-config`, and find what each rule lacks.

These functions start no process. A ValueError from result_of or rule_ids means that the output
cannot be read: it is not a missing case.
"""

import os
import re

RULE_FILE = "rules.yaml"
LACKS_CHECK = "a check that passes"
LACKS_RULEID = "a `ruleid` case that the rule reports"
LACKS_OK = "an `ok` case on a line of code in a file where the rule reports"
LACKS_RULE = "a rule in the rule file (a case, a check or text_rules names this id)"

_ID = r"[A-Za-z0-9_.\-]+"
_ANNOTATION = re.compile(
    rf"^\s*(?:#|//|/\*|\*|--|<!--)\s*(ruleid|ok)\s*:\s*({_ID}(?:\s*,\s*{_ID})*)"
)
_DUMP_ID = re.compile(r'Rule\.id\s*=\s*\("((?:[^"\\]|\\.)*)"')


def _same_path(directory, key, name):
    """True when the key and the staged file name, both absolute against the directory, are one file."""
    path, target = os.path.join(directory, key), os.path.join(directory, name)
    return os.path.realpath(path) == os.path.realpath(target)


def result_of(output, directory, case_files):
    """Return the result of the staged rule file and its checks, with `matches` keyed by case file name.

    `output` is the parsed JSON of `test --json .`. The keys of the output are paths: each is compared
    as a real path, absolute against the staged directory.
    """
    directory = os.path.abspath(directory)
    results = output.get("results", {}) if isinstance(output, dict) else {}
    keys = [key for key in results if _same_path(directory, key, RULE_FILE)]
    if len(keys) != 1:
        raise ValueError(f"{len(keys)} keys of `results` are {RULE_FILE}: {output!r}")
    result = results[keys[0]]
    checks = {}
    for rule_id, check in result.get("checks", {}).items():
        matches = {}
        for key, entry in check.get("matches", {}).items():
            names = [name for name in case_files if _same_path(directory, key, name)]
            if len(names) != 1:
                raise ValueError(f"{key!r} in `matches` of {rule_id} is not a staged case file")
            matches[names[0]] = entry
        checks[rule_id] = {**check, "matches": matches}
    return result, checks


def rule_ids(dump):
    """Return the ids of a `show dump-config` output, in their order."""
    if "invalid_rules = [];" not in dump:
        raise ValueError(f"the dump-config output has no `invalid_rules = [];`:\n{dump}")
    ids = _DUMP_ID.findall(dump)
    if not ids:
        raise ValueError(f"the dump-config output has no rule id:\n{dump}")
    return ids


def annotations(text):
    """Return (kind, id, target line) for each annotation of one case file; the target is the next line."""
    found = []
    for number, line in enumerate(text.splitlines(), start=1):
        match = _ANNOTATION.match(line)
        if match:
            for rule_id in match.group(2).split(","):
                found.append((match.group(1), rule_id.strip(), number + 1))
    return found


def comment_only(line):
    """True for a line whose first characters after white space start a comment."""
    return line.lstrip().startswith(("#", "//", "/*", "*"))


def _ok_counts(rule_id, lines, notes, reported, text_rules):
    """True when the file has an `ok` annotation of the rule on a line of code that the rule passes over."""
    for kind, note_id, target in notes:
        if kind != "ok" or note_id != rule_id or not 1 <= target <= len(lines):
            continue
        line = lines[target - 1]
        if not line.strip() or _ANNOTATION.match(line) or target in reported:
            continue
        if rule_id in text_rules or not comment_only(line):
            return True
    return False


def lacks(ids, checks, files, text_rules):
    """Return, for each rule id that is not complete, the list of what it lacks.

    `checks` is the second value of result_of. `files` maps each staged case file name to
    (its lines, its annotations). `text_rules` are the ids of the rules whose cases are comment lines.
    """
    missing = {}
    for rule_id in ids:
        check = checks.get(rule_id)
        found = []
        if not check or check.get("passed") is not True:
            found.append(LACKS_CHECK)
        reporting = []
        for name, entry in (check or {}).get("matches", {}).items():
            expected, reported = entry.get("expected_lines", []), entry.get("reported_lines", [])
            lines, notes = files.get(name, ([], []))
            cases = {t for kind, i, t in notes if kind == "ruleid" and i == rule_id}
            if expected and sorted(expected) == sorted(reported) and cases & set(reported):
                reporting.append((lines, notes, reported))
        if not reporting:
            found.append(LACKS_RULEID)
        if not any(_ok_counts(rule_id, *r, text_rules) for r in reporting):
            found.append(LACKS_OK)
        if found:
            missing[rule_id] = found
    for name, (lines, notes) in files.items():
        for _kind, note_id, target in notes:
            if target > len(lines):
                note = f"a target line for the annotation on {name} line {target - 1}"
                missing.setdefault(note_id, []).append(note)
    named = set(checks) | set(text_rules) | {n[1] for _l, notes in files.values() for n in notes}
    for unknown in sorted(named - set(ids)):
        missing.setdefault(unknown, []).append(LACKS_RULE)
    return missing
