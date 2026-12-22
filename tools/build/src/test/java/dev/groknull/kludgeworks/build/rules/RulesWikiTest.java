// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.build.rules;

import static org.assertj.core.api.Assertions.assertThat;

import io.cucumber.gherkin.GherkinParser;
import io.cucumber.messages.types.GherkinDocument;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.junit.jupiter.api.Test;

class RulesWikiTest {
  @Test
  void refusesARuleWithoutANameOrAnExampleAndAnExampleOutsideARule() {
    var errors =
        RulesWiki.check(
            List.of(
                document(
                    """
                    Feature: Tags
                      Example: Outside
                        Given a text

                      Rule: The tags of an occurrence
                        Example: Mine
                          Given a text

                      Rule: who-deleted-an-occurrence · Who deleted an occurrence

                      Rule: R-OLD-01 A rule as it was before rules had names
                        Example: Old
                          Given a text
                    """)));

    assertThat(errors)
        .containsExactly(
            "tags.feature: the example \"Outside\" is in no rule",
            "tags.feature: the rule \"The tags of an occurrence\" has no name (name · title, the"
                + " name in kebab case)",
            "tags.feature: who-deleted-an-occurrence has no example",
            "tags.feature: the rule \"R-OLD-01 A rule as it was before rules had names\" has no"
                + " name (name · title, the name in kebab case)");
  }

  @Test
  void refusesTwoRulesWithOneIdentifier() {
    var errors =
        RulesWiki.check(
            List.of(
                document(
                    """
                    Feature: Tags
                      Rule: tags-of-an-occurrence · The tags of an occurrence
                        Example: One
                          Given a text
                      Rule: tags-of-an-occurrence · The tags of an occurrence, again
                        Example: Two
                          Given a text
                    """)));

    assertThat(errors)
        .containsExactly("tags.feature: tags-of-an-occurrence is also in tags.feature");
  }

  @Test
  void findsNoChangeWhereOnlyTheLinesOfADescriptionBreakElsewhere() {
    var before =
        RulesWiki.rules(
            List.of(
                document(
                    """
                    Feature: Tags
                      Rule: tags-of-an-occurrence · The tags of an occurrence
                        An occurrence's tags are its own,
                        each once and in order.

                        Example: One
                          Given a text
                    """)));
    var after =
        RulesWiki.rules(
            List.of(
                document(
                    """
                    Feature: Tags
                      Rule: tags-of-an-occurrence · The tags of an occurrence
                        An occurrence's tags are its own, each once and in order.

                        Example: One
                          Given a text
                    """)));

    assertThat(after.get("TAGS/tags-of-an-occurrence"))
        .extracting(RulesWiki.Text::lines)
        .isEqualTo(Objects.requireNonNull(before.get("TAGS/tags-of-an-occurrence")).lines());
  }

  @Test
  void showsABackgroundADocStringAndAKnownBugWithALinkToItsIssue() {
    var document =
        document(
            """
            Feature: Tags
              Rule: tags-of-an-occurrence · The tags of an occurrence
                An occurrence's tags are its own.

                Background:
                  Given the comparison of the texts of 2015/1998 of 1 January 2026 and of 22 March 2026

                @known-bug @ISS-270
                Example: A repeal that reads as an amendment
                  When the reader reads the difference at the deleted point 6.5.5
                  Then it deletes
                    \"\"\"
                    The results of testing shall be recorded.
                    \"\"\"
                  But 2019/413 is not named
            """);

    var page =
        RulesWiki.page(
            document, new RulesWiki.Run(List.of(document), Map.of()), null, null, null, Map.of());

    assertThat(page.markdown())
        .contains(
            "**Background**\n\n- **Given** the comparison of the texts of 2015/1998 of 1 January"
                + " 2026 and of 22 March 2026\n")
        .contains(
            "> ⚠ **Known bug.** This example shows a bug that is filed: [ISS-270]"
                + "(https://www.notion.so/ISS-270).")
        .contains("- **Then** it deletes\n\n  > The results of testing shall be recorded.\n")
        .contains("- **But** 2019/413 is not named\n")
        .doesNotContain("`@known-bug`")
        .doesNotContain("`@ISS-");
  }

