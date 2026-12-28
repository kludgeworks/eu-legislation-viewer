<!-- SPDX-License-Identifier: MIT -->

# How to write a test

`viewer/src/test/rules/README.md` says how to write a business rule. `CodingRulesTest` and
`TestKindsTest` check the test classes. `viewer/tests.bzl` gives the run, the size, the tags and the
kind of a class from the end of its name.

## The kinds

| Kind | What it checks | Name | What it starts | What it may mock | Run |
| --- | --- | --- | --- | --- | --- |
| Feature | Business rules on recorded acts | `*Rules` | Cucumber and the rule book of the module | Nothing | `"rules"` |
| Known bugs | Examples with `@known-bug` (fails when one passes) | `*KnownBugs` | As a feature | Nothing | `"known-bugs"` |
| Domain | One type, service, parser, view or rule | `*Test` | Plain code, or the rule book of its module | Ports outside the unit | `"unit"` |
| Module | One module through its API and its events | `*ModuleIT` | `@Kind.ModuleIT`: Spring Modulith, Postgres and Valkey in containers | Cellar and `Clock` | `"integration"` |
| Adapter | One store or infrastructure adapter | `*AdapterIT` | `@Kind.AdapterIT`: Spring Boot, Postgres and Valkey in containers | Cellar and `Clock` | `"integration"` |
| Web | Routes, headers, status codes and responses of one controller | `*ControllerIT` | `@Kind.ControllerIT`: `@WebMvcTest`, no containers | Module APIs, `Clock` and `Release` | `"web"` |
| API documentation | API responses and REST Docs snippets | `*ApiDocumentationIT` | `@Kind.ApiDocumentationIT`: Spring Boot with `MockMvc`, containers | Cellar and `Clock` | `"api-docs"` |
| Application | Startup, HTTP server and flows across modules | `*ApplicationIT` | `@Kind.ApplicationIT`: Spring Boot on a local port, containers | Cellar and `Clock` | `"integration"` |
| Packaged jar | Startup and migrations of the shipped jar | `ViewerJarIT` | The jar as a process, real Postgres and Valkey | Nothing | Its own target |
| Scripts | The scripts of the pages | `viewer/src/test/js/*.test.js` | Vitest with `happy-dom` | Browser globals and timers | `//viewer:js_tests` |
| Stylesheets | The stylesheets | `viewer/src/test/css/*.test.js` | Vitest in Node | Nothing | `//viewer:css_tests` |

The annotations of the kinds are in `testing/Kind.java`. A test class does not write
`@SpringBootTest`, `@WebMvcTest` or `@ApplicationModuleTest` itself.

## Rules

- A business rule has its tests only in its feature.
- Test each behaviour at one level: the first kind of the table that can test it.
- Mock only what the table permits. Never mock the store or the broker that a test starts.
- A domain test gets a domain service from the helper of its module, for example
  `CatalogueServices`. A test names only the rule book of its own module.
- Write copies that differ only in their data as one parametrised test (`@ParameterizedTest`, or
  `test.each` in Vitest). The build refuses a copy of 100 tokens or more in the Java test code of
  the viewer (`//tools/build:cpd`).
- Test a view on recorded acts. Use made-up data only for a branch that no recorded act reaches.

`TestKindsTest` checks that each class has one kind, that a class with the name of a kind has the
annotation of the kind, that a module, adapter or application test mocks only the edges, that a
domain test starts nothing, and that no `*Test` has the name of a rule.

## Reports

The Cucumber plugin `RulesMessages` (`tools/build`) runs with the `"rules"` suites and writes
`rules.ndjson` and `rules-applied.json` to the test outputs for the wiki. `RulesCheckTest`, not this
plugin, checks that rules and records match.

## Tests outside the viewer

The converter (`libs/formex-converter`), the build tools (`tools/build`, `tools/bzl`) and the task
scripts (`tools/test/tasks`, `tools/mise-plugins`) use the kinds of the first table. They add no kind.

| Kind | What it checks | Name | What it starts |
| --- | --- | --- | --- |
| Rule | The examples of a linter rule or of a Schematron rule | `*.test.yml` (Vale), `*.case` (Semgrep), `LegalTextRulesTest` | The linter only |
| Domain | One function, template or class, in memory or on temporary files | `*Test` (for example `StylesheetTest`, `PmdCliTest`, and `RuleDocsTest`, `RulesAppliedTest` and `RulesWikiTest` in the rules package), `*_test.py`, `*_test.lua`, `*.xspec` | Nothing |
| Module | One use case through its entry: one task script, or the conversion of real files | `*.bats`, `test_lint_idea.nu`, `FormexConverterFixturesTest`, `RefusedDocumentsTest` | Real git or the real stylesheet. Doubles only for GitHub, the registries and the scanners |
| Adapter | Code against the real database or the real tool | `ExpandContractTest`, `PendingMigrationsTest`, `JooqCodegenTest`, `semgrep_rule_test.py`, `vale_rule_test.py` | Postgres, or the tool |
| Application | All of the converter on the corpus | `CorpusTests` | The corpus mirror (`mise run corpus:test`) |

- `ExpandContractTest`, `PendingMigrationsTest` and `JooqCodegenTest` start Postgres, but keep the
  end `Test`. They are exceptions: `TestKindsTest` reads only the viewer, so no check refuses their
  names.
- Write copies that differ only in their data as one table (`@ParameterizedTest`, `subTest`). XSpec
  has no table: keep one scenario for each shape of input.
- Put each scenario where the converter refuses its input in `errors.xspec`. A scenario that needs a
  full `ACT` with its CELEX stays in its file, because `errors.xspec` sets a blank CELEX.
