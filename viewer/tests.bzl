# SPDX-License-Identifier: MIT
"""How the tests of the viewer run, for modulith_app.

A test class runs by the end of its name, and TestKindsTest checks the names. The classes of a
module with the same end run in one JVM, for example :viewer-catalogue-unit. The classes of the
base package run by APPLICATION_RUNS, for example :viewer-unit.
"""

# Bazel keeps four cores for each of these tests. Tests that run together make each other slow.
DOCKER = [
    "cpu:4",
    "requires-docker",
]

# What each run can read. The JDK will stop Mockito when it attaches itself, so it starts as an agent.
TEST_RUN = {
    "data": [
        ":formex-extracts",
        "//libs/formex-converter:expected",
        "//libs/formex-converter:fixtures",
        "//libs/formex-converter:legal-text.xsd",
        "@maven//:org_mockito_mockito_core",
    ],
    # Many of these JVMs run on one machine, and without a limit each takes up to a quarter of its memory.
    # A Spring context holds its containers until it closes, so only the last one stays open.
    "jvm_flags": [
        "-Xmx1536m",
        "-Dspring.test.context.cache.maxSize=1",
        "-javaagent:$(rootpath @maven//:org_mockito_mockito_core)",
        "-Dlegal-text.xsd=$(rootpath //libs/formex-converter:legal-text.xsd)",
    ],
    "size": "medium",
}

# These runs use four threads. The runs with Spring contexts of their own do not.
THREADS = TEST_RUN | {
    "jvm_flags": TEST_RUN["jvm_flags"] + [
        "-D%s.execution.parallel.%s" % (engine, option)
        for engine in [
            "cucumber",
            "junit.jupiter",
        ]
        for option in [
            "enabled=true",
            "mode.classes.default=concurrent",
            "config.strategy=fixed",
            "config.fixed.parallelism=4",
        ]
    ],
    "tags": ["cpu:4"],
}

# A test class is in the first run whose `classes` fits, so "integration" (IT) comes after the runs
# with ControllerIT and ApiDocumentationIT. TestKindsTest reads `kinds` from the table of modulith_app.
TEST_RUNS = {
    "api-docs": TEST_RUN | {
        "application": True,
        "classes": "ApiDocumentationIT",
        "tags": DOCKER + ["api-snippets"],
    },
    # These tests start a Spring context without Docker (Testcontainers).
    "web": TEST_RUN | {"classes": "ControllerIT"},
    "integration": TEST_RUN | {
        "application": True,
        "classes": "IT",
        "kinds": [
            "ModuleIT",
            "AdapterIT",
            "ApplicationIT",
        ],
        # One Docker run for each module. Each class (a ModuleIT is an @ApplicationModuleTest) starts
        # its containers, one after the other.
        "size": "large",
        "tags": DOCKER,
    },
    # The examples tagged @known-bug. The run fails when one of them passes.
    "known-bugs": THREADS | {"classes": "KnownBugs"},
    # The business rules, without the examples tagged @known-bug.
    "rules": THREADS | {
        "classes": "Rules",
        "size": "large",
    },
    "unit": THREADS | {"classes": "Test"},
}

# The runs of the base package. Their classes test the whole application, also as one jar.
APPLICATION_RUNS = {
    "web": TEST_RUN | {"classes": "ControllerIT"},
    "integration": TEST_RUN | {
        "classes": "IT",
        "data": TEST_RUN["data"] + [
            ":migrations",
            ":viewer-app",
        ],
        "jvm_flags": TEST_RUN["jvm_flags"] + ["-Dviewer.jar=$(rlocationpath :viewer-app)"],
        "kinds": ["ApplicationIT"],
        "size": "large",
        "tags": DOCKER,
    },
    "unit": {
        "classes": "Test",
        "data": [
            ":legal-text-readers",
            ":viewer-all-test-classes",
            ":viewer-app",
            "//libs/formex-converter:legal-text.xsd",
        ],
        "jvm_flags": [
            # ArchUnit holds all classes: about 1 GB after a collection.
            "-Xmx2g",
            "-Dlegal-text.xsd=$(rlocationpath //libs/formex-converter:legal-text.xsd)",
            "-Dviewer.jar=$(rlocationpath :viewer-app)",
            "-Dviewer.legal-text-readers='$(rlocationpaths :legal-text-readers)'",
            "-Dviewer.test-classes='$(rlocationpaths :viewer-all-test-classes)'",
        ],
        "size": "medium",
        "tags": ["cpu:4"],
    },
}
