# SPDX-License-Identifier: MIT
"""Tests of dependency_advisories.py, on a real scan of lint:deps with an empty config."""

import importlib.util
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

SCAN = advisories.load(HERE / "testdata" / "advisory-scan.json")
SEMGREP = ("mise", "pipx:semgrep", "1.188.0")
GUAVA = ("bazel", "com.google.guava:guava", "33.6.0-jre")
WCMATCH_LOCK = ".mise/locks/pipx-semgrep/1.188.0/uv.lock"


def found(package, advisory):
    return next(
        o for o in advisories.occurrences(SCAN) if o["package"] == package and advisory in o["ids"]
    )


def as_pin(occurrence):
    """The wcmatch occurrence as if wcmatch were a mise tool of its own (constructed)."""
    return occurrence | {"source": ".mise/locks/pipx-wcmatch/8.5.2/uv.lock"}


WCMATCH_PIN = ("mise", "pipx:wcmatch", "8.5.2")


class OccurrenceTests(unittest.TestCase):
    def test_each_group_is_one_occurrence_with_the_aliases_of_its_records(self):
        ids = sorted(o["ids"] for o in advisories.occurrences(SCAN))
        self.assertEqual(
            [
                ["CVE-2026-102554", "GHSA-xxph-c9ww-hj94"],
                ["CVE-2026-132276", "GHSA-53pm-wgxf-c6qf"],
                ["CVE-2026-141598", "GHSA-5fhc-4v76-7q52"],
            ],
            ids,
        )
        wcmatch = found("wcmatch", "GHSA-5fhc-4v76-7q52")
        self.assertEqual(
            ("8.5.2", "PyPI", WCMATCH_LOCK),
            (wcmatch["version"], wcmatch["ecosystem"], wcmatch["source"]),
        )
        self.assertEqual("13.0.0", wcmatch["fixed"])
        self.assertEqual(
            "33.7.2-android", found("com.google.guava:guava", "GHSA-xxph-c9ww-hj94")["fixed"]
        )

    def test_the_alias_that_only_a_record_has_is_present(self):
        group = SCAN["results"][0]["packages"][0]["groups"]
        self.assertNotIn("CVE-2026-141598", [i for g in group for i in g["ids"]])
        occurrences = advisories.occurrences(SCAN)
        self.assertIn("CVE-2026-141598", advisories.report(occurrences, [])["present"])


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


class ClassifyTests(unittest.TestCase):
    def classify(self, selected, offered, pins, occurrences=None):
        occurrences = occurrences or advisories.occurrences(SCAN)
        return advisories.classify(occurrences, selected, offered, pins, numbers)

    def why(self, unfixed):
        return {(o["package"], o["ids"][-1]): o["why"] for o in unfixed}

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

    def test_a_transitive_guava_and_a_held_pin(self):
        _, unfixed = self.classify([], [], {SEMGREP})
        self.assertEqual(
            {
                (
                    "wcmatch",
                    "GHSA-53pm-wgxf-c6qf",
                ): "a dependency of pipx:semgrep, not a pinned version",
                (
                    "wcmatch",
                    "GHSA-5fhc-4v76-7q52",
                ): "a dependency of pipx:semgrep, not a pinned version",
                (
                    "com.google.guava:guava",
                    "GHSA-xxph-c9ww-hj94",
                ): "a dependency of tools/build/maven_install.json, not a pinned version",
            },
            self.why(unfixed),
        )
        _, unfixed = self.classify([], [], {SEMGREP, GUAVA})
        self.assertEqual(
            "no update is offered (fixed version: 33.7.2-android)",
            self.why(unfixed)[("com.google.guava:guava", "GHSA-xxph-c9ww-hj94")],
        )
        published = found("wcmatch", "GHSA-5fhc-4v76-7q52") | {"fixed": None}
        _, unfixed = self.classify([], [], {WCMATCH_PIN}, [as_pin(published)])
        self.assertEqual(
            ["no update is offered (fixed version: none published)"], [o["why"] for o in unfixed]
        )

    def test_only_the_major_that_fixes_is_marked(self):
        pinned = [as_pin(found("wcmatch", "GHSA-5fhc-4v76-7q52"))]
        minor, major = [*WCMATCH_PIN, "9.0"], [*WCMATCH_PIN, "13.0.0"]
        security, unfixed = self.classify([minor, major], [minor, major], {WCMATCH_PIN}, pinned)
        self.assertEqual({tuple(major): ["CVE-2026-141598", "GHSA-5fhc-4v76-7q52"]}, security)
        self.assertEqual([], unfixed)

    def test_a_fix_that_is_not_selected_waits_for_a_slot(self):
        pinned = [as_pin(found("wcmatch", "GHSA-5fhc-4v76-7q52"))]
        minor, major = [*WCMATCH_PIN, "9.0"], [*WCMATCH_PIN, "13.0.0"]
        security, unfixed = self.classify([minor], [minor, major], {WCMATCH_PIN}, pinned)
        self.assertEqual({}, security)
        self.assertEqual(
            ["a fix is offered (pipx:wcmatch 13.0.0), waiting for a free major update slot"],
            [o["why"] for o in unfixed],
        )

    def test_an_offered_update_that_is_affected_or_unknown(self):
        pinned = [as_pin(found("wcmatch", "GHSA-5fhc-4v76-7q52"))]
        for target, why in (
            ("12.0.4", "the offered update 12.0.4 is still affected"),
            ("13.0.0rc1", "cannot confirm that the offered update 13.0.0rc1 is fixed"),
        ):
            change = [*WCMATCH_PIN, target]
            _, unfixed = self.classify([change], [change], {WCMATCH_PIN}, pinned)
            self.assertEqual([why], [o["why"] for o in unfixed])


class ReportTests(unittest.TestCase):
    def test_one_advisory_in_two_lock_files_is_one_advisory(self):
        wcmatch = found("wcmatch", "GHSA-5fhc-4v76-7q52")
        other = wcmatch | {
            "source": ".mise/locks/pipx-other/1.0.0/uv.lock",
            "ids": ["GHSA-5fhc-4v76-7q52"],
        }
        occurrences = [wcmatch, other]
        _, unfixed = advisories.classify(occurrences, [], [], set(), numbers)
        result = advisories.report(occurrences, list(reversed(unfixed)))
        (advisory,) = result["unfixed"]
        self.assertEqual(["GHSA-5fhc-4v76-7q52", "CVE-2026-141598"], advisory["ids"])
        self.assertEqual(
            [other["source"], WCMATCH_LOCK], [o["source"] for o in advisory["occurrences"]]
        )
        self.assertEqual("13.0.0", advisory["occurrences"][0]["fixed"])
        self.assertTrue(result["scanned"])

    def test_not_scanned(self):
        self.assertEqual({"scanned": False, "present": [], "unfixed": []}, advisories.not_scanned())


if __name__ == "__main__":
    unittest.main()
