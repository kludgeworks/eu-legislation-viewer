# SPDX-License-Identifier: MIT
# The test of the BUILD rules of rules.yaml. No program runs this file.
# ruff: noqa: F821

# ruleid: bazel-genrule-glob-not-file-name
genrule(name="a", srcs=["a/B.java"], outs=["a.txt"])

# ruleid: bazel-genrule-glob-not-file-name
genrule(name="b", srcs=[JAVA + "a/B.java"], outs=["b.txt"])

# ruleid: bazel-genrule-glob-not-file-name
genrule(name="c", srcs=glob(["a/*.java"]) + [JAVA + "a/B.java"], outs=["c.txt"])

# ok: bazel-genrule-glob-not-file-name
genrule(name="d", srcs=glob([JAVA + "a/*.java"]) + [":version"], outs=[JAVA + "a/V.java"])

# ok: bazel-genrule-glob-not-file-name
genrule(name="e", srcs=[":sources"], outs=[JAVA + "a/V.java"])

# ok: bazel-genrule-glob-not-file-name
java_library(name="f", srcs=[JAVA + "a/B.java"])
