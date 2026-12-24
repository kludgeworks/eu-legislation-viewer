# SPDX-License-Identifier: MIT
"""Tests that the engine of Semgrep starts from the files that Bazel gives, with no tool of the machine."""

import importlib.util
import json
import os
import struct
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

ENGINE_PATH = Path(__file__).resolve().parents[1] / "bzl" / "rules" / "semgrep_engine.py"
spec = importlib.util.spec_from_file_location("semgrep_engine", ENGINE_PATH)
semgrep_engine = importlib.util.module_from_spec(spec)
spec.loader.exec_module(semgrep_engine)

CORE = os.path.abspath(os.environ["SEMGREP_CORE"])
CORE_FILES = [os.path.abspath(path) for path in os.environ["SEMGREP_CORE_FILES"].split()]
CA_BUNDLE = os.path.abspath(os.environ["SEMGREP_CA_BUNDLE"])

RULES = """rules:
  - languages: [python]
    message: Do not call spike.
    severity: ERROR
    id: spike-rule
    pattern: spike()
"""
CASES = """# ruleid: spike-rule
spike()
# ok: spike-rule
spoke()
"""
SELF_NAMES = ("libc.", "libpthread.", "librt.", "libm.", "libdl.", "libutil.", "libxnet.")
RULEID_LINE = CASES.splitlines().index("# ruleid: spike-rule") + 2
OK_LINE = CASES.splitlines().index("# ok: spike-rule") + 2
CONTRACT = "This is the Linux runtime contract of the engine, not a defect of a rule."


def base_environment():
    """The environment of conventions 3: no PATH, and HOME and XDG_CONFIG_HOME of the test."""
    root = tempfile.mkdtemp(dir=os.environ["TEST_TMPDIR"])
    return {"PATH": "", "HOME": f"{root}/home", "XDG_CONFIG_HOME": f"{root}/config"}


def engine_environment():
    environment = base_environment()
    environment.update(
        SEMGREP_SEND_METRICS="off", SEMGREP_ENABLE_VERSION_CHECK="0", SSL_CERT_FILE=CA_BUNDLE
    )
    return environment


def elf_headers(path):
    """Return (PT_INTERP or None, the DT_NEEDED names) of a 64-bit little-endian ELF file."""
    data = Path(path).read_bytes()
    if data[4] != 2 or data[5] != 1:
        raise AssertionError(f"{path} is not a 64-bit little-endian ELF file")
    (phoff,) = struct.unpack_from("<Q", data, 0x20)
    phentsize, phnum = struct.unpack_from("<HH", data, 0x36)
    interp, dynamic, loads = None, None, []
    for i in range(phnum):
        kind, _, offset, vaddr, _, filesz, _, _ = struct.unpack_from(
            "<IIQQQQQQ", data, phoff + i * phentsize
        )
        if kind == 3:
            interp = data[offset : offset + filesz].rstrip(b"\0").decode()
        elif kind == 2:
            dynamic = (offset, filesz)
        elif kind == 1:
            loads.append((vaddr, offset, filesz))
    if dynamic is None:
        return interp, []
    entries = [struct.unpack_from("<qQ", data, dynamic[0] + at) for at in range(0, dynamic[1], 16)]
    strtab = next(o + v - a for t, v in entries if t == 5 for a, o, n in loads if a <= v < a + n)
    names = []
    for tag, value in entries:
        if tag == 0:
            break
        if tag == 1:
            names.append(data[strtab + value : data.index(b"\0", strtab + value)].decode())
    return interp, names


