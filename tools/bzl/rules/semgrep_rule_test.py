# SPDX-License-Identifier: MIT
"""Runs the cases of a Semgrep rule file with the engine of Bazel (class RuleCases), or the self-test (Harness)."""

import functools
import json
import os
import re
import shutil
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))

import semgrep_cases as cases
import semgrep_engine as engine

NOT_A_CASE = "The engine did not run as expected (this is not a missing case)"


def engine_environment():
    """The engine environment of conventions 3 and 5, with directories of a new folder below TEST_TMPDIR."""
    root = tempfile.mkdtemp(dir=os.environ["TEST_TMPDIR"])
    return {
        "PATH": "",
        "HOME": f"{root}/home",
        "XDG_CONFIG_HOME": f"{root}/config",
        "SEMGREP_SEND_METRICS": "off",
        "SEMGREP_ENABLE_VERSION_CHECK": "0",
        "SSL_CERT_FILE": os.path.abspath(os.environ["SEMGREP_CA_BUNDLE"]),
    }


def stage(rule_file, case_files):
    """Copy the rule file as rules.yaml and each case file without `.case` into a new directory."""
    stem = Path(rule_file).name.split(".")[0]
    directory = tempfile.mkdtemp(dir=os.environ["TEST_TMPDIR"])
    shutil.copyfile(rule_file, os.path.join(directory, cases.RULE_FILE))
    for case_file in case_files:
        name = Path(case_file).name
        if not re.fullmatch(rf"{re.escape(stem)}\.[^/]+\.case", name):
            raise ValueError(f"the case file {case_file} does not have the name {stem}.<ext>.case")
        shutil.copyfile(case_file, os.path.join(directory, name.removesuffix(".case")))
    return directory


def run_engine(arguments, directory):
    """Start the engine in the staged directory. Return the exit code, stdout and stderr."""
    core = os.path.abspath(os.environ["SEMGREP_CORE"])
    files = [os.path.abspath(path) for path in os.environ["SEMGREP_CORE_FILES"].split()]
    executable, argv = engine.command(core, files, "osemgrep", arguments)
    # The paths come from Bazel and not from a user.
    result = subprocess.run(
        # nosemgrep: python.lang.security.audit.dangerous-subprocess-use-tainted-env-args.dangerous-subprocess-use-tainted-env-args
        argv,
        executable=executable,
        env=engine_environment(),
        cwd=directory,
        capture_output=True,
        text=True,
        check=False,
    )
    return result.returncode, result.stdout, result.stderr


def read(arguments, directory, codes, reader):
    """Start the engine and read its stdout. Another exit code or output that cannot be read fails."""
    code, stdout, stderr = run_engine(arguments, directory)
    try:
        if code not in codes:
            raise ValueError(f"the exit code is not one of {codes}")
        return code, reader(stdout)
    except ValueError as error:
        message = f"{NOT_A_CASE}: {arguments} exited {code}: {error}"
        raise AssertionError(f"{message}\nstdout:\n{stdout}\nstderr:\n{stderr}") from error


def run_cases(directory, names):
    """Run `test --json .`. Return the exit code, the JSON output and the checks of the rule file."""

    def reader(stdout):
        output = json.loads(stdout)
        return output, cases.result_of(output, directory, names)[1]

    code, (output, checks) = read(["test", "--json", "."], directory, (0, 1), reader)
    return code, output, checks


def ids_of(directory):
    return read(["show", "dump-config", cases.RULE_FILE], directory, (0,), cases.rule_ids)[1]


def case_texts(directory, case_names):
    """The lines and the annotations of each staged case file."""
    texts = {name: Path(directory, name).read_text() for name in case_names}
    return {name: (text.splitlines(), cases.annotations(text)) for name, text in texts.items()}


@functools.cache
def staged_cases():
    """Stage the rule file and the case files of the target, and run their cases one time."""
    rule_file = os.path.abspath(os.environ["SEMGREP_RULES"])
    case_files = [os.path.abspath(path) for path in os.environ["SEMGREP_CASES"].split()]
    if not case_files:
        raise AssertionError(f"The rule file {rule_file} has no case file.")
    directory = stage(rule_file, case_files)
    names = [Path(path).name.removesuffix(".case") for path in case_files]
    return directory, names, run_cases(directory, names)


