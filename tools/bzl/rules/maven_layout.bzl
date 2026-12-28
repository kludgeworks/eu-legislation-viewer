# SPDX-License-Identifier: MIT
"""The Maven layout of a package: src/<kind>/java, src/<kind>/kotlin and src/<kind>/resources.

These macros have the only globs of the four folders. The kind is "main" or "test".
"""

load("@rules_java//java:defs.bzl", "java_library")

def maven_sources(kind, pattern):
    """The Java and Kotlin sources of src/<kind> whose path below java or kotlin fits the pattern."""
    return native.glob(
        ["src/%s/java/%s.java" % (kind, pattern), "src/%s/kotlin/%s.kt" % (kind, pattern)],
        allow_empty = True,
    )

def maven_resources(name, kind, exclude = [], resources = [], **kwargs):
    """A library with each file of src/<kind>/resources, at the root of the class path.

    Args:
      name: the name of the library.
      kind: "main" or "test".
      exclude: the patterns of the files that are not in the library, relative to src/<kind>/resources.
      resources: generated files in src/<kind>/resources.
      **kwargs: the other attributes of java_library.
    """
    folder = "src/%s/resources" % kind
    java_library(
        name = name,
        resource_strip_prefix = "%s/%s" % (native.package_name(), folder),
        resources = native.glob(
            [folder + "/**"],
            exclude = [folder + "/" + pattern for pattern in exclude],
            allow_empty = True,
        ) + resources,
        **kwargs,
    )