class EngineTest(unittest.TestCase):
    def setUp(self):
        self.staged = tempfile.mkdtemp(dir=os.environ["TEST_TMPDIR"])
        Path(self.staged, "rules.yaml").write_text(RULES)
        Path(self.staged, "rules.py").write_text(CASES)

    def run_engine(self, arguments, environment, argv0="osemgrep"):
        executable, argv = semgrep_engine.command(CORE, CORE_FILES, argv0, arguments)
        # The paths come from Bazel and not from a user.
        return subprocess.run(
            # nosemgrep: python.lang.security.audit.dangerous-subprocess-use-tainted-env-args.dangerous-subprocess-use-tainted-env-args
            argv,
            executable=executable,
            env=environment,
            cwd=self.staged,
            capture_output=True,
            text=True,
            check=False,
        )

    def assert_exit(self, result, code):
        self.assertEqual(
            result.returncode,
            code,
            f"The engine did not run (this is not a missing case): {result.args} exited {result.returncode}\n"
            f"stdout:\n{result.stdout}\nstderr:\n{result.stderr}",
        )

    def same_file(self, key, name):
        return os.path.realpath(os.path.join(self.staged, key)) == os.path.realpath(
            os.path.join(self.staged, name)
        )

    def test_the_engine_runs_a_case(self):
        result = self.run_engine(["test", "--json", "."], engine_environment())
        self.assert_exit(result, 0)
        try:
            output = json.loads(result.stdout)
        except json.JSONDecodeError as error:
            self.fail(
                f"The output of {result.args} is not JSON (this is not a missing case): {error}\n{result.stdout}"
            )
        self.assertEqual(output["config_missing_tests"], [])
        print("keys of results:", list(output["results"]))
        rule_keys = [key for key in output["results"] if self.same_file(key, "rules.yaml")]
        self.assertEqual(len(rule_keys), 1, output["results"])
        checks = output["results"][rule_keys[0]]["checks"]
        self.assertEqual(list(checks), ["spike-rule"])
        self.assertTrue(checks["spike-rule"]["passed"], checks)
        matches = checks["spike-rule"]["matches"]
        self.assertEqual(len(matches), 1, matches)
        (case_key,) = matches
        self.assertTrue(self.same_file(case_key, "rules.py"), case_key)
        lines = matches[case_key]
        self.assertEqual(lines["expected_lines"], [RULEID_LINE])
        self.assertEqual(lines["reported_lines"], lines["expected_lines"])
        self.assertNotIn(OK_LINE, lines["reported_lines"])

    def test_the_engine_lists_the_ids(self):
        result = self.run_engine(["show", "dump-config", "rules.yaml"], engine_environment())
        self.assert_exit(result, 0)
        self.assertEqual(result.stdout.count('Rule.id = ("spike-rule", _);'), 1, result.stdout)
        self.assertIn("invalid_rules = [];", result.stdout)

    def test_the_engine_needs_a_ca_bundle(self):
        environment = engine_environment()
        del environment["SSL_CERT_FILE"]
        result = self.run_engine(["show", "dump-config", "rules.yaml"], environment)
        # Measured: with no bundle the engine exits 2 on macOS arm64 and on Linux amd64.
        self.assertEqual(result.returncode, 2, f"{result.args}\n{result.stdout}{result.stderr}")

    @unittest.skipUnless(sys.platform.startswith("linux"), "The loader of musl is only for Linux.")
    def test_the_engine_needs_only_the_kernel(self):
        loaders = [p for p in CORE_FILES if Path(p).name.startswith(semgrep_engine.LOADER_PREFIX)]
        self.assertEqual(len(loaders), 1, f"{CONTRACT} The loaders of musl in the files: {loaders}")
        loader = os.path.basename(loaders[0])
        libs = {Path(p).name for p in CORE_FILES if Path(p).parent.match("semgrep/bin/libs")}
        interp, _ = elf_headers(CORE)
        self.assertEqual(
            os.path.basename(interp or ""),
            loader,
            f"{CONTRACT} PT_INTERP of semgrep-core is {interp}",
        )
        elf_files = [
            p for p in dict.fromkeys([CORE, *CORE_FILES]) if Path(p).read_bytes()[:4] == b"\x7fELF"
        ]
        for path in elf_files:
            for name in elf_headers(path)[1]:
                if name not in libs and not name.startswith(SELF_NAMES):
                    self.fail(
                        f"{CONTRACT} {path} needs {name}, which is not in semgrep/bin/libs or the loader"
                    )
        # The name osemgrep refuses -version, so the engine starts with its own name here.
        result = self.run_engine(["-version"], base_environment(), argv0=None)
        self.assert_exit(result, 0)
        self.assertIn("1.188.0", result.stdout, f"{CONTRACT}\n{result.stdout}{result.stderr}")
        present = os.path.exists(interp)
        control = "not tried"
        if not present:
            with self.assertRaises(
                FileNotFoundError, msg=f"{CONTRACT} semgrep-core started without the loader"
            ) as raised:
                subprocess.run(
                    # nosemgrep: python.lang.security.audit.dangerous-subprocess-use-tainted-env-args.dangerous-subprocess-use-tainted-env-args
                    [CORE, "-version"],
                    env=base_environment(),
                    capture_output=True,
                    check=False,
                )
            control = str(raised.exception)
        print(
            f"engine loader: {loader}; the machine has {interp}: {'yes' if present else 'no'}; start without the loader: {control}"
        )


if __name__ == "__main__":
    unittest.main()
