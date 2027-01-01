# SPDX-License-Identifier: MIT
"""The bats test of a task script: <name>.bats, with the helpers and Bazel's jq."""

load("@bazel_lib//lib:bats.bzl", "bats_test")

_JQ = "@multitool//tools/jq"

_HELPERS = [
    "stub.bash",
    "test_helper.bash",
    "//tools/lib:ui.bash",
    _JQ,
]

def task_test(name, scripts = [], data = [], env = {}):
    """Tests the task scripts with <name>.bats.

    Args:
      name: the name of the test and of its .bats file.
      scripts: the task scripts that the test runs.
      data: other files that the test reads.
      env: environment variables in addition to JQ, which test_helper.bash puts on PATH.
    """
    bats_test(
        name = name,
        size = "small",
        srcs = [name + ".bats"],
        args = ["--print-output-on-failure"],
        data = _HELPERS + scripts + data,
        env = {"JQ": "$(rootpath %s)" % _JQ} | env,
    )
