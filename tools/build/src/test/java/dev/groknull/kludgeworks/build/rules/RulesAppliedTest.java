// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.build.rules;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;

import io.cucumber.gherkin.GherkinParser;
import io.cucumber.messages.types.GherkinDocument;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import org.junit.jupiter.api.Test;

class RulesAppliedTest {
  private static final String ATTRIBUTION =
      "dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Attribution";

  private static final String WHO = "WHO_MADE_A_CHANGE";

  @Test
  void findsARuleWithoutAMethodAndAMarkWithoutARule() {
    var documents =
        documents(
            """
            Feature: Who made a change
              Rule: amendments-around-and-in-an-occurrence · Amendments of the occurrences around and inside
                Example: One
                  Then it is told

              Rule: a-corrigendum-corrects · A corrigendum corrects
                Example: Two
                  Then it is told

              Rule: tags-else-cellar · The tags, else Cellar, name the acts
                Example: Three
                  Then it is told

              Rule: act-changes-only-what-the-law-has · An act changes only what the law has
                @known-bug @ISS-270
                Example: Four
                  Then it is told
            """);
    var scan =
        new RulesApplied.Scan(
            List.of(
                new RulesApplied.Applied(
                    WHO, "amendments-around-and-in-an-occurrence", ATTRIBUTION, "amendmentsOf"),
                new RulesApplied.Applied(WHO, "tags-else-cellar", ATTRIBUTION, "of"),
                new RulesApplied.Applied(WHO, "no-such-rule", ATTRIBUTION + "$Step", "of")),
            List.of());

    assertThat(RulesApplied.check(documents, scan))
        .containsExactly(
            "a-corrigendum-corrects (Who made a change) has no method that applies it: put"
                + " @Kludgement(group = RuleGroup.WHO_MADE_A_CHANGE, name ="
                + " \"a-corrigendum-corrects\") on the method that does",
            "@Kludgement names WHO_MADE_A_CHANGE/no-such-rule on Attribution.Step.of, but no"
                + " feature has that rule");
  }

  @Test
  void findsARuleWithTwoMethods() {
    var documents =
        documents(
            """
            Feature: Who made a change
              Rule: tags-else-cellar · The tags, else Cellar, name the acts
                Example: One
                  Then it is told
            """);
    var scan =
        new RulesApplied.Scan(
            List.of(
                new RulesApplied.Applied(WHO, "tags-else-cellar", ATTRIBUTION, "of"),
                new RulesApplied.Applied(WHO, "tags-else-cellar", ATTRIBUTION + "$Step", "named")),
            List.of());

    assertThat(RulesApplied.check(documents, scan))
        .containsExactly(
            "tags-else-cellar has 2 methods that apply it: Attribution.of, Attribution.Step.named:"
                + " one rule has one method: keep the mark on one of them");
  }

  @Test
  void savesTheMarksAndReadsThemBack() throws IOException {
    var file = Files.createTempFile("rules-applied", ".json");
    var applied =
        List.of(
            new RulesApplied.Applied(
                WHO, "amendments-around-and-in-an-occurrence", ATTRIBUTION, "amendmentsOf"),
            new RulesApplied.Applied(
                "THE_CHANGES_OF_ONE_ACT", "one-act-is-one-step", ATTRIBUTION + "$Step", "of"));

    RulesApplied.write(file, applied);

    assertThat(file).content(UTF_8).doesNotContain("revision");
    assertThat(RulesApplied.read(file)).containsExactlyElementsOf(applied);
    assertThat(applied.get(1).method()).isEqualTo("Attribution.Step.of");
    assertThat(applied.get(1).rule()).isEqualTo("THE_CHANGES_OF_ONE_ACT/one-act-is-one-step");
    assertThat(applied.get(1).source())
        .isEqualTo("dev/groknull/kludgeworks/eu/legislation/viewer/comparison/Attribution.java");
  }

  @Test
  void findsAPointWithARepeatedOrderAndAClassWithNone() {
    assertThat(problems("RepeatedOrder"))
        .containsExactly(
            "CallFixtures.RepeatedOrder.Repeated has 3 classes, and"
                + " CallFixtures.RepeatedOrder.Middle has no @Order: give each class of a point"
                + " @Order(n): 10, 20, 30",
            "CallFixtures.RepeatedOrder.Other and CallFixtures.RepeatedOrder.Small of"
                + " CallFixtures.RepeatedOrder.Repeated have one @Order(10): give each class of a"
                + " point its own number");
  }

