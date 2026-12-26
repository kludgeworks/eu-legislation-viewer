// SPDX-License-Identifier: MIT
package rules;

import static org.assertj.core.api.Assertions.assertThat;

import com.google.devtools.build.runfiles.Runfiles;
import dev.groknull.kludgeworks.build.rules.RuleCalls;
import dev.groknull.kludgeworks.build.rules.RulesApplied;
import dev.groknull.kludgeworks.build.rules.RulesWiki;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Objects;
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
 *   <li>No method of a rule reaches a different rule. The exception: the metarule of a feature
 *       makes and asks the rules of its feature. Other code makes each rule with {@code new}.
 * </ul>
 *
 * <p>It logs each place where a rule reaches a different rule on one line ({@link RuleCalls}). It
 * does not find a decision about the law that the code that asks a rule makes without a rule: a
 * review finds that.
 */
@NullMarked
class RulesCheckTest {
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
  void eachRuleMethodReachesNoOtherRuleMethod() throws Exception {
    var scan = RuleCalls.report(RulesCheckTest.class.getClassLoader());

    assertThat(RuleCalls.check(scan, RulesWiki.features(folder()))).isEmpty();
  }

  private static Path folder() throws IOException {
    var comparison =
        Runfiles.preload().unmapped().rlocation("_main/viewer/src/test/rules/comparison");
    return Objects.requireNonNull(Path.of(comparison).getParent());
  }
}
