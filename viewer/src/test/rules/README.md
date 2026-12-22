<!-- SPDX-License-Identifier: MIT -->

# How to write a business rule

`docs/design.md` says what a business rule is. This page says how to write a rule and its method.

## The tests of a sentence

Apply these four tests to each sentence of a rule. A sentence that fails a test is not in the rule.

1. **Gap.** The EU's data does not give the answer. A field, or a code with a published meaning,
   is not a rule.
2. **Judge.** Something outside the viewer can show that the sentence is incorrect. For the law,
   this is the act in the Official Journal. For the data, this is the practice of the Publications
   Office. EUR-Lex is evidence, not the judge, because it shows the same data.
3. **Example.** An act from the corpus shows the sentence, in an example of the rule.
4. **Result.** The sentence says what is correct, not how the viewer finds it.

## The statement

- A statement has only claims. A reason is a `#` comment above the rule.
- A statement does not name a different rule, and does not say how the viewer works internally.
- A fact is in one rule only. A fact that more than one rule uses is a term, which the description
  of its feature defines one time.
- Use the terms of the features and of `docs/design.md`, with one meaning for each word.
- Prefer a change to a rule to a new rule.
- A decision of the viewer, where the data and the law give no answer, goes below the comment
  `# The decisions of the viewer`. Write its result, not its algorithm.

## The feature file

- A rule is in the feature of the module that makes the decision, in the folder of that module. A
  module that uses the result does not state the rule again.
- A Rule starts with its name in kebab case, then its title:
  `Rule: tags-of-an-occurrence · The tags of an occurrence`. `@BusinessRule` gives that name.
- A Rule has an example on real texts for each of its clauses. Steps name places and acts as the
  pages do.
- The conditions of a rule are a list with items that start with "-". The mark "*" is a step
  keyword. Vale checks the words (ASD-STE100).
- When the words of a step change, change its Cucumber expression in the same commit.
- A Background in a Rule gives the step that all its examples start from. "But" starts a negative
  step after a positive step. A quote longer than a line is a doc string (`"""`).
- `@known-bug @ISS-<n>` marks an example that a filed bug makes fail. The known-bugs run fails
  when it passes: then remove the tags and close the issue.

## The method

- One rule has one method with `@BusinessRule`, and the method has the name of the rule in camel
  case.
- The parameters are facts: values, records and collections, not a clock or a repository. A `null`
  does not change what the method does.
- A rule method gets the result of a different rule as a parameter, and does not call its method.
  A parameter can be a function if the fact is expensive and not all cases use it.
- The caller of rule methods has no mark and decides nothing about the law.
- If no act from the corpus uses a branch, remove the branch.

`RulesCheckTest` checks the names, the marks and the calls between rule methods.

## Rule points

A rule point is an interface with `@RulePoint`, where more than one rule applies to the same fact.

- Each rule of the point is a named class, not a lambda or a method reference, whose one method has
  `@BusinessRule`. The class has the name of the rule in PascalCase, with the suffix `Rule` only if
  a type in scope has that name.
- A list beside the interface gives the order in which the rules apply. The code that uses the
  point has no mark, and uses the list in one of three ways:
  - **Compose.** Each rule reads what the rule before it gives. The order can change the result.
  - **Select.** The first rule that gives a result decides.
  - **Partition.** Each rule takes the facts that it applies to. The rules do not overlap.
