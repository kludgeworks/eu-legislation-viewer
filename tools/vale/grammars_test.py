# SPDX-License-Identifier: MIT
"""Proves that Vale loads each grammar that Bazel gives it: no alert in a string that holds a
comment delimiter, an alert there without the grammar, and the warning of Vale then."""

import json
import os
import re
import shutil
import subprocess
import unittest
from pathlib import Path

VALE = os.path.abspath(os.environ["VALE"])
VALE_INI = os.path.abspath(os.environ["VALE_INI"])
GRAMMARS = {Path(p).stem: os.path.abspath(p) for p in os.environ["GRAMMARS"].split()}
VIEW = next(
    os.path.abspath(p)
    for p in os.environ["STYLES"].split()
    if p.endswith("styles/config/views/ApiDocProse.yml")
)
TMP = Path(os.environ["TEST_TMPDIR"])
DELIMITERS = "comments are read by their delimiters"

PROBE_RULE = """extends: existence
message: "'%s' is a probe."
level: error
tokens:
  - zzprobe
"""

INI = """StylesPath = {styles}
MinAlertLevel = warning
Grammars = java, javascript, css, kotlin

[*.{{java,js,css}}]
BasedOnStyles = Probe

[*.kt]
View = ApiDocProse
BasedOnStyles = Probe
"""

# For each grammar: the file name, its text, the line of the comment, and the line of a string
# that holds a comment delimiter. Only the grammar knows that this string is not a comment.
SOURCES = {
    "java": (
        "Probe.java",
        ["class Probe {", "  // zzprobe", '  String s = "a // zzprobe";', "}"],
        2,
        3,
    ),
    "javascript": ("probe.js", ["// zzprobe", 'const s = "a // zzprobe";'], 1, 2),
    "css": ("probe.css", ["/* zzprobe */", '.a::before { content: "a /* zzprobe */"; }'], 1, 2),
    "kotlin": ("Probe.kt", ['fun page() = Prose("zzprobe")', 'val other = "zzprobe"'], 1, None),
}


def tree(name, without=None):
    """Writes a tree with the Probe style, the view and the grammars, less the one to leave out."""
    root = TMP / name
    shutil.rmtree(root, ignore_errors=True)
    styles = root / "styles"
    (styles / "Probe").mkdir(parents=True)
    (styles / "Probe" / "Word.yml").write_text(PROBE_RULE)
    (styles / "config" / "views").mkdir(parents=True)
    shutil.copyfile(VIEW, styles / "config" / "views" / "ApiDocProse.yml")
    (styles / "config" / "grammars").mkdir(parents=True)
    for grammar, wasm in GRAMMARS.items():
        if grammar != without:
            shutil.copyfile(wasm, styles / "config" / "grammars" / f"{grammar}.wasm")
    (root / ".vale.ini").write_text(INI.format(styles=styles))
    for folder in ("home", "config"):
        (root / folder).mkdir()
    return root


def vale(root, source):
    env = {"PATH": "", "HOME": str(root / "home"), "XDG_CONFIG_HOME": str(root / "config")}
    command = [VALE, f"--config={root / '.vale.ini'}", "--output=JSON", str(source)]
    # Bazel gives the path of Vale in the environment, and the test starts no shell
    # nosemgrep: python.lang.security.audit.dangerous-subprocess-use-tainted-env-args.dangerous-subprocess-use-tainted-env-args
    run = subprocess.run(command, cwd=root, env=env, capture_output=True, text=True, check=False)
    return command, run


def outputs(command, run):
    return (
        f"command: {command}\nexit code: {run.returncode}\n"
        f"stdout:\n{run.stdout}\nstderr:\n{run.stderr}"
    )


class GrammarsTest(unittest.TestCase):
    def alerts(self, command, run):
        """Gives (check, line, column) of each alert, or fails when Vale did not run."""
        report = outputs(command, run)
        if run.returncode not in (0, 1):
            self.fail(f"Vale did not run: this is not a missing case.\n{report}")
        try:
            answer = json.loads(run.stdout)
        except ValueError:
            answer = None
        if not isinstance(answer, dict) or not all(isinstance(v, list) for v in answer.values()):
            self.fail(f"Vale printed output that the test cannot read.\n{report}")
        alerts = [a for file_alerts in answer.values() for a in file_alerts]
        return [(a.get("Check"), a.get("Line"), (a.get("Span") or [None])[0]) for a in alerts]

    def check(self, grammar):
        file_name, lines, line, string = SOURCES[grammar]
        column = lines[line - 1].index("zzprobe") + 1
        text = "\n".join(lines) + "\n"

        root = tree(f"{grammar}-with")
        source = root / file_name
        source.write_text(text)
        command, run = vale(root, source)
        report = outputs(command, run)
        found = self.alerts(command, run)
        self.assertEqual(found, [("Probe.Word", line, column)], f"grammar {grammar}\n{report}")
        self.assertNotIn(DELIMITERS, run.stdout + run.stderr, report)

        bare = tree(f"{grammar}-without", without=grammar)
        bare_source = bare / file_name
        bare_source.write_text(text)
        bare_command, bare_run = vale(bare, bare_source)
        if string is not None:
            bare_lines = [found_line for _, found_line, _ in self.alerts(bare_command, bare_run)]
            self.assertIn(
                string,
                bare_lines,
                f"without the grammar {grammar}, Vale must read the string as a comment\n"
                f"{outputs(bare_command, bare_run)}",
            )
        named = re.compile(rf"\b{re.escape(grammar)}\b.*{re.escape(DELIMITERS)}")
        warnings = [w for w in bare_run.stderr.splitlines() if named.search(w)]
        if bare_run.returncode not in (0, 1) or not warnings:
            self.fail(
                f"The test cannot prove that Vale loaded the grammar {grammar}.\n"
                f"With the grammar:\n{report}\n"
                f"Without the grammar:\n{outputs(bare_command, bare_run)}"
            )
        print(f"grammar {grammar}: loaded; without it: {warnings[0].strip()}")

    def test_java(self):
        self.check("java")

    def test_javascript(self):
        self.check("javascript")

    def test_css(self):
        self.check("css")

    def test_kotlin(self):
        self.check("kotlin")

    def test_the_ini_names_these_grammars(self):
        lines = Path(VALE_INI).read_text().splitlines()
        named = [ln.split("=", 1)[1] for ln in lines if re.match(r"\s*Grammars\s*=", ln)]
        self.assertEqual(len(named), 1, f"{VALE_INI} must have one Grammars line")
        names = sorted(n.strip() for n in named[0].split(","))
        methods = sorted(m[len("test_") :] for m in dir(self) if m.startswith("test_"))
        methods.remove("the_ini_names_these_grammars")
        self.assertEqual(names, methods)
        self.assertEqual(sorted(GRAMMARS), methods, "the grammars that Bazel gives the test")


if __name__ == "__main__":
    unittest.main()
