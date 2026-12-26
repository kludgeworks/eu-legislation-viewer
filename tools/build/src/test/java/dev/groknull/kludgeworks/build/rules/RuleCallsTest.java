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
            "G/caller (CallFixtures.Direct.Caller.answer) reaches H/reached"
                + " (CallFixtures.Direct.Reached.answer), direct: CallFixtures.Direct.Caller.answer"
                + " -> CallFixtures.Direct.Reached.answer");
    assertThat(scan.direct()).isEqualTo(1);
    assertThat(scan.indirect()).isZero();
    assertThat(scan.calls().getFirst().reached().rule()).isEqualTo("H/reached");
  }

  @Test
  void findsACallThroughAHelperOfAnotherType() {
    assertThat(describe("Indirect"))
        .containsExactly(
            "G/caller (CallFixtures.Indirect.Caller.answer) reaches G/reached"
                + " (CallFixtures.Indirect.Reached.answer), indirect:"
                + " CallFixtures.Indirect.Caller.answer -> CallFixtures.Indirect.Helper.help ->"
                + " CallFixtures.Indirect.Reached.answer");
  }

  @Test
  void findsACallInTheBodyOfALambda() {
    assertThat(describe("Lambda"))
        .containsExactly(
            "G/caller (CallFixtures.Lambda.Caller.answer) reaches G/reached"
                + " (CallFixtures.Lambda.Reached.answer), indirect:"
                + " CallFixtures.Lambda.Caller.answer -> CallFixtures.Lambda.Caller.lambda$answer$0"
                + " -> CallFixtures.Lambda.Reached.answer");
  }

  @Test
  void findsAMethodReference() {
    assertThat(describe("Reference"))
        .containsExactly(
            "G/caller (CallFixtures.Reference.Caller.answer) reaches G/reached"
                + " (CallFixtures.Reference.Reached.answer), direct:"
                + " CallFixtures.Reference.Caller.answer -> CallFixtures.Reference.Reached.answer");
  }

  @Test
  void findsACallThroughAnInterfaceInEachImplementation() {
    assertThat(describe("Interfaces"))
        .containsExactly(
            "G/caller (CallFixtures.Interfaces.Caller.answer) reaches G/reached"
                + " (CallFixtures.Interfaces.Reached.answer), indirect:"
                + " CallFixtures.Interfaces.Caller.answer -> CallFixtures.Interfaces.Circle.area ->"
                + " CallFixtures.Interfaces.Reached.answer");
  }

  @Test
  void doesNotFollowAFunctionThatTheRuleMethodTakes() {
    assertThat(describe("Parameter")).isEmpty();
  }

  @Test
  void endsOnRecursionAndOnCycles() {
    assertThat(describe("Cycles"))
        .containsExactly(
            "G/caller (CallFixtures.Cycles.Caller.answer) reaches G/reached"
                + " (CallFixtures.Cycles.Reached.answer), indirect:"
                + " CallFixtures.Cycles.Caller.answer -> CallFixtures.Cycles.loop ->"
                + " CallFixtures.Cycles.Reached.answer");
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
            "INFO G/caller (CallFixtures.Indirect.Caller.answer) reaches G/reached"
                + " (CallFixtures.Indirect.Reached.answer), indirect:"
                + " CallFixtures.Indirect.Caller.answer -> CallFixtures.Indirect.Helper.help ->"
                + " CallFixtures.Indirect.Reached.answer");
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

  @Test
  void findsARecordThatNoMethodOutsideARuleMakes() {
    assertThat(RuleCalls.check(recordScan("Unmade")))
        .containsExactly(
            "RecordFixtures.Unmade.Lonely is a rule, but no method outside a rule makes it: a"
                + " service makes it with new and asks answer()");
  }

  @Test
  void findsARuleMethodThatMakesADifferentRule() {
    assertThat(recordScan("Makes").calls())
        .extracting(RuleCalls.Call::describe)
        .containsExactly(
            "/caller (RecordFixtures.Makes.Caller.answer) reaches /called"
                + " (RecordFixtures.Makes.Called.<init>), direct:"
                + " RecordFixtures.Makes.Caller.answer -> RecordFixtures.Makes.Called.<init>",
            "/caller (RecordFixtures.Makes.Caller.answer) reaches /called"
                + " (RecordFixtures.Makes.Called.answer), direct:"
                + " RecordFixtures.Makes.Caller.answer -> RecordFixtures.Makes.Called.answer");
  }

  @Test
  void findsAPrivateMethodOfARecordThatCallsADifferentRule() {
    assertThat(recordScan("Private").calls())
        .extracting(RuleCalls.Call::describe)
        .contains(
            "/caller (RecordFixtures.Private.Caller.helper) reaches /helped"
                + " (RecordFixtures.Private.Helped.answer), direct:"
                + " RecordFixtures.Private.Caller.helper -> RecordFixtures.Private.Helped.answer",
            "/caller (RecordFixtures.Private.Caller.answer) reaches /helped"
                + " (RecordFixtures.Private.Helped.<init>), indirect:"
                + " RecordFixtures.Private.Caller.answer -> RecordFixtures.Private.Caller.helper ->"
                + " RecordFixtures.Private.Helped.<init>");
  }

  private static RuleCalls.Scan recordScan(String fixture) {
    var scan = RuleCalls.scan(RuleCallsTest.class.getClassLoader(), RecordFixtures.names(fixture));
    assertThat(scan.unread()).isEmpty();
    return scan;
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
