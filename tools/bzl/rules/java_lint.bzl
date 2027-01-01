# SPDX-License-Identifier: MIT
"""PMD, SpotBugs and Refaster on our Java libraries, binaries and tests, and on the Java code of our
Kotlin libraries, as an aspect.

.bazelrc switches it on for each build and test. A finding fails the build, because the reports are
in the output group _validation, and the tests still run. It reads the Java sources of the
repository, not generated sources, and omits a target with the tag no-lint.

It follows the attributes in _ATTRS from the targets of the command. It does not follow the tools of
a genrule or the data of a test, so a build of such a target alone does not check their Java code. A
build of //... checks each target.
"""

load("@rules_java//java/common:java_info.bzl", "JavaInfo")
load("@rules_java//java/common:java_plugin_info.bzl", "JavaPluginInfo")
load("//tools/bzl/rules:errorprone_checks.bzl", "REFASTER_NAME_PATTERN")

def _own_jars(java):
    # The runtime_output_jars of a java_test do not have its own jar.
    return [output.class_jar for output in java.outputs.jars]

def _pmd(ctx, name, srcs, java):
    report = ctx.actions.declare_file(name + ".pmd.txt")
    listed = ctx.actions.declare_file(name + ".pmd-srcs")
    ctx.actions.write(listed, ",".join([f.path for f in srcs]))
    args = ctx.actions.args()
    args.add_all(["check", "--no-progress", "--no-cache", "-f", "text", "-R", ctx.file._pmd_rules])
    args.add("--file-list", listed)
    args.add("--report-file", report)
    args.add_joined("--aux-classpath", java.transitive_runtime_jars, join_with = ":")
    ctx.actions.run_shell(
        # PMD writes its findings into the report. Bazel deletes that when the action fails.
        command = '"$@" 2> "{0}.err" || {{ cat "{0}.err" "{0}" >&2; exit 1; }}'.format(report.path),
        arguments = [ctx.executable._pmd.path, args],
        inputs = depset(srcs + [listed, ctx.file._pmd_rules], transitive = [java.transitive_runtime_jars]),
        tools = [ctx.attr._pmd[DefaultInfo].files_to_run],
        outputs = [report],
        mnemonic = "Pmd",
        env = {"TMPDIR": "/tmp"},
    )
    return report

def _spotbugs(ctx, name, java):
    report = ctx.actions.declare_file(name + ".spotbugs.txt")
    args = ctx.actions.args()
    args.add_all(["-textui", "-effort:default", "-exclude", ctx.file._spotbugs_exclude])
    args.add_joined("-pluginList", ctx.files._spotbugs_plugins, join_with = ":")
    listed = ctx.actions.declare_file(name + ".spotbugs-classpath")

    # Of the dependencies only the interfaces, so that a change inside a method does not analyse again
    # all that depends on it. PMD needs the full jars: the interface jars do not show that a class is a
    # record, and PMD then fails on a record pattern.
    classpath = ctx.actions.args()
    classpath.set_param_file_format("multiline")
    classpath.add_all(java.transitive_compile_time_jars)
    ctx.actions.write(listed, classpath)
    args.add("-auxclasspathFromFile", listed)
    args.add_all(_own_jars(java))
    ctx.actions.run_shell(
        # SpotBugs also ends with 0 when it cannot read the filter or a class. Only its log says so.
        command = '"$@" > "{0}" 2> "{0}.err" && [ ! -s "{0}" ] && ! grep -q "errors occurred during analysis" "{0}.err" || {{ cat "{0}.err" "{0}" >&2; exit 1; }}'.format(report.path),
        arguments = [ctx.executable._spotbugs.path, args],
        inputs = depset(
            _own_jars(java) + [listed, ctx.file._spotbugs_exclude] + ctx.files._spotbugs_plugins,
            transitive = [java.transitive_compile_time_jars],
        ),
        tools = [ctx.attr._spotbugs[DefaultInfo].files_to_run],
        outputs = [report],
        mnemonic = "SpotBugs",
    )
    return report

