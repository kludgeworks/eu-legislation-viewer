// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.act;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActAddress;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Applying;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Preparation;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ProvisionId;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Text;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ActPage;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ActText;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Applicability;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ComparisonServices;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.Differ;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.InPosition;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.ActDetail;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.ActDetailAddress;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.ReadyText;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Modification;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextId;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.LegalTexts;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.Failure;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words;
import java.net.URI;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

/**
 * Tests what the place The act shows in each state of the page. The texts and their differences are
 * real (2015/1998, texts of 1 January 2026 and 1 October 2026); the page around them is
 * constructed: 2026/449 made each change except the first, which 2025/920 made.
 */
@NullMarked
class TheActViewTest {
  private static final Words WORDS = Words.of(null, List.of());
  private static final Element EARLIER = LegalTexts.stored("02015R1998-20260101");
  private static final Element LATER = LegalTexts.stored("02015R1998-20261001");
  private static final ActPage.Reference ADOPTED = reference("32015R1998", "2015/1998");
  private static final ActPage.Reference SEPTEMBER_2025 = reference("32025R0920", "2025/920");
  private static final ActPage.Reference FEBRUARY_2026 = reference("32026R0449", "2026/449");
  private static final LocalDate MARCH = LocalDate.parse("2026-03-22");
  private static final LocalDate OCTOBER = LocalDate.parse("2026-10-01");
  private static final ActAddress AFTER =
      ActAddress.parse("/eli/reg_impl/2015/1998/eng/after/32026R0449", null, null).orElseThrow();
  private static final List<ActPage.Change> CHANGES = changes();
  private static final ActText<ActPage.Change> TEXT =
      ActText.of(EARLIER, LATER, CHANGES, ComparisonServices.get(InPosition.class)::of);
  private static final ProvisionId TAGGED = new ProvisionId.Occurrence("anx/pnt_6.6.1.1");
  private static final ProvisionId TAG_IN_PARAGRAPH = new ProvisionId.Occurrence("anx/pnt_1.1.2.2");
  private static final ProvisionId TAG_IN_DELETION = new ProvisionId.Occurrence("anx/pnt_1.2.6.2");
  private static final ProvisionId DIRECT_TAG = new ProvisionId.Occurrence("anx/pnt_1.2.3.1");
  // The text keeps a deleted point 6.1.3 and has a live point 6.1.3 after it.
  private static final ProvisionId KEPT = new ProvisionId.Deleted("anx/pnt_6.1.3");
  private static final ProvisionId LIVE_AFTER_KEPT = new ProvisionId.Occurrence("anx/pnt_6.1.3");
  // One deletion keeps points 6.8.1.6 to 6.8.1.9; two of them have a link here.
  private static final ProvisionId KEPT_FIRST = new ProvisionId.Deleted("anx/pnt_6.8.1.6");
  private static final ProvisionId KEPT_THIRD = new ProvisionId.Deleted("anx/pnt_6.8.1.8");

  @Test
  void aReadyPageShowsEachChangeWithItsActAndCountsOnlyTheChangesOfItsAct() {
    var doc = render(AFTER, page(ready(), null), ready(TEXT), null);

    assertThat(doc.select("h1.title").text()).isEqualTo("Aviation security");
    assertThat(doc.select(".which .selected").text())
        .isEqualTo("After 2026/449. Applies from 22 March 2026.");
    assertThat(doc.select(".which a.count").text()).isEqualTo("70 changes");
    assertThat(doc.select(".which a.count").attr("href")).isEqualTo("#change-2");
  }

  @Test
  void aReadyPageSignsEachChangeAndStepsThroughTheChangesOfItsAct() {
    var doc = render(AFTER, page(ready(), null), ready(TEXT), null);

    assertThat(doc.select("a.act-sign")).hasSize(71);
    assertThat(doc.select("a.act-sign.other")).hasSize(1);
    assertThat(doc.select("a.act-sign.other").text()).isEqualTo("2025/920");
    assertThat(doc.select("a.act-sign[data-step]")).hasSize(70);
    assertThat(doc.select("a.act-sign .day").eachText()).contains("Applies from 1 October 2026");
    assertThat(doc.select("a.next-change")).hasSize(69);
  }

