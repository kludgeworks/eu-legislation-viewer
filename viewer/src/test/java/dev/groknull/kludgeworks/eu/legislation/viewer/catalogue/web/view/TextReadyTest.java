// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.ReadComponents;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.DivergenceNotesView.DivergenceNote;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Outline;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words;
import java.util.List;
import java.util.Locale;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.junit.jupiter.api.Test;

/**
 * Tests the divergence notes of a built text. The script of the page reads {@code data-end} and
 * {@code data-heading} as the string "true". The notes are constructed: one of each kind that
 * holds, and one of each kind that does not hold.
 */
class TextReadyTest {
  private static final Message PLACES =
      Message.of("note.places").with("places", "Article 18a, Article 50a");

  @Test
  void aPendingNoteThatHoldsIsAtTheEndOfTheOccurrence() {
    var page = written();

    assertThat(page.expectFirst("p.pending-note[data-occurrence=art_1]").attr("data-end"))
        .isEqualTo("true");
    assertThat(page.expectFirst("p.pending-note[data-occurrence=art_2]").hasAttr("data-end"))
        .isFalse();
  }

  @Test
  void aProspectiveNoteThatHoldsIsBesideTheHeadingOnly() {
    var page = written();

    assertThat(page.expectFirst("p.prospective-note[data-occurrence=art_3]").attr("data-heading"))
        .isEqualTo("true");
    assertThat(
            page.expectFirst("p.prospective-note[data-occurrence=art_4]").hasAttr("data-heading"))
        .isFalse();
  }

  private static Document written() {
    var notes =
        new DivergenceNotesView(
            List.of(
                note("art_1", true, true),
                note("art_2", true, false),
                note("art_3", false, true),
                note("art_4", false, false)));
    var ready =
        new ReadPage.TextRegion.Ready(
            "/content/1",
            "text-1",
            Outline.empty(),
            new TagsView(List.of()),
            notes,
            "/eli/reg_impl/2015/1998/2021-12-31/eng/provision",
            List.of(),
            "/eli/reg_impl/2015/1998/2021-12-31/eng",
            "https://eur-lex.europa.eu/legal-content/EN/TXT/?uri=CELEX:02015R1998-20211231");
    return Jsoup.parse(ReadComponents.textReady(Words.in(Locale.UK), ready));
  }

  private static DivergenceNote note(String occurrence, boolean pending, boolean holds) {
    return new DivergenceNote(
        occurrence, pending, holds, PLACES, "2019/103", "/eli/reg_impl/2019/103/eng");
  }
}
