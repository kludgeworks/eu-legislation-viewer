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
  /** Held, so that the handler on it is not lost. */
  private static final Logger LOGGER = Logger.getLogger(RuleCalls.class.getName());

  @Test
  void findsADirectCallAndGivesTheMarkOfTheReachedMethod() {
    var scan = scan("Direct");

    assertThat(scan.calls())
        .extracting(RuleCalls.Call::describe)
        .containsExactly(
            "G/caller (CallFixtures.Direct.caller) reaches H/reached"
                + " (CallFixtures.Direct.reached), direct: CallFixtures.Direct.caller ->"
                + " CallFixtures.Direct.reached");
    assertThat(scan.direct()).isEqualTo(1);
    assertThat(scan.indirect()).isZero();
    assertThat(scan.calls().getFirst().reached().rule()).isEqualTo("H/reached");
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
  void givesOneErrorForEachFinding() {
    var scan = scan("Direct");

    assertThat(RuleCalls.check(scan)).containsExactly(scan.calls().getFirst().describe());
    assertThat(RuleCalls.check(scan("Alone"))).isEmpty();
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

  @Test
  void takesTheCasesOfOneRuleAsOneRule() {
    var scan = scan("Cases");

    assertThat(scan.calls()).isEmpty();
    assertThat(scan.asks()).isEmpty();
  }

  @Test
  void findsARuleThatAsksTheRegistryDirectlyOrThroughAHelper() {
    var scan = scan("Asks");

    assertThat(scan.asks())
        .extracting(RuleCalls.Ask::describe)
        .containsExactly(
            "G/direct (CallFixtures.Asks.Direct.answer) asks a rule point:"
                + " CallFixtures.Asks.Direct.answer -> CallFixtures.Registry.get: a rule asks no"
                + " point: give the rule the answer as a fact",
            "G/helped (CallFixtures.Asks.Helped.answer) asks a rule point:"
                + " CallFixtures.Asks.Helped.answer -> CallFixtures.Asks.Lookup.look ->"
                + " CallFixtures.Registry.get: a rule asks no point: give the rule the answer as a"
                + " fact");
    assertThat(RuleCalls.check(scan)).hasSize(2);
    assertThat(scan.summary())
        .isEqualTo(
            "Rule methods that reach another rule method: 0 direct, 0 indirect, 2 that ask a rule"
                + " point");
  }

  @Test
  void takesTheBridgeOfAGenericPointAsNoRuleAndNoCall() {
    var scan = scan("Bridge");

    assertThat(scan.calls()).isEmpty();
    assertThat(scan.asks()).isEmpty();
  }

  @Test
  void findsACallThroughAGenericPointThatTheBridgeTakesToTheRuleMethod() {
    var scan = scan("Generic");

    // The middle step is the bridge answer(Object) of Words, which calls answer(String).
    assertThat(scan.calls())
        .extracting(RuleCalls.Call::describe)
        .containsExactly(
            "G/caller (CallFixtures.Generic.Caller.answer) reaches G/counted"
                + " (CallFixtures.Generic.Words.answer), indirect:"
                + " CallFixtures.Generic.Caller.answer -> CallFixtures.Generic.Words.answer ->"
                + " CallFixtures.Generic.Words.answer");
    assertThat(scan.indirect()).isEqualTo(1);
  }

  private static RuleCalls.Scan scan(String fixture) {
    var scan = RuleCalls.scan(RuleCallsTest.class.getClassLoader(), CallFixtures.names(fixture));
    assertThat(scan.unread()).isEmpty();
    return scan;
  }

  private static List<String> describe(String fixture) {
    return scan(fixture).calls().stream().map(RuleCalls.Call::describe).toList();
  }
}
