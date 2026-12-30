# SPDX-License-Identifier: MIT
"""Tests that run the cases of a Semgrep rule file with the engine that Bazel gives."""

load("@rules_python//python:defs.bzl", "py_test")

def _engine_test(name, test_class, data = [], env = {}):
    py_test(
        name = name,
        size = "small",
        srcs = ["//tools/bzl/rules:semgrep_%s.py" % f for f in ("rule_test", "cases", "engine")] + ["//tools/bzl/rules:tool_run.py"],
        main = "//tools/bzl/rules:semgrep_rule_test.py",
        args = [test_class],
        data = ["//tools/semgrep:core", "//tools/semgrep:core_files", "//tools/semgrep:ca_bundle"] + data,
        env = dict(
            SEMGREP_CA_BUNDLE = "$(rootpath //tools/semgrep:ca_bundle)",
            SEMGREP_CORE = "$(rootpath //tools/semgrep:core)",
            SEMGREP_CORE_FILES = "$(rootpaths //tools/semgrep:core_files)",
            **env,
        ),
        tags = ["block-network"],
    )

def semgrep_rule_test(name, rules, cases, text_rules = []):
    """Runs the `cases` (each <stem of rules>.<ext>.case) of the rule file `rules`, and finds what each rule lacks.

    `text_rules` are the ids of the rules whose cases are comment lines."""
    _engine_test(name, "RuleCases", [rules] + cases, {
        "SEMGREP_CASES": " ".join(["$(rootpath %s)" % case for case in cases]),
        "SEMGREP_RULES": "$(rootpath %s)" % rules,
        "SEMGREP_TEXT_RULES": " ".join(text_rules),
    })

def semgrep_harness_test(name):
    """Proves the test of semgrep_rule_test on rules and cases that the test holds."""
    _engine_test(name, "Harness")
