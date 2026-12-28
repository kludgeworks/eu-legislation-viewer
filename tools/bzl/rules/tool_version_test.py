# SPDX-License-Identifier: MIT
"""Tests that a tool of Bazel has the version that mise.toml pins for it."""

import os
import subprocess
import sys
import tempfile
import tomllib
import unittest
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))


def has_version(output, version):
    """Return True if one word of `output`, with a `v` or `jq-` at its start removed, is equal to `version`."""
    return any(word.removeprefix("jq-").removeprefix("v") == version for word in output.split())


def mise_version(text, key):
    """Return the version of `key` in the [tools] of a mise.toml text."""
    value = tomllib.loads(text)["tools"][key]
    return value["version"] if isinstance(value, dict) else value


class Comparison(unittest.TestCase):
    def test_the_same_version_with_or_without_a_prefix(self):
        self.assertTrue(has_version("semgrep-core version: 1.188.0", "1.188.0"))
        self.assertTrue(has_version("vale version v1.188.0\n", "1.188.0"))
        self.assertTrue(has_version("jq-1.188.0\n", "1.188.0"))

    def test_a_different_version(self):
        for word in ("1.188.00", "1.188.0-rc1", "11.188.0"):
            with self.subTest(word=word):
                self.assertFalse(has_version(f"tool {word}", "1.188.0"))

    def test_no_equal_word(self):
        self.assertFalse(has_version("version: 1.188.0, built today", "1.188.0"))
        self.assertFalse(has_version("", "1.188.0"))

    def test_a_string_or_a_table_in_mise_toml(self):
        text = '[tools]\nvale = "3.30.0"\n"pipx:semgrep" = { version = "1.188.0" }\n'
        self.assertEqual(mise_version(text, "vale"), "3.30.0")
        self.assertEqual(mise_version(text, "pipx:semgrep"), "1.188.0")


class VersionTest(unittest.TestCase):
    def test_the_tool_has_the_version_of_mise_toml(self):
        key = os.environ["MISE_KEY"]
        expected = mise_version(Path(os.environ["MISE_TOML"]).read_text(), key)
        tool = os.path.abspath(os.environ["TOOL"])
        arguments = os.environ["VERSION_ARGS"].split()
        argv0 = os.environ.get("TOOL_ARGV0")
        if "ENGINE_FILES" in os.environ:
            import semgrep_engine

            files = [os.path.abspath(path) for path in os.environ["ENGINE_FILES"].split()]
            executable, argv = semgrep_engine.command(tool, files, argv0, arguments)
        else:
            executable, argv = tool, [argv0 or tool, *arguments]
        root = tempfile.mkdtemp(dir=os.environ["TEST_TMPDIR"])
        environment = {"PATH": "", "HOME": f"{root}/home", "XDG_CONFIG_HOME": f"{root}/config"}
        # The paths come from Bazel and not from a user.
        result = subprocess.run(
            # nosemgrep: python.lang.security.audit.dangerous-subprocess-use-tainted-env-args.dangerous-subprocess-use-tainted-env-args
            argv,
            executable=executable,
            env=environment,
            capture_output=True,
            text=True,
            check=False,
        )
        self.assertEqual(
            result.returncode,
            0,
            f"The tool did not run (this is not a version difference): {result.args} exited "
            f"{result.returncode}\nstdout:\n{result.stdout}\nstderr:\n{result.stderr}",
        )
        output = result.stdout + result.stderr
        self.assertTrue(
            has_version(output, expected),
            f"mise.toml pins {key} {expected}, but the tool of Bazel ({os.environ['BAZEL_PIN']}) "
            f"prints: {output.strip()}. Make the two pins equal.",
        )


if __name__ == "__main__":
    unittest.main(verbosity=2)
