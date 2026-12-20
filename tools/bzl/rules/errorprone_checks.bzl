# SPDX-License-Identifier: MIT
"""The Error Prone checks of our own that the strict package configuration makes errors.

Bazel's JavaBuilder runs only the default errors of Error Prone. Thus a check with the default
severity WARNING, or a check that is not on by default, reports only when the strict package
configuration (tools/build/BUILD.bazel) names it from ERROR_PRONE_CHECKS. A warning does not stop
the build, because -Werror does not count the warnings of Error Prone.
UngroupedOverloads is on, so that the overloads of one name stay together.

These checks do not run:
- Var, VarWithPrimitive, BooleanParameter, AddNullMarkedToClass, YodaCondition, SystemOut and
  Java8ApiChecker: they are not our style, or they give thousands of findings and no gain.
- ImmutableMemberCollection and the checks that prefer Guava: we do not use Guava types.
- InconsistentOverloads: it gives no fix, and a manual fix changes the order of record components
  and of the parameters of Cucumber steps.
"""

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
