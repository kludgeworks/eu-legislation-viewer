# SPDX-License-Identifier: MIT
"""Our Java targets: Bazel's own, and the lint of their sources.

Each macro makes the target `name`, and `name`-lint, which runs PMD and SpotBugs one time each over
its sources, as build actions. A finding fails the build of `name`-lint. `bazel build //...` and
`bazel test //...` build it, but a `bazel test` of one target or with --build_tests_only does not.
To omit the lint, say why in `no_lint`.
"""

load("@contrib_rules_jvm//java:defs.bzl", _java_junit5_test = "java_junit5_test", _java_test_suite = "java_test_suite")
load("@rules_java//java:defs.bzl", _java_binary = "java_binary", _java_library = "java_library")
load("@rules_java//java/common:java_info.bzl", "JavaInfo")

# SpotBugs exits with 0 also when it finds something, or when a part of its analysis fails. Its
# standard error lists its errors, which fail the lint, and then the classes that it does not know.
_RUN = """
report=$1
shift
"$@" >"$report" 2>"$report.err" || {
  cat "$report" "$report.err" >&2
  exit 1
}
status=0
if [ -s "$report" ]; then
  cat "$report" >&2
  status=1
fi
if grep -q '^The following errors occurred during analysis' "$report.err"; then
  sed '/^The following classes needed for analysis were missing/,$d' "$report.err" >&2
  status=1
fi
exit $status
"""

# The memory is the peak that each took on the viewer's test classes, in MB.
def _pmd_resources(_os, _inputs):
    return {"cpu": 2, "memory": 2600}

def _spotbugs_resources(_os, _inputs):
    return {"cpu": 2, "memory": 1200}

def _java_lint_impl(ctx):
    infos = [target[JavaInfo] for target in ctx.attr.targets]
    jars = [output.class_jar for info in infos for output in info.outputs.jars]
    classpath = depset(jars, transitive = [
        info.transitive_runtime_jars
        for info in infos + [dep[JavaInfo] for dep in ctx.attr.deps]
    ])

    def run(linter, executable, args, inputs, resources):
        report = ctx.actions.declare_file("%s.%s.txt" % (ctx.label.name, linter.lower()))
        ctx.actions.run_shell(
            command = _RUN,
            arguments = [report.path, executable.executable.path] + args,
            inputs = inputs,
            tools = [executable],
            outputs = [report],
            mnemonic = linter,
            progress_message = linter + " on %{label}",
            resource_set = resources,
        )
        return report

    sources = ctx.actions.args()
    sources.use_param_file("%s", use_always = True)
    sources.set_param_file_format("multiline")
    sources.add_all(ctx.files.srcs)
    pmd = ctx.actions.args()
    pmd.add_all(["check", "--no-progress", "--no-cache", "--format", "text"])
    pmd.add("--rulesets", ctx.file._pmd_rules)
    pmd.add_joined("--aux-classpath", classpath, join_with = ctx.configuration.host_path_separator)
    pmd.add("--file-list")

    spotbugs = ctx.actions.args()
    spotbugs.add_all(["-textui", "-effort:default"])
    spotbugs.add("-exclude", ctx.file._spotbugs_exclude)
    spotbugs.add_joined("-pluginList", ctx.files._spotbugs_plugins, join_with = ctx.configuration.host_path_separator)
    spotbugs.add_all(jars)

    return [DefaultInfo(files = depset([
        run("PMD", ctx.attr._pmd[DefaultInfo].files_to_run, [pmd, sources], depset(ctx.files.srcs + [ctx.file._pmd_rules], transitive = [classpath]), _pmd_resources),
        run("SpotBugs", ctx.attr._spotbugs[DefaultInfo].files_to_run, [spotbugs], jars + [ctx.file._spotbugs_exclude] + ctx.files._spotbugs_plugins, _spotbugs_resources),
    ]))]

java_lint = rule(
    implementation = _java_lint_impl,
    doc = "Runs PMD on the sources, and SpotBugs on the classes, of Java targets. A finding fails the build.",
    attrs = {
        "deps": attr.label_list(
            providers = [JavaInfo],
            doc = "What the targets compile against, for PMD's types: a java_test does not give it.",
        ),
        "srcs": attr.label_list(allow_files = [".java"], mandatory = True),
        "targets": attr.label_list(
            providers = [JavaInfo],
            mandatory = True,
            doc = "The targets that compile srcs",
        ),
        "_pmd": attr.label(default = "//tools/build:pmd_cli", executable = True, cfg = "exec"),
        "_pmd_rules": attr.label(default = "//tools/build:pmd.xml", allow_single_file = True),
        "_spotbugs": attr.label(default = "//tools/build:spotbugs_cli", executable = True, cfg = "exec"),
        "_spotbugs_exclude": attr.label(default = "//tools/build:spotbugs-exclude.xml", allow_single_file = True),
        "_spotbugs_plugins": attr.label_list(default = [
            "@maven//:com_h3xstream_findsecbugs_findsecbugs_plugin",
            "@maven//:com_mebigfatguy_sb_contrib_sb_contrib",
        ]),
    },
)

def _lint(name, targets, no_lint, kwargs):
    if kwargs.get("srcs") and not no_lint:
        java_lint(
            name = name + "-lint",
            testonly = kwargs.get("testonly", False),
            srcs = kwargs["srcs"],
            targets = targets,
            deps = kwargs.get("deps", []),
        )

def java_library(name, no_lint = None, **kwargs):
    """A java_library, with the lint of its sources.

    Args:
      name: the library.
      no_lint: why its sources have no lint here, for example because a tool writes them.
      **kwargs: passed to java_library.
    """
    _java_library(name = name, **kwargs)
    _lint(name, [name], no_lint, kwargs)

def java_binary(name, no_lint = None, **kwargs):
    """A java_binary, with the lint of its sources, if it has any.

    Args:
      name: the binary.
      no_lint: why its sources have no lint here.
      **kwargs: passed to java_binary.
    """
    _java_binary(name = name, **kwargs)
    _lint(name, [name], no_lint, kwargs)

def java_junit5_test(name, no_lint = None, **kwargs):
    """A java_junit5_test of contrib_rules_jvm, with the lint of its sources, if it has any.

    Args:
      name: the test.
      no_lint: why its sources have no lint here.
      **kwargs: passed to java_junit5_test.
    """
    _java_junit5_test(name = name, **kwargs)
    _lint(name, [name], no_lint, kwargs | {"testonly": True})

def java_test_suite(name, srcs, test_suffixes = ["Test.java"], no_lint = None, **kwargs):
    """A java_test_suite of contrib_rules_jvm on JUnit 5, with one lint for all its test classes.

    Args:
      name: the test_suite.
      srcs: the test classes, one test for each, and the classes that they share.
      test_suffixes: how the file name of a test class ends.
      no_lint: why its sources have no lint here.
      **kwargs: passed to java_test_suite.
    """
    _java_test_suite(name = name, srcs = srcs, runner = "junit5", test_suffixes = test_suffixes, **kwargs)
    tests = [src for src in srcs if any([src.endswith(suffix) for suffix in test_suffixes])]

    # The library that contrib_rules_jvm makes of the classes that are not tests.
    shared = [name + "-test-lib"] if len(tests) < len(srcs) else []
    _lint(name, [src.removesuffix(".java") for src in tests] + shared, no_lint, kwargs | {"srcs": srcs, "testonly": True})