  @Test
  void aReadyPageHasTheSwitchTheOutlineAndUniqueIds() {
    var doc = render(AFTER, page(ready(), null), ready(TEXT), null);

    assertThat(doc.select("a.switch").text()).isEqualTo("Hide the changes");
    assertThat(doc.select(".act-outline .changed")).isNotEmpty();
    assertThat(doc.select("[id]").eachAttr("id")).doesNotHaveDuplicates();
  }

  @Test
  void theItemsHaveTheOrderOfTheDesign() {
    var doc = render(AFTER, page(ready(), null), ready(TEXT), null);

    var order =
        doc
            .select(
                "h1.title, p.which, article.act-text, nav.act-outline, aside.act-acts, p.official")
            .stream()
            .map(element -> element.tagName() + "." + element.className())
            .toList();
    assertThat(order)
        .containsExactly(
            "h1.title",
            "p.which",
            "article.act-text",
            "nav.act-outline",
            "aside.act-acts",
            "p.official");
    assertThat(doc.select("p.official a").attr("href"))
        .isEqualTo("https://eur-lex.europa.eu/eli/reg_impl/2015/1998/oj/eng");
    assertThat(doc.select("aside.act-acts a.line").eachText().getFirst()).startsWith("2015/1998");
  }

  @Test
  void eachTagOnThePageOpensTheHistoryOfItsProvisionOrIsNotWritten() {
    // Point 6.6.1.1 has a tag as its first child and a tag in its paragraph.
    var doc = render(AFTER, page(ready(), null), ready(TEXT), null);

    var point = Objects.requireNonNull(doc.getElementById(TAGGED.path()));
    assertThat(point.select("a.tag"))
        .singleElement()
        .satisfies(tag -> {
          assertThat(tag.attr("hx-get")).contains("/history/");
          assertThat(tag.attr("href")).contains("history=anx%2Fpnt_6.6.1.1");
        });
    assertThat(doc.select("text-tag")).isEmpty();
  }

  @Test
  void aKeptDeletionWithALinkHasItsControlAndTheLiveProvisionWithItsEIdHasItsOwn() {
    var doc = render(AFTER, page(ready(), null), ready(TEXT), null);

    var deletion = doc.select("div.deleted[data-deleted=anx/pnt_6.1.3]");
    assertThat(deletion.select("a.tag").eachAttr("href"))
        .singleElement()
        .satisfies(href -> assertThat(href).contains("history=deleted%2Fanx%2Fpnt_6.1.3"));
    assertThat(doc.select("a.tag").eachAttr("href"))
        .filteredOn(href -> href.matches(".*history=anx%2Fpnt_6\\.1\\.3[#&].*"))
        .hasSize(1);
  }

  @Test
  void eachDeletedProvisionWithALinkHasItsControlBesideItsNumberInTheFlowOfTheDeletion() {
    var doc = render(AFTER, page(ready(), null), ready(TEXT), null);

    var deletion = doc.select("div.deleted[data-deleted^=anx/pnt_6.8.1.6]");
    assertThat(deletion.select("> .tag")).isEmpty();
    var provisions = deletion.select("> .deleted-provision");
    assertThat(provisions.eachText()).containsExactly("6.8.1.6", "6.8.1.8");
    assertThat(provisions.select("> a.tag").eachAttr("href"))
        .satisfiesExactly(
            href -> assertThat(href).contains("history=deleted%2Fanx%2Fpnt_6.8.1.6"),
            href -> assertThat(href).contains("history=deleted%2Fanx%2Fpnt_6.8.1.8"));
  }

