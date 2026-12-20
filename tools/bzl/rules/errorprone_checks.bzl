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

REFASTER_NAME_PATTERN selects the Refaster rules of Picnic that the strict package configuration
makes errors. It does not select these rules:
- The Immutable*, Multimap and Preconditions rules, StreamRules.StreamsStream,
  StringRules.StringsIsNullOrEmpty, ComparatorRules.ComparatorsMax and ComparatorsMin: they add
  Guava.
- AssertJThrowingCallableRules: they remove the typed exception of assertThatExceptionOfType.
- AssertJIntegerRules and AssertJLongRules: we keep isZero() and isOne().
- JUnitToAssertJRules: they add AssertJ to targets that do not depend on it.
- OptionalRules.RefasterEmitCommentBeforeOptionalOfFilter: it writes a comment into the code.
- StringRules.StringValueOfWithObject: Picnic's IdentityConversion refuses its result.
The pattern has no backslash and no dollar sign, because Bazel removes backslashes from a javacopt.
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

_REFASTER_OFF = [
    "(?:Immutable[A-Za-z]*|Multimap|Preconditions|AssertJThrowingCallable|AssertJInteger|AssertJLong|JUnitToAssertJ)Rules[^A-Za-z]",
    "StreamRules[^A-Za-z]StreamsStream",
    "StringRules[^A-Za-z]StringsIsNullOrEmpty",
    "ComparatorRules[^A-Za-z]Comparators(?:Max|Min)",
    "StringRules[^A-Za-z]StringValueOfWithObject",
    "OptionalRules[^A-Za-z]RefasterEmitCommentBeforeOptionalOfFilter",
]

REFASTER_NAME_PATTERN = "(?!%s).*" % "|".join(_REFASTER_OFF)
