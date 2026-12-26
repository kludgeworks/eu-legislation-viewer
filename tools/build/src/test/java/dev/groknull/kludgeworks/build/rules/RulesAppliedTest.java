// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.build.rules;

import static org.assertj.core.api.Assertions.assertThat;

import io.cucumber.gherkin.GherkinParser;
import io.cucumber.messages.types.GherkinDocument;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class RulesAppliedTest {
  private static final String ATTRIBUTION =
      "dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Attribution";

  private static final String WHO = "WHO_MADE_A_CHANGE";

  @Test
  void findsARuleWithoutARecordAndARecordWithoutARule() {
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
                applied("amendments-around-and-in-an-occurrence", ATTRIBUTION),
                applied("tags-else-cellar", ATTRIBUTION + "$Tags"),
                applied("no-such-rule", ATTRIBUTION + "$Step")),
            List.of(),
            List.of());

    assertThat(RulesApplied.check(documents, scan))
        .containsExactly(
            "Attribution.Step is the rule no-such-rule, but no feature has a rule of that name:"
                + " rename the record",
            "a-corrigendum-corrects (Who made a change) has no record that applies it: make a"
                + " record ACorrigendumCorrects that implements Rule");
  }

  @Test
  void savesTheRecordsAndReadsThemBack() throws IOException {
    var file = Files.createTempFile("rules-applied", ".json");
    var applied =
        List.of(
            applied("amendments-around-and-in-an-occurrence", ATTRIBUTION),
            new RulesApplied.Applied(
                "THE_CHANGES_OF_ONE_ACT", "one-act-is-one-step", ATTRIBUTION + "$Step"));

    RulesApplied.write(file, applied);

    assertThat(RulesApplied.read(file)).containsExactlyElementsOf(applied);
    assertThat(applied.get(1).shown()).isEqualTo("Attribution.Step");
    assertThat(applied.get(1).rule()).isEqualTo("THE_CHANGES_OF_ONE_ACT/one-act-is-one-step");
    assertThat(applied.get(1).source())
        .isEqualTo("dev/groknull/kludgeworks/eu/legislation/viewer/comparison/Attribution.java");
  }

  @Test
  void savesEachRecordWithTheGroupOfItsFeature() throws IOException {
    var file = Files.createTempFile("rules-applied", ".json");
    var documents =
        documents(
            """
            Feature: Who made a change
              Rule: tags-else-cellar · The tags, else Cellar, name the acts
                Example: One
                  Then it is told
            """);

    RulesApplied.save(file, values("Named"), documents);

    assertThat(RulesApplied.read(file))
        .filteredOn(each -> each.name().equals("tags-else-cellar"))
        .extracting(RulesApplied.Applied::group)
        .containsExactly(WHO);
  }

  @Test
  void findsATypeThatImplementsTheContractAndIsNotARecord() {
    var scan = recordScan("NotARecord");

    assertThat(scan.applied()).isEmpty();
    assertThat(RulesApplied.check(List.of(), scan))
        .containsExactly(
            "RecordFixtures.NotARecord.TagsElseCellar implements Rule: a rule is a record");
  }

  @Test
  void takesAnInterfaceThatExtendsTheContractAsNoRule() {
    assertThat(scan("Bridge").applied())
        .extracting(RulesApplied.Applied::shown)
        .containsExactly("CallFixtures.Bridge.Length");
  }

  @Test
  void namesARecordFromItsType() {
    assertThat(values("Named")).extracting(RulesApplied.Applied::name).contains("tags-else-cellar");
  }

  @Test
  void leavesAFinalRuleOutOfTheName() {
    assertThat(values("Named")).extracting(RulesApplied.Applied::name).contains("not-known");
  }

  @Test
  void namesARecordWithAWordOfOneLetter() {
    assertThat(values("Named"))
        .extracting(RulesApplied.Applied::name)
        .contains("a-year-of-two-digits");
  }

  @Test
  void takesTheGroupOfARecordFromTheFeatureThatHasItsName() {
    var documents =
        documents(
            """
            Feature: Who made a change
              Rule: tags-else-cellar · The tags, else Cellar, name the acts
                Example: One
                  Then it is told
            """);

    assertThat(RulesApplied.grouped(values("Named"), documents))
        .filteredOn(each -> each.name().equals("tags-else-cellar"))
        .extracting(RulesApplied.Applied::rule)
        .containsExactly(WHO + "/tags-else-cellar");
  }

  @Test
  void findsARecordWhoseNameNoFeatureHas() {
    var documents =
        documents(
            """
            Feature: Who made a change
              Rule: a-corrigendum-corrects · A corrigendum corrects
                @known-bug @ISS-1
                Example: One
                  Then it is told
            """);

    assertThat(RulesApplied.check(documents, recordScan("Unnamed")))
        .containsExactly(
            "RecordFixtures.Unnamed.OnlyCorrigenda is the rule only-corrigenda, but no feature has"
                + " a rule of that name: rename the record");
  }

  @Test
  void findsTwoRecordsWithOneName() {
    var documents =
        documents(
            """
            Feature: What counts as a difference
              Rule: spaces-are-no-change · Spaces are no change
                Example: One
                  Then it is told
            """,
            "what-counts-as-a-difference.feature");

    assertThat(RulesApplied.check(documents, recordScan("Twice")))
        .containsExactly(
            "spaces-are-no-change has 2 records: RecordFixtures.Twice.North.SpacesAreNoChange,"
                + " RecordFixtures.Twice.South.SpacesAreNoChange: one record applies a rule");
  }

  @Test
  void findsTwoFeaturesWithARuleOfOneName() {
    var documents = new ArrayList<GherkinDocument>();
    documents.addAll(
        documents(
            """
            Feature: Who made a change
              Rule: tags-else-cellar · The tags, else Cellar, name the acts
                Example: One
                  Then it is told
            """));
    documents.addAll(
        documents(
            """
            Feature: Who deleted an occurrence
              Rule: tags-else-cellar · The tags, else Cellar, name the acts
                Example: Two
                  Then it is told
            """,
            "who-deleted-an-occurrence.feature"));

    assertThat(
            RulesApplied.check(documents, new RulesApplied.Scan(List.of(), List.of(), List.of())))
        .contains(
            "the features Who made a change, Who deleted an occurrence each have a rule"
                + " tags-else-cellar: give each rule a name that no other feature has");
  }

  /** Returns a rule record as a scan finds it: with no group. */
  private static RulesApplied.Applied applied(String name, String type) {
    return new RulesApplied.Applied("", name, type);
  }

  private static RulesApplied.Scan scan(String fixture) {
    var scan =
        RulesApplied.scan(RulesAppliedTest.class.getClassLoader(), CallFixtures.names(fixture));
    assertThat(scan.unread()).isEmpty();
    return scan;
  }

  private static RulesApplied.Scan recordScan(String fixture) {
    var scan =
        RulesApplied.scan(RulesAppliedTest.class.getClassLoader(), RecordFixtures.names(fixture));
    assertThat(scan.unread()).isEmpty();
    return scan;
  }

  private static List<RulesApplied.Applied> values(String fixture) {
    return recordScan(fixture).applied();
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
