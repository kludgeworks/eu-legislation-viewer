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
 * also checks the tie between the rules and the code, both ways: each rule has a rule class of the
 * viewer that applies it ({@code @Kludgement}), unless its examples are all known bugs, the classes
 * of one rule are in one rule point, each mark names a rule that a feature has, and each mark is on
 * a rule class or a rule point. It checks the order and the default of each rule point. And it
 * fails on each place where a rule reaches a different rule or asks a rule point ({@link
 * RuleCalls}), and logs each place on one line. It does not find a decision about the law that a
 * caller of a rule point makes without a rule: a review finds that.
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
  void eachRuleHasAClassThatAppliesItAndEachMarkARule() throws Exception {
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
