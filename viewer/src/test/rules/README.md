<!-- SPDX-License-Identifier: MIT -->

# How to write a business rule

`docs/design.md` says what a business rule is. This page says how to write one, and how the method
that applies it looks. The header of `BUILD.bazel` in this folder gives the form of a feature file.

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
