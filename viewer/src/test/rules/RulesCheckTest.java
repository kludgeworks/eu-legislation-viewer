// SPDX-License-Identifier: MIT
package rules;

import static org.assertj.core.api.Assertions.assertThat;

import com.google.devtools.build.runfiles.Runfiles;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.lang.ArchRule;
import dev.groknull.kludgeworks.build.rules.RuleDocs;
import dev.groknull.kludgeworks.build.rules.RulesApplied;
import dev.groknull.kludgeworks.build.rules.RulesWiki;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.Test;

/**
 * Checks the business rules as the wiki's writer does, on each build: each rule has a name and at
 * least one example, each example is in a rule, and no two rules of a feature have one name. It
 * also checks the tie between the rules and the code, both ways. A rule is a record of the viewer
 * that implements the contract {@code Rule}: its components are the facts, and {@code answer()}
 * gives the answer. The name of the record in kebab case, without a final "Rule", is the name of
 * its rule.
 *
 * <ul>
 *   <li>Each rule of a feature has one record, unless its examples are all known bugs.
 *   <li>Each record has the name of a rule of one feature, or the name of a feature (a metarule).
 *   <li>A rule name is in one feature only.
 *   <li>A rule depends on no different rule. The exception: the metarule of a feature depends on
 *       the rules of its feature ({@link RuleDependencies}).
 *   <li>Code that is not a rule, or the metarule of its feature, makes each rule.
 *   <li>Each rule record has one snippet in its Javadoc, and it shows the statement of its own rule
 *       ({@link RuleDocs}).
 * </ul>
 *
 * <p>It does not find a decision about the law that the code that asks a rule makes without a rule:
 * a review finds that.
 */
@NullMarked
class RulesCheckTest {
  /** The contract of a rule of the viewer. */
  private static final String VIEWER_RULE =
      "dev.groknull.kludgeworks.eu.legislation.viewer.rules.Rule";

  private static final String WHO = "WHO_MADE_A_CHANGE";

  @Test
  void eachRuleHasANameAndAnExample() throws Exception {
    var features = RulesWiki.features(folder());

    assertThat(features).isNotEmpty();
    assertThat(RulesWiki.check(features)).isEmpty();
  }

  @Test
  void eachRuleHasARecordThatAppliesItAndEachRecordARule() throws Exception {
    var scan = RulesApplied.scan(RulesCheckTest.class.getClassLoader());

    assertThat(scan.applied()).isNotEmpty();
    assertThat(RulesApplied.check(RulesWiki.features(folder()), scan)).isEmpty();
  }

  @Test
  void noRuleReachesAnotherRule() throws Exception {
    assertThat(violations(viewer().noRuleReachesAnotherRule(), viewerClasses())).isEmpty();
  }

  @Test
  void codeOutsideARuleMakesEachRule() throws Exception {
    assertThat(violations(viewer().eachRuleIsMadeOutsideARule(), viewerClasses())).isEmpty();
  }

  @Test
  void findsARuleThatMakesAnotherRule() {
    var rule = fixtures(Map.of(), Set.of()).noRuleReachesAnotherRule();

    assertThat(
            violations(
                rule,
                classes(
                    RuleFixtures.Makes.class,
                    RuleFixtures.Makes.Caller.class,
                    RuleFixtures.Makes.Called.class)))
        .singleElement()
        .asString()
        .startsWith(
            RuleFixtures.Makes.Caller.class.getName()
                + " reaches the rule "
                + RuleFixtures.Makes.Called.class.getName()
                + ": ");
    assertThat(violations(rule, classes(RuleFixtures.Makes.class, RuleFixtures.Makes.Called.class)))
        .isEmpty();
  }