  @Test
  void namesTheMethodsThatApplyARuleLinkedToTheirSource() {
    var document =
        RulesWikiTest.document(
            """
            Feature: Who made a change
              Rule: amendments-around-and-in-an-occurrence · Amendments of the occurrences around and inside
                Example: A point takes the amendment of the point around it
                  Then the steps are told

              Rule: act-changes-only-what-the-law-has · An act changes only what the law has
                @known-bug @ISS-270
                Example: A point that an act deleted
                  Then the steps are told
            """,
            "who-made-a-change.feature");
    var applied =
        new RulesApplied.Applied(
            "WHO_MADE_A_CHANGE",
            "amendments-around-and-in-an-occurrence",
            "dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Attribution",
            "amendmentsOf");

    var page =
        RulesWiki.page(
            document,
            new RulesWiki.Run(List.of(document), Map.of()),
            null,
            null,
            "2c55d943",
            Map.of(applied.rule(), List.of(applied)));

    assertThat(page.markdown())
        .contains(
            "## amendments-around-and-in-an-occurrence · Amendments of the occurrences around and"
                + " inside")
        .contains(
            "_Applied by_ [`Attribution.amendmentsOf`](https://github.com/kludgeworks/"
                + "eu-legislation-viewer/blob/2c55d943/viewer/src/main/java/dev/groknull/kludgeworks/"
                + "eu/legislation/viewer/comparison/Attribution.java)")
        .contains("_Applied by no method yet: its examples are known bugs._");
  }

  @Test
  void readsTheMarksThatTheRunSavedForThePage() throws Exception {
    var document =
        RulesWikiTest.document(
            """
            Feature: Who made a change
              Rule: amendments-around-and-in-an-occurrence · Amendments of the occurrences around and inside
                Example: A point takes the amendment of the point around it
                  Then the steps are told
            """,
            "who-made-a-change.feature");
    var folder = Files.createTempDirectory("rules-run");
    RulesApplied.write(
        folder.resolve(RulesApplied.FILE),
        List.of(
            new RulesApplied.Applied(
                "WHO_MADE_A_CHANGE",
                "amendments-around-and-in-an-occurrence",
                "dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Attribution",
                "amendmentsOf")));

    var page =
        RulesWiki.page(
            document,
            new RulesWiki.Run(List.of(document), Map.of()),
            null,
            null,
            "2c55d943",
            RulesApplied.byRule(RulesApplied.read(folder.resolve(RulesApplied.FILE))));

    assertThat(page.markdown()).contains("_Applied by_ [`Attribution.amendmentsOf`]");
  }

  @Test
  void readsTheMarksOfAnEarlierReleaseThatHaveARevision() throws Exception {
    var file = Files.createTempFile("rules-applied", ".json");
    Files.writeString(
        file,
        """
        [ {
          "group" : "WHO_MADE_A_CHANGE",
          "name" : "amendments-around-and-in-an-occurrence",
          "revision" : 2,
          "type" : "dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Attribution",
          "member" : "amendmentsOf"
        } ]
        """);

    assertThat(RulesApplied.read(file))
        .containsExactly(
            new RulesApplied.Applied(
                "WHO_MADE_A_CHANGE",
                "amendments-around-and-in-an-occurrence",
                "dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Attribution",
                "amendmentsOf"));
  }

  @Test
  void readsTheMarksOfAnEarlierReleaseThatHaveNoPointAndSavesThePointOfAClass() throws Exception {
    var file = Files.createTempFile("rules-applied", ".json");
    Files.writeString(
        file,
        """
        [ {
          "group" : "WHO_MADE_A_CHANGE",
          "name" : "tags-else-cellar",
          "type" : "dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Attribution",
          "member" : "of"
        } ]
        """);

    var old = RulesApplied.read(file).getFirst();
    assertThat(old.point()).isNull();
    assertThat(old.order()).isNull();
    assertThat(old.form()).isNull();

    var point = "dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Point";
    var applied =
        List.of(new RulesApplied.Applied("G", "cases", point + "$Large", null, point, 20, "EACH"));
    RulesApplied.write(file, applied);
    assertThat(RulesApplied.read(file)).containsExactlyElementsOf(applied);
  }

