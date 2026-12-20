# SPDX-License-Identifier: MIT
"""The Error Prone checks of our own that the strict package configuration makes errors."""

# Error Prone's own checks that are errors in our packages. Bazel's JavaBuilder runs only Error
# Prone's default errors, so a check of default severity WARNING, or one that Error Prone has off,
# reports only when the strict package configuration (tools/build/BUILD.bazel) names it. A warning would not fail the build: -Werror does not count
# Error Prone's warnings. UngroupedOverloads is on: the overloads of one name stand together. Off,
# with the reason: Var and VarWithPrimitive, BooleanParameter, AddNullMarkedToClass, YodaCondition,
# SystemOut and Java8ApiChecker (not our style, or thousands of findings with no gain);
# ImmutableMemberCollection and the checks that prefer Guava (we do not use Guava types);
# InconsistentOverloads (it offers no fix, and its fix would reorder record components and the
# parameters of Cucumber steps).
ERROR_PRONE_CHECKS = [
    "DefaultLocale",
    "DifferentNameButSame",
    "FutureReturnValueIgnored",
    "MissingBraces",
    "RemoveUnusedImports",
    "StringSplitter",
    "UngroupedOverloads",
    "UnnecessarilyFullyQualified",
    "UnusedMethod",
    "UnusedVariable",
]
