# SPDX-License-Identifier: MIT
"""A test that runs the Vale cases of the rules of one style, or of views, with the real Vale."""

load("@rules_python//python:defs.bzl", "py_test")

_TEST = "//tools/bzl/rules:vale_rule_test.py"

def vale_rule_test(name, cases, rules = [], views = []):
    """Makes a py_test that checks the cases of each rule or view, and runs them with `vale test`.

    Args:
      name: the name of the test.
      cases: the case files (.test.yml).
      rules: the rule files of one style. Give this or views, not the two.
      views: the view files.
    """
    if bool(rules) == bool(views):
        fail("vale_rule_test needs exactly one of rules and views")
    targets = rules or views
    py_test(
        name = name,
        size = "small",
        srcs = [_TEST, "//tools/bzl/rules:tool_run.py", "//tools/bzl/rules:vale_cases.py"],
        main = _TEST,
        data = cases + targets + [
            "//tools/vale:grammars",
            "//tools/vale:styles",
            "@multitool//tools/vale",
        ],
        env = {
            "CASES": " ".join(["$(rootpaths %s)" % c for c in cases]),
            "GRAMMARS": "$(rootpaths //tools/vale:grammars)",
            "KIND": "rule" if rules else "view",
            "STYLES": "$(rootpaths //tools/vale:styles)",
            "TARGETS": " ".join(["$(rootpaths %s)" % t for t in targets]),
            "VALE": "$(rootpath @multitool//tools/vale)",
        },
        tags = ["block-network"],
    )