  @Test
  void listsTheClassesOfAPointInTheirOrderAndThePlaceOfEachRule() {
    var document =
        RulesWikiTest.document(
            """
            Feature: Who made a change
              Rule: cases · The cases
                Example: One
                  Then it is told

              Rule: second · The second
                Example: Two
                  Then it is told
            """,
            "who-made-a-change.feature");
    var who = "WHO_MADE_A_CHANGE";
    var cases = "dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Cases";
    var point = "dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Point";
    var large = new RulesApplied.Applied(who, "cases", cases + "$Large", null, cases, 20, "FIRST");
    var small = new RulesApplied.Applied(who, "cases", cases + "$Small", null, cases, 10, "FIRST");
    var first =
        new RulesApplied.Applied(who, "first", point + "$First", null, point, 10, "IN_TURN");
    var second =
        new RulesApplied.Applied(who, "second", point + "$Second", null, point, 20, "IN_TURN");

    var markdown =
        RulesWiki.page(
                document,
                new RulesWiki.Run(List.of(document), Map.of()),
                null,
                null,
                null,
                RulesApplied.byRule(List.of(large, small, second, first)))
            .markdown();

    assertThat(markdown)
        .contains(
            "_Applied by_ [`Cases.Small`](https://github.com/kludgeworks/eu-legislation-viewer/"
                + "blob/main/viewer/src/main/java/dev/groknull/kludgeworks/eu/legislation/viewer/"
                + "comparison/Cases.java), [`Cases.Large`]")
        .contains("_2 of 2 in `Point`. Each rule reads the answer of the rule before it._")
        .doesNotContain("in `Cases`");
  }

  @Test
  void findsAChangeInADocStringOrATag() {
    var before =
        RulesWiki.rules(
            List.of(
                document(
                    """
                    Feature: Tags
                      Rule: tags-of-an-occurrence · The tags of an occurrence
                        Example: One
                          Then it deletes
                            \"\"\"
                            one
                            \"\"\"
                    """)));
    var after =
        RulesWiki.rules(
            List.of(
                document(
                    """
                    Feature: Tags
                      Rule: tags-of-an-occurrence · The tags of an occurrence
                        @known-bug
                        Example: One
                          Then it deletes
                            \"\"\"
                            two
                            \"\"\"
                    """)));

    assertThat(Objects.requireNonNull(after.get("TAGS/tags-of-an-occurrence")).lines())
        .contains("@known-bug", "    two")
        .isNotEqualTo(Objects.requireNonNull(before.get("TAGS/tags-of-an-occurrence")).lines());
  }

  @Test
  void findsNoChangeWhereARuleLosesOnlyItsRevisionButAChangeOfAKnownBugOrAnIssue() {
    var release =
        RulesWiki.rules(
            List.of(
                document(
                    """
                    Feature: Tags
                      @revision-2
                      Rule: tags-of-an-occurrence · The tags of an occurrence
                        Example: One
                          Given a text

                      @revision-3
                      Rule: footnotes · The footnotes
                        @known-bug @ISS-270
                        Example: One
                          Given a text

                      @revision-1
                      Rule: notes · The notes
                        @known-bug @ISS-270
                        Example: One
                          Given a text
                    """)));
    var now =
        document(
            """
            Feature: Tags
              Rule: tags-of-an-occurrence · The tags of an occurrence
                Example: One
                  Given a text

              Rule: footnotes · The footnotes
                @known-bug @ISS-271
                Example: One
                  Given a text

              Rule: notes · The notes
                Example: One
                  Given a text
            """);

    var page =
        RulesWiki.page(
            now,
            new RulesWiki.Run(List.of(now), Map.of()),
            release,
            "2026.12.5",
            "abc123",
            Map.of());

    assertThat(page.changes()).isEqualTo(2);
    assertThat(page.markdown())
        .doesNotContain("The tags of an occurrence `Changed`")
        .contains("The footnotes `Changed`")
        .contains("The notes `Changed`");
  }

  private static GherkinDocument document(String feature) {
    return document(feature, "tags.feature");
  }

  private static GherkinDocument document(String feature, String file) {
    var parser = GherkinParser.builder().includeSource(false).includePickles(false).build();
    return parser
        .parse(file, feature.getBytes(StandardCharsets.UTF_8))
        .flatMap(envelope -> envelope.getGherkinDocument().stream())
        .findFirst()
        .orElseThrow();
  }
}