  @Test
  void theFragmentOfAHistoryKeepsTheChangesHidden() {
    var hidden = AFTER.withChanges(false);

    var doc = render(hidden, page(ready(), null), ready(TEXT), null);

    var point = Objects.requireNonNull(doc.getElementById(TAGGED.path()));
    assertThat(point.select("a.tag").attr("hx-get"))
        .contains("/history/")
        .contains("changes=hidden");
  }

  @Test
  void eachProvisionWithAHistoryHasOneControlAtItsOwnLevelWhateverLevelItsTagsAreAt() {
    // Point 1.1.2.2 has its tag only in a paragraph, point 1.2.6.2 only in a kept deletion, and
    // point 1.2.3.1 as its first child.
    var doc = render(AFTER, page(ready(), null), ready(TEXT), null);

    for (var provision : List.of(TAG_IN_PARAGRAPH, TAG_IN_DELETION, DIRECT_TAG)) {
      var occurrence = Objects.requireNonNull(doc.getElementById(provision.path()));
      assertThat(occurrence.select("a.tag"))
          .as(provision.path())
          .singleElement()
          .satisfies(tag -> {
            assertThat(tag.parent()).isEqualTo(occurrence);
            assertThat(tag.attr("href"))
                .contains("history=" + provision.path().replace("/", "%2F"));
          });
    }
    assertThat(doc.select("p a.tag, p section")).isEmpty();
    var without = Objects.requireNonNull(doc.getElementById("anx/pnt_1.3.1.1"));
    assertThat(without.select("a.tag")).isEmpty();
  }

  @Test
  void aPageWhoseTextsArePreparedShowsTheProgressAndALinkThatLoadsItAgain() {
    var preparation = preparation(new Text.Ready(new TextId(1)), new Text.Waiting(0));
    var doc = render(AFTER, page(new ActPage.Preparing(preparation), null), null, null);

    assertThat(doc.select(".preparing .state").eachText().getFirst())
        .isEqualTo("The viewer is preparing the texts of this act. 1 of 2 texts are ready.");
    assertThat(doc.select(".preparing p").eachAttr("hx-sse:connect")).containsExactly(AFTER.href());
    assertThat(doc.select(".preparing a").attr("href")).isEqualTo(AFTER.href());
    assertThat(doc.select(".which .selected").text()).startsWith("After 2026/449.");
    assertThat(doc.select(".which .count, a.act-sign, a.switch")).isEmpty();
  }

  @Test
  void aPageWhosePreparationFailedOffersToTryAgainOnlyWhereThatCanHelp() {
    var retry = preparation(new Text.Failed(Failure.UNAVAILABLE));
    var once = preparation(new Text.Failed(Failure.NO_FORMEX));

    var failed = version(LocalDate.parse("2026-01-01"));
    var again =
        render(AFTER, page(new ActPage.Failed(retry, failed, null, null), null), null, null);
    var not = render(AFTER, page(new ActPage.Failed(once, failed, null, null), null), null, null);

    assertThat(again.select("form.retry").attr("method")).isEqualTo("post");
    assertThat(not.select("form.retry")).isEmpty();
  }

