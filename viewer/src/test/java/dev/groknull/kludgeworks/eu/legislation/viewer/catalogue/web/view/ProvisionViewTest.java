// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CatalogueServices;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ProvisionId;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TextTags;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra.RecordedActs;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheHistory;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheVersions;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

/**
 * Tests the words of the history of a provision of 2015/1998 on the Read page. The versions, the
 * dates and the changes are Cellar's, recorded. 2017/815 and 2019/103 each replaced point 4.1.3.1
 * of the Annex.
 */
class ProvisionViewTest {
  private static final TheHistory HISTORY = CatalogueServices.get(TheHistory.class);

  static final Act AVSEC = RecordedActs.act(new ActIdentifier("32015R1998"));
  static final LocalDate TODAY = LocalDate.of(2026, 11, 17);
  static final String POINT = "anx/pnt_4.1.3.1";
  static final Version READING =
      AVSEC.timeline().startingOn(LocalDate.of(2026, 10, 1)).orElseThrow();
  static final String ARTICLE = "art_9";
  static final List<String> OCCURRENCES =
      List.of("anx", "anx/pnt_4", "anx/pnt_4.1", "anx/pnt_4.1.3", POINT, ARTICLE);

  private static ProvisionView history(String occurrence, Map<Version, TextTags> texts) {
    return ProvisionView.of(
        HISTORY.provisionOn(
            HISTORY.of(AVSEC, Language.ENG),
            READING,
            new ProvisionId.Occurrence(occurrence),
            texts,
            TODAY),
        TODAY,
        ReadFixtures.inTheLanguage(AVSEC, Language.ENG, TODAY),
        Citing.cite(AVSEC),
        Citing.plain());
  }

  /**
   * Returns the history of {@code provision} on {@code day} in the text of {@code act} on that day,
   * whose only built text is {@code text}. The act is recorded.
   */
  private static ProvisionView history(
      String celex, LocalDate day, ProvisionId provision, TextTags text) {
    var act = RecordedActs.act(new ActIdentifier(celex));
    var reading =
        CatalogueServices.get(TheVersions.class)
            .applicableOn(act.timeline(), day, Language.ENG)
            .orElseThrow();
    return ProvisionView.of(
        HISTORY.provisionOn(
            HISTORY.of(act, Language.ENG), reading, provision, Map.of(reading, text), day),
        TODAY,
        ReadFixtures.inTheLanguage(act, Language.ENG, TODAY),
        Citing.cite(act),
        Citing.plain());
  }

  @Test
  void listsTheActsThatChangedTheProvisionNewestFirstWithALinkToEachChange() {
    var view =
        history(
            POINT,
            Map.of(
                READING,
                new TextTags(
                    OCCURRENCES,
                    Set.copyOf(OCCURRENCES),
                    Map.of(),
                    Map.of(),
                    Set.of(),
                    Map.of(),
                    Map.of(),
                    Set.of())));

    assertThat(said(view.heading())).startsWith("History of ").doesNotContain("this provision");
    assertThat(said(view.count())).endsWith(" amending acts changed it");
    var own =
        view.lines().stream().filter(line -> "replaced it.".equals(said(line.words()))).toList();
    assertThat(own).extracting(ProvisionView.Line::act).containsExactly("2019/103", "2017/815");
    var oldest = own.getLast();
    assertThat(oldest.href()).isEqualTo("/eli/reg_impl/2015/1998/eng/history/32017R0815");
    assertThat(oldest.change())
        .isEqualTo("/eli/reg_impl/2015/1998/eng/history/32017R0815#at-AN_PO_4.1.3.1");
    assertThat(said(oldest.statement())).startsWith("Applies from 1 June 2017");
    assertThat(oldest.tone()).isNull();
    assertThat(view.unknown()).isNull();
  }

  @Test
  void offersTheComparisonOfTheWordingIfTwoActsChangedTheProvision() {
    var view =
        history(
            POINT,
            Map.of(
                READING,
                new TextTags(
                    OCCURRENCES,
                    Set.copyOf(OCCURRENCES),
                    Map.of(),
                    Map.of(),
                    Set.of(),
                    Map.of(),
                    Map.of(),
                    Set.of())));

    assertThat(view.compare())
        .startsWith("/eli/reg_impl/2015/1998/eng/compare?from=2016-02-29&to=2026-10-01")
        .endsWith("&occurrence=anx%2Fpnt_4.1.3.1");
  }

