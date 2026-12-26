<!-- SPDX-License-Identifier: MIT -->

# How to write a business rule

`docs/design.md` says what a business rule is. `RulesCheckTest` checks the names of the rules, the
tie between the features and the rule records, and the calls between rules. This page gives the
other conventions.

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
  then its title. The rule record has that name in PascalCase.
- A Rule has an example on real texts for each clause. Steps name places and acts as pages do.
- Conditions are a list with items that start with "-". "*" is a step keyword.
- When the words of a step change, change its Cucumber expression in the same commit.
- A Background gives the first step of its examples. "But" starts a negative step.
- A quote longer than a line is a doc string.
- `@known-bug @ISS-<n>` marks an example that a filed bug makes fail.

## Rule records

A rule is a record. Its components are the facts, and its one method `answer()` gives the answer.
The record implements the contract `Rule<A>` of the module `viewer.rules`. It has no annotation of
the project, no Spring stereotype and no order. No rule is a bean. A person who writes a rule must
know these five things:

1. Write the `Rule:` in the feature. The name of the rule in PascalCase is the name of the record.
   A final `Rule` is optional, for a name that a type in scope has.
2. The components are the facts, and `answer()` gives the answer. A fact that is costly and that
   only some paths read is a `Supplier`. A record copies a `Collection` or a `Map` component in its
   compact constructor. A rule with a function component is equal only to itself: no code relies
   on the equality of rules.
3. If the rule gives no answer for some facts, `answer()` returns `Optional`.
4. A rule does not make a different rule and does not call one. The service gives each fact.
5. Code outside a rule (a domain service or an adapter) makes the rule with `new` and asks
   `answer()`: `new TheRule(facts).answer()`. A rule that is a list of cases in order of priority
   is one `answer()`, with the cases as returns in that order. The last return has no condition.

Only a method outside a rule makes a rule. The exception is a metarule: a record with the name of
its feature, for example `TheStateOnADay` for `the-state-on-a-day.feature`. It makes the rules of
its feature that a service asks together, in their order, and gives one answer. Only the metarule
of a feature can make the rules of that feature. A metarule adds no statement: the feature has no
`Rule:` with its name.

A domain service is a Spring `@Service`, and the scan of the application finds it. A test gets it
from a rule book: the nested class `Rules` of the helper of its module, for example
`CatalogueServices.Rules`. A rule book makes a bean of each domain service of one module. Cucumber
steps get the service by injection, and a unit test gets it from the helper of its module. A test
names only the rule book of its own module.

A branch that no example reaches is a coverage gap. An example on a real act closes it, else delete
the branch.

`RulesCheckTest` proves that each rule of a feature has one record, and that each record has a rule
or is a metarule. With ArchUnit, it proves that a rule depends on no different rule. The exception
is a metarule, which depends on the rules of its feature. It also proves that code outside a rule,
or the metarule of its feature, makes each rule. It does not
prove that the code that asks a rule makes no decision about the law without a rule. A review of
the code finds such a decision.