  @Test
  void aPageWhoseTextFailedNamesThatTextAndLinksToTheTextsOnEachSide() {
    // The shape of 2015/1998 after 2025/920: its text of 21 May 2025 failed, between the texts
    // after 2024/2108 and after 2026/449.
    var failed = version(LocalDate.parse("2025-05-21"));
    var before = line(reference("32024R2108", "2024/2108"), false, false, null);
    var after = line(FEBRUARY_2026, false, false, MARCH);
    var once = preparation(new Text.Failed(Failure.NO_FORMEX));
    var address = AFTER.after(SEPTEMBER_2025.act());

    var doc =
        render(address, page(new ActPage.Failed(once, failed, before, after), null), null, null);

    assertThat(doc.select(".act-text .state").text())
        .isEqualTo(
            "The preparation of the text of 21 May 2025 failed. EUR-Lex has this text ↗ (opens"
                + " EUR-Lex).");
    assertThat(doc.select(".act-text .state a").attr("href"))
        .isEqualTo(failed.eurLex(Language.ENG).toString());
    assertThat(doc.select(".act-text .sides a").eachText())
        .containsExactly("Read the text after 2024/2108", "Read the text after 2026/449");
    assertThat(doc.select(".act-text .sides a").eachAttr("href"))
        .containsExactly(
            address.after(new ActIdentifier("32024R2108")).href(),
            address.after(FEBRUARY_2026.act()).href());
    var adopted =
        render(
            address,
            page(new ActPage.Failed(once, failed, line(ADOPTED, true, false, null), null), null),
            null,
            null);
    assertThat(adopted.select(".act-text .sides a").text()).isEqualTo("Read 2015/1998 as adopted");
    assertThat(adopted.select(".act-text .sides a").attr("href"))
        .isEqualTo(address.adopted().href());
  }

  @Test
  void aPageWithNoTextSaysWhichTextIsMissing() {
    var doc = render(AFTER, page(new ActPage.NoText(), null), null, null);

    assertThat(doc.select(".act-text .state").text())
        .isEqualTo("The Publications Office has no text after 2026/449.");
    assertThat(doc.select("a.act-sign")).isEmpty();
  }

  @Test
  void anActThatNoActChangedHasAStatementInThePlaceOfTheList() {
    var adopted = ActAddress.parse("/eli/reg_impl/2015/1998/eng", null, null).orElseThrow();
    var page =
        new ActPage(
            ADOPTED.act(),
            Language.ENG,
            "Aviation security",
            URI.create("https://eur-lex.europa.eu/eli/reg_impl/2015/1998/oj/eng"),
            line(ADOPTED, true, true, LocalDate.parse("2016-02-01")),
            null,
            new ActPage.Ready(null, stored("2016-02-01", 1)),
            List.of(),
            List.of(),
            List.of(),
            List.of(),
            List.of(),
            Set.of(Language.ENG));
    var doc = render(adopted, page, ready(new ActText<>(LATER, List.of())), null);

    assertThat(doc.select(".which .selected").text())
        .isEqualTo("2015/1998 as adopted. Applies from 1 February 2016.");
    assertThat(doc.select(".act-acts .unamended").text()).isEqualTo("No act changed this act.");
    assertThat(doc.select(".act-acts ol, form.compare, .steps, a.switch, a.act-sign")).isEmpty();
  }

  @Test
  void anOpenChangeShowsItsActItsDayAndTheWordingOnEachSide() {
    var change = CHANGES.get(1);
    var occurrence = change.difference().occurrence();
    var opened =
        new ActPage.OpenChange(
            change,
            new ActPage.Citation(occurrence.kind(), occurrence.num()),
            change.difference().shown(),
            null);
    var address = new ActDetailAddress(AFTER, change.id(), null, null);
    var detail = new ActDetail.Wording(address, opened, null, null, null);

    var doc = render(AFTER, page(ready(), null), ready(TEXT), detail);

    var open = doc.select("section.open-change");
    assertThat(open).hasSize(1);
    assertThat(open.select(".summary").text())
        .startsWith("2026/449 replaced")
        .contains("Applies from 22 March 2026");
    assertThat(open.select(".side").eachText()).containsExactly("Before", "After");
    assertThat(open.select(".wording-side").get(1).text()).isEqualTo("After No text");
    assertThat(open.select("a").eachText()).contains("2026/449 on EUR-Lex", "Close");
    assertThat(open.select("[id]")).isEmpty();
    assertThat(doc.select("[id]").eachAttr("id")).doesNotHaveDuplicates();
  }

