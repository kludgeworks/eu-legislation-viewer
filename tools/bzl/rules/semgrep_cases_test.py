# SPDX-License-Identifier: MIT
"""Tests of the functions of semgrep_cases.py, on texts and dictionaries that the test holds."""

import importlib.util
import os
import sys
import tempfile
import unittest
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
spec = importlib.util.spec_from_file_location("semgrep_cases", HERE / "semgrep_cases.py")
cases = importlib.util.module_from_spec(spec)
spec.loader.exec_module(cases)

PY = "x = 1\n# ruleid: tested\nbad()\n# ok: tested\ngood()\n"


def staged(**texts):
    """The lines and the annotations of each case file."""
    return {name: (text.splitlines(), cases.annotations(text)) for name, text in texts.items()}


def check(passed=True, **matches):
    """A check whose matches map each case file to (expected lines, reported lines)."""
    entries = {n: {"expected_lines": e, "reported_lines": r} for n, (e, r) in matches.items()}
    return {"passed": passed, "matches": entries}


class LacksTests(unittest.TestCase):
    def test_empty_checks_give_each_id(self):
        missing = cases.lacks(["a", "b"], {}, {}, [])
        self.assertEqual(["a", "b"], list(missing))
        self.assertEqual([cases.LACKS_CHECK, cases.LACKS_RULEID, cases.LACKS_OK], missing["a"])

    def test_complete_rule(self):
        checks = {"tested": check(**{"rules.py": ([3], [3])})}
        self.assertEqual({}, cases.lacks(["tested"], checks, staged(**{"rules.py": PY}), []))

    def test_passed_check_with_no_expected_line(self):
        checks = {"tested": check(**{"rules.py": ([], [])})}
        missing = cases.lacks(
            ["tested"], checks, staged(**{"rules.py": "# ok: tested\ngood()\n"}), []
        )
        self.assertEqual({"tested": [cases.LACKS_RULEID, cases.LACKS_OK]}, missing)

    def test_ok_on_the_last_line(self):
        text = "# ruleid: tested\nbad()\n# ok: tested\n"
        checks = {"tested": check(**{"rules.py": ([2], [2])})}
        missing = cases.lacks(["tested"], checks, staged(**{"rules.py": text}), [])
        note = "a target line for the annotation on rules.py line 3"
        self.assertEqual({"tested": [cases.LACKS_OK, note]}, missing)

    def test_ok_in_a_file_where_the_rule_reports_nothing(self):
        files = staged(
            **{"rules.py": "# ruleid: tested\nbad()\n", "rules.js": "// ok: tested\ngood();\n"}
        )
        checks = {"tested": check(**{"rules.py": ([2], [2]), "rules.js": ([], [])})}
        self.assertEqual({"tested": [cases.LACKS_OK]}, cases.lacks(["tested"], checks, files, []))

    def test_ok_target_that_the_rule_reports(self):
        files = {"rules.py": (["# case", "bad()"], [("ruleid", "tested", 2), ("ok", "tested", 2)])}
        checks = {"tested": check(**{"rules.py": ([2], [2])})}
        self.assertEqual({"tested": [cases.LACKS_OK]}, cases.lacks(["tested"], checks, files, []))

    def test_ok_before_a_placeholder_comment(self):
        files = staged(**{"rules.py": "# ruleid: tested\nbad()\n# ok: tested\n# placeholder\n"})
        checks = {"tested": check(**{"rules.py": ([2], [2])})}
        self.assertEqual({"tested": [cases.LACKS_OK]}, cases.lacks(["tested"], checks, files, []))
        self.assertEqual({}, cases.lacks(["tested"], checks, files, ["tested"]))
        files = staged(
            **{"rules.py": "# ruleid: tested\nbad()\n# ok: tested\n# ruleid: tested\nbad()\n"}
        )
        checks = {"tested": check(**{"rules.py": ([2, 5], [2, 5])})}
        self.assertEqual(
            {"tested": [cases.LACKS_OK]}, cases.lacks(["tested"], checks, files, ["tested"])
        )

    def test_unknown_ids_are_reported(self):
        checks = {"tested": check(**{"rules.py": ([3], [3])}), "gone": check()}
        missing = cases.lacks(["tested"], checks, staged(**{"rules.py": PY}), ["other"])
        self.assertEqual({"gone": [cases.LACKS_RULE], "other": [cases.LACKS_RULE]}, missing)


class AnnotationTests(unittest.TestCase):
    def test_whole_word_and_target_line(self):
        self.assertEqual([("ok", "a-b", 3)], cases.annotations("x\n# ok: a-b\ny\n"))

    def test_lists_and_todo(self):
        text = "// ruleid: a, b\nx\n// todoruleid: c\n// todook: d\ny\n"
        self.assertEqual([("ruleid", "a", 2), ("ruleid", "b", 2)], cases.annotations(text))

    def test_comment_only(self):
        for line in ("# x", "  // x", "/* x", " * x"):
            self.assertTrue(cases.comment_only(line), line)
        self.assertFalse(cases.comment_only("x = 1  # y"))


class RuleIdsTests(unittest.TestCase):
    def test_no_invalid_rules(self):
        with self.assertRaises(ValueError):
            cases.rule_ids('{ Rule.id = ("a", ()); }')

    def test_no_id(self):
        with self.assertRaises(ValueError):
            cases.rule_ids("invalid_rules = [];")

    def test_ids_in_order(self):
        dump = 'Rule.id = ("zeta", ());\nmessage = "Rule.id = (\\"x\\", _)";\nRule.id = ("alpha", ());\ninvalid_rules = [];'
        self.assertEqual(["zeta", "alpha"], cases.rule_ids(dump))


class ResultOfTests(unittest.TestCase):
    def setUp(self):
        self.directory = tempfile.mkdtemp(dir=os.environ.get("TEST_TMPDIR"))
        for name in ("rules.yaml", "rules.py"):
            Path(self.directory, name).write_text("")

    def output(self, *keys):
        result = {"checks": {"a": check(**{"./rules.py": ([2], [2])})}}
        return {"results": {key: result for key in keys}}

    def test_accepted_keys(self):
        for key in ("rules.yaml", "./rules.yaml", os.path.join(self.directory, "rules.yaml")):
            _result, checks = cases.result_of(self.output(key), self.directory, ["rules.py"])
            self.assertEqual(["rules.py"], list(checks["a"]["matches"]), key)

    def test_no_key_or_two_keys(self):
        for output in (self.output("other.yaml"), self.output("rules.yaml", "./rules.yaml")):
            with self.assertRaises(ValueError):
                cases.result_of(output, self.directory, ["rules.py"])

    def test_match_key_that_is_not_a_case_file(self):
        with self.assertRaises(ValueError):
            cases.result_of(self.output("rules.yaml"), self.directory, ["rules.js"])


if __name__ == "__main__":
    unittest.main()
