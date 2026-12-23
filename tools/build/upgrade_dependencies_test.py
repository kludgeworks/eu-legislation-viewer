# SPDX-License-Identifier: MIT
"""Tests of the version skips of upgrade_dependencies.py, with real dependency-skips.toml files."""

import contextlib
import importlib.util
import io
import json
import os
import sys
import tempfile
import unittest
from pathlib import Path
from unittest import mock
from urllib.error import HTTPError

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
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
                minor, majors, pins = updater.discover()
        self.assertEqual([["bazel", "io.x:lib", "6.0.1", "6.0.3"]], minor)
        self.assertEqual({}, majors)
        self.assertEqual({("bazel", "io.x:lib", "6.0.1")}, pins)
        self.assertEqual([("io.x:lib@6.1.0", "broken release")], reported)


class MavenReleasesTests(unittest.TestCase):
    REPOSITORIES = ("https://one.example/maven2/", "https://two.example/maven2/")
    PATH = "androidx/compose/runtime/runtime-desktop/maven-metadata.xml"

    def releases(self, answers):
        """Ask two repositories in order; each answers with an HTTP status or a metadata file."""
        asked = []

        def urlopen(url, timeout):
            asked.append(url)
            answer = answers[len(asked) - 1]
            if isinstance(answer, int):
                raise HTTPError(url, answer, "status", None, None)
            return io.BytesIO(answer.read_bytes())

        stderr = io.StringIO()
        with tempfile.TemporaryDirectory() as folder:
            lock = Path(folder) / "maven_install.json"
            lock.write_text(
                json.dumps({"repositories": {repository: [] for repository in self.REPOSITORIES}})
            )
            with (
                mock.patch.object(updater, "MAVEN_LOCK", lock),
                mock.patch.object(updater, "urlopen", urlopen),
                contextlib.redirect_stderr(stderr),
            ):
                found = updater.maven_releases("androidx.compose.runtime:runtime-desktop")
        self.assertEqual([r + self.PATH for r in self.REPOSITORIES], asked)
        return found, stderr.getvalue()

    def test_a_404_tries_the_next_repository(self):
        found, stderr = self.releases([404, HERE / "testdata" / "maven-metadata.xml"])
        self.assertIn("1.12.1", found)
        self.assertEqual("1.14.0-alpha03", found[-1])
        self.assertEqual("", stderr)

    def test_an_artifact_that_no_repository_has_gives_no_releases_and_one_line(self):
        found, stderr = self.releases([404, 404])
        self.assertEqual([], found)
        self.assertEqual(1, len(stderr.splitlines()))
        self.assertIn("androidx.compose.runtime:runtime-desktop: no repository", stderr)

    def test_another_error_status_fails(self):
        with self.assertRaises(HTTPError):
            self.releases([503])


ROOT = "/home/runner/work/eu.legislation.cli/eu.legislation.cli"
WCMATCH = ("mise", "pipx:wcmatch", "8.5.2")


def wcmatch_scan():
    """The real scan, with wcmatch moved to the lock of a mise tool of its own (constructed)."""
    scan = json.loads((HERE / "testdata" / "advisory-scan.json").read_text())
    for result in scan["results"]:
        result["source"]["path"] = result["source"]["path"].replace(
            "pipx-semgrep/1.188.0", "pipx-wcmatch/8.5.2"
        )
    return json.dumps(scan)


class PlanTests(unittest.TestCase):
    def plan(self, minor, majors, open_branches=(), scan=None, pins=frozenset({WCMATCH})):
        stderr = io.StringIO()
        with tempfile.TemporaryDirectory() as folder:
            path = None
            if scan is not None:
                path = Path(folder) / "scan.json"
                path.write_text(scan)
            with (
                mock.patch.object(updater, "discover", return_value=(minor, majors, pins)),
                mock.patch.object(updater.os, "getcwd", return_value=ROOT),
                contextlib.redirect_stderr(stderr),
            ):
                jobs = updater.plan(set(open_branches), path)["include"]
        return jobs, stderr.getvalue()

    def test_the_security_line_is_under_the_update_whose_target_fixes(self):
        minor = [[*WCMATCH, "8.6"]]
        majors = {WCMATCH[:2]: [*WCMATCH, "13.0.0"]}
        jobs, stderr = self.plan(minor, majors, scan=wcmatch_scan())
        major, minor_job = jobs
        self.assertIn(
            "security: expected to fix GHSA-53pm-wgxf-c6qf, GHSA-5fhc-4v76-7q52, CVE-2026-132276, "
            "CVE-2026-141598 (`pipx:wcmatch` `8.5.2` \u2192 `13.0.0`)",
            major["body"],
        )
        self.assertNotIn("security:", minor_job["body"])
        self.assertEqual(
            "3 advisories on main: 2 expected to be fixed by a selected update\n", stderr
        )

    def majors(self, *names):
        return {("mise", n): ["mise", n, "1.0", "2.0"] for n in names} | {
            WCMATCH[:2]: [*WCMATCH, "13.0.0"]
        }

    def test_a_major_that_fixes_waits_when_three_major_prs_are_open(self):
        majors = self.majors("a", "b", "c")
        open_branches = [updater.major_branch("mise", n) for n in ("a", "b", "c")]
        jobs, _ = self.plan([], majors, open_branches, wcmatch_scan())
        self.assertEqual(sorted(open_branches), [job["branch"] for job in jobs])

    def test_a_major_that_fixes_comes_before_the_other_new_majors(self):
        jobs, _ = self.plan([], self.majors("a", "b", "c"), scan=wcmatch_scan())
        self.assertEqual(
            [updater.major_branch(*WCMATCH[:2]), *(updater.major_branch("mise", n) for n in "ab")],
            [job["branch"] for job in jobs],
        )

    def test_without_a_usable_scan_the_plan_is_that_of_today(self):
        minor = [[*WCMATCH, "8.6"]]
        majors = self.majors("a", "b", "c")
        today = updater.matrix(minor, majors, set())["include"]
        for scan, cause in (
            (None, "no scan given"),
            ("[]", "is not an osv-scanner JSON scan"),
            ("{", "cannot read"),
        ):
            with self.subTest(scan=scan):
                jobs, stderr = self.plan(minor, majors, scan=scan)
                self.assertEqual(today, jobs)
                first, last = stderr.splitlines()
                self.assertIn(cause, first)
                self.assertTrue(first.endswith(": no update is marked as a security fix"))
                self.assertEqual(
                    "0 advisories on main: 0 expected to be fixed by a selected update", last
                )


if __name__ == "__main__":
    unittest.main()