class RuleCases(unittest.TestCase):
    def test_the_engine_ran_the_cases(self):
        _directory, _names, (_code, output, _checks) = staged_cases()
        self.assertEqual(output.get("config_missing_tests"), [], f"{NOT_A_CASE}: {output}")

    def test_the_cases_pass(self):
        _directory, _names, (code, _output, checks) = staged_cases()
        failed = [
            f"{rule_id} in {name}: expected lines {lines.get('expected_lines')}, "
            f"reported lines {lines.get('reported_lines')}"
            for rule_id, check in checks.items()
            if check.get("passed") is not True
            for name, lines in check["matches"].items()
        ]
        self.assertEqual(failed, [], "\n".join(failed))
        self.assertEqual(code, 0, f"`test --json .` exited {code} with all checks passed: {checks}")

    def test_each_rule_has_cases(self):
        directory, names, (_code, _output, checks) = staged_cases()
        text_rules = os.environ.get("SEMGREP_TEXT_RULES", "").split()
        missing = cases.lacks(ids_of(directory), checks, case_texts(directory, names), text_rules)
        lines = [f"{rule_id} lacks {', '.join(what)}" for rule_id, what in missing.items()]
        self.assertEqual(missing, {}, "\n".join(lines))


HARNESS_RULES = """rules:
  - {id: tested, languages: [python], message: m, severity: ERROR, pattern: bad()}
  - {languages: [python], message: m, severity: ERROR, id: reordered, pattern: worse()}
  - {id: tested-too, languages: [python], message: m, severity: ERROR, pattern: awful()}
"""
HARNESS_CASES = (
    "# ruleid: tested\nbad()\n# ok: tested\ngood()\n"
    "# ruleid: tested-too\nawful()\n# ok: tested-too-long\nfine()\n"
)


class Harness(unittest.TestCase):
    def test_the_inventory_of_a_run(self):
        source = tempfile.mkdtemp(dir=os.environ["TEST_TMPDIR"])
        Path(source, "rules.yaml").write_text(HARNESS_RULES)
        Path(source, "rules.py.case").write_text(HARNESS_CASES)
        directory = stage(f"{source}/rules.yaml", [f"{source}/rules.py.case"])
        self.assertEqual(sorted(os.listdir(directory)), ["rules.py", "rules.yaml"])
        _code, _output, checks = run_cases(directory, ["rules.py"])
        ids = ids_of(directory)
        self.assertEqual(ids, ["tested", "reordered", "tested-too"])
        bare = (
            {"tested", "tested-too"} <= set(checks) <= {"tested", "tested-too", "tested-too-long"}
        )
        self.assertTrue(bare, list(checks))
        missing = cases.lacks(ids, checks, case_texts(directory, ["rules.py"]), [])
        self.assertEqual(
            missing,
            {
                "reordered": [cases.LACKS_CHECK, cases.LACKS_RULEID, cases.LACKS_OK],
                "tested-too": [cases.LACKS_OK],
                "tested-too-long": [cases.LACKS_RULE],
            },
        )

    def test_the_start_of_the_engine(self):
        environment = engine_environment()
        self.assertEqual(environment["PATH"], "")
        self.assertNotIn("LD_LIBRARY_PATH", environment)
        bundle = environment["SSL_CERT_FILE"]
        self.assertTrue(os.path.isabs(bundle) and os.path.isfile(bundle), bundle)
        libs, loader = "/w/semgrep/bin/libs", "/m/lib/ld-musl-x86_64.so.1"
        core, files = "/w/semgrep/bin/semgrep-core", [f"{libs}/libgmp.so.10", loader]
        started = [loader, "--library-path", libs, "--argv0", "osemgrep", core, "-x"]
        self.assertEqual(engine.command(core, files, "osemgrep", ["-x"]), (loader, started))
        self.assertEqual(
            engine.command(core, files[:1], "osemgrep", ["-x"]), (core, ["osemgrep", "-x"])
        )


if __name__ == "__main__":
    unittest.main()
