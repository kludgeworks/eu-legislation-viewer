# SPDX-License-Identifier: MIT
"""A Spring Modulith application: one library for each application module, and their tests.

modulith_app makes these targets, here for the application viewer and its module catalogue:
  :viewer                          the code of the base package, with all modules at run time
  :viewer-catalogue                what other modules use. They compile against the types of the
                                   base package of the module and of @NamedInterface, or all when
                                   the module is OPEN. They run with all of the module
  :viewer-catalogue-internals      the module itself, Java and Kotlin together, for its tests only
  :viewer-catalogue-test-classes   its test folder
  :viewer-catalogue-unit           a test run, which is one JVM
  :viewer-shared-test-classes      the test folders that are not of a module, for all tests
  :viewer-own-classes              the base package without the modules, for the tests of a module
  :viewer-all-test-classes         the jars of all test classes
  :viewer-unit                     a test run of the base package, from application_runs
  :resources, :test-resources      src/main/resources and src/test/resources, without a prefix,
                                   because the jar of the application names them from the package
  :test-runs                       /dev/kludgeworks/build/modulith/test-runs.json in
                                   :test-resources: a list with the place, the name, `classes` and
                                   the kinds of each run
Each test library has //tools/build:modulith_test_support, which gives a module test the model of
the modules without the test classes.
The modules and their dependencies come from the source code: see modulith_modules.bzl. The Kotlin
toolchain needs experimental_strict_kotlin_deps = "error". Without it, the Kotlin tests of a module
can use the internals of another module.
"""

load("@bazel_skylib//rules:write_file.bzl", "write_file")
load("@rules_java//java:defs.bzl", "java_library", "java_test")
load("@rules_java//java/common:java_info.bzl", "JavaInfo")
load("@rules_kotlin//kotlin:jvm.bzl", "kt_jvm_library")
load(":maven_layout.bzl", "maven_resources", "maven_sources")

def _exposed_types_impl(ctx):
    if len(ctx.attr.runtime_deps) != 1:
        fail("%s: runtime_deps must have one label, the library of the module." % ctx.label)
    internals = ctx.attr.runtime_deps[0]
    jar = internals[JavaInfo].java_outputs[0]
    api = ctx.actions.declare_file(ctx.label.name + "-api.jar")
    ctx.actions.run(
        executable = ctx.executable._tool,
        arguments = [jar.compile_jar.path, api.path, str(ctx.label).replace("@@//", "//"), ctx.attr.package],
        inputs = [jar.compile_jar],
        outputs = [api],
        mnemonic = "ModulithApi",
        progress_message = "Exposed types of the module %{label}",
    )
    return [
        JavaInfo(
            output_jar = jar.class_jar,
            compile_jar = api,
            deps = [dep[JavaInfo] for dep in ctx.attr.deps],
            runtime_deps = [internals[JavaInfo]],
        ),
        DefaultInfo(files = depset([jar.class_jar]), runfiles = internals[DefaultInfo].default_runfiles),
        OutputGroupInfo(_validation = depset([api])),
    ]

_exposed_types = rule(
    implementation = _exposed_types_impl,
    attrs = {
        "deps": attr.label_list(providers = [JavaInfo]),
        "package": attr.string(mandatory = True),
        # The library of the module. The aspects read an attribute with this name.
        "runtime_deps": attr.label_list(mandatory = True, providers = [JavaInfo]),
        "_tool": attr.label(default = "//tools/build:modulith_api", executable = True, cfg = "exec"),
    },
    provides = [JavaInfo],
)

def _own_classes_impl(ctx):
    jar = ctx.attr.library[JavaInfo].java_outputs[0]
    return [
        JavaInfo(output_jar = jar.class_jar, compile_jar = jar.compile_jar),
        DefaultInfo(files = depset([jar.class_jar])),
    ]

_own_classes = rule(
    implementation = _own_classes_impl,
    doc = "The classes of a library without its dependencies.",
    attrs = {"library": attr.label(mandatory = True, providers = [JavaInfo])},
    provides = [JavaInfo],
)

