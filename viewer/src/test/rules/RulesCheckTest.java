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
 * also checks the tie between the rules and the code, both ways: each rule has a method of the
 * viewer that applies it ({@code @Kludgement}), unless its examples are all known bugs, only one
 * such method or the classes of one rule point, and each such mark names a rule that a feature has.
 * It checks the order and the default of each rule point. And it fails on each place where a rule
 * reaches a different rule or asks a rule point ({@link RuleCalls}), and logs each place on one
 * line.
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
  void eachRuleHasAMethodThatAppliesItAndEachMarkARule() throws Exception {
    var scan = RulesApplied.scan(RulesCheckTest.class.getClassLoader());

    assertThat(scan.applied()).isNotEmpty();
    assertThat(RulesApplied.check(RulesWiki.features(folder()), scan)).isEmpty();
  }

  @Test
  void eachRuleMethodReachesNoOtherRuleMethod() throws Exception {
    var scan = RuleCalls.report(RulesCheckTest.class.getClassLoader());

    assertThat(RuleCalls.check(scan)).isEmpty();
  }

  private static Path folder() throws IOException {
    var comparison =
        Runfiles.preload().unmapped().rlocation("_main/viewer/src/test/rules/comparison");
    return Objects.requireNonNull(Path.of(comparison).getParent());
  }
}
