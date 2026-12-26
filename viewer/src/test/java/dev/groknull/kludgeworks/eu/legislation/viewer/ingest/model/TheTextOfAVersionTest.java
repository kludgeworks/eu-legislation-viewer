// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.ingest.model;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.IngestServices;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

/** The rule the-formex-of-a-different-document, on the numbers of real documents. */
class TheTextOfAVersionTest {
  private static final TheFormexOfADifferentDocument RULE =
      IngestServices.get(TheFormexOfADifferentDocument.class);

  private static boolean theFormexOfADifferentDocument(
      String filedUnder, boolean consolidated, @Nullable LocalDate starts) {
    return RULE.answer(new TheFormexOfADifferentDocument.Facts(filedUnder, consolidated, starts));
  }

  @Test
  void refusesADifferentVersionOfTheConsolidation() {
    assertThat(
            theFormexOfADifferentDocument("02013D0255-20160529", true, LocalDate.of(2016, 10, 1)))
        .isTrue();
  }

  @Test
  void refusesADocumentOfTheOfficialJournalWithTheNumberOfAConsolidatedVersion() {
    assertThat(theFormexOfADifferentDocument("01997L0024-20131211", false, null)).isTrue();
  }

  @Test
  void refusesAConsolidatedTextWithTheNumberOfADocumentOfTheOfficialJournal() {
    assertThat(theFormexOfADifferentDocument("32020XG0131(01)", true, LocalDate.of(2020, 1, 31)))
        .isTrue();
  }

  @Test
  void acceptsAConsolidatedTextWithItsNumber() {
    assertThat(
            theFormexOfADifferentDocument("02015R1998-20260322", true, LocalDate.of(2026, 3, 22)))
        .isFalse();
  }

  @Test
  void acceptsADocumentOfTheOfficialJournalWithItsNumber() {
    assertThat(theFormexOfADifferentDocument("32015R1998", false, null)).isFalse();
  }
}
