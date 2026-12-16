# SPDX-License-Identifier: MIT
"""Tests of the version skips of upgrade_dependencies.py, with real dependency-skips.toml files."""

import importlib.util
import os
import tempfile
import unittest
from pathlib import Path
from unittest import mock

HERE = Path(__file__).resolve().parent
spec = importlib.util.spec_from_file_location("updater", HERE / "upgrade_dependencies.py")
updater = importlib.util.module_from_spec(spec)
spec.loader.exec_module(updater)


def entry(versions, reason='"why"', extra=""):
    reason_line = f"reason = {reason}\n" if reason else ""
    return f'[[skip]]\nartifact = "lib"\nversions = {versions}\n{reason_line}{extra}'


class SkipTests(unittest.TestCase):
    def load(self, text):
        with tempfile.TemporaryDirectory() as folder:
            path = Path(folder) / "dependency-skips.toml"
            path.write_text(text)
            return updater.load_skips(path)

    def test_exact_skip_hides_that_version_and_offers_the_newest_other(self):
        skips = self.load(entry('["6.1.0"]'))
        self.assertIsNotNone(updater.skip_for(skips, "lib", "6.1.0"))
        self.assertIsNone(updater.skip_for(skips, "lib", "6.0.3"))
        self.assertIsNone(updater.skip_for(skips, "other", "6.1.0"))

    def test_range_skip_covers_the_range_and_an_exact_item_beside_it(self):
        skips = self.load(entry('["2.0.0", ">=6.1.0, <6.1.2"]'))
        banned = [
            v
            for v in ("2.0.0", "6.0.9", "6.1.0", "6.1.1", "6.1.2")
            if updater.skip_for(skips, "lib", v)
        ]
        self.assertEqual(["2.0.0", "6.1.0", "6.1.1"], banned)

    def test_invalid_entries_fail_with_a_clear_message(self):
        cases = {
            "needs a non-empty reason": entry('["6.1.0"]', reason=None),
            "unknown keys ['why']": entry('["6.1.0"]', extra='why = "y"\n'),
            "cannot read version '~6.1'": entry('["~6.1"]'),
            "cannot read version '6.1.0, <6.2'": entry('["6.1.0, <6.2"]'),
            "needs versions": entry("[]"),
        }
        for message, text in cases.items():
            with (
                self.subTest(message),
                self.assertRaisesRegex(ValueError, message.replace("[", r"\[").replace("]", r"\]")),
            ):
                self.load(text)

    def test_entry_is_stale_only_when_the_pin_is_above_every_banned_version(self):
        exact, rng, open_range = (
            self.load(entry(v))[0] for v in ('["6.1.0"]', '[">=6.1.0, <6.1.2"]', '[">=6.1.0"]')
        )
        self.assertFalse(updater.skip_is_stale(exact, (6, 1, 0)))
        self.assertTrue(updater.skip_is_stale(exact, (6, 2, 0)))
        self.assertFalse(updater.skip_is_stale(rng, (6, 1, 1)))
        self.assertTrue(updater.skip_is_stale(rng, (6, 1, 2)))
        self.assertFalse(updater.skip_is_stale(open_range, (9, 0, 0)))

    def test_notes_name_the_newest_banned_release_and_a_removable_entry(self):
        skips = self.load(entry('["6.1.0", "6.1.1"]', reason='"broken"'))[0]
        self.assertEqual(
            [("lib@6.1.1", "broken")], updater.skip_notes(skips, ["6.1.0", "6.1.1"], [(6, 0, 1)])
        )
        ((pin, note),) = updater.skip_notes(skips, [], [(6, 2, 0)])
        self.assertEqual("lib", pin)
        self.assertIn("entry can be removed", note)

    def test_the_real_skips_file_is_valid(self):
        updater.load_skips(HERE / "dependency-skips.toml")


class DiscoverTests(unittest.TestCase):
    def test_discover_offers_the_newest_release_that_is_not_skipped_and_reports_the_skip(self):
        with tempfile.TemporaryDirectory() as folder:
            root = Path(folder)
            (root / "MODULE.bazel").write_text(
                'maven.install(artifacts = [\n    "io.x:lib:6.0.1",\n])\n'
            )
            (root / "tools/build").mkdir(parents=True)
            (root / "tools/build/dependency-skips.toml").write_text(
                entry('["6.1.0"]', reason='"broken release"').replace('"lib"', '"io.x:lib"')
            )
            reported = []
            previous = Path.cwd()
            os.chdir(root)
            self.addCleanup(os.chdir, previous)
            with (
                mock.patch.object(updater, "releases", return_value=["6.0.3", "6.1.0"]),
                mock.patch.object(updater, "mise_tools", return_value={}),
                mock.patch.object(updater, "npm_packages", return_value={}),
                mock.patch.object(updater, "action_files", return_value=[]),
                mock.patch.object(updater, "report_skipped", side_effect=reported.extend),
            ):
                minor, majors = updater.discover()
        self.assertEqual([["bazel", "io.x:lib", "6.0.1", "6.0.3"]], minor)
        self.assertEqual({}, majors)
        self.assertEqual([("io.x:lib@6.1.0", "broken release")], reported)


if __name__ == "__main__":
    unittest.main()