  @Test
  void anOpenHistoryListsEachActThatChangedTheProvision() {
    var history =
        new ActPage.History(
            TAGGED,
            ready().later(),
            new ActPage.Citation("point", "6.6.1.1"),
            List.of(
                new ActPage.HistoryEntry(
                    SEPTEMBER_2025,
                    List.of(Modification.INSERTED),
                    applies(
                        SEPTEMBER_2025,
                        new Applying.From(LocalDate.parse("2025-06-01"), false, List.of())),
                    null),
                new ActPage.HistoryEntry(
                    FEBRUARY_2026,
                    List.of(Modification.REPLACED),
                    applies(FEBRUARY_2026, new Applying.From(MARCH, false, List.of())),
                    null)));
    var detail = new ActDetail.History(new ActDetailAddress(AFTER, null, TAGGED, null), history);

    var doc = render(AFTER, page(ready(), null), ready(TEXT), detail);

    var open = doc.select("section.provision-history");
    assertThat(open.select(".history-title").text()).isEqualTo("History of point 6.6.1.1");
    assertThat(open.select(".history-entries li").eachText())
        .containsExactly(
            "2025/920 inserted point 6.6.1.1. Applies from 1 June 2025",
            "2026/449 replaced point 6.6.1.1. Applies from 22 March 2026");
    assertThat(open.select(".history-entries a").eachAttr("href"))
        .allMatch(href -> href.contains("amendment="));
  }

  /**
   * An act replaced the point that holds the point whole, and so wrote its words. The second act is
   * constructed: it changed the point itself.
   */
  @Test
  void aLineOfAChangeAtAProvisionThatHoldsTheProvisionNamesTheHolder() {
    var replacing = reference("32019R0103", "2019/103");
    var history =
        new ActPage.History(
            DIRECT_TAG,
            ready().later(),
            new ActPage.Citation("level", "1.2.3.1"),
            List.of(
                new ActPage.HistoryEntry(FEBRUARY_2026, List.of(Modification.REPLACED), null, null),
                new ActPage.HistoryEntry(
                    replacing,
                    List.of(Modification.REPLACED),
                    null,
                    new ActPage.Citation("level", "1.2.3"))));
    var detail =
        new ActDetail.History(new ActDetailAddress(AFTER, null, DIRECT_TAG, null), history);

    var open =
        render(AFTER, page(ready(), null), ready(TEXT), detail).select("section.provision-history");

    assertThat(open.select(".history-title").text()).isEqualTo("History of 1.2.3.1");
    assertThat(open.select(".history-entries li").eachText())
        .containsExactly("2026/449 replaced 1.2.3.1.", "2019/103 replaced 1.2.3.");
  }

  @Test
  void aComparedPageNamesTheOtherTextAndEndsTheComparisonAtTheSameAddress() {
    var compared = AFTER.comparedWith(SEPTEMBER_2025.act());
    var other = line(SEPTEMBER_2025, false, false, LocalDate.parse("2025-06-01"));

    var doc = render(compared, page(ready(), other), ready(TEXT), null);

    assertThat(doc.select(".which .compared").text())
        .isEqualTo("Compared with the text after 2025/920.");
    assertThat(doc.select(".which a.end").attr("href")).isEqualTo(AFTER.href());
    assertThat(doc.select("form.compare option[selected]").val()).isEqualTo("32025R0920");
  }

  @Test
  void aPageWithTheChangesHiddenGivesOnlyTheirNumberAndTheWayBack() {
    var hidden = AFTER.withChanges(false);

    var doc = render(hidden, page(ready(), null), ready(new ActText<>(LATER, List.of())), null);

    assertThat(doc.select(".which span.count").text()).isEqualTo("70 changes");
    assertThat(doc.select(".which a.count, .steps, a.act-sign, a.next-change")).isEmpty();
    assertThat(doc.select("a.switch").text()).isEqualTo("Show the changes");
    assertThat(doc.select("a.switch").attr("href")).isEqualTo(AFTER.href());
    assertThat(doc.select(".act-outline .changed")).isEmpty();
  }