def _refaster(ctx, name, srcs, java):
    """Error Prone with the one check Refaster."""
    report = ctx.actions.declare_file(name + ".refaster.sarif")

    # The jar of the target itself has its generated and its Kotlin classes. Only a Java rule has
    # compilation_info, and only there does a test show its classpath.
    compilation = java.compilation_info
    classpath = depset(_own_jars(java), transitive = [
        compilation.compilation_classpath if compilation else java.transitive_compile_time_jars,
    ])
    error_prone = ctx.toolchains[_JAVA_TOOLCHAIN].java._javabuilder.tool.executable
    plugins = depset([error_prone], transitive = [ctx.attr._picnic[JavaPluginInfo].plugins.processor_jars])
    args = ctx.actions.args()
    args.use_param_file("@%s", use_always = True)
    args.set_param_file_format("multiline")
    args.add("--diagnostics", report)
    args.add_all(classpath, before_each = "--cp")
    args.add_all(plugins, before_each = "--pp")
    options = compilation.javac_options.to_list() if compilation else []
    args.add_all(
        [t for option in options for t in ctx.tokenize(option) if t.startswith("--add-exports=")] +
        ["-XepDisableAllChecks", "-Xep:Refaster:ERROR", "-XepOpt:Refaster:NamePattern=" + REFASTER_NAME_PATTERN],
        before_each = "--javacopt",
    )
    args.add_all(srcs, before_each = "--src")
    ctx.actions.run_shell(
        # The report says true only when javac ends without an error, thus a crash, a finding and an
        # empty report all fail.
        command = '"$@" || exit 1; grep -q \'"executionSuccessful" *: *true\' "{0}" || {{ echo "Refaster has a finding or did not run:"; cat "{0}"; exit 1; }} >&2'.format(report.path),
        arguments = [ctx.executable._error_prone.path, args],
        inputs = depset(srcs, transitive = [classpath, plugins]),
        tools = [ctx.attr._error_prone[DefaultInfo].files_to_run],
        outputs = [report],
        mnemonic = "Refaster",
    )
    return report

_JAVA_TOOLCHAIN = "@bazel_tools//tools/jdk:toolchain_type"

_TOOLS = {
    "_error_prone": attr.label(default = "//tools/build:errorprone_action", executable = True, cfg = "exec"),
    "_picnic": attr.label(default = "//tools/build:picnic", providers = [JavaPluginInfo]),
    "_pmd": attr.label(default = "//tools/build:pmd_cli", executable = True, cfg = "exec"),
    "_pmd_rules": attr.label(default = "//tools/build:pmd.xml", allow_single_file = True),
    "_spotbugs": attr.label(default = "//tools/build:spotbugs_cli", executable = True, cfg = "exec"),
    "_spotbugs_exclude": attr.label(default = "//tools/build:spotbugs-exclude.xml", allow_single_file = True),
    "_spotbugs_plugins": attr.label_list(default = [
        "@maven//:com_h3xstream_findsecbugs_findsecbugs_plugin",
        "@maven//:com_mebigfatguy_sb_contrib_sb_contrib",
    ]),
}

_KINDS = ["java_library", "java_binary", "java_test", "kt_jvm_library"]

# The attribute app is of the rule spring_boot_jar, and associates is of Kotlin.
_ATTRS = ["deps", "runtime_deps", "exports", "app", "associates"]

def _java_lint_aspect_impl(target, ctx):
    below = [
        dep[OutputGroupInfo]._validation
        for name in _ATTRS
        for deps in [getattr(ctx.rule.attr, name, [])]
        for dep in (deps if type(deps) == "list" else [deps])
        if OutputGroupInfo in dep and "_validation" in dep[OutputGroupInfo]
    ]
    reports = []
    srcs = [f for f in getattr(ctx.rule.files, "srcs", []) if f.extension == "java" and f.is_source]
    if srcs and ctx.rule.kind in _KINDS and not target.label.repo_name and "no-lint" not in ctx.rule.attr.tags:
        name = target.label.name
        java = target[JavaInfo]
        reports = [_refaster(ctx, name, srcs, java), _pmd(ctx, name, srcs, java), _spotbugs(ctx, name, java)]
    return [OutputGroupInfo(_validation = depset(reports, transitive = below))]

java_lint_aspect = aspect(
    implementation = _java_lint_aspect_impl,
    attr_aspects = _ATTRS,
    attrs = _TOOLS,
    toolchains = [_JAVA_TOOLCHAIN],
)