  @Test
  void theTenseObeysTheDayAndTheAddressKeepsTheDay() {
    var day = LocalDate.of(2017, 5, 1);
    var view =
        ProvisionView.of(
            HISTORY.provisionOn(
                HISTORY.of(AVSEC, Language.ENG),
                READING,
                new ProvisionId.Occurrence(POINT),
                Map.of(
                    READING,
                    new TextTags(
                        OCCURRENCES,
                        Set.copyOf(OCCURRENCES),
                        Map.of(),
                        Map.of(),
                        Set.of(),
                        Map.of(),
                        Map.of(),
                        Set.of())),
                day),
            TODAY,
            ReadFixtures.inTheLanguage(AVSEC, Language.ENG, TODAY),
            Citing.cite(AVSEC),
            Citing.plain());

    var oldest =
        view.lines().stream()
            .filter(line -> line.act().equals("2017/815"))
            .findFirst()
            .orElseThrow();
    assertThat(said(oldest.statement())).isEqualTo("Was not yet in force.");
    assertThat(oldest.tone()).isEqualTo("not-in-force");
    assertThat(oldest.href()).endsWith("/history/32017R0815?on=2017-05-01");
  }

  @Test
  void anActThatOnlyTheTextTagsTheProvisionWithChangedIt() {
    var tagged = new ActIdentifier("32020R0910");
    var view =
        history(
            ARTICLE,
            Map.of(
                READING,
                new TextTags(
                    OCCURRENCES,
                    Set.copyOf(OCCURRENCES),
                    Map.of(tagged, Set.of(ARTICLE)),
                    Map.of(),
                    Set.of(tagged),
                    Map.of(),
                    Map.of(),
                    Set.of())));

    assertThat(said(view.heading())).isEqualTo("History of this provision");
    assertThat(said(view.count())).isEqualTo("1 amending act changed it");
    assertThat(view.lines())
        .extracting(ProvisionView.Line::act, line -> said(line.words()), ProvisionView.Line::change)
        .containsExactly(tuple("2020/910", "changed it.", null));
    assertThat(view.compare()).isNull();
  }

  @Test
  void anActThatOnlyTheTextTagsTheProvisionWithHasItsDateOnAPastDay() {
    var tagged = new ActIdentifier("32020R0910");
    var texts =
        Map.of(
            READING,
            new TextTags(
                OCCURRENCES,
                Set.copyOf(OCCURRENCES),
                Map.of(tagged, Set.of(ARTICLE)),
                Map.of(),
                Set.of(tagged),
                Map.of(),
                Map.of(),
                Set.of()));
    var view =
        ProvisionView.of(
            HISTORY.provisionOn(
                HISTORY.of(AVSEC, Language.ENG),
                READING,
                new ProvisionId.Occurrence(ARTICLE),
                texts,
                READING.date()),
            TODAY,
            ReadFixtures.inTheLanguage(AVSEC, Language.ENG, TODAY),
            Citing.cite(AVSEC),
            Citing.plain());

    assertThat(view.lines())
        .singleElement()
        .extracting(line -> said(line.statement()))
        .asString()
        .startsWith("Applied from ");
  }

  @Test
  void saysThatTheDataNamesNoActForAProvisionThatNoActChanged() {
    var view =
        history(
            ARTICLE,
            Map.of(
                READING,
                new TextTags(
                    OCCURRENCES,
                    Set.copyOf(OCCURRENCES),
                    Map.of(),
                    Map.of(),
                    Set.of(),
                    Map.of(),
                    Map.of(),
                    Set.of())));

    assertThat(view.lines()).isEmpty();
    assertThat(view.count()).isNull();
    assertThat(said(view.unknown()))
        .isEqualTo("The data names no act that changed this provision.");
  }

  @Test
  void theOccurrencesWithAHistoryToShowAreTheChangedOccurrences() {
    var occurrences =
        HISTORY.withAHistory(
            AVSEC,
            Language.ENG,
            READING,
            Map.of(
                READING,
                new TextTags(
                    OCCURRENCES,
                    Set.copyOf(OCCURRENCES),
                    Map.of(),
                    Map.of(),
                    Set.of(),
                    Map.of(),
                    Map.of(),
                    Set.of())));

    assertThat(occurrences)
        .contains(new ProvisionId.Occurrence(POINT))
        .doesNotContain(new ProvisionId.Occurrence(ARTICLE));
  }

