# SPDX-License-Identifier: MIT
"""Checks that each rule or view has its cases, and runs the cases with the real Vale in a staged
tree: our styles, the four grammars and a .vale.ini with only the StylesPath."""

import os
import shutil
import subprocess
import sys
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import vale_cases as vc

VALE = os.path.abspath(os.environ["VALE"])
KIND = os.environ["KIND"]
TARGETS = os.environ["TARGETS"].split()
CASES = os.environ["CASES"].split()
STYLES = os.environ["STYLES"].split()
GRAMMARS = os.environ["GRAMMARS"].split()
TMP = Path(os.environ["TEST_TMPDIR"])


def stage(root):
    """Copies the styles, the grammars and the cases into root, with the paths of the repository."""
    shutil.rmtree(root, ignore_errors=True)
    for path in STYLES + CASES:
        (root / path).parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(path, root / path)
    grammars = root / vc.STYLES / "config" / "grammars"
    grammars.mkdir(parents=True, exist_ok=True)
    for path in GRAMMARS:
        shutil.copyfile(path, grammars / f"{Path(path).stem}.wasm")
    (root / ".vale.ini").write_text(vc.ini_text())
    for folder in ("home", "config"):
        (root / folder).mkdir()


def run_vale(cases):
    """Runs `vale test` on the case files in a new staged tree; returns the command and the run."""
    root = TMP / "tree"
    stage(root)
    env = {"PATH": "", "HOME": str(root / "home"), "XDG_CONFIG_HOME": str(root / "config")}
    command = [VALE, f"--config={root / '.vale.ini'}", "test", *cases]
    # Bazel gives the path of Vale in the environment, and the test starts no shell
    # nosemgrep: python.lang.security.audit.dangerous-subprocess-use-tainted-env-args.dangerous-subprocess-use-tainted-env-args
    run = subprocess.run(command, cwd=root, env=env, capture_output=True, text=True, check=False)
    return command, run


def outputs(command, run):
    return (
        f"command: {command}\nexit code: {run.returncode}\n"
        f"stdout:\n{run.stdout}\nstderr:\n{run.stderr}"
    )


class Cases(unittest.TestCase):
    def test_each_rule_has_cases(self):
        names, nested = vc.names_of(KIND, TARGETS)
        files = {path: Path(path).read_text() for path in CASES}
        found = vc.lacks(KIND, names, nested, files)
        lines = [f"{name}: {', '.join(what)}" for name, what in sorted(found.items())]
        self.assertEqual(found, {}, "Each rule or view must have its cases:\n" + "\n".join(lines))

    def test_the_cases_pass(self):
        if not CASES:
            self.fail("The target has no case file, so the test does not start Vale.")
        command, run = run_vale(CASES)
        report = outputs(command, run)
        if vc.grammar_missing(run.stdout + run.stderr):
            self.fail(f"A grammar is not in the staged tree: this is not a missing case.\n{report}")
        if run.returncode == 1:
            self.fail(f"A case failed.\n{report}")
        if run.returncode != 0:
            self.fail(f"Vale did not run the cases: this is not a missing case.\n{report}")


if __name__ == "__main__":
    unittest.main()