  @Test
  void findsAFirstPointWithNoDefaultOrAnEarlyDefaultAndAFirstOrNonePointWithADefault() {
    assertThat(problems("NoDefault"))
        .containsExactly(
            "CallFixtures.NoDefault.Chosen is FIRST and has 0 defaults: exactly one class does not"
                + " declare supports, and it has the largest @Order");
    assertThat(problems("EarlyDefault"))
        .containsExactly(
            "the default CallFixtures.EarlyDefault.Other of CallFixtures.EarlyDefault.Early does"
                + " not have the largest @Order: give it a number larger than 20",
            "CallFixtures.EarlyDefault.Always of CallFixtures.EarlyDefault.Optional does not"
                + " declare supports, but a FIRST_OR_NONE point has no default: declare supports,"
                + " or make the point FIRST");
  }

  @Test
  void findsAFirstOrNoneClassThatIsItsOwnPointWithADefault() {
    assertThat(problems("OwnPoint"))
        .containsExactly(
            "CallFixtures.OwnPoint.Always of CallFixtures.OwnPoint.Always does not declare"
                + " supports, but a FIRST_OR_NONE point has no default: declare supports, or make"
                + " the point FIRST");
  }

  @Test
  void findsARuleClassWithNoNameOrWithTwoGroups() {
    assertThat(problems("NoName"))
        .containsExactly(
            "CallFixtures.NoName.Alone has no rule name: put @Kludgement(name = \"...\") on the"
                + " class or on its rule point",
            "CallFixtures.NoName.Both has 2 rule groups (CallFixtures.NoName.Left: G,"
                + " CallFixtures.NoName.Right: H): keep one group on the nearest level, or put the"
                + " group on the class",
            "CallFixtures.NoName.Both is in 2 rule points (CallFixtures.NoName.Left,"
                + " CallFixtures.NoName.Right): a rule class implements exactly one nearest marked"
                + " point");
  }

  @Test
  void findsARuleClassInTwoNearestPoints() {
    assertThat(problems("TwoPoints"))
        .containsExactly(
            "CallFixtures.TwoPoints.Between is in 2 rule points (CallFixtures.TwoPoints.North,"
                + " CallFixtures.TwoPoints.South): a rule class implements exactly one nearest"
                + " marked point");
  }

  @Test
  void findsAMarkWithTwoGroups() {
    assertThat(problems("ManyGroups"))
        .containsExactly(
            "the mark on CallFixtures.ManyGroups.Wide has 2 groups (G, H): give a mark exactly one"
                + " group");
  }

  @Test
  void takesTheGroupOnAClassBeforeTheGroupOnItsPoint() {
    var scan = scan("GroupOverride");
    var point = CallFixtures.NAME + "$GroupOverride$Shared";

    assertThat(scan.problems()).isEmpty();
    assertThat(scan.applied())
        .containsExactly(
            new RulesApplied.Applied(
                "G", "second", point.replace("Shared", "Second"), null, point, 20, "FIRST"),
            new RulesApplied.Applied(
                "H", "first", point.replace("Shared", "First"), null, point, 10, "FIRST"));
  }

  @Test
  void takesTheClassesOfOnePointAsOneRuleAndRefusesTwoPoints() {
    var documents =
        documents(
            """
            Feature: G
              Rule: cases · The cases
                Example: One
                  Then it is told
            """,
            "g.feature");
    var scan = scan("Cases");

    assertThat(scan.applied()).hasSize(2);
    assertThat(RulesApplied.check(documents, scan)).isEmpty();

    var other =
        new RulesApplied.Applied("G", "cases", ATTRIBUTION, null, ATTRIBUTION, null, "FIRST");
    var mixed =
        new RulesApplied.Scan(List.of(scan.applied().getFirst(), other), List.of(), List.of());
    assertThat(RulesApplied.check(documents, mixed))
        .containsExactly(
            "cases has classes in 2 rule points: CallFixtures.Cases.Above, Attribution: the classes"
                + " of one rule are in one point");
  }

  @Test
  void takesTheBridgeOfAGenericPointAsNoMark() {
    assertThat(scan("Bridge").applied())
        .extracting(RulesApplied.Applied::method)
        .containsExactly("CallFixtures.Bridge.Length");
  }

  private static RulesApplied.Scan scan(String fixture) {
    var scan =
        RulesApplied.scan(RulesAppliedTest.class.getClassLoader(), CallFixtures.names(fixture));
    assertThat(scan.unread()).isEmpty();
    return scan;
  }

  private static List<String> problems(String fixture) {
    return scan(fixture).problems();
  }

  private static List<GherkinDocument> documents(String feature) {
    return documents(feature, "who-made-a-change.feature");
  }

  private static List<GherkinDocument> documents(String feature, String file) {
    var parser = GherkinParser.builder().includeSource(false).includePickles(false).build();
    try (var envelopes = parser.parse(file, feature.getBytes(StandardCharsets.UTF_8))) {
      return envelopes.flatMap(each -> each.getGherkinDocument().stream()).toList();
    }
  }
}