  @Test
  void anActThatThePublicationsOfficeDidNotTellAboutInTimeGetsALinkToTryAgain() {
    var doc = Jsoup.parse(ActComponents.notAnswered(WORDS, AFTER.href()));

    assertThat(doc.select("h1").text()).isEqualTo("No answer yet");
    assertThat(doc.select("p a").attr("href")).isEqualTo(AFTER.href());
    var none = Jsoup.parse(ActComponents.noPage(WORDS, "act.none.page"));
    assertThat(none.select("p").eachText().getFirst())
        .isEqualTo("The viewer has no page at this address.");
  }

  @Test
  void anAddressOfAGoneFormSaysThatTheActCanExistAndLinksToFind() {
    var doc = Jsoup.parse(ActComponents.noPage(WORDS, "act.none.gone"));

    assertThat(doc.select("h1").text()).isEqualTo("No such page");
    assertThat(doc.select("p").eachText().getFirst())
        .isEqualTo(
            "The viewer does not use this form of address. The act can have a page at a different"
                + " address: find it with its number or its title.");
    assertThat(doc.select("p a").attr("href")).isEqualTo("/");
  }

  @Test
  void theLanguagesOfTheActLinkToTheSameTextInEachLanguage() {
    var doc = Jsoup.parse(ActComponents.languages(WORDS, AFTER, page(ready(), null)));

    assertThat(doc.select("a.language").eachAttr("hreflang")).containsExactly("en", "nl");
    assertThat(doc.select("a.language[aria-current=page]").attr("href")).isEqualTo(AFTER.href());
    assertThat(doc.select("a.language").get(1).attr("href"))
        .isEqualTo(AFTER.in(Language.NLD).href());
  }

  /** The limits of the budget of the page that its HTML can show. */
  @Test
  void theHeadOfThePageKeepsToTheBudget() {
    var doc = render(AFTER, page(ready(), null), ready(TEXT), null);

    var above = doc.select(".act-head h1, .act-head p, p.which");
    assertThat(above).as("viewer lines above the legal text").hasSize(2);
    var sentences = doc.select(".which .selected").text().split("(?<=\\.)\\s+");
    assertThat(sentences).as("viewer sentences above the legal text").hasSize(2);
    assertThat(doc.select(".act-acts li"))
        .allSatisfy(line -> assertThat(DAYS.matcher(line.text()).results().count()).isLessThan(2));
    assertThat(doc.select(".which a, .which button")).as("controls always in view").hasSize(4);
    var viewer = doc.clone();
    viewer.select(".legal-text").remove();
    var visible = viewer.select(".act-page").text();
    assertThat(IDENTIFIERS.matcher(visible).find()).as("identifiers in view").isFalse();
    assertThat(VISIT.matcher(visible).find()).as("words of the day of the visit").isFalse();
    assertThat(doc.select("a.act-sign"))
        .as("one step from the page to a change with its act")
        .allSatisfy(sign -> {
          assertThat(sign.attr("href")).contains("change=");
          assertThat(sign.select(".acts").text()).isNotBlank();
        });
  }

  private static final Pattern DAYS =
      Pattern.compile(
          "\\b\\d{1,2} (January|February|March|April|May|June|July|August"
              + "|September|October|November|December) \\d{4}\\b");
  private static final Pattern IDENTIFIERS = Pattern.compile("\\b[0-9]{5}[A-Z]{1,2}[0-9]{4}");
  private static final Pattern VISIT =
      Pattern.compile("\\b(today|currently|now|in force|no longer)\\b", Pattern.CASE_INSENSITIVE);

  private static Document render(
      ActAddress address, ActPage page, @Nullable ReadyText text, @Nullable ActDetail detail) {
    return Jsoup.parse(ActComponents.theAct(WORDS, address, page, text, detail));
  }

  private static ReadyText ready(ActText<ActPage.Change> text) {
    return new ReadyText(text, null, null);
  }

  private static ActPage.Ready ready() {
    return new ActPage.Ready(stored("2026-01-01", 1), stored("2026-10-01", 2));
  }

