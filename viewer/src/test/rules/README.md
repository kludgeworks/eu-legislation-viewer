<!-- SPDX-License-Identifier: MIT -->

# How to write a business rule

`docs/design.md` says what a business rule is. This page says how to write one, and how the method
that applies it looks, and the form of a feature file.

## The tests of a sentence

Apply these four tests to each sentence of a rule, not to the rule as a whole. A sentence that
fails a test is not in the rule.

1. **Gap.** The EU's data does not give the answer for this case. A field, or a code with a
   published meaning, is not a rule.
2. **Judge.** Something outside the viewer can show that the sentence is incorrect. For the law, this
   is the act in the Official Journal. For a convention of the data, this is the practice of the
   Publications Office. EUR-Lex is evidence. It is not the judge, because it shows the same data.
3. **Example.** An act from the corpus shows the sentence, in an example of the rule.
4. **Result.** The sentence says what is correct. It does not say how the viewer finds it.

## The statement

- A statement has only claims. A reason is a `#` comment above the rule.
- A statement does not name a different rule.
- A statement does not say what the viewer does internally. For example, it does not say that the
  viewer makes a text, tries again, or keeps a result.
- A fact is in one rule only. If more than one rule uses a fact, the fact is a term. The
  description of the feature that owns the term defines it, one time.
- One word has one meaning. Use the terms of the features and of `docs/design.md`.
- Prefer a change to a rule to a new rule. Fewer rules are better.

## Two types of rule

- **A rule about the EU's data or law.** We found it in the corpus. Most rules of the catalogue
  are of this type.
- **A decision of the viewer.** The data and the law give no answer, and the viewer decides. For
  example, how two texts pair, or what counts as a word. Write the result that the decision gives,
  not the algorithm. An example on an act from the corpus shows it. A feature puts these rules
  below the comment `# The decisions of the viewer`.

## Where a rule is

A rule is in the feature of the module that makes the decision. A module that only uses the result
does not state the rule again.

## The feature file

- One feature holds one area of rules, in the folder of the module whose domain applies them.
  Each module's rules suite runs its own features with Cucumber. The writer of the wiki reads the
  run.
- A Rule holds its name in kebab case, its title and its text, for example
  `Rule: tags-of-an-occurrence · The tags of an occurrence`. The name is unique in its feature,
  and `@BusinessRule` names it.
- The tag `@revision-<n>` on the Rule gives its revision when its meaning changes. A Rule without
  the tag has revision 1.
- A Rule has an example for each of its clauses, on real texts. Steps name places and acts as the
  pages do.
- The words are ASD-STE100 Simplified Technical English, and the Vale step of hk checks them. The
  conditions of a rule, or the steps of a procedure, are a list with items that start with "-".
  The mark "*" is a step keyword.
- The words of a step change with its Cucumber expression, in the same change.
- A Background in a Rule gives the step that all its examples start from. "But" starts a negative
  step after a positive step. A quote longer than a line is a doc string (`"""`).
- The tag `@known-bug` marks an example that states what the domain must do, which a filed bug
  makes fail today. Give it with the number of the issue, `@ISS-<n>`. Each module's rules run
  does not run these examples. Its known-bugs run checks that each example still fails.
- When a known bug passes, its known-bugs run fails. Then remove the tag and close the issue.

## The method

- One rule has one method, with the mark `@BusinessRule`. One method has one rule. The name of the
  method is the name of the rule in camel case.
- The parameters are facts: values, records and collections. A parameter is not a clock or a
  repository. A `null` does not change what the method does.
- A rule method does not call a different rule method, directly or through other code. It gets the
  result of that rule as a parameter. A parameter can be a function if the fact is expensive and
  not all cases use it.
- The caller of rule methods has no mark. It calls each rule and gives the results to the next
  rule. It decides nothing about the law.
- If no act from the corpus uses a branch, remove the branch.

`RulesCheckTest` checks the marks, the names and the calls between rule methods. The build fails if
a rule method calls a different rule method, directly or through other code.

## Rule points

A rule point is a place in the code where more than one rule applies to the same fact. For
example, `WhatCountsAsADifference.ReadingRule` is the point where the rules read a block or a
token. The points are:

- `ReadingRule` of `WhatCountsAsADifference` (compose).
- `SiblingRule` of `HowTwoTextsPair` (compose).
- `PlaceDivergenceRule` of `TheTextAndTheLawOnADay` (select).
- `StateRule` of `TheStateOnADay` (partition).

- The point is an interface with the mark `@RulePoint`. It has one method.
- Each rule of the point is a named class that implements the interface. Its one method has the
  mark `@BusinessRule`.
- The name of a rule class is its `@BusinessRule` name in PascalCase. The class has the suffix
  `Rule` only if that name is also the name of a type in scope.
- A rule is never a lambda or a method reference. `RulesCheckTest` then sees each rule.
- A list beside the interface holds the rules. The position of a rule in the list is the order in
  which it applies. For compose, a test shows why the order is important. For select and
  partition, the rules do not overlap, so the order is not important.
- The code that uses the point has no mark. It uses the list in one of three ways:
  - **Compose.** Each rule reads what the rule before it gives.
  - **Select.** The first rule that gives a result decides.
  - **Partition.** Each rule takes the facts that it applies to.
- The rules of a point do not call one another. The code that uses the point gives the result of a
  rule to the next rule.