def _library(srcs, inside = [], deps = [], **kwargs):
    """A library of Java, Kotlin or both.

    The libraries in `inside` are open to it. For Kotlin they are `associates`, because only an
    associate sees what is `internal`. For Java they are `deps`, where a package sees its own types.
    """
    if any([src.endswith(".kt") for src in srcs]):
        kt_jvm_library(srcs = srcs, associates = inside, deps = deps, **kwargs)
    else:
        # A library without sources, for example of a module without tests, cannot have deps.
        java_library(srcs = srcs, deps = inside + deps if srcs else [], **kwargs)

def junit_run(name, srcs, runtime_deps, **kwargs):
    """Runs test classes in one JVM.

    Args:
      name: the name of the test.
      srcs: the sources of the test classes, in src/test/java or src/test/kotlin.
      runtime_deps: the libraries that have the classes.
      **kwargs: the other attributes of java_test.
    """
    java_test(
        name = name,
        args = [src.split("/", 3)[3].rpartition(".")[0].replace("/", ".") for src in srcs],
        main_class = "dev.kludgeworks.build.tests.SuiteRunner",
        use_testrunner = False,
        runtime_deps = runtime_deps + ["//tools/build:suite_runner"] + _per_method(["//tools/testsperline:listener"]),
        data = kwargs.pop("data", []) + _per_method(["@maven//:org_jacoco_org_jacoco_agent_runtime"]),
        # The last -D of a property wins, so these come after the flags of the run.
        jvm_flags = kwargs.pop("jvm_flags", []) + _per_method([
            "-javaagent:$(rootpath @maven//:org_jacoco_org_jacoco_agent_runtime)=output=none,sessionid=start,includes=dev.groknull.kludgeworks.eu.legislation.*",
            "-Dtestsperline.memo=false",
        ] + ["-D%s.execution.parallel.enabled=false" % engine for engine in ["cucumber", "junit.jupiter"]]),
        **kwargs,
    )

def _per_method(values):
    """The values only in the run of tests per method (--config=tests-per-method, tools/testsperline)."""
    return select({
        "//tools/testsperline:on": values,
        "//conditions:default": [],
    })

def _runs(name, srcs, runs, application):
    for run, attributes in runs.items():
        attributes = dict(attributes)
        end = attributes.pop("classes")
        attributes.pop("kinds", None)
        runtime_deps = [name + "-test-classes"] + (application if attributes.pop("application", False) else [])
        classes = [src for src in srcs if src.endswith((end + ".java", end + ".kt"))]
        srcs = [src for src in srcs if src not in classes]
        if classes:
            junit_run(name = "%s-%s" % (name, run), srcs = classes, runtime_deps = runtime_deps, **attributes)

def _all_used(modules, module):
    """The modules that a module uses, directly or through other modules."""
    used = {name: True for name in modules[module]}
    for _ in modules:
        used.update({name: True for other in used for name in modules[other]})
    return sorted(used)

