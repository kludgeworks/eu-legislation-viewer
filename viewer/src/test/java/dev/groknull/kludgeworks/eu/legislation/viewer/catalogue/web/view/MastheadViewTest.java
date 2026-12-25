// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDates;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CatalogueServices;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Publication;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Timeline;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra.RecordedActs;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheHistory;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheVersions;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.MastheadView.Choice;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.assertj.core.groups.Tuple;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

/**
 * Tests the head of the page of 2015/1998, made by {@link MastheadView}. The data is Cellar's
 * answer, recorded. The versions are in 23 languages, without Irish. The titles are in the same 23
 * languages.
 */
class MastheadViewTest {
  private static final TheHistory HISTORY = CatalogueServices.get(TheHistory.class);
  private static final TheVersions VERSIONS = CatalogueServices.get(TheVersions.class);

  static final Act AVSEC = RecordedActs.act(new ActIdentifier("32015R1998"));
  static final Version VERSION =
      AVSEC.timeline().startingOn(LocalDate.of(2021, 12, 31)).orElseThrow();
  static final LocalDate ASKED = LocalDate.of(2022, 1, 10);

  @Test
  void titlesTheActInThePagesLanguageAndLinksItsIdsToEurLex() {
    var head = MastheadView.reading(HISTORY.of(AVSEC, Language.FRA), VERSION, ASKED);
    assertThat(head.title()).startsWith("Règlement d'exécution (UE) 2015/1998 de la Commission");
    assertThat(head.titleLanguage()).isEqualTo("fr");
    assertThat(head.eli()).isEqualTo("eli/reg_impl/2015/1998/oj");
    assertThat(head.eliHref()).isEqualTo("https://eur-lex.europa.eu/eli/reg_impl/2015/1998/oj");
    assertThat(head.celexHref())
        .isEqualTo("https://eur-lex.europa.eu/legal-content/FR/TXT/?uri=CELEX:32015R1998");
  }

  @Test
  void splitsAnEnglishTitleAfterItsDate() {
    var head = MastheadView.reading(HISTORY.of(AVSEC, Language.ENG), VERSION, ASKED);
    assertThat(head.title())
        .isEqualTo("Commission Implementing Regulation (EU) 2015/1998 of 5 November 2015");
    assertThat(head.subject()).startsWith("laying down detailed measures");
    assertThat(MastheadView.reading(HISTORY.of(AVSEC, Language.FRA), VERSION, ASKED).subject())
        .isNull();
  }

  @Test
  void titlesItInEnglishWhereCellarHasNoTitleInTheLanguage() {
    var head = MastheadView.reading(HISTORY.of(AVSEC, Language.GLE), VERSION, ASKED);
    assertThat(head.title()).startsWith("Commission Implementing Regulation (EU) 2015/1998");
    assertThat(head.titleLanguage()).isEqualTo("en");
  }

  @Test
  void listsAllTheLanguagesInTheEusOrderGreyingThoseTheVersionIsntIn() {
    var head = MastheadView.reading(HISTORY.of(AVSEC, Language.FRA), VERSION, ASKED);
    assertThat(head.language()).isEqualTo("français");
    assertThat(head.languages())
        .hasSize(24)
        .extracting(Choice::iso)
        .startsWith("bg", "es", "cs")
        .endsWith("fi", "sv");
    assertThat(head.languages())
        .filteredOn(Choice::current)
        .singleElement()
        .extracting(Choice::name, Choice::href)
        .containsExactly("français", "/eli/reg_impl/2015/1998/2022-01-10/fra");
    assertThat(head.languages())
        .filteredOn(choice -> choice.iso().equals("de"))
        .singleElement()
        .extracting(Choice::name, Choice::href)
        .containsExactly("Deutsch", "/eli/reg_impl/2015/1998/2022-01-10/deu");
    assertThat(head.languages())
        .filteredOn(choice -> choice.missing() != null)
        .singleElement()
        .extracting(Choice::name, Choice::href, choice -> said(choice.missing()))
        .containsExactly("Gaeilge", null, "Not for this text");
  }

