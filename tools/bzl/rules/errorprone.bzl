# SPDX-License-Identifier: MIT
"""Error Prone as an aspect: its findings and its fixes as outputs, apart from the compile.

bazel build --config=errorprone //...  (the findings: <name>.errorprone.sarif)
bazel build --config=errorprone --output_groups=+errorprone_patch \
  --aspects_parameters=fix=MissingBraces //libs/...  (the fixes: <name>.errorprone.patch)

For each target with Java code that the strict package configuration covers, an action runs javac with
Error Prone as a javac plugin, over the target's sources, with its classpath, its processors (the
--plugin and exported plugins among them) and its javacopts. The classpath holds the header jars
of the deps, so the target's own compile need not succeed. The findings action has the options of
the build, and Refaster, which the compile leaves to the aspect java_lint. The patch action runs
only the checks in `fix`, because Error Prone's patch mode runs only those. Its patch has paths
from the workspace root (git apply -p0), and its findings (<name>.errorprone-fix.sarif) are in the
same output group.
"""

load("@rules_java//java/common:java_info.bzl", "JavaInfo")
load("@rules_java//java/common:java_plugin_info.bzl", "JavaPluginInfo")
load("//tools/bzl/rules:errorprone_checks.bzl", "REFASTER_NAME_PATTERN")

_JAVA_TOOLCHAIN = "@bazel_tools//tools/jdk:toolchain_type"

# rules_java has no public API for the scope of a package configuration, or for the JavaBuilder jar
# that holds the Error Prone of the build.
def _strict(toolchain, label):
    for config in toolchain._package_configuration:
        if config.matches(config.package_specs, label):
            return True
    return False

def _errorprone_impl(target, ctx):
    if JavaInfo not in target or ctx.rule.kind not in ("java_library", "java_binary", "java_test", "kt_jvm_library"):
        return []
    toolchain = ctx.toolchains[_JAVA_TOOLCHAIN].java

    # Also the generated sources, for example OutlinesVersion.java, because the build checks them.
    srcs = [f for f in getattr(ctx.rule.files, "srcs", []) if f.extension == "java"]
    info = target[JavaInfo]
    if not srcs or not _strict(toolchain, target.label):
        return []
    compilation = info.compilation_info

    # The header jar of the target has the classes of its source jars, for example the jOOQ tables,
    # and its Kotlin classes.
    classpath = depset(transitive = [
        info.compile_jars,
        compilation.compilation_classpath if compilation else info.transitive_compile_time_jars,
    ])
    if compilation:
        options = compilation.javac_options.to_list()
        processing = info.annotation_processing
        processors = processing.processor_classnames if processing else []
        plugins = processing.processor_classpath if processing else depset()
    else:
        # kt_jvm_library does not say how it compiles its Java code: these are the options of the
        # build. The header jar has the generated classes, so no processor runs.
        options = depset(order = "preorder", transitive = [
            config.javac_opts
            for config in toolchain._package_configuration
            if config.matches(config.package_specs, target.label)
        ] + [ctx.fragments.java.default_javac_flags_depset, toolchain._javacopts]).to_list()
        processors = []
        plugins = depset(transitive = [
            plugin[JavaPluginInfo].plugins.processor_jars
            for plugin in ctx.rule.attr.plugins
            if JavaPluginInfo in plugin
        ])
    error_prone = toolchain._javabuilder.tool.executable

    # The javacopts in the order of the Javac action: toolchain, --javacopt, package configuration.
    # The strict configuration stops Refaster, and the last option wins.
    javacopts = [t for opt in reversed(options) for t in ctx.tokenize(opt)] + [
        "-Xep:Refaster:ERROR",
        "-XepOpt:Refaster:NamePattern=" + REFASTER_NAME_PATTERN,
    ]
    processorpath = depset([error_prone], transitive = [plugins])

    def run(diagnostics, patch = None):
        args = ctx.actions.args()
        args.use_param_file("@%s", use_always = True)
        args.set_param_file_format("multiline")
        args.add("--diagnostics", diagnostics)
        if patch:
            args.add("--patch", patch)
            args.add("--patch-checks", ctx.attr.fix)
        args.add_all(classpath, before_each = "--cp")
        args.add_all(processorpath, before_each = "--pp")
        args.add_all(processors, before_each = "--processor")
        args.add_all(javacopts, before_each = "--javacopt")
        args.add_all(srcs, before_each = "--src")
        ctx.actions.run_shell(
            # A finding or a compile error is data, with the level error. A run that failed without
            # one is a crash of javac.
            command = '"$@" || exit 1; if grep -q \'"executionSuccessful" *: *false\' "{0}" && ! grep -q \'"level" *: *"error"\' "{0}"; then cat "{0}" >&2; exit 1; fi'.format(diagnostics.path),
            arguments = [ctx.executable._action.path, args],
            inputs = depset(srcs, transitive = [classpath, processorpath]),
            tools = [ctx.attr._action[DefaultInfo].files_to_run],
            outputs = [diagnostics] + ([patch] if patch else []),
            mnemonic = "ErrorProneFix" if patch else "ErrorProne",
            progress_message = "Error Prone's fixes for %{label}" if patch else "Error Prone on %{label}",
        )

    # The findings action does not use `fix`, thus a new `fix` runs only the patch action again.
    diagnostics = ctx.actions.declare_file(target.label.name + ".errorprone.sarif")
    run(diagnostics)
    groups = {"errorprone_diagnostics": depset([diagnostics])}
    if ctx.attr.fix:
        patch = ctx.actions.declare_file(target.label.name + ".errorprone.patch")
        fix_diagnostics = ctx.actions.declare_file(target.label.name + ".errorprone-fix.sarif")
        run(fix_diagnostics, patch)

        # The group also has the findings of the checks in `fix`, also of the checks that the build
        # does not run.
        groups["errorprone_patch"] = depset([patch, fix_diagnostics])
    return [OutputGroupInfo(**groups)]

errorprone = aspect(
    implementation = _errorprone_impl,
    attrs = {
        # The checks whose fixes go into the patch, with commas between them. The name Refaster
        # selects the rules of Picnic.
        "fix": attr.string(default = ""),
        "_action": attr.label(
            default = "//tools/build:errorprone_action",
            executable = True,
            cfg = "exec",
        ),
    },
    fragments = ["java"],
    toolchains = [_JAVA_TOOLCHAIN],
)
