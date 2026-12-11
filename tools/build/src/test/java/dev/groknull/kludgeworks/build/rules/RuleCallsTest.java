// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.build.rules;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import org.junit.jupiter.api.Test;

class RuleCallsTest {
  private static final String FIXTURES = CallFixtures.NAME;

  /** Held, so that the handler on it is not lost. */
  private static final Logger LOGGER = Logger.getLogger(RuleCalls.class.getName());

  @Test
  void findsADirectCallAndGivesEachMarkOfTheReachedMethod() {
    var scan = scan("Direct");

    assertThat(scan.calls())
        .extracting(RuleCalls.Call::describe)
        .containsExactly(
            "G/caller (CallFixtures.Direct.caller) reaches G/reached,H/also-reached"
                + " (CallFixtures.Direct.reached), direct: CallFixtures.Direct.caller ->"
                + " CallFixtures.Direct.reached");
    assertThat(scan.direct()).isEqualTo(1);
    assertThat(scan.indirect()).isZero();
    assertThat(scan.calls().getFirst().reached())
        .extracting(RulesApplied.Applied::revision)
        .containsExactly(1, 2);
  }

  @Test
  void findsACallThroughAHelperOfAnotherType() {
    assertThat(describe("Indirect"))
        .containsExactly(
            "G/caller (CallFixtures.Indirect.caller) reaches G/reached"
                + " (CallFixtures.Indirect.reached), indirect: CallFixtures.Indirect.caller ->"
                + " CallFixtures.Indirect.Helper.help -> CallFixtures.Indirect.reached");
  }

  @Test
  void findsACallInTheBodyOfALambda() {
    assertThat(describe("Lambda"))
        .containsExactly(
            "G/caller (CallFixtures.Lambda.caller) reaches G/reached"
                + " (CallFixtures.Lambda.reached), indirect: CallFixtures.Lambda.caller ->"
                + " CallFixtures.Lambda.lambda$caller$0 -> CallFixtures.Lambda.reached");
  }

  @Test
  void findsAMethodReference() {
    assertThat(describe("Reference"))
        .containsExactly(
            "G/caller (CallFixtures.Reference.caller) reaches G/reached"
                + " (CallFixtures.Reference.reached), direct: CallFixtures.Reference.caller ->"
                + " CallFixtures.Reference.reached");
  }

  @Test
  void findsACallThroughAnInterfaceInEachImplementation() {
    assertThat(describe("Interfaces"))
        .containsExactly(
            "G/caller (CallFixtures.Interfaces.caller) reaches G/reached"
                + " (CallFixtures.Interfaces.reached), indirect: CallFixtures.Interfaces.caller ->"
                + " CallFixtures.Interfaces.Circle.area -> CallFixtures.Interfaces.reached");
  }

  @Test
  void doesNotFollowAFunctionThatTheRuleMethodTakes() {
    assertThat(describe("Parameter")).isEmpty();
  }

  @Test
  void endsOnRecursionAndOnCycles() {
    assertThat(describe("Cycles"))
        .containsExactly(
            "G/caller (CallFixtures.Cycles.caller) reaches G/reached"
                + " (CallFixtures.Cycles.reached), indirect: CallFixtures.Cycles.caller ->"
                + " CallFixtures.Cycles.loop -> CallFixtures.Cycles.reached");
  }

  @Test
  void findsNothingWhenAHelperReachesNoRule() {
    assertThat(describe("Alone")).isEmpty();
  }

  @Test
  void failsOnTheFindingsOnlyWhenSwitchedOn() {
    var scan = scan("Direct");

    assertThat(RuleCalls.failing()).isFalse();
    assertThat(RuleCalls.check(scan, false)).isEmpty();
    assertThat(RuleCalls.check(scan, true)).containsExactly(scan.calls().getFirst().describe());
  }

  @Test
  void logsTheCountsThenOneLineForEachFinding() {
    var lines = new ArrayList<String>();
    var handler =
        new Handler() {
          @Override
          public void publish(LogRecord record) {
            lines.add(record.getLevel() + " " + record.getMessage());
          }

          @Override
          public void flush() {}

          @Override
          public void close() {}
        };
    LOGGER.addHandler(handler);
    try {
      RuleCalls.log(scan("Indirect"));
    } finally {
      LOGGER.removeHandler(handler);
    }

    assertThat(lines)
        .containsExactly(
            "INFO Rule methods that reach another rule method: 0 direct, 1 indirect",
            "INFO G/caller (CallFixtures.Indirect.caller) reaches G/reached"
                + " (CallFixtures.Indirect.reached), indirect: CallFixtures.Indirect.caller ->"
                + " CallFixtures.Indirect.Helper.help -> CallFixtures.Indirect.reached");
  }

  private static RuleCalls.Scan scan(String fixture) {
    var scan =
        RuleCalls.scan(
            RuleCallsTest.class.getClassLoader(),
            FIXTURES + "$" + fixture,
            FIXTURES + "$Mark",
            FIXTURES + "$Marks");
    assertThat(scan.unread()).isEmpty();
    return scan;
  }

  private static List<String> describe(String fixture) {
    return scan(fixture).calls().stream().map(RuleCalls.Call::describe).toList();
  }
}