def modulith_app(
        name,
        base_package,
        modules,
        deps,
        generated_srcs = [],
        plugins = [],
        resources = [],
        runtime_deps = [],
        test_deps = [],
        test_resources_exclude = [],
        test_runs = {},
        application_runs = {},
        visibility = None):
    """An application, its modules and their tests.

    A test of a module can use its internals, and the exposed types and the test classes of each
    module that it uses, directly or through others. It can also use the base package. A folder of
    test classes without a module in src/main is for the tests of all modules, and can use only the
    libraries. The test classes of the base package can use everything.

    Args:
      name: the name of the application, and the start of the name of each other target.
      base_package: the package of the application class.
      modules: each module with the modules that it uses. The modulith_app of the repository that
        modulith.app makes in MODULE.bazel gives this and base_package.
      deps: the libraries. The application and each module can use all of them.
      generated_srcs: generated sources, as src/main/java/... . Each belongs to the module in whose
        folder it is.
      plugins: the plugins of javac. A library with Kotlin does not read them from --plugin.
      resources: generated files in src/main/resources.
      runtime_deps: what the application has at run time only.
      test_deps: the libraries of the tests, in addition to deps.
      test_resources_exclude: the files of src/test/resources that are not on the class path,
        relative to that folder.
      test_runs: the test runs of each module. The key is the name of the run. The value has the
        attributes of its java_test, in `classes` the end of the names of its test classes, and
        `application = True` when they start the application. The other runs have only the modules
        that their module uses. A class is in the first run that fits. `kinds` lists the ends of the
        names of the kinds that the run takes, when they are longer than `classes`.
      application_runs: the test runs of the base package, in the same form as test_runs. Each has
        all of the application.
      visibility: the visibility of the application. The filegroup of all test classes has it also,
        so that the check of copies (//tools/build:cpd) can read them.
    """
    folder = base_package.replace(".", "/")
    maven_resources(name = "resources", kind = "main", resources = resources)
    write_file(
        name = "test-runs",
        testonly = True,
        out = "src/test/resources/dev/kludgeworks/build/modulith/test-runs.json",
        content = [json.encode([
            {
                "place": place,
                "name": run,
                "classes": attributes["classes"],
                "kinds": attributes.get("kinds", [attributes["classes"]]),
            }
            for place, runs in [("module", test_runs), ("application", application_runs)]
            for run, attributes in runs.items()
        ])],
    )
    maven_resources(
        name = "test-resources",
        kind = "test",
        exclude = test_resources_exclude,
        resources = [":test-runs"],
        testonly = True,
    )
    runtime_deps = runtime_deps + [":resources"]
    exposed = {module: "%s-%s" % (name, module) for module in modules}
    all_test_deps = deps + test_deps + ["//tools/build:modulith_test_support"]
    shared = name + "-shared-test-classes"
    shared_srcs = [
        src
        for src in maven_sources("test", folder + "/*/**/*")
        if src.partition("/%s/" % folder)[2].partition("/")[0] not in modules
    ]
    for src in shared_srcs:
        for run in test_runs.values():
            if src.endswith((run["classes"] + ".java", run["classes"] + ".kt")):
                fail("%s would never run: its folder is not a module of src/main. Move it to the folder of a module or to the base package." % src)
    _library(
        name = shared,
        testonly = True,
        srcs = shared_srcs,
        plugins = plugins,
        runtime_deps = [":test-resources"],
        deps = all_test_deps,
    )
    for src in generated_srcs:
        if src.partition("src/main/java/%s/" % folder)[2].partition("/")[0] not in modules:
            fail("generated_srcs: %s is not in the folder of a module, so no library has it." % src)
    for module, uses in modules.items():
        target = exposed[module]
        module_deps = deps + [exposed[used] for used in uses]
        generated = "src/main/java/%s/%s/" % (folder, module)
        _library(
            name = target + "-internals",
            srcs = maven_sources("main", "%s/%s/**/*" % (folder, module)) + [src for src in generated_srcs if src.startswith(generated)],
            plugins = plugins,
            deps = module_deps,
        )
        _exposed_types(
            name = target,
            package = "%s.%s" % (base_package, module),
            runtime_deps = [target + "-internals"],
            deps = module_deps,
        )
        all_used = [exposed[used] for used in _all_used(modules, module)]
        test_srcs = maven_sources("test", "%s/%s/**/*" % (folder, module))
        _library(
            name = target + "-test-classes",
            testonly = True,
            srcs = test_srcs,
            inside = [target + "-internals"],
            plugins = plugins,
            runtime_deps = runtime_deps + [":test-resources"],
            deps = all_test_deps + [name + "-own-classes", shared] + all_used + [used + "-test-classes" for used in all_used],
        )
        _runs(target, test_srcs, test_runs, application = [name])
    _library(
        name = name,
        srcs = maven_sources("main", folder + "/*"),
        plugins = plugins,
        runtime_deps = runtime_deps,
        visibility = visibility,
        deps = deps + exposed.values(),
    )

    test_srcs = maven_sources("test", folder + "/*")
    _library(
        name = name + "-test-classes",
        testonly = True,
        srcs = test_srcs,
        plugins = plugins,
        runtime_deps = [":test-resources"],
        deps = all_test_deps + [name, shared] +
               [target + end for target in exposed.values() for end in ["-internals", "-test-classes"]],
    )
    _runs(name, test_srcs, application_runs, application = [])

    # The tests of a module compile against these, and do not depend on all modules through them.
    _own_classes(name = name + "-own-classes", library = name)
    native.filegroup(
        name = name + "-all-test-classes",
        testonly = True,
        srcs = [shared] + [target + "-test-classes" for target in [name] + exposed.values()],
        visibility = visibility,
    )
