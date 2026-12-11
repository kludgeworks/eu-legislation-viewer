<!-- SPDX-License-Identifier: MIT -->

# Review instructions

These instructions are for a review of a change to this repository.

## Severity

- **Important**: a wrong law or a wrong date on a page or in the API. A loss of data. A build or a
  test that breaks. A broken rule of the list below.
- **Nit**: do not report a nit. Style, names and a different way to write the same code are not
  findings.
- Report at most five findings of low importance.

## Evidence

A finding gives the file and the line of the change. It also gives one of these:

- a real act, with its CELEX number
- a file of this repository that shows the case, with its line
- a test that fails

Do not report a case that only a hypothetical input shows. If no real act and no file of the
repository shows it, do not report it. Do not use the name of a method as proof of what it does:
read its code.

## Do not report

- What the checks already find: the formatters and linters of `hk.pkl`, the rules in `semgrep/`,
  Vale, `ModularityTests`, `RulesCheckTest`, and the tests of the stylesheets and the scripts.
- Generated files: `maven_install.json`, `pmd_maven_install.json`, the lock files, and the expected
  output of the converter, except where it disagrees with its source Formex.
- The Formex and Cellar files that the tests keep as Cellar gave them.

## Always check

- A view only formats. A rule about the law or its dates is a method of the domain, with a test.
- The page and the API give the same answers.
- A date of a change comes from Cellar, not from the start of a consolidated version.
- Entry into force and application are two different facts. Provisional application and a date
  for a part keep their meaning.
- A new text of a business rule keeps each condition of the old text. Each sentence of a rule has
  an example on a real act.
- No code for compatibility: no shim, no old address, no deprecation. The project has no clients.
- A standard mechanism, not a workaround. No SQL made from strings, no serialiser written by hand.
- A test has our code as its subject, not the behaviour of a framework.
- A module boundary uses the annotations of jMolecules, not a new rule written in ArchUnit.
- Each unit of work writes one informative log line. One place logs a failure, once.
- One term has one meaning in the code, the rules and the pages.
- Stored data of the old release does not stay wrong after a deploy.
- When one place has a defect, find the same defect in its siblings.
- A Kotlin view has no state and no effect, and it takes each word from the bundle.
