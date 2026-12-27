<!-- SPDX-License-Identifier: MIT -->

# How to write a test

`viewer/src/test/rules/README.md` says how to write a business rule. `CodingRulesTest` and
`TestKindsTest` check the structure of the test classes. This page gives the kinds of tests and the
other conventions.

## The kinds

| Kind | What it checks | Name | What it starts | What it can replace with a double | Run |
| --- | --- | --- | --- | --- | --- |
| Feature | Business rules of a module on recorded acts | `*Rules` | Cucumber and the rule book of the module | Nothing | `"rules"` |
| Known bugs | Examples with `@known-bug` (fails when one passes) | `*KnownBugs` | Cucumber and the rule book of the module | Nothing | `"known-bugs"` |
| Domain | One type, service, parser, view or rule of the code | `*Test` | Plain code, or the rule book of its module | Ports outside the unit, in plain code | `"unit"` (`//viewer:viewer-unit` in the base package) |
| Module | One module through its API and its events | `*ModuleIT` | Spring Boot without a web server, with Postgres and Valkey in containers | Cellar and `Clock` | `"integration"` |
| Adapter | One store or infrastructure adapter | `*AdapterIT` | Spring Boot without a web server, with Postgres or Valkey in containers | Ports outside the adapter (Cellar and `Clock`) | `"integration"` |
| Web | Routes, headers, status codes and responses of one controller | `*ControllerIT` | `@WebMvcTest` (or Tomcat with the controller alone), without containers | Module APIs, `Clock` and `Release` | `"web"` (`//viewer:viewer-web` in the base package) |
| API documentation | API responses and REST Docs snippets | `*ApiDocumentationIT` | Spring Boot with `MockMvc`, and Postgres and Valkey in containers | Cellar and `Clock` | `"api-docs"` |
| Application | Whole-application startup, HTTP server and flows across modules | `*ApplicationIT` | Spring Boot on a local port, with Postgres and Valkey in containers | Cellar and `Clock` | `//viewer:viewer-integration` |
| Packaged jar | Startup and migrations of the shipped jar | `ViewerJarIT` | The shipped jar as a process of its own, with real Postgres and Valkey | Nothing | Its own target |
| Scripts | Domain tests of the scripts | `viewer/src/test/js/*.test.js` | Vitest with `happy-dom` | Browser globals and timers | `//viewer:js_tests` |
| Stylesheets | Build checks of the stylesheets | `viewer/src/test/css/*.test.js` | Vitest in Node | Nothing | `//viewer:css_tests` |

In `viewer/tests.bzl`, `"integration"` runs `*ModuleIT` and `*AdapterIT` together in one Docker run
for each module. `viewer/tests.bzl` gives the size and the tags of a run from the end of the class
name, so no check reads the size or the tags. `ViewerJarIT` keeps its name and runs by its own
target.

A flow that only the running application shows is an application test
(`CatalogueFlowsApplicationIT`, `ComparisonFlowsApplicationIT`).

## One level for each behaviour

- A business rule has its tests only in its feature.
- Check each behaviour at one level only. Prefer the first kind that can check a behaviour:
  feature, then domain, then module, then adapter, then web.
- Replace with a double only what the table permits for that kind. Never replace the store or the
  broker that an integration test starts.
- A domain test gets a domain service from the helper of its module, for example
  `CatalogueServices`. A test names only the rule book of its own module.

## How to write a test

- A test method is a sentence in camel case, for example `keepsAnActReadFromCellarWhole`. No check
  reads the method names.
- Write a group of copies that differ only in their inputs and expected answers as one parametrised
  test (`@ParameterizedTest`, or `test.each` in Vitest).
- Test a view on recorded acts. Keep a view test on made-up data only for a branch that no recorded
  act reaches, and give it a name that states the case.

## Checks and reports

`TestKindsTest` checks five rules on the test classes:

1. Each class has one kind.
2. The kind agrees with what the class starts and with its package.
3. A module, adapter or application test uses only the doubles of its kind.
4. A domain test has no Spring test annotation and no container.
5. No `*Test` has the name of a `Rule` or of a feature.

A mise task (pull request `test-report`) writes the tests-per-method report. It counts the tests
that reach each method. It is a report and never a gate.

The Cucumber plugin `RulesMessages` (`tools/build`, package `rules`) is the one report that runs
with the `"rules"` suites, because the wiki needs the results of the examples. It writes
`rules.ndjson` and `rules-applied.json` to the outputs of the test
(`TEST_UNDECLARED_OUTPUTS_DIR`). It does not check that rules and records match: `RulesCheckTest`
is the only check of that. It fails a run only on an I/O error when it reads the classpath or
writes `rules.ndjson` or `rules-applied.json`.