  @Test
  void greysALanguageThatHasNoTextForADayComparedSayingWhich() {
    var from = AVSEC.timeline().versions().getFirst();
    var head =
        MastheadView.comparing(
            HISTORY.of(AVSEC, Language.ENG),
            from.date(),
            VERSION.date().plusDays(3),
            null,
            VERSIONS.languagesOn(AVSEC.timeline(), from.date()),
            VERSIONS.languagesOn(AVSEC.timeline(), VERSION.date().plusDays(3)));
    assertThat(head.languages())
        .filteredOn(choice -> choice.missing() != null)
        .extracting(Choice::name, choice -> said(choice.missing()))
        .contains(Tuple.tuple("Gaeilge", "No text in Irish for the two days"));
    // No tab opens Compare. On the Compare page, the history and Read are links.
    assertThat(head.history()).isNotNull();
    assertThat(head.read()).isNotNull();
    // The switch keeps the days asked, not the first days of their versions.
    assertThat(head.languages())
        .filteredOn(choice -> choice.name().equals("Deutsch"))
        .extracting(Choice::href)
        .singleElement()
        .asString()
        .endsWith("to=" + VERSION.date().plusDays(3));
    // It keeps the provision that the page is limited to.
    assertThat(
            MastheadView.comparing(
                    HISTORY.of(AVSEC, Language.ENG),
                    from.date(),
                    VERSION.date().plusDays(3),
                    "anx/pnt_1",
                    VERSIONS.languagesOn(AVSEC.timeline(), from.date()),
                    VERSIONS.languagesOn(AVSEC.timeline(), VERSION.date().plusDays(3)))
                .languages())
        .filteredOn(choice -> choice.name().equals("Deutsch"))
        .extracting(Choice::href)
        .singleElement()
        .asString()
        .endsWith("&occurrence=anx%2Fpnt_1");
  }

  @Test
  void labelsTheHistoryWithTheNumberOfAmendingActs() {
    var head = MastheadView.reading(HISTORY.of(AVSEC, Language.ENG), VERSION, ASKED);
    assertThat(said(head.historyLabel()))
        .isEqualTo("Amending acts (%s)", HISTORY.amendingActsOf(AVSEC, Language.ENG).size());
    assertThat(head.historyEmpty()).isFalse();
  }

  @Test
  void saysThatTheHistoryIsEmptyForAnActWithNoAmendingActAndNoCorrigendum() {
    var alone =
        new Act(
            AVSEC.id(),
            AVSEC.eli(),
            AVSEC.type(),
            AVSEC.titles(),
            AVSEC.dateOfDocument(),
            AVSEC.inForce(),
            AVSEC.endOfValidity(),
            List.of(),
            new Timeline(List.of(AVSEC.timeline().first())),
            new ActDates(AVSEC.id(), AVSEC.dates().own(), Map.of()),
            List.of(),
            Map.of());
    var head =
        MastheadView.reading(HISTORY.of(alone, Language.ENG), alone.timeline().first(), ASKED);
    assertThat(said(head.historyLabel())).isEqualTo("Amending acts (0)");
    assertThat(head.historyEmpty()).isTrue();
  }

  @Test
  void namesTheCorrigendaWhereTheyAreAllThatTheHistoryShows() {
    var corrigendum = new ActIdentifier("32015R1998R(01)");
    var first = AVSEC.timeline().first();
    var corrected =
        new Act(
            AVSEC.id(),
            AVSEC.eli(),
            AVSEC.type(),
            AVSEC.titles(),
            AVSEC.dateOfDocument(),
            AVSEC.inForce(),
            AVSEC.endOfValidity(),
            List.of(),
            new Timeline(
                List.of(
                    first,
                    new Version(
                        Version.Kind.CONSOLIDATED,
                        first.date().plusDays(30),
                        "02015R1998-corrected",
                        false,
                        List.of(corrigendum),
                        first.languages(),
                        Map.of()))),
            new ActDates(AVSEC.id(), AVSEC.dates().own(), Map.of()),
            List.of(),
            Map.of(corrigendum, new Publication(null, Map.of(Language.ENG, "Corrigendum"), null)));
    var head = MastheadView.reading(HISTORY.of(corrected, Language.ENG), first, ASKED);
    assertThat(said(head.historyLabel())).isEqualTo("Amending acts (0) · Corrigenda (1)");
    assertThat(head.historyEmpty()).isFalse();
  }

  /** Returns {@code message} as the English bundle says it, or null for no message. */
  private static @Nullable String said(@Nullable Message message) {
    return message == null ? null : Words.in(Locale.UK).text(message);
  }
}
