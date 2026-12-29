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
  private static final String AROUND =
      "dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Attribution";

  private static final String TAGS =
      """
      Feature: The tags of a text
        Rule: tags-of-an-occurrence · The tags of an occurrence
          Example: One
            Given a text
      """;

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
  void refusesTwoFeatureFilesWithOneName() {
    var errors =
        RulesWiki.check(
            List.of(
                document(
                    """
                    Feature: Tags of a comparison
                      Rule: tags-of-an-occurrence · The tags of an occurrence
                        Example: One
                          Given a text
                    """,
                    "comparison/tags.feature"),
                document(
                    """
                    Feature: Tags of an act
                      Rule: tags-of-an-act · The tags of an act
                        Example: One
                          Given an act
                    """,
                    "catalogue/tags.feature")));

    assertThat(errors)
        .containsExactly(
            "catalogue/tags.feature: its group TAGS is also the group of comparison/tags.feature:"
                + " give each feature file a name that no other feature file has");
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
            document,
            new RulesWiki.Run(List.of(document), Map.of()),
            null,
            null,
            null,
            Map.of(),
            Map.of());

    assertThat(page.markdown())
        .contains(
            """
            **Background**

            - **Given** the comparison of the texts of 2015/1998 of 1 January \
            2026 and of 22 March 2026
            """)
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
            "WHO_MADE_A_CHANGE", "amendments-around-and-in-an-occurrence", AROUND);

    var page =
        RulesWiki.page(
            document,
            new RulesWiki.Run(List.of(document), Map.of()),
            null,
            null,
            "2c55d943",
            Map.of(applied.rule(), List.of(applied)),
            Map.of());

    assertThat(page.markdown())
        .contains(
            "## amendments-around-and-in-an-occurrence · Amendments of the occurrences around and"
                + " inside")
        .contains(
            "_Applied by_ [`Attribution`](https://github.com/kludgeworks/"
                + "eu-legislation-viewer/blob/2c55d943/viewer/src/main/java/dev/groknull/kludgeworks/"
                + "eu/legislation/viewer/comparison/Attribution.java)")
        .contains("_Applied by no class yet: its examples are known bugs._");
  }

  @Test
  void readsTheRulesThatTheRunSavedForThePage() throws Exception {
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
                "WHO_MADE_A_CHANGE", "amendments-around-and-in-an-occurrence", AROUND)));

    var page =
        RulesWiki.page(
            document,
            new RulesWiki.Run(List.of(document), Map.of()),
            null,
            null,
            "2c55d943",
            RulesApplied.byRule(RulesApplied.read(folder.resolve(RulesApplied.FILE))),
            Map.of());

    assertThat(page.markdown()).contains("_Applied by_ [`Attribution`]");
  }

  @Test
  void readsTheRecordsOfAnEarlierReleaseThatHaveMoreFieldsAndSavesARecord() throws Exception {
    var file = Files.createTempFile("rules-applied", ".json");
    Files.writeString(
        file,
        """
        [ {
          "group" : "WHO_MADE_A_CHANGE",
          "name" : "tags-else-cellar",
          "type" : "dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Attribution",
          "member" : "of",
          "point" : "dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Point",
          "order" : 20,
          "form" : "EACH"
        } ]
        """);

    var old = RulesApplied.read(file).getFirst();
    assertThat(old.shown()).isEqualTo("Attribution");
    assertThat(old.rule()).isEqualTo("WHO_MADE_A_CHANGE/tags-else-cellar");

    var cases = "dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Cases";
    var applied = List.of(new RulesApplied.Applied("G", "cases", cases + "$Large"));
    RulesApplied.write(file, applied);
    assertThat(RulesApplied.read(file)).containsExactlyElementsOf(applied);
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
  void keepsTheParagraphsAndTheListsOfADescription() {
    var document =
        document(
            """
            Feature: Tags
              A tag names an act.
              It is in the text.

              A tag tells one of these:
              - what the act replaced or
                inserted
              - what the act deleted
              The content module reads the tags.

              Rule: tags-of-an-occurrence · The tags of an occurrence
                The first case that applies gives the tags:
                1. its own tags
                2. the tags of the occurrence
                   that holds it

                Example: One
                  Given a text
            """);

    var page =
        RulesWiki.page(
            document,
            new RulesWiki.Run(List.of(document), Map.of()),
            null,
            null,
            null,
            Map.of(),
            Map.of());

    assertThat(page.markdown())
        .contains(
            """
            A tag names an act. It is in the text.

            A tag tells one of these:

            - what the act replaced or inserted
            - what the act deleted

            The content module reads the tags.
            """)
        .contains(
            """
            The first case that applies gives the tags:

            1. its own tags
            2. the tags of the occurrence that holds it
            """);
  }

  @Test
  void refusesATagThatNamesNoPrincipleAndAPrincipleThatOneFeatureFollows() {
    var documents =
        List.of(
            document(
                """
                @principle:one-version
                Feature: The tags of a text
                  @principle:no-guess
                  @principle:no-gues
                  Rule: tags-of-an-occurrence · The tags of an occurrence
                    @principle:no-guess
                    Example: One
                      Given a text
                """,
                "content/the-tags-of-a-text.feature"),
            document(
                """
                @principle:tag-firs
                Feature: Who made a change
                  @principle:one-version
                  Rule: tags-else-cellar · The tags, else Cellar
                    Example: Two
                      Given a text
                """,
                "comparison/who-made-a-change.feature"));

    assertThat(
            RulesWiki.principles(
                """
                # The principles

                ## one-version · One version, unchanged

                Each text is one version.

                ## no-guess · No guess

                The viewer does not guess.

                ## tags-first · The tags first

                The tags win.

                ## The codes of Cellar
                """,
                documents))
        .containsExactly(
            "the principles page has the heading \"The codes of Cellar\", which has no name (name ·"
                + " title, the name in kebab case)",
            "content/the-tags-of-a-text.feature: tags-of-an-occurrence: the tag"
                + " @principle:no-gues names no principle of the principles page",
            "content/the-tags-of-a-text.feature: the example \"One\" has a tag of a principle: tag"
                + " its rule or its feature",
            "comparison/who-made-a-change.feature: the tag @principle:tag-firs names no principle"
                + " of the principles page",
            "the principle no-guess is followed by the rules of 1 feature: give it the rules of two"
                + " or more features, or remove it",
            "the principle tags-first is followed by the rules of 0 features: give it the rules of"
                + " two or more features, or remove it");
    assertThat(RulesWiki.principles("No principle.", documents))
        .contains("the principles page has no principle");
  }

  @Test
  void combinesTheTagsOfTheFeatureWithTheTagsOfEachRule() {
    var document =
        document(
            """
            @principle:one-version
            Feature: The tags of a text
              @principle:no-guess
              @principle:my-own
              Rule: tags-of-an-occurrence · The tags of an occurrence
                Example: One
                  Given a text

              Rule: tags-of-a-row · The tags of a row
                Example: Two
                  Given a text
            """,
            "content/the-tags-of-a-text.feature");
    var feature = document.getFeature().orElseThrow();
    var rules = RulesWiki.rules(List.of(document));
    var page =
        """
        # The principles

        Intro.

        ## one-version · One version, unchanged

        Each text is one version.

        ## no-guess · No guess

        The viewer does not guess.
        """;

    assertThat(
            RulesWiki.followed(
                feature,
                Objects.requireNonNull(rules.get("THE_TAGS_OF_A_TEXT/tags-of-an-occurrence"))
                    .rule()))
        .containsExactly("one-version", "no-guess", "my-own");
    assertThat(
            RulesWiki.followed(
                feature,
                Objects.requireNonNull(rules.get("THE_TAGS_OF_A_TEXT/tags-of-a-row")).rule()))
        .containsExactly("one-version");
    assertThat(RulesWiki.home(page, List.of(document)))
        .isEqualTo(
            """
            # The principles

            Intro.

            ## one-version · One version, unchanged

            Each text is one version.

            - [The tags of a text](The-tags-of-a-text): [`tags-of-an-occurrence`](The-tags-of-a-text#tags-of-an-occurrence--the-tags-of-an-occurrence), [`tags-of-a-row`](The-tags-of-a-text#tags-of-a-row--the-tags-of-a-row)

            ## no-guess · No guess

            The viewer does not guess.

            - [The tags of a text](The-tags-of-a-text): [`tags-of-an-occurrence`](The-tags-of-a-text#tags-of-an-occurrence--the-tags-of-an-occurrence)
            """);
    assertThat(
            RulesWiki.page(
                    document,
                    new RulesWiki.Run(List.of(document), Map.of()),
                    null,
                    null,
                    null,
                    Map.of(),
                    RulesWiki.onThePage(page))
                .markdown())
        .contains(
            """
            ## tags-of-an-occurrence · The tags of an occurrence

            Principles: [One version, unchanged](Home#one-version--one-version-unchanged), [No \
            guess](Home#no-guess--no-guess), `my-own`

            """)
        .contains(
            """
            ## tags-of-a-row · The tags of a row

            Principles: [One version, unchanged](Home#one-version--one-version-unchanged)

            """)
        .doesNotContain("Tags:");
  }

  @Test
  void keepsTheAnchorOfARuleThatIsNewOrChangedSinceTheRelease() {
    var released = document(TAGS, "content/the-tags-of-a-text.feature");
    var now =
        document(
            """
            @principle:one-version
            Feature: The tags of a text
              Rule: tags-of-an-occurrence · The tags of an occurrence
                An occurrence's tags are its own.

                Example: One
                  Given a text

              Rule: tags-of-a-row · The tags of a row
                Example: Two
                  Given a text
            """,
            "content/the-tags-of-a-text.feature");

    var page =
        RulesWiki.page(
            now,
            new RulesWiki.Run(List.of(now), Map.of()),
            RulesWiki.rules(List.of(released)),
            "v2026.12.9",
            null,
            Map.of(),
            Map.of());
    var home =
        RulesWiki.home(
            """
            ## one-version · One version, unchanged
            """,
            List.of(now));

    assertThat(page.markdown())
        .contains("## tags-of-an-occurrence · The tags of an occurrence\n\n`Changed`\n\n")
        .contains("## tags-of-a-row · The tags of a row\n\n`New`\n\n");
    assertThat(home)
        .isEqualTo(
            """
            ## one-version · One version, unchanged

            - [The tags of a text](The-tags-of-a-text): [`tags-of-an-occurrence`](The-tags-of-a-text#tags-of-an-occurrence--the-tags-of-an-occurrence), [`tags-of-a-row`](The-tags-of-a-text#tags-of-a-row--the-tags-of-a-row)
            """);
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
