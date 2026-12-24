# SPDX-License-Identifier: MIT
"""Tests of the functions that read the Vale case files, with texts in the test."""

import sys
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import vale_cases as vc

SPDX = vc.SPDX + " MIT\n"
T = "tools/vale/tests/"
S = "tools/vale/styles/"


def case(name, want="''", rule="A", view=None, style="S"):
    lines = [f"- name: {name}", f"  rule: ../../styles/{style}/{rule}.yml"]
    lines += [f"  view: {view}"] if view else []
    lines += ["  input: |", "    Some text.", "", "    More text."]
    lines += ["  want: |", f"    {want}"] if want != "''" else [f"  want: {want}"]
    return "\n".join(lines) + "\n"


def alert(rule):
    return f"1:1:{rule}:A message."


class CasesOfTests(unittest.TestCase):
    def test_reads_each_case(self):
        text = SPDX + case("reports", alert("S.A")) + "\n# a note\n" + case("silent", view="G")
        cases = vc.cases_of(text + '- name: x\n  rule: ../../styles/S/A.yml\n  want: ""\n', "f")
        self.assertEqual(cases[0], vc.Case("reports", "S.A", None, None, (alert("S.A"),)))
        self.assertEqual(cases[1], vc.Case("silent", "S.A", "G", None, ()))
        self.assertEqual(cases[2], vc.Case("x", "S.A", None, None, ()))

    def test_refuses_each_line_that_the_layout_does_not_allow(self):
        keys = "the key lang is not of the set about, rule, view, format, input, want"
        for text, line, words in (
            (case("a") + "  lang: en\n", 9, keys),
            ("- name: a\n  want: ''\n", 2, "a case with no rule"),
            (case("a", "S.A here"), 9, "a want line that is not an alert"),
            ("- name: a\n  rule: ../../styles/S/A.yml\n  want: []\n", 4, "a flow list or map"),
        ):
            with self.subTest(words), self.assertRaises(ValueError) as raised:
                vc.cases_of(SPDX + text, "S/A.test.yml")
            self.assertEqual(str(raised.exception), f"S/A.test.yml:{line}: {words}")


class RuleLacksTests(unittest.TestCase):
    PATHS = (S + "S/A.yml", S + "S/B.yml", S + "S/C.yml", S + "S/sub/D.yml")

    def setUp(self):
        self.names, self.nested = vc.names_of("rule", self.PATHS)
        self.files = {
            T + "S/A.test.yml": SPDX + case("a", alert("S.A")) + case("b"),
            T + "S/B.test.yml": SPDX + case("b", rule="B"),
        }

    def test_names_of_puts_a_rule_in_a_subfolder_in_the_nested_list(self):
        self.assertEqual(self.names, ["S.A", "S.B", "S.C"])
        self.assertEqual(self.nested, [S + "S/sub/D.yml"])

    def test_lacks_names_each_rule_that_is_not_complete(self):
        expected = {"S.B": [vc.NO_REPORT], "S.C": [vc.NO_FILE], S + "S/sub/D.yml": [vc.NESTED]}
        self.assertEqual(vc.lacks("rule", self.names, self.nested, self.files), expected)
        self.files[T + "S/sub/D.test.yml"] = SPDX + case("d", alert("S.sub.D"))
        self.assertEqual(vc.lacks("rule", self.names, self.nested, self.files), expected)

    def test_an_alert_of_another_rule_does_not_count(self):
        self.files[T + "S/A.test.yml"] = SPDX + case("a", alert("S.B")) + case("b")
        found = vc.lacks("rule", self.names, self.nested, self.files)
        self.assertEqual(found["S.A"], [vc.NO_REPORT])

    def test_a_case_file_of_no_rule(self):
        self.files[T + "S/E.test.yml"] = SPDX + case("e", rule="E")
        found = vc.lacks("rule", self.names, [], self.files)
        self.assertEqual(found[T + "S/E.test.yml"], [vc.NO_TARGET])

    def test_no_case_file_at_all(self):
        found = vc.lacks("rule", self.names, [], {})
        self.assertEqual(found, {name: [vc.NO_FILE] for name in self.names})


class ViewLacksTests(unittest.TestCase):
    PATHS = (S + "config/views/G.yml", S + "config/views/H.yml")

    def setUp(self):
        self.names, self.nested = vc.names_of("view", self.PATHS)
        self.files = {
            T + "views/G.test.yml": SPDX + case("a", alert("S.A"), view="G") + case("b", view="G"),
            T + "views/H.test.yml": SPDX + case("a", view="H") + case("b", alert("S.A")),
        }

    def test_lacks_names_each_view_that_is_not_complete(self):
        self.assertEqual((self.names, self.nested), (["G", "H"], []))
        found = vc.lacks("view", self.names, self.nested, self.files)
        self.assertEqual(found, {"H": [vc.NO_REPORT]})

    def test_no_case_file_at_all(self):
        found = vc.lacks("view", self.names, [], {})
        self.assertEqual(found, {"G": [vc.NO_FILE], "H": [vc.NO_FILE]})


class OutputTests(unittest.TestCase):
    def test_grammar_missing(self):
        warning = (
            "W101 grammar \"java\" is not installed; add 'Grammars = java' to .vale.ini and run"
            " 'vale sync'; until then, comments are read by their delimiters"
        )
        self.assertTrue(vc.grammar_missing(warning))
        self.assertFalse(vc.grammar_missing("\u2714 0 errors, 0 warnings and 0 suggestions."))

    def test_ini_text(self):
        self.assertEqual(vc.ini_text(), "StylesPath = tools/vale/styles\n")


if __name__ == "__main__":
    unittest.main()