  @Test
  void aNewerActNamedByATagComesFirstAndItsComparisonEndsAtTheText() {
    var tagged = new ActIdentifier("32017R2226");
    var point = "art_10/par_1/pnt_k";
    var view =
        history(
            "32008R0767",
            LocalDate.of(2017, 12, 29),
            new ProvisionId.Occurrence(point),
            new TextTags(
                List.of("art_10", "art_10/par_1", point),
                Set.of("art_10", "art_10/par_1", point),
                Map.of(tagged, Set.of(point)),
                Map.of(),
                Set.of(tagged),
                Map.of(),
                Map.of(),
                Set.of()));

    assertThat(view.lines())
        .extracting(ProvisionView.Line::act)
        .containsExactly("2017/2226", "Reg. (EC) 810/2009", "Reg. (EC) 810/2009");
    assertThat(view.compare()).contains("&to=2017-12-29");
  }

  @Test
  void aDeletedArticleThatTheTextKeepsHasTheChangeOfTheActThatRepealedIt() {
    var repealing = new ActIdentifier("32019R2072");
    var view =
        history(
            "32018R2019",
            LocalDate.of(2025, 6, 23),
            new ProvisionId.Deleted("art_2"),
            new TextTags(
                List.of("art_1", "art_2", "art_3"),
                Set.of("art_1", "art_3"),
                Map.of(),
                Map.of(repealing, Set.of("art_2")),
                Set.of(repealing),
                Map.of(),
                Map.of(),
                Set.of()));

    assertThat(said(view.heading())).isEqualToIgnoringCase("History of Article 2");
    assertThat(said(view.count())).isEqualTo("1 amending act changed it");
    assertThat(view.lines())
        .singleElement()
        .satisfies(line -> {
          assertThat(line.act()).isEqualTo("2019/2072");
          assertThat(said(line.words())).isEqualTo("repealed it.");
          assertThat(said(line.statement())).startsWith("Applied from 14 December 2019");
          assertThat(line.change()).contains("#at-AR_2");
        });
    assertThat(view.compare()).isNull();
  }

  @Test
  void aDeletedPointWithNoChangeOfItsActAtItHasTheDayOfTheChangeAtThePointThatHoldsIt() {
    var deleting = new ActIdentifier("32009R0810");
    var view =
        history(
            "32008R0767",
            LocalDate.of(2025, 10, 12),
            new ProvisionId.Deleted("art_4/pnt_1/pnt_b"),
            new TextTags(
                List.of("art_4", "art_4/pnt_1", "art_4/pnt_1/pnt_a", "art_4/pnt_1/pnt_b"),
                Set.of("art_4", "art_4/pnt_1", "art_4/pnt_1/pnt_a"),
                Map.of(),
                Map.of(deleting, Set.of("art_4/pnt_1/pnt_b")),
                Set.of(deleting),
                Map.of(),
                Map.of(),
                Set.of()));

    assertThat(view.lines())
        .singleElement()
        .satisfies(line -> {
          assertThat(line.act()).endsWith(" 810/2009");
          assertThat(said(line.words())).isEqualTo("deleted it.");
          assertThat(said(line.statement())).startsWith("Applied from 5 April 2010");
          assertThat(line.change()).isNull();
        });
  }

  @Test
  void theTitleHasTheChangeOfTheActThatReplacedIt() {
    var replacing = new ActIdentifier("32019L2034");
    var view =
        history(
            "32013L0036",
            LocalDate.of(2026, 1, 11),
            new ProvisionId.Title(),
            new TextTags(
                List.of("art_1"),
                Set.of("art_1"),
                Map.of(),
                Map.of(),
                Set.of(replacing),
                Map.of(),
                Map.of(),
                Set.of(replacing)));

    assertThat(said(view.heading())).isEqualTo("History of the title");
    assertThat(view.lines())
        .singleElement()
        .satisfies(line -> {
          assertThat(line.act()).isEqualTo("2019/2034");
          assertThat(said(line.words())).isEqualTo("replaced it.");
          assertThat(line.change()).endsWith("#at-TIT");
        });
    assertThat(view.compare()).isNull();
  }

  /** Returns {@code message} as the English bundle says it, or null for no message. */
  private static @Nullable String said(@Nullable Message message) {
    return message == null ? null : Words.in(Locale.UK).text(message);
  }
}