  private static Applicability applies(ActPage.Reference act, Applying applying) {
    return new Applicability.Applies(act.act(), applying, List.of(), List.of(), List.of());
  }

  private static ActPage page(ActPage.Texts texts, ActPage.@Nullable ActLine comparedWith) {
    var selected = line(FEBRUARY_2026, false, true, MARCH);
    return new ActPage(
        ADOPTED.act(),
        Language.ENG,
        "Aviation security",
        URI.create("https://eur-lex.europa.eu/eli/reg_impl/2015/1998/oj/eng"),
        selected,
        comparedWith,
        texts,
        CHANGES,
        List.of(
            new ActPage.Section(
                "anx",
                "annex",
                "ANNEX",
                "",
                false,
                true,
                List.of(
                    new ActPage.Section("anx/pnt_6", "point", "6.", "", true, false, List.of())))),
        List.of(
            TAGGED,
            TAG_IN_PARAGRAPH,
            TAG_IN_DELETION,
            DIRECT_TAG,
            KEPT,
            LIVE_AFTER_KEPT,
            KEPT_FIRST,
            KEPT_THIRD),
        List.of(
            line(ADOPTED, true, false, LocalDate.parse("2016-02-01")),
            line(SEPTEMBER_2025, false, false, LocalDate.parse("2025-06-01")),
            selected),
        List.of(),
        Set.of(Language.ENG, Language.NLD));
  }

  private static ActPage.ActLine line(
      ActPage.Reference act, boolean adopted, boolean selected, @Nullable LocalDate applies) {
    return new ActPage.ActLine(act, null, adopted, applies, List.of(), null, selected);
  }

  private static List<ActPage.Change> changes() {
    var differences =
        ComparisonServices.get(Differ.class)
            .differences(
                EARLIER, LegalTexts.tagging(EARLIER), LATER, LegalTexts.tagging(LATER), Set.of())
            .differences();
    var changes = new ArrayList<ActPage.Change>();
    for (var at = 0; at < differences.size(); at++) {
      var other = at == 0;
      var by = by(other ? SEPTEMBER_2025 : FEBRUARY_2026, at == 2 ? OCTOBER : null);
      changes.add(change(differences.get(at), by, !other));
    }
    return changes;
  }

  private static ActPage.Change change(Difference difference, ActPage.ByAct by, boolean counts) {
    return new ActPage.Change(
        difference, List.of(by), List.of(), null, Modification.REPLACED, counts);
  }

  private static ActPage.ByAct by(ActPage.Reference act, @Nullable LocalDate different) {
    var applying = new Applying.From(MARCH, false, List.of());
    return new ActPage.ByAct(
        act,
        Modification.REPLACED,
        new Applicability.Applies(act.act(), applying, List.of(), List.of(), List.of()),
        different == null ? null : new Applying.From(different, false, List.of()));
  }

  private static Preparation preparation(Text... texts) {
    var all = new LinkedHashMap<Version, Text>();
    for (var at = 0; at < texts.length; at++) {
      all.put(version(LocalDate.parse("2026-01-01").plusDays(at)), texts[at]);
    }
    return new Preparation(
        ADOPTED.act(), Language.ENG, Instant.parse("2026-11-06T08:00:00Z"), null, all, 0);
  }

  private static ActPage.StoredText stored(String day, long id) {
    return new ActPage.StoredText(version(LocalDate.parse(day)), new TextId(id));
  }

  private static Version version(LocalDate day) {
    return new Version(
        Version.Kind.CONSOLIDATED,
        day,
        "02015R1998-" + day.toString().replace("-", ""),
        false,
        List.of(),
        Set.of(Language.ENG),
        Map.of());
  }

  private static ActPage.Reference reference(String celex, String cited) {
    return new ActPage.Reference(
        new ActIdentifier(celex), cited, URI.create("https://eur-lex.europa.eu/" + celex));
  }
}
