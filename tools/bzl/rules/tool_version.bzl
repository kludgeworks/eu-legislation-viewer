# SPDX-License-Identifier: MIT
"""A test that proves that a tool of Bazel has the version of mise.toml."""

load("@rules_python//python:defs.bzl", "py_test")

def tool_version_test(name, tool, mise_key, version_args, data = [], argv0 = None, engine_files = None):
    """Starts `tool` with `version_args` and compares its version with the value of `mise_key` in mise.toml.

    Args:
      name: the name of the test.
      tool: the label of the tool.
      mise_key: the key of the tool in the [tools] of mise.toml.
      version_args: the arguments that make the tool print its version.
      data: more files for the test.
      argv0: the name that the tool gets. None gives the path of the tool.
      engine_files: the files of the engine of Semgrep. Then the command of semgrep_engine.py starts the tool.
    """
    srcs = ["//tools/bzl/rules:tool_run.py", "//tools/bzl/rules:tool_version_test.py"]
    env = {
        "BAZEL_PIN": "tools/build/multitool.lock.json" if tool.startswith("@multitool//") else "MODULE.bazel",
        "MISE_KEY": mise_key,
        "MISE_TOML": "$(rootpath //:mise.toml)",
        "TOOL": "$(rootpath %s)" % tool,
        "VERSION_ARGS": " ".join(version_args),
    }
    data = [tool, "//:mise.toml"] + data
    if argv0 != None:
        env["TOOL_ARGV0"] = argv0
    if engine_files != None:
        srcs.append("//tools/bzl/rules:semgrep_engine.py")
        data.append(engine_files)
        env["ENGINE_FILES"] = "$(rootpaths %s)" % engine_files
    py_test(
        name = name,
        size = "small",
        srcs = srcs,
        main = "//tools/bzl/rules:tool_version_test.py",
        data = data,
        env = env,
        tags = ["block-network"],
    )
