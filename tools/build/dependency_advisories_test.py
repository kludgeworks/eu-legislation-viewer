# SPDX-License-Identifier: MIT
"""Tests of dependency_advisories.py, on a real osv-scanner JSON scan with an empty config."""

import copy
import importlib.util
import json
import unittest
from pathlib import Path

HERE = Path(__file__).resolve().parent


def module(name):
    spec = importlib.util.spec_from_file_location(name, HERE / f"{name}.py")
    loaded = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(loaded)
    return loaded


advisories = module("dependency_advisories")
numbers = module("upgrade_dependencies").numbers

SCAN = json.loads((HERE / "testdata" / "advisory-scan.json").read_text())
ROOT = "/home/runner/work/eu.legislation.cli/eu.legislation.cli"
SEMGREP = ("mise", "pipx:semgrep", "1.188.0")
GUAVA = ("bazel", "com.google.guava:guava", "33.6.0-jre")
WCMATCH_LOCK = ".mise/locks/pipx-semgrep/1.188.0/uv.lock"
WCMATCH_PIN = ("mise", "pipx:wcmatch", "8.5.2")


def found(package, advisory, scan=SCAN):
    return next(
        o
        for o in advisories.occurrences(scan, ROOT)
        if o["package"] == package and advisory in o["ids"]
    )


def as_pin(occurrence):
    """The wcmatch occurrence as if wcmatch were a mise tool of its own (constructed)."""
    return occurrence | {"source": ".mise/locks/pipx-wcmatch/8.5.2/uv.lock"}


class OccurrenceTests(unittest.TestCase):
    def test_each_group_is_one_occurrence_with_the_aliases_of_its_records(self):
        self.assertEqual(
            [
                (
                    ["CVE-2026-102554", "GHSA-xxph-c9ww-hj94"],
                    "com.google.guava:guava",
                    "33.6.0-jre",
                    "Maven",
                    "tools/build/maven_install.cdx.json",
                ),
                (
                    ["CVE-2026-132276", "GHSA-53pm-wgxf-c6qf"],
                    "wcmatch",
                    "8.5.2",
                    "PyPI",
                    WCMATCH_LOCK,
                ),
                (
                    ["CVE-2026-141598", "GHSA-5fhc-4v76-7q52"],
                    "wcmatch",
                    "8.5.2",
                    "PyPI",
                    WCMATCH_LOCK,
                ),
            ],
            sorted(
                (o["ids"], o["package"], o["version"], o["ecosystem"], o["source"])
                for o in advisories.occurrences(SCAN, ROOT)
            ),
        )

    def test_a_source_outside_the_root_stays_as_it_is(self):
        (occurrence, *_) = advisories.occurrences(SCAN, "/elsewhere")
        self.assertTrue(occurrence["source"].startswith(ROOT))


class StillAffectedTests(unittest.TestCase):
    def test_a_version_in_the_list_or_in_a_range_is_affected(self):
        wcmatch = found("wcmatch", "GHSA-5fhc-4v76-7q52")
        self.assertTrue(advisories.still_affected("12.0.4", wcmatch, numbers))
        self.assertTrue(advisories.still_affected("12.5", wcmatch, numbers))
        self.assertFalse(advisories.still_affected("13.0.0", wcmatch, numbers))

    def test_a_later_range_affects_a_version_above_the_first_fix(self):
        two_ranges = {  # constructed
            "affected": [
                {
                    "ranges": [
                        {"type": "ECOSYSTEM", "events": [{"introduced": "0"}, {"fixed": "2.0"}]},
                        {
                            "type": "SEMVER",
                            "events": [{"introduced": "3.0.0"}, {"last_affected": "3.1.0"}],
                        },
                    ]
                }
            ]
        }
        self.assertFalse(advisories.still_affected("2.5", two_ranges, numbers))
        self.assertTrue(advisories.still_affected("3.1", two_ranges, numbers))
        self.assertFalse(advisories.still_affected("3.1.1", two_ranges, numbers))

    def test_what_cannot_be_compared_is_not_confirmed(self):
        guava = found("com.google.guava:guava", "GHSA-xxph-c9ww-hj94")
        self.assertIsNone(advisories.still_affected("33.7.2-jre", guava, numbers))
        self.assertIsNone(
            advisories.still_affected("13.0.0rc1", found("wcmatch", "GHSA-5fhc-4v76-7q52"), numbers)
        )
        git = {"affected": [{"ranges": [{"type": "GIT", "events": [{"introduced": "0"}]}]}]}
        limit = {
            "affected": [
                {"ranges": [{"type": "ECOSYSTEM", "events": [{"introduced": "0"}, {"limit": "2"}]}]}
            ]
        }
        for occurrence in (git, limit, {"affected": []}):
            self.assertIsNone(advisories.still_affected("1.0", occurrence, numbers))


