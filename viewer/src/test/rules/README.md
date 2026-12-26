<!-- SPDX-License-Identifier: MIT -->

# How to write a business rule

`docs/design.md` says what a business rule is. `RulesCheckTest` checks the names, the marks, the
order of each point and the calls between rules. This page gives the other conventions.

## The four tests of each sentence

1. **Gap.** The EU's data does not give the answer. A field, or a code with a published meaning,
   is not a rule.
2. **Judge.** The Official Journal (for the law) or the practice of the Publications Office (for
   the data) can show that the sentence is incorrect. EUR-Lex is evidence, not the judge.
3. **Example.** An act from the corpus shows the sentence, in an example of the rule.
4. **Result.** The sentence says what is correct, not how the viewer finds it.

## The statement

- A statement has only claims, in the terms of the features and of `docs/design.md`. A reason is
  a `#` comment above the rule. A statement does not name a different rule or describe the code.
- A fact is in one rule, or is a term of the feature. Prefer a change to a rule to a new rule.
- A decision of the viewer, where the data and the law give no answer, goes below the comment
  `# The decisions of the viewer`. Write its result, not its algorithm.
- A decision of the code that is not a rule is in the table of the pull request that examined it,
  with its reason.

## The feature file

- A Rule is in the feature of the module that decides it. It starts with its name in kebab case,
  then its title. `@Kludgement` gives that name.
- A Rule has an example on real texts for each clause. Steps name places and acts as pages do.
- Conditions are a list with items that start with "-". "*" is a step keyword.
- When the words of a step change, change its Cucumber expression in the same commit.
- A Background gives the first step of its examples. "But" starts a negative step.
- A quote longer than a line is a doc string.
- `@known-bug @ISS-<n>` marks an example that a filed bug makes fail.

## Rule points

A rule point is one question about one subject. Its rules are classes. A service asks the point. The code that asks it decides nothing about the law.

1. **Rule.** A class that implements `Rule<F, A>`, a Spring Plugin. A pure function of its facts.
2. **Point.** An interface that extends `Rule`, with a record `Facts` when its rules read more
   than one value. A value that only some rules read can be a `Supplier`. One file holds the point,
   its facts and its rule classes, in the order of the rules.
3. **Mark.** `@Kludgement(group, name, form)` on the point. A point with more than one Gherkin rule
   has no name, and each rule class has its name. A rule alone at its question implements `Rule`.
4. **Cases.** A statement that is a list of cases in order of priority has one class for each case,
   with the case as its Javadoc. A choice between two, or one computation, is one class.
5. **Form.** Each class of a point with two or more classes has `@Order(10)`, `@Order(20)`, ...
   - `FIRST` (default, `getRequiredPluginFor`): the first rule that applies gives the answer. The
     last class is the default. A choice by type or by key is `FIRST`.
   - `FIRST_OR_NONE` (`getPluginFor`): the same, with no default. Only where no answer is correct.
   - `EACH` (`getPluginsFor`): each rule that applies gives an answer.
   - `IN_TURN` (`getPlugins`): each rule reads the answer of the rule before it. The service asks
     `supports` of each rule in turn, with the facts as the rule before left them.
6. **Names.** The rule's name in PascalCase, plus `Rule` on a clash. A case names its condition.
7. **Service.** A domain service has Spring `@Service`. It is in an internal package of its
   module: `model`. In the comparison, `model` holds what runs when the viewer compares two texts,
   and `attribution` holds what runs when a reader opens a page. Its constructor gets `List<Point>` for each
   point and makes `PluginRegistry.of(list)`, and gets a rule that is alone by its class. It builds
   the facts, asks the point and gives the answer to the next point. Only a service reaches a rule.
   Records hold data and views get answers. Other beans of the module inject the service. Another
   module asks the API of the module (its base package) and gets data.
8. **Rule book.** Each module has one `@Configuration(proxyBeanMethods = false)` with a
   `@ComponentScan` of its base package, no default filters, and two include filters: assignable to
   `Rule`, and Spring `@Service`. It excludes `application`, because the application services have
   the same annotation. A rule class has no Spring stereotype.
9. **Tests.** Cucumber steps get the service by injection, a unit test from the helper of its
   module, for example `CatalogueServices`. A test names only the rule book of its own module. The
   readers of Cellar are not in a rule book: their tests add them by name. No test has a rule point
   or Spring as its subject.
10. **No change by form.** A change of form changes no result. A branch that no example reaches is
    a coverage gap. An example on a real act closes it, else delete the branch.

A metarule is a record with the name of its feature, for example `TheStateOnADay` for
`the-state-on-a-day.feature`. It makes the rules of its feature that a service asks together, in
their order, and gives one answer. Only the metarule of a feature can make the rules of that
feature. A metarule adds no statement: the feature has no `Rule:` with its name.

`RulesCheckTest` proves two things: a mark is only on a rule class or a rule point, and each rule of
a feature has a class. It does not prove that no caller of a point makes a decision about the law
without a rule. A review of the code finds such a decision.
