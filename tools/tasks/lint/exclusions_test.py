# SPDX-License-Identifier: MIT
"""lint:exclusions with the real PMD on the small files of exclusions_cases."""

import os
import sys
import tempfile
import unittest

# The XML is the repository's own, or a report of our tools: no untrusted input.
# nosemgrep: python.lang.security.use-defused-xml.use-defused-xml
import xml.etree.ElementTree as ET
from pathlib import Path
from unittest import mock

sys.path.insert(0, str(Path(__file__).parent))
import exclusions

ROOT = Path(__file__).parents[3]
CASES = ROOT / "tools/tasks/lint/exclusions_cases"
# nosemgrep: python.lang.security.use-defused-xml-parse.use-defused-xml-parse
TARGET = ET.parse(CASES / "pmd-target.xml").getroot()
TOOLS = exclusions.Tools(pmd=str(ROOT / "tools/build/pmd_cli"))


def inputs(*names):
    return exclusions.Inputs(
        str(ROOT), [str((CASES / f"{n}.java").relative_to(ROOT)) for n in names]
    )


def categories():
    return exclusions.pmd_categories(next(ROOT.parent.glob("**/*pmd-java-*.jar")))


class ExclusionsTest(unittest.TestCase):
    def test_each_exception_leaves_the_rule_on_outside_it(self):
        known = categories()
        rules = sorted(
            r.attrib["ref"].rsplit("/", 1)[1]
            for r in TARGET.findall(f"{{{exclusions.NS}}}rule")
            if not r.attrib["ref"].endswith(".xml")
        )
        rules.remove("LooseCoupling")
        files = sorted(p.stem for p in CASES.glob("*.java"))
        expected = {
            (name, str((CASES / f"{name}.java").relative_to(ROOT)), number)
            for name in files
            for number, line in enumerate((CASES / f"{name}.java").read_text().splitlines(), 1)
            if line.endswith("// fires")
        }
        found = exclusions.pmd(TOOLS, inputs(*files), exclusions.only(TARGET, rules, known))
        # A file shows its own rule, and a second file of a rule has the rule's name as its start.
        actual = {
            (Path(f.path).stem, f.path, f.line)
            for f in found
            if Path(f.path).stem.startswith(f.rule)
        }
        self.assertEqual(expected, actual)
        self.assertEqual(
            set(rules), {f.rule for f in found if Path(f.path).stem.startswith(f.rule)}
        )

    def test_an_exclusion_that_hides_nothing_fails(self):
        with tempfile.TemporaryDirectory() as temp:
            rules, filtered = Path(temp, "pmd.xml"), Path(temp, "spotbugs.xml")
            filtered.write_text("<FindBugsFilter/>")
            text = (
                f'<ruleset name="t" xmlns="{exclusions.NS}"><description>t</description>'
                '<rule ref="category/java/bestpractices.xml">{}</rule></ruleset>'
            )
            for names, status in (
                (["SystemPrintln"], 0),
                (["SystemPrintln", "UnusedPrivateMethod"], 1),
            ):
                rules.write_text(text.format("".join(f'<exclude name="{n}"/>' for n in names)))
                counts = exclusions.audit(TOOLS, inputs("SystemPrintln"), rules, filtered)
                self.assertEqual(status, exclusions.report_audit(counts))

    def test_the_summary_of_a_job_names_first_what_hides_nothing(self):
        with tempfile.TemporaryDirectory() as temp:
            summary = Path(temp, "summary.md")
            with mock.patch.dict(os.environ, {"GITHUB_STEP_SUMMARY": str(summary)}):
                self.assertEqual(1, exclusions.report_audit([("pmd A", 2), ("pmd B", 0)]))
            self.assertEqual(
                "1 exclusions hide nothing: pmd B\n\n```text\n     2  pmd A\n     0  pmd B\n```\n",
                summary.read_text(),
            )


if __name__ == "__main__":
    os.environ.setdefault("TMPDIR", os.environ.get("TEST_TMPDIR", "/tmp"))
    unittest.main()