class SecurityFixTests(unittest.TestCase):
    def fixes(self, changes, pins, occurrences=None):
        occurrences = occurrences or advisories.occurrences(SCAN, ROOT)
        return advisories.security_fixes(occurrences, changes, pins, numbers)

    def test_pins_are_only_direct_versions_and_the_tools_own_package(self):
        wcmatch = found("wcmatch", "GHSA-5fhc-4v76-7q52")
        guava = found("com.google.guava:guava", "GHSA-xxph-c9ww-hj94")
        self.assertIsNone(advisories.pin_of(wcmatch, {SEMGREP}))
        self.assertIsNone(advisories.pin_of(guava, {SEMGREP}))
        self.assertEqual(GUAVA, advisories.pin_of(guava, {GUAVA}))
        self.assertEqual(WCMATCH_PIN, advisories.pin_of(as_pin(wcmatch), {WCMATCH_PIN}))
        npm = wcmatch | {
            "ecosystem": "npm",
            "source": "viewer/pnpm-lock.yaml",
            "package": "vite",
            "version": "7.0.0",
        }
        self.assertEqual(
            ("npm", "vite", "7.0.0"), advisories.pin_of(npm, {("npm", "vite", "7.0.0")})
        )

    def test_a_transitive_guava_is_no_pin_and_marks_nothing(self):
        guava = found("com.google.guava:guava", "GHSA-xxph-c9ww-hj94")
        self.assertIsNone(advisories.pin_of(guava, {SEMGREP}))
        self.assertEqual({}, self.fixes([[*GUAVA[:2], "33.6.0-jre", "33.7.2"]], {SEMGREP}))

    def test_only_the_major_that_fixes_is_marked(self):
        pinned = [as_pin(found("wcmatch", "GHSA-5fhc-4v76-7q52"))]
        minor, major = [*WCMATCH_PIN, "9.0"], [*WCMATCH_PIN, "13.0.0"]
        self.assertEqual(
            {tuple(major): ["CVE-2026-141598", "GHSA-5fhc-4v76-7q52"]},
            self.fixes([minor, major], {WCMATCH_PIN}, pinned),
        )

    def test_a_later_range_that_affects_the_target_is_not_a_fix(self):
        later = {  # constructed
            "type": "ECOSYSTEM",
            "events": [{"introduced": "13.0.0"}, {"fixed": "13.1.0"}],
        }
        occurrence = as_pin(found("wcmatch", "GHSA-5fhc-4v76-7q52"))
        occurrence["affected"] = [*occurrence["affected"], {"ranges": [later]}]
        self.assertEqual({}, self.fixes([[*WCMATCH_PIN, "13.0.0"]], {WCMATCH_PIN}, [occurrence]))

    def test_a_version_that_cannot_be_compared_is_not_marked(self):
        guava = [*GUAVA, "33.7.2-jre"]
        pinned = [as_pin(found("wcmatch", "GHSA-5fhc-4v76-7q52"))]
        self.assertEqual({}, self.fixes([guava], {GUAVA}))
        self.assertEqual({}, self.fixes([[*WCMATCH_PIN, "13.0.0rc1"]], {WCMATCH_PIN}, pinned))

    def test_the_cve_record_with_only_git_ranges_does_not_decide(self):
        scan = copy.deepcopy(SCAN)
        (wcmatch,) = scan["results"][0]["packages"]
        cve = {  # constructed in the shape of the CVE records of OSV.dev
            "id": "CVE-2026-141598",
            "aliases": ["GHSA-5fhc-4v76-7q52"],
            "affected": [
                {
                    "ranges": [
                        {
                            "type": "GIT",
                            "repo": "https://github.com/facelessuser/wcmatch",
                            "events": [{"introduced": "0"}],
                        }
                    ]
                }
            ],
        }
        ghsa = next(r for r in wcmatch["vulnerabilities"] if r["id"] == "GHSA-5fhc-4v76-7q52")
        major = (*WCMATCH_PIN, "13.0.0")
        for records, expected in (
            ([cve], {}),
            ([cve, ghsa], {major: ["CVE-2026-141598", "GHSA-5fhc-4v76-7q52"]}),
        ):
            wcmatch["vulnerabilities"] = records
            wcmatch["groups"] = [{"ids": [r["id"] for r in records]}]
            pinned = [as_pin(found("wcmatch", "CVE-2026-141598", scan))]
            self.assertEqual(expected, self.fixes([major], {WCMATCH_PIN}, pinned))


if __name__ == "__main__":
    unittest.main()