  @Test
  void letsAMetaruleMakeOnlyTheRulesOfItsFeature() {
    var classes =
        classes(
            RuleFixtures.Metarule.class,
            RuleFixtures.Metarule.WhoMadeAChange.class,
            RuleFixtures.Metarule.TagsElseCellar.class,
            RuleFixtures.Metarule.SpacesAreNoChange.class);
    var metarules = Set.of(RuleFixtures.Metarule.WhoMadeAChange.class.getName());
    var twoFeatures = fixtures(groups("WHAT_COUNTS_AS_A_DIFFERENCE"), metarules);
    var oneFeature = fixtures(groups(WHO), metarules);

    assertThat(violations(twoFeatures.noRuleReachesAnotherRule(), classes))
        .singleElement()
        .asString()
        .startsWith(
            RuleFixtures.Metarule.WhoMadeAChange.class.getName()
                + " reaches the rule "
                + RuleFixtures.Metarule.SpacesAreNoChange.class.getName()
                + ": ");
    assertThat(violations(twoFeatures.eachRuleIsMadeOutsideARule(), classes))
        .containsExactly(
            RuleFixtures.Metarule.SpacesAreNoChange.class.getName()
                + " is a rule, but no class outside a rule makes it");
    assertThat(violations(oneFeature.noRuleReachesAnotherRule(), classes)).isEmpty();
    assertThat(violations(oneFeature.eachRuleIsMadeOutsideARule(), classes)).isEmpty();
  }

  /** The groups of the case Metarule: {@code SpacesAreNoChange} is in {@code group}. */
  private static Map<String, String> groups(String group) {
    return Map.of(
        RuleFixtures.Metarule.WhoMadeAChange.class.getName(), WHO,
        RuleFixtures.Metarule.TagsElseCellar.class.getName(), WHO,
        RuleFixtures.Metarule.SpacesAreNoChange.class.getName(), group);
  }

  @Test
  void findsARuleThatNoClassMakes() {
    var rule = fixtures(Map.of(), Set.of()).eachRuleIsMadeOutsideARule();

    assertThat(
            violations(
                rule,
                classes(
                    RuleFixtures.Unmade.class,
                    RuleFixtures.Unmade.Made.class,
                    RuleFixtures.Unmade.Lonely.class)))
        .containsExactly(
            RuleFixtures.Unmade.Lonely.class.getName()
                + " is a rule, but no class outside a rule makes it");
    assertThat(violations(rule, classes(RuleFixtures.Unmade.class, RuleFixtures.Unmade.Made.class)))
        .isEmpty();
  }

  /** The rules of the viewer, with the group of each rule and its metarules from the features. */
  private static RuleDependencies viewer() throws IOException {
    var scan = RulesApplied.scan(RulesCheckTest.class.getClassLoader());
    var grouped = RulesApplied.grouped(scan.applied(), RulesWiki.features(folder()));
    return new RuleDependencies(
        VIEWER_RULE,
        grouped.stream()
            .collect(Collectors.toMap(RulesApplied.Applied::type, RulesApplied.Applied::group)),
        grouped.stream()
            .filter(RulesApplied::isMetarule)
            .map(RulesApplied.Applied::type)
            .collect(Collectors.toSet()));
  }

  private static JavaClasses viewerClasses() {
    return new ClassFileImporter().importPackages(RulesApplied.PACKAGE);
  }

  private static RuleDependencies fixtures(Map<String, String> groups, Set<String> metarules) {
    return new RuleDependencies(RuleFixtures.Rule.class.getName(), groups, metarules);
  }

  private static JavaClasses classes(Class<?>... types) {
    return new ClassFileImporter().importClasses(types);
  }

  private static List<String> violations(ArchRule rule, JavaClasses classes) {
    return rule.evaluate(classes).getFailureReport().getDetails();
  }

  @Test
  void eachSnippetShowsTheStatementOfItsRule() throws Exception {
    var scan = RulesApplied.scan(RulesCheckTest.class.getClassLoader());
    var sources = Runfiles.preload().unmapped().rlocation("_main/viewer/src/main/java");
    var docs = RuleDocs.read(Path.of(sources), scan.applied());

    assertThat(RuleDocs.snippets(folder(), RulesWiki.features(folder()), scan.applied(), docs))
        .isEmpty();
  }

  private static Path folder() throws IOException {
    var comparison =
        Runfiles.preload().unmapped().rlocation("_main/viewer/src/test/rules/comparison");
    return Objects.requireNonNull(Path.of(comparison).getParent());
  }
}
