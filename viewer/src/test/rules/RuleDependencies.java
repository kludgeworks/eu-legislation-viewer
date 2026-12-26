// SPDX-License-Identifier: MIT
package rules;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.Dependency;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import org.jspecify.annotations.NullMarked;

/**
 * The ArchUnit rules of the calls between rules. A rule is a class that implements the contract.
 * Each rule has a group: the feature that has its name.
 *
 * @param contract the binary name of the contract that each rule implements
 * @param groups the group of each rule, by its binary name
 * @param metarules the binary names of the metarules
 */
@NullMarked
record RuleDependencies(String contract, Map<String, String> groups, Set<String> metarules) {
  RuleDependencies {
    groups = Map.copyOf(groups);
    metarules = Set.copyOf(metarules);
  }

  /**
   * A rule depends on no different rule. The exception: the metarule of a feature depends on the
   * rules of its feature.
   */
  ArchRule noRuleReachesAnotherRule() {
    return ArchRuleDefinition.classes()
        .that(rules())
        .should(
            new ArchCondition<>("depend on no different rule, except a metarule on its feature") {
              @Override
              public void check(JavaClass rule, ConditionEvents events) {
                var reached = new TreeMap<String, Dependency>();
                for (var each : rule.getDirectDependenciesFromSelf()) {
                  var target = each.getTargetClass().getBaseComponentType();
                  if (isRule(target) && !target.equals(rule) && !ownMetarule(rule, target)) {
                    reached.putIfAbsent(target.getName(), each);
                  }
                }
                reached.forEach((target, first) ->
                    events.add(
                        SimpleConditionEvent.violated(
                            first,
                            rule.getName()
                                + " reaches the rule "
                                + target
                                + ": "
                                + first.getDescription())));
              }
            });
  }

  /** Code that is not a rule, or the metarule of its feature, depends on each rule. */
  ArchRule eachRuleIsMadeOutsideARule() {
    return ArchRuleDefinition.classes()
        .that(rules())
        .should(
            new ArchCondition<>("be reached by a class that is not a rule, or by its metarule") {
              @Override
              public void check(JavaClass rule, ConditionEvents events) {
                var made =
                    rule.getDirectDependenciesToSelf().stream()
                        .map(Dependency::getOriginClass)
                        .anyMatch(origin -> !isRule(origin) || ownMetarule(origin, rule));
                if (!made) {
                  events.add(
                      SimpleConditionEvent.violated(
                          rule,
                          rule.getName() + " is a rule, but no class outside a rule makes it"));
                }
              }
            });
  }

  private DescribedPredicate<JavaClass> rules() {
    return DescribedPredicate.describe("implement " + contract, this::isRule);
  }

  private boolean isRule(JavaClass type) {
    return !type.isInterface() && type.isAssignableTo(contract);
  }

  private boolean ownMetarule(JavaClass metarule, JavaClass rule) {
    return metarules.contains(metarule.getName())
        && Objects.equals(groups.get(metarule.getName()), groups.get(rule.getName()));
  }
}
