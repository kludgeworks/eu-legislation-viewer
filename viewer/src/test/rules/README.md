<!-- SPDX-License-Identifier: MIT -->

# How to write a business rule

`docs/design.md` says what a business rule is. This page says how to write a rule and its method.

A business rule is a point where the viewer infers. The EU applies a rule internally and does not
publish it. The corpus shows the result of that rule. The viewer has a rule that gives the same result.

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
  `Rule: tags-of-an-occurrence · The tags of an occurrence`. `@Kludgement` gives that name.
- A Rule has an example on real texts for each of its clauses. Steps name places and acts as the
  pages do.
- The conditions of a rule are a list with items that start with "-". The mark "*" is a step
  keyword. Vale checks the words (ASD-STE100).
- When the words of a step change, change its Cucumber expression in the same commit.
- A Background in a Rule gives the step that all its examples start from. "But" starts a negative
  step after a positive step. A quote longer than a line is a doc string (`"""`).
- `@known-bug @ISS-<n>` marks an example that a filed bug makes fail. The known-bugs run fails
  when it passes: then remove the tags and close the issue.

## Rule points

A rule point is one question about one subject. Its rules are classes. A service asks the point.

1. **Rule.** `Rule<F, A>` extends `Plugin<F>` of Spring Plugin. It has
   `default boolean supports(F facts)` (the default is `true`) and `A answer(F facts)`. A rule is a
   pure function of its facts. It asks no point and calls no other rule.
2. **Point.** A point is an interface that extends `Rule`. It has a nested record `Facts` when its
   rules read more than one value. The facts are the parameters that the rules need. A value that
   only some rules read can be a `Supplier`. The point, its facts and its rule classes are in one
   file, with the classes in the order of the rules.
3. **Mark.** `@Kludgement(group, name, form)`. The point has the group and the form.
   - A point that is one Gherkin rule with cases has also the name. Its case classes have no mark.
   - A point with more than one Gherkin rule has no name. Each rule class has
     `@Kludgement(name = ...)`.
   - A rule that is alone at its question is one class that implements `Rule` directly, with the
     group and the name.
   - A class has the name and the group of the class, else of the nearest interface that it
     implements.
4. **Cases.** A rule whose statement is a list of cases in order of priority has one class for each
   case. The sentence of the case is the Javadoc of the class. A choice between two, or one
   computation, is one class.
5. **Order and form.** Each class of a point with two or more classes has `@Order(n)`, with n =
   10, 20, 30, and no number two times.
   - `FIRST` (the default): the first rule that applies gives the answer. The point has one default
     class, which does not declare `supports` and has the largest number. The service calls
     `getRequiredPluginFor`.
   - `FIRST_OR_NONE`: the same, but the point can give no answer, and has no default
     (`getPluginFor`). Use it only where no answer is correct.
   - `EACH`: each rule that applies gives an answer (`getPluginsFor`). Collect, filter or
     partition the answers.
   - `IN_TURN`: each rule reads the answer of the rule before it. The service keeps the list that
     Spring sorts by `@Order`, and folds over all the rules of that list in order. It asks
     `supports` of each rule with the facts as the rule before left them.
   - A choice by type or by key is `FIRST`.
6. **Class names.** The name of the rule in PascalCase. Add the suffix `Rule` only if a type in
   scope has that name. A case class has a name that says its condition.
7. **Domain service.** A class with `@Service` of jMolecules, in the domain package of its module.
   Its constructor gets `List<Point>` for each point (Spring sorts it by `@Order`) and makes
   `PluginRegistry.of(list)`. The service gets a rule that is alone by its class. The service builds the
   facts, asks the point, and gives the answer to the facts of the next point. A static factory or
   a record method that reaches a rule is a method of a domain service. A record holds data only.
   A bean of `application`, `infra` or `web` gets the service by constructor injection. A view
   gets answers only.
8. **Rule book.** Each module has one `@Configuration(proxyBeanMethods = false)` with a
   `@ComponentScan` of the base package of the module. It has `useDefaultFilters = false` and two
   include filters: assignable to `Rule`, and annotation `@Service` of jMolecules. A rule class has
   no Spring stereotype.
9. **Tests.** The Cucumber steps get the domain service by injection (cucumber-spring). A unit test
   or a fixture gets it from the test class `RuleBooks`. A module has one composition of rule books
   for its Cucumber context, its `RuleBooks` method and its temporary seam. A unit that gives a
   service a dependency on a different module changes all three. Only a test class names the rule
   book of a different module. The temporary seam of a module names the rule book of its own
   module. Production code of a module never names the rule book of a different module: the
   application finds each book by its scan. A seam never serves a service that needs a
   different module: such a service gets static code as a parameter from the bean above. A bean of
   `infra` that tests need (the readers of Cellar) is not in a rule book. A test class of its own
   package makes a context from the rule book of the module and those classes, by name. No test
   has a rule point or Spring as its subject: the features prove the order.
10. **No change by form.** A change of form does not change a feature file, a rule statement or a
    result, unless the unit says so. Do not delete a branch because no fixture reaches it. Keep
    it, and report it as a coverage gap (`agent:plan gap`). A real act, or a decision of the owner,
    closes the gap. Comments are short and in ASD-STE100.

`RulesCheckTest` checks what the build enforces: the names, the marks, the order and the calls
between rules. This page does not state it again.

The goal is that the code that asks a point decides nothing about the law. This is not the state
of the code today. Until the plan ends, a rule can be a static method with the
mark. A caller can hold a decision that no rule states yet. Each such decision becomes a rule in
a feature.
