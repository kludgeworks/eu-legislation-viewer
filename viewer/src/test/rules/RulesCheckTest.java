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
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.Test;

/**
 * Checks the business rules and their tie to the rule records on each build. The checks are in
 * viewer/src/test/rules/README.md.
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
  void eachPrincipleTagNamesAPrincipleThatTwoFeaturesFollow() throws Exception {
    var page = Files.readString(folder().resolve("PRINCIPLES.md"));

    assertThat(RulesWiki.principles(page, RulesWiki.features(folder()))).isEmpty();
  }

  @Test
  void eachRuleHasARecordThatAppliesItAndEachRecordARule() throws Exception {
    var scan = RulesApplied.scan(Thread.currentThread().getContextClassLoader());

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
    var scan = RulesApplied.scan(Thread.currentThread().getContextClassLoader());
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
    var scan = RulesApplied.scan(Thread.currentThread().getContextClassLoader());
    var sources = Runfiles.preload().unmapped().rlocation("_main/viewer/src/main/java");
    var docs = RuleDocs.read(Path.of(sources), scan.applied());

    assertThat(RuleDocs.snippets(folder(), RulesWiki.features(folder()), scan.applied(), docs))
        .isEmpty();
    assertThat(RuleDocs.comments(folder(), RulesWiki.features(folder()), scan.applied(), docs))
        .isEmpty();
  }

  private static Path folder() throws IOException {
    var comparison =
        Runfiles.preload().unmapped().rlocation("_main/viewer/src/test/rules/comparison");
    return Objects.requireNonNull(Path.of(comparison).getParent());
  }
}
