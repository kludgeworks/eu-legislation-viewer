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

def _task_test_impl(name, visibility, scripts, data, env):
    bats_test(
        name = name,
        visibility = visibility,
        size = "small",
        srcs = [name + ".bats"],
        args = ["--print-output-on-failure"],
        data = _HELPERS + scripts + data,
        env = {"JQ": "$(rootpath %s)" % _JQ} | env,
    )

task_test = macro(
    doc = "Tests the task scripts with <name>.bats.",
    implementation = _task_test_impl,
    attrs = {
        "scripts": attr.label_list(
            configurable = False,
            doc = "The task scripts that the test runs.",
        ),
        "data": attr.label_list(
            configurable = False,
            doc = "Other files that the test reads.",
        ),
        "env": attr.string_dict(
            configurable = False,
            doc = "Environment variables in addition to JQ, which test_helper.bash puts on PATH.",
        ),
    },
)
